"""Deterministic, tiered product search.

Ranking (lower tier = shown first):
  1  exact product name (case-insensitive)
  2  normalised name — ignores case, extra spaces, harmless punctuation, the
     "Organic"/"Cold-Pressed" prefix, or matches the bracketed alternate name
     ("Finger Millet" for "Organic Ragi (Finger Millet)")
  3  approved alias (admin-managed `aliases` field — never auto-generated)
  4  every meaningful query word appears in the product name
  5  every meaningful query word appears in the category / sub-category name

Descriptions, ingredient text and the legacy `search_keywords` blob are NOT
matched, so "Oats" no longer pulls in muesli and "Mustard Seeds" no longer
returns Mustard Oil. There is no fuzzy fallback into results: a misspelling
only produces a `did_you_mean` suggestion.
"""
import re
import difflib
import logging

from db import db

logger = logging.getLogger("aaharnest.search")

# Words that describe processing/positioning rather than the product itself.
FILLER = {"organic", "cold", "pressed", "pure", "natural", "the", "and", "of", "with", "a", "an", "for", "buy"}
_PUNCT = re.compile(r"[^\w\s\u0900-\u0DFF]", re.UNICODE)  # keep Indic letters + vowel signs
_SPACES = re.compile(r"\s+")
LOCAL_FIELDS = ("odia_name", "hindi_name", "bengali_name")


def normalize(s: str) -> str:
    """Lowercase, strip punctuation (hyphens, brackets, &, …) and collapse spaces."""
    return _SPACES.sub(" ", _PUNCT.sub(" ", (s or "").lower())).strip()


def _stem(t: str) -> str:
    # conservative plural folding: oats→oat, seeds→seed, dals→dal, pulses→pulse
    if len(t) > 3 and t.endswith("s") and not t.endswith("ss"):
        return t[:-1]
    return t


def tokens(s: str) -> list[str]:
    return [_stem(t) for t in normalize(s).split() if len(t) > 1 or t.isdigit()]


def meaningful(toks: list[str]) -> list[str]:
    core = [t for t in toks if t not in FILLER]
    return core or toks


def clean_aliases(raw) -> list[str]:
    """Trim, collapse spaces and de-duplicate (case-insensitive) a list of aliases."""
    out, seen = [], set()
    for a in raw or []:
        a = _SPACES.sub(" ", str(a)).strip()
        n = normalize(a)
        if n and n not in seen:
            seen.add(n)
            out.append(a)
    return out


def alias_fields(aliases: list[str]) -> dict:
    """Derived, indexable fields stored next to `aliases`."""
    return {
        "aliases_norm": [normalize(a) for a in aliases],
        "alias_tokens": sorted({t for a in aliases for t in tokens(a)}),
    }


def _name_parts(name: str):
    base = re.sub(r"\(.*?\)", " ", name or "")
    paren = " ".join(re.findall(r"\((.*?)\)", name or ""))
    return base, paren


def _cat_names(cats: dict, p: dict) -> list[str]:
    return [x for x in (cats.get(p.get("category")), p.get("subcategory")) if x]


def classify(q: str, p: dict, cats: dict) -> tuple[int, str] | None:
    """Return (tier, match_type) for product `p`, or None if it does not match."""
    qn = normalize(q)
    qt = meaningful(tokens(q))
    if not qn or not qt:
        return None
    qset = set(qt)
    name = p.get("name") or ""
    if name.strip().lower() == q.strip().lower():
        return 1, "exact"
    base, paren = _name_parts(name)
    core_variants = {
        " ".join(meaningful(tokens(name))),
        " ".join(meaningful(tokens(base))),
    }
    if paren:
        core_variants.add(" ".join(meaningful(tokens(paren))))
    if normalize(name) == qn or " ".join(qt) in core_variants:
        return 2, "name"
    for a in p.get("aliases") or []:
        at = set(meaningful(tokens(a)))
        if at and qset <= at:
            return 3, "alias"
    for f in LOCAL_FIELDS:
        for a in re.split(r"[,(/)]", p.get(f) or ""):
            at = set(meaningful(tokens(a)))
            if at and qset <= at:
                return 3.5, "local"
    if qset <= set(tokens(name)):
        return 4, "partial"
    for cn in _cat_names(cats, p):
        if qset <= set(tokens(cn)):
            return 5, "category"
    return None


async def _category_map() -> dict:
    cats = await db.categories.find({}, {"_id": 0, "slug": 1, "name": 1}).to_list(200)
    return {c["slug"]: c["name"] for c in cats}


def _candidate_filter(q: str, cats: dict) -> dict:
    """Cheap Mongo pre-filter so ranking only touches plausible documents."""
    qt = meaningful(tokens(q))
    ors = [{"name": {"$regex": rf"\b{re.escape(t)}", "$options": "i"}} for t in qt]
    ors.append({"alias_tokens": {"$all": qt}})
    for f in LOCAL_FIELDS:
        ors.append({f: {"$regex": re.escape(qt[0]), "$options": "i"}})
    hit_cats = [slug for slug, nm in cats.items() if set(qt) <= set(tokens(nm))]
    if hit_cats:
        ors.append({"category": {"$in": hit_cats}})
    ors.append({"subcategory": {"$regex": rf"\b{re.escape(qt[0])}", "$options": "i"}})
    return {"$or": ors}


async def rank_products(q: str, base_query: dict, limit: int = 400) -> list[dict]:
    """Return matching product docs (raw) in rank order, each tagged with
    `_tier` / `match_type`. `base_query` carries the caller's normal filters.
    Hindi/Odia-script queries (e.g. from voice search) are also tried as their
    English-letter transliteration, snapped to real catalogue words."""
    hits = await _rank_one(q, base_query, limit)
    if INDIC.search(q or ""):
        latin = await transliterate_to_catalogue(q)
        if latin:
            seen = {h["slug"] for h in hits}
            hits += [h for h in await _rank_one(latin, base_query, limit) if h["slug"] not in seen]
    return hits


INDIC = re.compile(r"[\u0900-\u097F\u0B00-\u0B7F]")

# Generic Hindi/Odia kitchen words (transliterated) → the English word used in
# product names. Dictionary words only — product-specific names stay admin-managed.
GLOSSARY = {
    "dali": "dal", "tel": "oil", "tela": "oil", "tail": "oil", "chaval": "rice", "chawal": "rice", "chaula": "rice",
    "chaul": "rice", "atta": "flour", "ata": "flour", "sarson": "mustard", "sarason": "mustard", "sorisa": "mustard", "sorisha": "mustard", "sorish": "mustard",
    "mung": "moong", "muga": "moong", "jira": "cumin", "jeera": "cumin", "dhaniya": "coriander", "dhania": "coriander",
    "gud": "jaggery", "guda": "jaggery", "chana": "chana", "buta": "chana", "til": "sesame", "rasi": "sesame",
    "mirch": "chilli", "lanka": "chilli", "kaju": "cashew", "badam": "almond", "nariyal": "coconut", "nadia": "coconut",
    "chai": "tea", "cha": "tea", "ots": "oat", "oatsa": "oat", "jai": "oat", "daal": "dal", "dala": "dal", "masur": "masoor", "arhar": "toor", "harada": "toor", "biri": "urad",
}


def _translit_raw(q: str) -> str:
    from indic_transliteration import sanscript
    from indic_transliteration.sanscript import transliterate
    out = []
    for w in q.split():
        if re.search(r"[\u0B00-\u0B7F]", w):
            t = transliterate(w, sanscript.ORIYA, sanscript.ITRANS)
            schwa = False
        elif re.search(r"[\u0900-\u097F]", w):
            t = transliterate(w, sanscript.DEVANAGARI, sanscript.ITRANS)
            schwa = True  # Hindi drops the final inherent "a" (दाल → dal)
        else:
            out.append(w)
            continue
        t = t.replace("M", "n").replace(".n", "n").replace("~N", "n").replace("~n", "n")
        t = t.lower().replace("aa", "a").replace("ii", "i").replace("uu", "u").replace("^", "").replace(".", "")
        t = re.sub(r"iy([aeiou])", r"i\1", t)
        if schwa and len(t) > 3 and t.endswith("a") and t[-2] not in "aeiou":
            t = t[:-1]
        out.append(t)
    return " ".join(out)


async def transliterate_to_catalogue(q: str) -> str | None:
    """Indic → Latin, then each word snapped to the closest real name/alias/local-name word."""
    try:
        raw = _translit_raw(q)
    except Exception as e:
        logger.warning(f"transliteration failed: {e}")
        return None
    vocab = set()
    async for p in db.products.find({"status": "PUBLISHED"}, {"_id": 0, "name": 1, "aliases": 1, **{f: 1 for f in LOCAL_FIELDS}}):
        for a in [p.get("name") or ""] + (p.get("aliases") or []) + [p.get(f) or "" for f in LOCAL_FIELDS]:
            vocab.update(tokens(a))
    vocab -= FILLER
    words = []
    for t in tokens(raw):
        t = GLOSSARY.get(t, t)
        if t in vocab:
            words.append(t)
            continue
        m = difflib.get_close_matches(t, vocab, n=1, cutoff=0.75)
        if not m:
            return None
        words.append(m[0])
    return " ".join(words) or None


async def _rank_one(q: str, base_query: dict, limit: int = 400) -> list[dict]:
    if not meaningful(tokens(q)):
        return []
    cats = await _category_map()
    query = {"$and": [base_query, _candidate_filter(q, cats)]}
    docs = await db.products.find(query, {"_id": 0}).to_list(limit)
    hits = []
    qlen = len(meaningful(tokens(q)))
    for p in docs:
        c = classify(q, p, cats)
        if not c:
            continue
        p["_tier"], p["match_type"] = c
        extra = len(meaningful(tokens(p.get("name") or ""))) - qlen
        p["_key"] = (c[0], max(extra, 0), p.get("top_seller_rank") or 999, p.get("name") or "")
        hits.append(p)
    hits.sort(key=lambda p: p["_key"])
    for p in hits:
        p.pop("_key", None)
    return hits


async def did_you_mean(q: str) -> str | None:
    """Spelling hint only — built from real product-name / alias vocabulary."""
    joined = clean_spoken(q)
    if joined != normalize(q) and await rank_products(joined, {"status": "PUBLISHED"}, limit=60):
        return joined
    qt = meaningful(tokens(q))
    if not qt:
        return None
    vocab = set()
    async for p in db.products.find({"status": "PUBLISHED"}, {"_id": 0, "name": 1, "aliases": 1, **{f: 1 for f in LOCAL_FIELDS}}):
        vocab.update(tokens(p.get("name") or ""))
        for a in (p.get("aliases") or []) + [p.get(f) or "" for f in LOCAL_FIELDS]:
            vocab.update(tokens(a))
    vocab -= FILLER
    fixed, changed = [], False
    for t in qt:
        if t in vocab:
            fixed.append(t)
            continue
        m = difflib.get_close_matches(t, vocab, n=1, cutoff=0.8)
        if not m:
            return None
        fixed.append(m[0])
        changed = True
    return " ".join(fixed) if changed else None


async def suggest(q: str, limit: int = 8) -> list[dict]:
    """Type-ahead: earlier words must match whole name/alias words, the last
    word may be a prefix ("ra" → Ragi, Rajma)."""
    qt = tokens(q)
    if not qt:
        return []
    head, last = qt[:-1], normalize(q).split()[-1]
    out = []
    cursor = db.products.find({"status": "PUBLISHED", "variant_primary": {"$ne": False}},
                              {"_id": 0, "name": 1, "slug": 1, "image": 1, "aliases": 1, "category": 1, **{f: 1 for f in LOCAL_FIELDS}})
    async for p in cursor:
        locals_ = [x for f in LOCAL_FIELDS for x in re.split(r"[,(/)]", p.get(f) or "") if x.strip()]
        for label, src in [(p["name"], "name")] + [(a, "alias") for a in (p.get("aliases") or []) + locals_]:
            lt = tokens(label)
            raw = normalize(label).split()
            if set(head) <= set(lt) and any(w.startswith(last) for w in raw):
                starts = raw[0].startswith(last) or (len(raw) > 1 and raw[0] in FILLER and raw[1].startswith(last))
                out.append({"slug": p["slug"], "name": p["name"], "image": p.get("image"),
                            "matched": label if src == "alias" else None, "_k": (0 if starts else 1, src != "name", p["name"])})
                break
    out.sort(key=lambda x: x["_k"])
    for o in out:
        o.pop("_k")
    return out[:limit]


async def log_search(q: str, hits: list[dict], source: str = "search"):
    """Analytics: popular, zero-result and alias-driven searches."""
    try:
        from catalog_logic import now_utc
        await db.search_logs.insert_one({
            "q": q[:120], "norm": normalize(q)[:120], "results": len(hits), "zero": not hits,
            "alias_hit": any(h.get("match_type") == "alias" for h in hits),
            "source": source, "at": now_utc().isoformat(),
        })
    except Exception as e:  # never break search because analytics failed
        logger.warning(f"search log failed: {e}")


# Aliases the store owner explicitly approved in the brief. Applied once
# (tracked in app_config) so later admin edits/removals are never overwritten.
APPROVED_ALIASES = {
    "organic-ragi-whole": ["Finger Millet", "Mandia", "Nachni"],
    "cold-pressed-mustard-oil": ["Sarson Oil"],
    "organic-turmeric-powder": ["Haldi Powder"],
}


async def ensure_search_setup():
    await db.products.create_index("aliases_norm")
    await db.products.create_index("alias_tokens")
    await db.search_logs.create_index([("at", -1)])
    await db.search_logs.create_index("norm")
    if await db.app_config.find_one({"key": "aliases_seed_v1"}):
        return
    for slug_part, aliases in APPROVED_ALIASES.items():
        async for p in db.products.find({"slug": slug_part},
                                        {"_id": 0, "slug": 1, "aliases": 1, "variant_group": 1}):
            merged = clean_aliases((p.get("aliases") or []) + aliases)
            group = p.get("variant_group") or p["slug"]
            await db.products.update_many({"$or": [{"slug": p["slug"]}, {"variant_group": group}]},
                                          {"$set": {"aliases": merged, **alias_fields(merged)}})
    await db.app_config.insert_one({"key": "aliases_seed_v1", "value": True})


# ============================= QUERY CLEAN-UP =============================
# Command words around a product name ("search for oats please", "mujhe dal chahiye").
VOICE_FILLERS = {"search", "for", "find", "show", "me", "i", "want", "need", "to", "buy", "order", "get", "please",
                 "some", "can", "you", "give", "add", "look", "looking", "mujhe", "chahiye", "dikhao", "do", "hai", "ka", "ki", "ke"}
# Speech engines often split catalogue compounds into two dictionary words.
COMPOUNDS = {("ground", "nut"): "groundnut", ("sun", "flower"): "sunflower", ("coco", "nut"): "coconut",
             ("finger", "millets"): "finger millet", ("jag", "gery"): "jaggery", ("bar", "nyard"): "barnyard"}
_vocab_cache: dict = {"at": 0.0, "words": set()}


async def catalogue_vocabulary() -> set[str]:
    """Every word of real product names, admin aliases, local (Odia/Hindi/Bengali) names and
    category names — cached for 60s. This is the vocabulary voice results are checked against."""
    import time
    if time.time() - _vocab_cache["at"] < 60 and _vocab_cache["words"]:
        return _vocab_cache["words"]
    words: set[str] = set()
    async for p in db.products.find({"status": "PUBLISHED"}, {"_id": 0, "name": 1, "aliases": 1, **{f: 1 for f in LOCAL_FIELDS}}):
        for a in [p.get("name") or ""] + (p.get("aliases") or []) + [p.get(f) or "" for f in LOCAL_FIELDS]:
            words.update(tokens(a))
    for c in (await _category_map()).values():
        words.update(tokens(c))
    words -= FILLER
    _vocab_cache.update(at=time.time(), words=words)
    return words


def clean_spoken(text: str) -> str:
    """Normalise a transcript: case, punctuation, spaces, spoken command words, split compounds."""
    raw = normalize(text).split()
    core = [w for w in raw if w not in VOICE_FILLERS] or raw
    out, i = [], 0
    while i < len(core):
        pair = tuple(core[i:i + 2])
        if len(pair) == 2 and pair in COMPOUNDS:
            out.append(COMPOUNDS[pair]); i += 2
        else:
            out.append(core[i]); i += 1
    return " ".join(out)
