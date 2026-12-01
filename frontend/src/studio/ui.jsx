import { useEffect, useState } from "react";
import { Loader2, Search, ShieldCheck, Inbox, ChevronLeft, ChevronRight, AlertTriangle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { InputOTP, InputOTPGroup, InputOTPSlot } from "@/components/ui/input-otp";

export const inr = (n) => (n == null ? "—" : `₹${Number(n).toLocaleString("en-IN")}`);
export const when = (s) => {
  if (!s) return "—";
  const d = new Date(s);
  return isNaN(d) ? s : d.toLocaleString("en-IN", { day: "2-digit", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" });
};
export const mins = (m) => (m == null ? "—" : m < 60 ? `${m}m` : m < 1440 ? `${Math.round(m / 60)}h` : `${Math.round(m / 1440)}d`);

export function useDebounced(value, ms = 300) {
  const [v, setV] = useState(value);
  useEffect(() => { const t = setTimeout(() => setV(value), ms); return () => clearTimeout(t); }, [value, ms]);
  return v;
}

export const btnPrimary = "bg-[#1B4D3E] text-white hover:bg-[#143D31] focus-visible:ring-2 focus-visible:ring-[#1B4D3E] focus-visible:ring-offset-2";

export function PageHeader({ overline, title, desc, actions, testid }) {
  return (
    <div className="mb-6 flex flex-wrap items-end justify-between gap-4" data-testid={testid || "page-header"}>
      <div className="max-w-2xl">
        {overline && <div className="st-overline mb-1.5">{overline}</div>}
        <h1 className="st-serif text-[28px] font-semibold leading-tight text-[#121E17] md:text-[32px]">{title}</h1>
        {desc && <p className="mt-1.5 text-[14px] leading-relaxed text-[#4B5E53]">{desc}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

const TONES = {
  success: "bg-[#E8F5E9] text-[#14532D] border-[#C8E6C9]",
  warning: "bg-[#FEF3C7] text-[#78350F] border-[#FDE68A]",
  danger: "bg-[#FEE2E2] text-[#7F1D1D] border-[#FECACA]",
  info: "bg-[#E0F2FE] text-[#0C4A6E] border-[#BAE6FD]",
  neutral: "bg-[#EDF2EE] text-[#22352B] border-[#DCE5DE]",
};
const STATUS_TONE = {
  PUBLISHED: "success", ACTIVE: "success", DELIVERED: "success", COMPLETED: "success", RESOLVED: "success", VALID: "success", success: "success", APPROVED: "info",
  DRAFT: "neutral", CLOSED: "neutral", NO_EXPIRY: "neutral", LOW: "neutral", NORMAL: "neutral", inactive: "neutral",
  PENDING_PAYMENT: "neutral", PLACED: "warning", CONFIRMED: "info", PROCESSING: "info", PACKED: "info", SHIPPED: "info", OUT_FOR_DELIVERY: "info",
  OPEN: "warning", IN_PROGRESS: "info", REQUESTED: "warning", VERIFIED: "info", RECEIVED: "warning", ACKNOWLEDGED: "info", UNDER_REVIEW: "info",
  EXPIRING: "warning", HIGH: "warning", PENDING: "warning", active: "success",
  CANCELLED: "danger", REFUNDED: "neutral", FAILED: "danger", REJECTED: "danger", EXPIRED: "danger", URGENT: "danger", DISABLED: "danger", failure: "danger", denied: "danger",
};

export function Pill({ children, tone, testid }) {
  const t = tone || STATUS_TONE[children] || "neutral";
  return (
    <span data-testid={testid} className={`inline-flex items-center whitespace-nowrap rounded-full border px-2.5 py-0.5 text-[11.5px] font-semibold ${TONES[t]}`}>
      {String(children ?? "—").replace(/_/g, " ")}
    </span>
  );
}

export function SearchBox({ value, onChange, placeholder = "Search…", testid = "table-search-input" }) {
  return (
    <div className="relative w-full max-w-xs">
      <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#7A8C81]" />
      <Input value={value} onChange={(e) => onChange(e.target.value)} placeholder={placeholder} data-testid={testid}
        className="h-9 border-[#DCE5DE] bg-white pl-9 text-[13.5px] focus-visible:ring-[#1B4D3E]" />
    </div>
  );
}

export function FilterPills({ options, value, onChange, counts, testid = "status-filter" }) {
  return (
    <div className="flex flex-wrap gap-1.5" data-testid={testid}>
      {options.map(([v, label]) => (
        <button key={v || "all"} type="button" onClick={() => onChange(v)} data-testid={`${testid}-${(v || "all").toLowerCase()}`}
          className={`rounded-full border px-3 py-1 text-[12.5px] font-medium transition-colors duration-150 ${value === v ? "border-[#1B4D3E] bg-[#1B4D3E] text-white" : "border-[#DCE5DE] bg-white text-[#36493E] hover:border-[#1B4D3E]/40"}`}>
          {label}{counts && v && counts[v] != null ? <span className="ml-1.5 opacity-70">{counts[v]}</span> : null}
        </button>
      ))}
    </div>
  );
}

export function Toolbar({ children }) {
  return <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E5EBE6] bg-white p-4">{children}</div>;
}

/* columns: [{ key, label, render?(row), className? }] */
export function DataTable({ columns, rows, loading, error, empty = "Nothing here yet.", emptyHint, rowKey = "id", onRowClick, testid = "data-table" }) {
  return (
    <div className="overflow-x-auto" data-testid={testid}>
      <table className="w-full min-w-[720px] border-collapse text-left text-[13.5px]">
        <thead>
          <tr className="border-b border-[#E5EBE6] bg-[#F8FAF7]">
            {columns.map((c) => (
              <th key={c.key} className={`px-4 py-3 text-[11px] font-semibold uppercase tracking-wider text-[#4B5E53] ${c.className || ""}`}>{c.label}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {loading && [0, 1, 2, 3, 4].map((i) => (
            <tr key={i} className="border-b border-[#EEF2EF]">
              {columns.map((c) => <td key={c.key} className="px-4 py-3.5"><div className="h-3.5 w-3/4 animate-pulse rounded bg-[#EDF2EE]" /></td>)}
            </tr>
          ))}
          {!loading && error && (
            <tr><td colSpan={columns.length} className="px-4 py-10">
              <div className="flex items-center justify-center gap-2 text-[#B91C1C]" data-testid={`${testid}-error`}><AlertTriangle className="h-4 w-4" />{error}</div>
            </td></tr>
          )}
          {!loading && !error && rows?.length === 0 && (
            <tr><td colSpan={columns.length} className="px-4 py-14">
              <EmptyState title={empty} hint={emptyHint} testid={`${testid}-empty`} />
            </td></tr>
          )}
          {!loading && !error && rows?.map((r, i) => (
            <tr key={r[rowKey] ?? i} onClick={onRowClick ? () => onRowClick(r) : undefined} data-testid={`${testid}-row-${r[rowKey] ?? i}`}
              className={`st-row border-b border-[#EEF2EF] last:border-0 ${onRowClick ? "cursor-pointer" : ""}`}>
              {columns.map((c) => <td key={c.key} className={`px-4 py-3 align-middle text-[#22352B] ${c.className || ""}`}>{c.render ? c.render(r) : r[c.key] ?? "—"}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function EmptyState({ title, hint, testid = "empty-state", icon: Icon = Inbox }) {
  return (
    <div className="flex flex-col items-center gap-2 text-center" data-testid={testid}>
      <div className="flex h-11 w-11 items-center justify-center rounded-full bg-[#EAF3EF] text-[#1B4D3E]"><Icon className="h-5 w-5" /></div>
      <div className="st-serif text-[16px] font-semibold text-[#121E17]">{title}</div>
      {hint && <p className="max-w-sm text-[13px] text-[#526359]">{hint}</p>}
    </div>
  );
}

export function Pager({ page, pageSize, total, onPage, testid = "pager" }) {
  const pages = Math.max(1, Math.ceil((total || 0) / pageSize));
  return (
    <div className="flex items-center justify-between gap-3 border-t border-[#E5EBE6] bg-white px-4 py-3 text-[12.5px] text-[#4B5E53]" data-testid={testid}>
      <span data-testid={`${testid}-summary`}>{total ? `${(page - 1) * pageSize + 1}–${Math.min(page * pageSize, total)} of ${total}` : "0 results"}</span>
      <div className="flex items-center gap-1">
        <Button variant="outline" size="sm" disabled={page <= 1} onClick={() => onPage(page - 1)} data-testid={`${testid}-prev`} className="h-8 border-[#DCE5DE]"><ChevronLeft className="h-4 w-4" /></Button>
        <span className="px-2">Page {page} / {pages}</span>
        <Button variant="outline" size="sm" disabled={page >= pages} onClick={() => onPage(page + 1)} data-testid={`${testid}-next`} className="h-8 border-[#DCE5DE]"><ChevronRight className="h-4 w-4" /></Button>
      </div>
    </div>
  );
}

export function Panel({ children, className = "", testid }) {
  return <div className={`st-card overflow-hidden ${className}`} data-testid={testid}>{children}</div>;
}

export function Field({ label, children, hint }) {
  return (
    <label className="block">
      <span className="mb-1 block text-[12.5px] font-semibold text-[#2B3E33]">{label}</span>
      {children}
      {hint && <span className="mt-1 block text-[11.5px] text-[#6B7D72]">{hint}</span>}
    </label>
  );
}

export function OtpInput({ value, onChange, testid = "otp-input", autoFocus = true }) {
  return (
    <InputOTP maxLength={6} value={value} onChange={onChange} autoFocus={autoFocus} data-testid={testid} inputMode="numeric">
      <InputOTPGroup>
        {[0, 1, 2, 3, 4, 5].map((i) => <InputOTPSlot key={i} index={i} className="h-11 w-11 border-[#CFDBD2] text-[16px] font-semibold st-mono" />)}
      </InputOTPGroup>
    </InputOTP>
  );
}

/* Confirmation dialog. With `stepUp`, also collects a fresh authenticator code. */
export function ConfirmDialog({ open, onOpenChange, title, description, confirmLabel = "Confirm", destructive, stepUp, onConfirm, busy, children, testid = "confirm-dialog" }) {
  const [code, setCode] = useState("");
  useEffect(() => { if (!open) setCode(""); }, [open]);
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="studio-root max-w-md !min-h-0" data-testid={testid}>
        <DialogHeader>
          <DialogTitle className="st-serif text-[20px]">{title}</DialogTitle>
          {description && <DialogDescription className="text-[13.5px] text-[#4B5E53]">{description}</DialogDescription>}
        </DialogHeader>
        {children}
        {stepUp && (
          <div className="rounded-xl border border-[#E5EBE6] bg-[#F8FAF7] p-4">
            <div className="mb-2 flex items-center gap-2 text-[12.5px] font-semibold text-[#1B4D3E]"><ShieldCheck className="h-4 w-4" />Authenticator code required</div>
            <OtpInput value={code} onChange={setCode} testid={`${testid}-otp`} />
          </div>
        )}
        <DialogFooter className="gap-2">
          <Button variant="outline" onClick={() => onOpenChange(false)} data-testid={`${testid}-cancel`}>Cancel</Button>
          <Button disabled={busy || (stepUp && code.length !== 6)} onClick={() => onConfirm(code)} data-testid={`${testid}-confirm`}
            className={destructive ? "bg-[#B91C1C] text-white hover:bg-[#991B1B]" : btnPrimary}>
            {busy && <Loader2 className="mr-2 h-4 w-4 animate-spin" />}{confirmLabel}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

export function Stat({ label, value, sub, icon: Icon, tone = "default", testid }) {
  const ring = { default: "text-[#1B4D3E] bg-[#EAF3EF]", warn: "text-[#B45309] bg-[#FEF3C7]", danger: "text-[#B91C1C] bg-[#FEE2E2]" }[tone];
  return (
    <div className="st-card st-lift p-5" data-testid={testid}>
      <div className="flex items-start justify-between">
        <span className="st-overline">{label}</span>
        {Icon && <span className={`flex h-8 w-8 items-center justify-center rounded-lg ${ring}`}><Icon className="h-4 w-4" /></span>}
      </div>
      <div className="st-serif mt-3 text-[30px] font-semibold leading-none text-[#121E17]" data-testid={testid ? `${testid}-value` : undefined}>{value}</div>
      {sub && <div className="mt-2 text-[12.5px] text-[#526359]">{sub}</div>}
    </div>
  );
}
