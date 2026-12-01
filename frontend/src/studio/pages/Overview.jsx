import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Package, Truck, IndianRupee, RotateCcw, LifeBuoy, ShieldAlert, AlertTriangle, PackageX, Flame, Sparkles } from "lucide-react";
import { ResponsiveContainer, AreaChart, Area, XAxis, YAxis, Tooltip, CartesianGrid } from "recharts";
import { sapi, apiError } from "@/studio/api";
import { useStudio } from "@/studio/auth";
import { PageHeader, Stat, Panel, Pill, EmptyState, inr, when } from "@/studio/ui";

function MiniList({ title, items, render, empty, testid, link }) {
  return (
    <Panel testid={testid}>
      <div className="flex items-center justify-between border-b border-[#E5EBE6] px-5 py-3.5">
        <h3 className="st-serif text-[16px] font-semibold">{title}</h3>
        {link && <Link to={link} className="text-[12.5px] font-semibold text-[#1B4D3E] hover:underline">View all</Link>}
      </div>
      {items?.length ? <ul className="divide-y divide-[#EEF2EF]">{items.map(render)}</ul> : <div className="px-5 py-8"><EmptyState title={empty} testid={`${testid}-empty`} /></div>}
    </Panel>
  );
}

export default function Overview() {
  const { staff } = useStudio();
  const { data: d, isLoading, error } = useQuery({ queryKey: ["studio", "dashboard"], queryFn: () => sapi.get("/studio/dashboard").then((r) => r.data), refetchInterval: 60_000 });
  const hour = new Date().getHours();
  const greet = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
  return (
    <div data-testid="overview-page">
      <PageHeader overline="Studio overview" title={`${greet}, ${staff?.name?.split(" ")[0] || ""}`} desc="Live figures from the store database. Sections appear according to your permissions." />
      {error && <div className="mb-4 rounded-lg border border-[#FECACA] bg-[#FEF2F2] px-4 py-3 text-[13px] text-[#991B1B]" data-testid="dashboard-error">{apiError(error, "Couldn't load the dashboard.")}</div>}
      {isLoading && <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">{[0, 1, 2, 3].map((i) => <div key={i} className="st-card h-[118px] animate-pulse" />)}</div>}
      {d && (
        <>
          {d.refunds?.awaiting_approval > 0 && (
            <Link to="/refunds" className="mb-5 flex items-center gap-3 rounded-xl border border-[#FDE68A] bg-[#FFFBEB] px-4 py-3 text-[13.5px] text-[#78350F] transition-colors duration-150 hover:bg-[#FEF3C7]" data-testid="refund-approval-alert">
              <AlertTriangle className="h-4 w-4" /><b>{d.refunds.awaiting_approval}</b> verified refund{d.refunds.awaiting_approval > 1 ? "s" : ""} waiting for second-person approval
            </Link>
          )}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {d.orders && <Stat testid="stat-total-orders" label="Total orders" value={d.orders.total} icon={Package} sub={`${d.orders.delivered} delivered · ${d.orders.cancelled} cancelled`} />}
            {d.orders && <Stat testid="stat-awaiting-fulfilment" label="Awaiting fulfilment" value={d.orders.awaiting_fulfilment} icon={Truck} tone={d.orders.awaiting_fulfilment ? "warn" : "default"} sub={`${d.orders.shipped} in transit`} />}
            {d.revenue && <Stat testid="stat-revenue" label="Gross sales (7 days)" value={inr(d.revenue.last_7_days)} icon={IndianRupee} sub={`Today ${inr(d.revenue.today)} · All time ${inr(d.revenue.gross_total)}`} />}
            {d.refunds && <Stat testid="stat-pending-refunds" label="Pending refunds" value={d.refunds.pending} icon={RotateCcw} tone={d.refunds.pending ? "warn" : "default"} />}
            {d.tickets && <Stat testid="stat-open-tickets" label="Open support tickets" value={d.tickets.open} icon={LifeBuoy} sub={`${d.tickets.high_priority} high priority`} tone={d.tickets.high_priority ? "warn" : "default"} />}
            {d.grievances && <Stat testid="stat-grievances" label="Unresolved grievances" value={d.grievances.unresolved} icon={ShieldAlert} tone={d.grievances.unresolved ? "danger" : "default"} />}
            {d.inventory && <Stat testid="stat-low-stock" label="Low stock" value={d.inventory.low_stock} icon={AlertTriangle} tone={d.inventory.low_stock ? "warn" : "default"} sub={`${d.inventory.published} of ${d.inventory.products} products live`} />}
            {d.inventory && <Stat testid="stat-out-of-stock" label="Out of stock" value={d.inventory.out_of_stock} icon={PackageX} tone={d.inventory.out_of_stock ? "danger" : "default"} />}
          </div>

          {d.revenue && (
            <Panel className="mt-5 p-5" testid="revenue-chart">
              <div className="mb-3 flex flex-wrap items-baseline justify-between gap-2">
                <h3 className="st-serif text-[17px] font-semibold">Sales — last 14 days</h3>
                <span className="text-[12px] text-[#526359]">{d.revenue.note} Refunded: {inr(d.revenue.refunded_total)}</span>
              </div>
              {d.revenue.daily.some((x) => x.amount > 0) ? (
                <div className="h-56">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={d.revenue.daily} margin={{ left: 0, right: 8, top: 8 }}>
                      <defs><linearGradient id="stg" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#1B4D3E" stopOpacity={0.28} /><stop offset="100%" stopColor="#1B4D3E" stopOpacity={0} /></linearGradient></defs>
                      <CartesianGrid stroke="#EEF2EF" vertical={false} />
                      <XAxis dataKey="day" tickFormatter={(v) => v.slice(5)} tick={{ fontSize: 11, fill: "#526359" }} axisLine={false} tickLine={false} />
                      <YAxis tickFormatter={(v) => `₹${v}`} tick={{ fontSize: 11, fill: "#526359" }} axisLine={false} tickLine={false} width={60} />
                      <Tooltip formatter={(v) => inr(v)} />
                      <Area type="monotone" dataKey="amount" stroke="#1B4D3E" strokeWidth={2} fill="url(#stg)" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              ) : <div className="py-10"><EmptyState title="No sales in the last 14 days" hint="Figures will appear as soon as orders are placed." testid="revenue-empty" /></div>}
            </Panel>
          )}

          <div className="mt-5 grid gap-5 lg:grid-cols-3">
            {d.recent_orders && <MiniList testid="recent-orders" title="Recent orders" link="/orders" items={d.recent_orders} empty="No orders yet"
              render={(o) => <li key={o.order_number} className="flex items-center justify-between px-5 py-3 text-[13px]"><span className="st-mono font-medium">{o.order_number}</span><span className="flex items-center gap-2">{o.grand_total != null && <span>{inr(o.grand_total)}</span>}<Pill>{o.status}</Pill></span></li>} />}
            {d.inventory && <MiniList testid="low-stock-list" title="Low & out of stock" link="/inventory" items={[...d.inventory.out_of_stock_items, ...d.inventory.low_stock_items].slice(0, 7)} empty="Stock levels look healthy"
              render={(p) => <li key={p.slug} className="flex items-center justify-between gap-3 px-5 py-2.5 text-[13px]"><span className="truncate">{p.name}</span><Pill tone={p.stock <= 0 ? "danger" : "warning"}>{p.stock <= 0 ? "Out" : `${p.stock} left`}</Pill></li>} />}
            {d.deals && <MiniList testid="active-deals" title={<span className="flex items-center gap-2"><Flame className="h-4 w-4 text-[#D97706]" />Today's deals</span>} link="/deals" items={d.deals} empty="No deals are live today"
              render={(x) => <li key={x.slug} className="flex items-center justify-between gap-3 px-5 py-2.5 text-[13px]"><span className="truncate">{x.name}</span><span className="flex items-center gap-2"><b>{inr(x.deal_price)}</b><Pill tone={x.live ? "success" : "neutral"}>{x.live ? "Live" : "Scheduled"}</Pill></span></li>} />}
            {d.recent_products && <MiniList testid="recent-products" title={<span className="flex items-center gap-2"><Sparkles className="h-4 w-4 text-[#1B4D3E]" />Recently added</span>} link="/products" items={d.recent_products} empty="No products yet"
              render={(p) => <li key={p.slug} className="flex items-center justify-between gap-3 px-5 py-2.5 text-[13px]"><span className="truncate">{p.name}</span><span className="text-[11.5px] text-[#6B7D72]">{when(p.created_at).split(",")[0]}</span></li>} />}
          </div>
          {!d.orders && !d.inventory && !d.tickets && !d.grievances && !d.refunds && (
            <Panel className="p-10"><EmptyState title="Nothing to show for your role" hint="Use the sidebar to open the sections you manage." /></Panel>
          )}
        </>
      )}
    </div>
  );
}
