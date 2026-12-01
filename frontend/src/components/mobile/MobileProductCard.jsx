import { ProductCard } from "@/components/product/ProductCard";

/* Mobile uses the same shared ProductCard as the rest of the site (one design everywhere). */
export function MobileProductCard({ p, className = "" }) {
  return <ProductCard p={p} className={className} />;
}
