import { useRef, useState } from "react";
import { Expand, Heart, X } from "lucide-react";
import { Dialog, DialogContent, DialogTitle } from "@/components/ui/dialog";
import { ProductImg } from "@/components/ProductImg";
import { PackBrandTag } from "@/components/Logo";

/* Reusable product gallery.
   - md+: vertical thumbnails (lg) / horizontal (md), hover-zoom on the main image, click opens full-size view.
   - < md: full-width swipeable gallery with dots + thumbnail strip, tap to zoom, wishlist on the photo.
   Square frames everywhere, so nothing shifts while images load. */
export function ProductGallery({ p, wished, onWish }) {
  const images = (p.images?.length ? p.images : [p.image]).filter(Boolean);
  const [idx, setIdx] = useState(0);
  const [zoom, setZoom] = useState(false);
  const [origin, setOrigin] = useState(null);
  const track = useRef(null);
  const i = Math.min(idx, images.length - 1);

  const go = (n) => { setIdx(n); track.current?.scrollTo({ left: n * (track.current?.clientWidth || 0), behavior: "smooth" }); };
  const onMove = (e) => { const r = e.currentTarget.getBoundingClientRect(); setOrigin(`${((e.clientX - r.left) / r.width) * 100}% ${((e.clientY - r.top) / r.height) * 100}%`); };

  const Thumb = ({ n, className = "" }) => (
    <button type="button" onClick={() => go(n)} aria-label={`Show image ${n + 1}`} aria-current={n === i}
      data-testid={`pdp-thumb-${n}`}
      className={`shrink-0 overflow-hidden rounded-xl border bg-white transition-[border-color,box-shadow] duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-nest-forest ${n === i ? "border-nest-forest shadow-[0_0_0_1px_#174B32]" : "border-nest-sand hover:border-nest-forest/50"} ${className}`}>
      <ProductImg p={p} src={images[n]} index={n} sizes="80px" alt="" loading="lazy" className="aspect-square h-full w-full object-cover" />
    </button>
  );

  return (
    <div data-testid="pdp-gallery">
      {/* ---------- mobile: swipe gallery ---------- */}
      <div className="md:hidden">
        <div className="relative overflow-hidden rounded-[22px] border border-nest-sand bg-white">
          <div ref={track} onScroll={(e) => setIdx(Math.round(e.currentTarget.scrollLeft / e.currentTarget.clientWidth))}
            className="flex snap-x snap-mandatory overflow-x-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden" data-testid="m-pdp-gallery">
            {images.map((src, n) => (
              <button key={src + n} type="button" onClick={() => setZoom(true)} aria-label="Zoom image" className="w-full shrink-0 snap-center">
                <ProductImg p={p} src={src} index={n} sizes="100vw" alt={n === 0 ? p.name : `${p.name} — image ${n + 1}`}
                  fetchPriority={n === 0 ? "high" : undefined} loading={n === 0 ? "eager" : "lazy"}
                  className="aspect-square w-full object-cover" data-testid={n === 0 ? "product-main-image" : undefined} />
              </button>
            ))}
          </div>
          <button type="button" onClick={onWish} aria-label={wished ? "Remove from wishlist" : "Add to wishlist"} aria-pressed={wished} data-testid="pdp-wishlist"
            className="absolute right-3 top-3 flex h-11 w-11 items-center justify-center rounded-full bg-white/95 text-nest-forest shadow-[0_2px_10px_rgba(37,41,35,0.12)] transition-transform duration-150 active:scale-95">
            <Heart className={`h-5 w-5 ${wished ? "fill-nest-forest" : ""}`} />
          </button>
          <PackBrandTag className="absolute bottom-3 left-3" />
          {images.length > 1 && (
            <div className="absolute inset-x-0 bottom-3 flex justify-center gap-1.5" data-testid="m-pdp-dots">
              {images.map((_, n) => <span key={n} className={`h-1.5 rounded-full transition-[width,background-color] duration-200 ${n === i ? "w-5 bg-nest-forest" : "w-1.5 bg-white"}`} />)}
            </div>
          )}
        </div>
        {images.length > 1 && (
          <div className="mt-3 flex gap-2.5 overflow-x-auto [scrollbar-width:none]">{images.map((_, n) => <Thumb key={n} n={n} className="h-16 w-16" />)}</div>
        )}
      </div>

      {/* ---------- tablet / desktop ---------- */}
      <div className="hidden gap-4 md:flex md:flex-col lg:flex-row">
        {images.length > 1 && (
          <div className="order-2 flex gap-3 lg:order-1 lg:w-[76px] lg:flex-col" data-testid="pdp-thumbs">
            {images.slice(0, 5).map((_, n) => <Thumb key={n} n={n} className="h-[72px] w-[72px] lg:h-[76px] lg:w-[76px]" />)}
          </div>
        )}
        <div className="relative order-1 min-w-0 flex-1 lg:order-2">
          <button type="button" onClick={() => setZoom(true)} onMouseMove={onMove} onMouseLeave={() => setOrigin(null)}
            aria-label="Open full-size image" data-testid="pdp-main-image-button"
            className="group block w-full cursor-zoom-in overflow-hidden rounded-[26px] border border-nest-sand bg-white shadow-[0_10px_40px_-18px_rgba(23,75,50,0.25)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-nest-forest">
            <ProductImg p={p} src={images[i]} index={i} sizes="(min-width: 1280px) 40vw, 50vw" alt={p.name}
              fetchPriority="high" data-testid="product-main-image"
              style={origin ? { transformOrigin: origin, transform: "scale(1.8)" } : undefined}
              className="aspect-square w-full object-cover transition-transform duration-200 ease-out" />
          </button>
          <span className="pointer-events-none absolute right-4 top-4 flex h-9 w-9 items-center justify-center rounded-full bg-white/90 text-nest-charcoal/70 shadow-sm"><Expand className="h-4 w-4" /></span>
          <PackBrandTag className="pointer-events-none absolute bottom-4 right-4" />
        </div>
      </div>

      <Dialog open={zoom} onOpenChange={setZoom}>
        <DialogContent className="max-w-[min(92vw,900px)] border-none bg-white p-2 sm:rounded-3xl [&>button]:hidden" data-testid="pdp-zoom-dialog">
          <DialogTitle className="sr-only">{p.name}</DialogTitle>
          <div className="overflow-auto rounded-2xl">
            <ProductImg p={p} src={images[i]} index={i} sizes="900px" alt={p.name} className="w-full object-contain" />
          </div>
          {images.length > 1 && <div className="flex justify-center gap-2 p-2">{images.map((_, n) => <Thumb key={n} n={n} className="h-12 w-12" />)}</div>}
          <div className="absolute right-4 top-4">
            <button type="button" onClick={() => setZoom(false)} aria-label="Close" data-testid="pdp-zoom-close"
              className="flex h-10 w-10 items-center justify-center rounded-full bg-white/95 text-nest-charcoal shadow"><X className="h-5 w-5" /></button>
          </div>
        </DialogContent>
      </Dialog>
    </div>
  );
}
