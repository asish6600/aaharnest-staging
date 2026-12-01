"""Independent AI provider layer (no Emergent dependency).

Text  : Google Gemini REST API (generativelanguage.googleapis.com) — SEO studio, support bot.
Image : Cloudflare Workers AI REST API — conservative product-photo retouching.

Everything is configured through environment variables, so providers/models can be
changed without touching application code:

    AI_PROVIDER=gemini            # text provider: "gemini" | "none"
    AI_API_KEY=...                # Gemini API key (GEMINI_API_KEY is accepted as an alias)
    AI_MODEL=gemini-3.8-flash     # default text model
    SEO_AI_MODEL / SUPPORT_BOT_MODEL   optional per-feature overrides (Gemini model ids)
    AI_FALLBACK_MODELS=gemini-3.5-flash-lite,gemini-flash-lite-latest   tried in order when the primary model is overloaded,
                                          rate-limited, retired or times out (comma list; empty = none)
    AI_TIMEOUT_SECONDS=60

    AI_IMAGE_PROVIDER=cloudflare  # image provider: "cloudflare" | "none"
    AI_IMAGE_MODEL=@cf/black-forest-labs/flux-2-dev
    CLOUDFLARE_ACCOUNT_ID=...
    CLOUDFLARE_API_TOKEN=...      # token with "Workers AI: Read/Edit" permission only
    AI_IMAGE_TIMEOUT_SECONDS=120

When a provider is not configured, calls raise AIUnavailable. Callers already degrade:
the support bot falls back to its rule-based flow + human ticket, SEO suggestions return
a clear 503, and the image pipeline uses its deterministic photo correction. Nothing is
ever fabricated.
"""
from __future__ import annotations

import asyncio
import base64
import logging
import os

import httpx

logger = logging.getLogger("aaharnest.ai")

GEMINI_BASE = "https://generativelanguage.googleapis.com/v1beta"
CF_BASE = "https://api.cloudflare.com/client/v4/accounts"
_RETRY_STATUS = {429, 500, 502, 503, 504}


class AIUnavailable(RuntimeError):
    """Provider not configured (missing key / disabled)."""


class AITimeout(RuntimeError):
    pass


class AIError(RuntimeError):
    """Provider reachable but the call failed (auth, quota, bad request, safety block…)."""

    def __init__(self, msg: str, status: int | None = None):
        super().__init__(msg)
        self.status = status


def _env(name: str, default: str = "") -> str:
    return (os.environ.get(name) or default).strip()


# ------------------------------------------------------------------ config
def text_provider() -> str:
    return _env("AI_PROVIDER", "gemini").lower()


def text_key() -> str:
    return _env("AI_API_KEY") or _env("GEMINI_API_KEY")


def text_model(override_env: str | None = None) -> str:
    m = _env(override_env) if override_env else ""
    # legacy values from the Emergent build (e.g. "claude-sonnet-5-5") are not Gemini ids
    if m and not m.startswith("gemini"):
        m = ""
    return m or _env("AI_MODEL", "gemini-3.8-flash")


def text_enabled() -> bool:
    return text_provider() == "gemini" and bool(text_key())


def image_provider() -> str:
    return _env("AI_IMAGE_PROVIDER", "cloudflare").lower()


def image_model() -> str:
    return _env("AI_IMAGE_MODEL", "@cf/black-forest-labs/flux-2-dev")


def image_enabled() -> bool:
    return image_provider() == "cloudflare" and bool(_env("CLOUDFLARE_ACCOUNT_ID")) and bool(_env("CLOUDFLARE_API_TOKEN"))


def status() -> dict:
    """Non-secret configuration summary for health/admin screens."""
    return {
        "text": {"provider": text_provider(), "model": text_model(), "configured": text_enabled()},
        "image": {"provider": image_provider(), "model": image_model(), "configured": image_enabled()},
    }


# ------------------------------------------------------------------ http helper
async def _post_with_retry(url: str, *, timeout: float, attempts: int = 3, **kw) -> httpx.Response:
    last: Exception | None = None
    for i in range(attempts):
        try:
            async with httpx.AsyncClient(timeout=httpx.Timeout(timeout, connect=15)) as c:
                r = await c.post(url, **kw)
            if r.status_code in _RETRY_STATUS and i < attempts - 1:
                await asyncio.sleep(1.5 * (2 ** i))
                continue
            return r
        except httpx.TimeoutException as e:
            last = e
            if i == attempts - 1:
                raise AITimeout("AI provider timed out") from e
        except httpx.HTTPError as e:
            last = e
            if i == attempts - 1:
                raise AIError(f"AI provider unreachable: {type(e).__name__}") from e
        await asyncio.sleep(1.5 * (2 ** i))
    raise AIError(f"AI provider failed: {type(last).__name__ if last else 'unknown'}")


# ------------------------------------------------------------------ text (Gemini)
def fallback_models() -> list[str]:
    raw = os.environ.get("AI_FALLBACK_MODELS")
    raw = "gemini-3.5-flash-lite,gemini-flash-lite-latest" if raw is None else raw
    return [m.strip() for m in raw.split(",") if m.strip().startswith("gemini")]


async def generate_text(system: str, prompt: str, *, model: str | None = None, json_mode: bool = False,
                        temperature: float = 0.4, max_tokens: int = 4096, timeout: float | None = None,
                        return_model: bool = False):
    """Single-turn generation. Returns the model's text. Raises AIUnavailable/AITimeout/AIError.
    Overload (503), rate limit (429), retired model (404) or timeout on the primary model
    moves on to AI_FALLBACK_MODELS; any other error (bad key, safety block) is raised at once."""
    chain = [model or text_model()]
    chain += [m for m in fallback_models() if m not in chain]
    last: Exception | None = None
    for m in chain:
        try:
            text = await _generate_once(system, prompt, model=m, json_mode=json_mode, temperature=temperature,
                                        max_tokens=max_tokens, timeout=timeout)
            return (text, m) if return_model else text
        except AITimeout as e:
            last = e
        except AIError as e:
            if e.status not in (404, 429, 503):
                raise
            last = e
        logger.warning("gemini model %s unavailable, trying next fallback", m)
    raise last or AIError("AI provider failed")


async def _generate_once(system: str, prompt: str, *, model: str, json_mode: bool, temperature: float,
                         max_tokens: int, timeout: float | None) -> str:
    if text_provider() != "gemini":
        raise AIUnavailable("AI text provider is disabled (AI_PROVIDER).")
    key = text_key()
    if not key:
        raise AIUnavailable("AI_API_KEY is not configured.")
    gen_cfg: dict = {"temperature": temperature, "maxOutputTokens": max_tokens}
    if json_mode:
        gen_cfg["responseMimeType"] = "application/json"
    body = {
        "systemInstruction": {"parts": [{"text": system}]},
        "contents": [{"role": "user", "parts": [{"text": prompt}]}],
        "generationConfig": gen_cfg,
    }
    t = timeout or float(_env("AI_TIMEOUT_SECONDS", "60") or 60)
    # 2 attempts per model: an overloaded model moves on to the fallback chain quickly
    r = await _post_with_retry(f"{GEMINI_BASE}/models/{model}:generateContent", timeout=t, attempts=2,
                               headers={"x-goog-api-key": key, "Content-Type": "application/json"}, json=body)
    if r.status_code != 200:
        try:
            err = r.json().get("error", {})
            msg = f"{err.get('status', '')} {err.get('message', '')}".strip()
        except ValueError:
            msg = r.text[:200]
        logger.error("gemini %s -> %s %s", model, r.status_code, msg[:200])
        raise AIError(f"Gemini error {r.status_code}: {msg[:160]}", status=r.status_code)
    data = r.json()
    cands = data.get("candidates") or []
    if not cands:
        reason = (data.get("promptFeedback") or {}).get("blockReason", "no candidates")
        raise AIError(f"Gemini returned no answer ({reason})")
    parts = (cands[0].get("content") or {}).get("parts") or []
    text = "".join(p.get("text", "") for p in parts if not p.get("thought"))
    if not text.strip():
        raise AIError(f"Gemini returned an empty answer ({cands[0].get('finishReason', '')})")
    return text


# ------------------------------------------------------------------ image (Cloudflare Workers AI)
def _dims(w: int, h: int, longest: int = 1024) -> tuple[int, int]:
    s = longest / max(w, h)
    rnd = lambda v: max(256, min(1920, int(round(v * s / 16)) * 16))  # noqa: E731
    return rnd(w), rnd(h)


async def edit_image(jpeg: bytes | None, prompt: str, width: int, height: int, *, timeout: float | None = None) -> bytes:
    """Reference-image edit. `jpeg` must already be < 512×512 (Workers AI limit for FLUX.2
    reference inputs). Returns the edited image bytes. The caller runs the structural
    comparison and discards anything that altered the product."""
    if image_provider() != "cloudflare":
        raise AIUnavailable("AI image provider is disabled (AI_IMAGE_PROVIDER).")
    acct, token = _env("CLOUDFLARE_ACCOUNT_ID"), _env("CLOUDFLARE_API_TOKEN")
    if not acct or not token:
        raise AIUnavailable("CLOUDFLARE_ACCOUNT_ID / CLOUDFLARE_API_TOKEN are not configured.")
    ow, oh = _dims(width, height)
    t = timeout or float(_env("AI_IMAGE_TIMEOUT_SECONDS", "120") or 120)
    files = {
        "prompt": (None, prompt),
        "width": (None, str(ow)),
        "height": (None, str(oh)),
        "steps": (None, _env("AI_IMAGE_STEPS", "25")),
    }
    if jpeg:  # reference-image edit; omitted = plain text-to-image generation
        files["input_image_0"] = ("source.jpg", jpeg, "image/jpeg")
    r = await _post_with_retry(f"{CF_BASE}/{acct}/ai/run/{image_model()}", timeout=t, attempts=2,
                               headers={"Authorization": f"Bearer {token}"}, files=files)
    ctype = r.headers.get("content-type", "")
    if r.status_code == 200 and ctype.startswith("image/"):
        return r.content
    try:
        data = r.json()
    except ValueError:
        raise AIError(f"Workers AI error {r.status_code}")
    if r.status_code != 200 or not data.get("success", True):
        errs = "; ".join(str(e.get("message", e)) for e in (data.get("errors") or []))[:200]
        logger.error("workers-ai %s -> %s %s", image_model(), r.status_code, errs)
        raise AIError(f"Workers AI error {r.status_code}: {errs}")
    b64 = (data.get("result") or {}).get("image")
    if not b64:
        raise AIError("Workers AI returned no image")
    return base64.b64decode(b64)
