import { useState } from "react";
import { useQuery, useQueryClient, keepPreviousData } from "@tanstack/react-query";
import { Plus, Pencil, ShieldOff, KeyRound, LogOut, CheckCircle2, AlertTriangle, Copy, ShieldCheck } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Checkbox } from "@/components/ui/checkbox";
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { sapi, apiError } from "@/studio/api";
import { useStudio } from "@/studio/auth";
import { PasswordFields } from "@/studio/pages/AuthPages";
import { PageHeader, Panel, Toolbar, SearchBox, FilterPills, DataTable, Pager, Pill, Field, ConfirmDialog, OtpInput, when, useDebounced, btnPrimary } from "@/studio/ui";

function OneTimeSecret({ value, onClose, title }) {
  return (
    <Dialog open={!!value} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="studio-root max-w-md" data-testid="one-time-secret-dialog">
        <DialogHeader><DialogTitle className="st-serif">{title}</DialogTitle></DialogHeader>
        <p className="text-[13px] text-[#4B5E53]">Shown once. Share it through a secure channel — never by plain email or chat. The person must change it and enrol MFA at first sign-in.</p>
        <div className="st-mono rounded-lg bg-[#F2F6F3] px-3 py-2.5 text-center text-[15px] font-semibold" data-testid="one-time-secret-value">{value}</div>
        <DialogFooter><Button variant="outline" onClick={() => { navigator.clipboard?.writeText(value); toast.success("Copied"); }}><Copy className="mr-1.5 h-4 w-4" />Copy</Button><Button className={btnPrimary} onClick={onClose}>Done</Button></DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

export function Staff() {
  const qc = useQueryClient();
  const { staff: me } = useStudio();
  const [create, setCreate] = useState(null);
  const [edit, setEdit] = useState(null);
  const [secret, setSecret] = useState(null);
  const [confirm, setConfirm] = useState(null);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "staff"], queryFn: () => sapi.get("/studio/staff").then((r) => r.data.staff) });
  const { data: roles } = useQuery({ queryKey: ["studio", "roles"], queryFn: () => sapi.get("/studio/roles").then((r) => r.data) });
  const inv = () => qc.invalidateQueries({ queryKey: ["studio", "staff"] });
  const isSuper = me?.roles?.includes("super_admin");
  const roleOpts = (roles?.roles || []).filter((r) => r.key !== "super_admin" || isSuper);
  const toggleRole = (obj, set, key) => set({ ...obj, roles: obj.roles.includes(key) ? obj.roles.filter((r) => r !== key) : [...obj.roles, key] });
  const RolePicker = ({ obj, set }) => (
    <div className="grid gap-2 sm:grid-cols-2">{roleOpts.map((r) => (
      <label key={r.key} className={`flex cursor-pointer items-start gap-2 rounded-lg border p-2.5 text-[12.5px] transition-colors duration-150 ${obj.roles.includes(r.key) ? "border-[#1B4D3E] bg-[#EAF3EF]" : "border-[#E5EBE6]"}`}>
        <Checkbox checked={obj.roles.includes(r.key)} onCheckedChange={() => toggleRole(obj, set, r.key)} data-testid={`role-checkbox-${r.key}`} />
        <span><b>{r.label}</b><span className="block text-[11px] text-[#6B7D72]">{r.permissions.length} permissions</span></span>
      </label>))}</div>
  );
  const doCreate = async () => {
    try { const { data: d } = await sapi.post("/studio/staff", create); setSecret(d.temporary_password); setCreate(null); inv(); toast.success("Staff account created"); } catch (e) { toast.error(apiError(e)); }
  };
  const doEdit = async () => {
    try { await sapi.patch(`/studio/staff/${edit.id}`, { roles: edit.roles, name: edit.name }); toast.success("Permissions updated — their sessions were signed out"); setEdit(null); inv(); } catch (e) { toast.error(apiError(e)); }
  };
  const run = async () => {
    const [kind, s] = confirm;
    try {
      if (kind === "disable") await sapi.patch(`/studio/staff/${s.id}`, { status: s.status === "ACTIVE" ? "DISABLED" : "ACTIVE" });
      if (kind === "revoke") await sapi.post(`/studio/staff/${s.id}/revoke-sessions`);
      if (kind === "reset") { const { data: d } = await sapi.post(`/studio/staff/${s.id}/reset-access`); setSecret(d.temporary_password); }
      toast.success("Done"); inv(); setConfirm(null);
    } catch (e) { toast.error(apiError(e)); }
  };
  return (
    <>
      <PageHeader overline="Administration" title="Staff & Permissions" desc="Least privilege by default. Nobody can change their own roles, only a Super Admin can grant Super Admin, and the last Super Admin can't be removed."
        actions={<Button className={btnPrimary} onClick={() => setCreate({ email: "", name: "", roles: [] })} data-testid="staff-create-button"><Plus className="mr-1.5 h-4 w-4" />Add staff</Button>} />
      <Panel>
        <DataTable loading={isLoading} error={error && apiError(error)} rows={data} testid="staff-table" columns={[
          { key: "name", label: "Staff", render: (s) => <div><div className="font-semibold">{s.name}{s.id === me?.id && <span className="ml-1.5 text-[11px] text-[#6B7D72]">(you)</span>}</div><div className="text-[12px] text-[#6B7D72]">{s.email}</div></div> },
          { key: "roles", label: "Roles", render: (s) => <div className="flex flex-wrap gap-1">{s.role_labels.map((l) => <Pill key={l} tone="info">{l}</Pill>)}</div> },
          { key: "mfa", label: "MFA", render: (s) => (s.mfa_enabled ? <Pill tone="success">Enrolled</Pill> : <Pill tone="warning">Pending</Pill>) },
          { key: "last", label: "Last sign-in", render: (s) => when(s.last_login_at) },
          { key: "sess", label: "Sessions", render: (s) => s.active_sessions },
          { key: "status", label: "Status", render: (s) => <Pill>{s.locked ? "LOCKED" : s.status}</Pill> },
          { key: "a", label: "", render: (s) => s.id === me?.id ? null : <div className="flex gap-1">
            <Button size="sm" variant="ghost" title="Edit roles" onClick={() => setEdit({ ...s })} data-testid={`staff-edit-${s.id}`}><Pencil className="h-4 w-4" /></Button>
            <Button size="sm" variant="ghost" title="Sign out everywhere" onClick={() => setConfirm(["revoke", s])} data-testid={`staff-revoke-${s.id}`}><LogOut className="h-4 w-4" /></Button>
            <Button size="sm" variant="ghost" title="Reset password & MFA" onClick={() => setConfirm(["reset", s])} data-testid={`staff-reset-${s.id}`}><KeyRound className="h-4 w-4" /></Button>
            <Button size="sm" variant="ghost" title={s.status === "ACTIVE" ? "Disable" : "Enable"} onClick={() => setConfirm(["disable", s])} data-testid={`staff-disable-${s.id}`}><ShieldOff className={`h-4 w-4 ${s.status === "ACTIVE" ? "text-[#B91C1C]" : "text-[#15803D]"}`} /></Button>
          </div> },
        ]} />
      </Panel>
      {roles && <Panel className="mt-5 p-5" testid="role-matrix"><h3 className="st-serif mb-3 text-[17px] font-semibold">Role permissions</h3>
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">{roles.roles.map((r) => <div key={r.key} className="rounded-xl border border-[#E5EBE6] p-3"><div className="font-semibold">{r.label}</div>
          <ul className="mt-1.5 space-y-0.5 text-[12px] text-[#4B5E53]">{r.permissions.map((p) => <li key={p}>• {roles.permissions[p]}</li>)}</ul></div>)}</div></Panel>}
      <Dialog open={!!create} onOpenChange={(o) => !o && setCreate(null)}>
        <DialogContent className="studio-root max-w-xl" data-testid="staff-create-dialog">
          <DialogHeader><DialogTitle className="st-serif">Add a staff member</DialogTitle></DialogHeader>
          {create && <div className="space-y-3">
            <div className="grid gap-3 sm:grid-cols-2"><Field label="Full name"><Input value={create.name} onChange={(e) => setCreate({ ...create, name: e.target.value })} data-testid="staff-name-input" /></Field>
              <Field label="Work email"><Input type="email" value={create.email} onChange={(e) => setCreate({ ...create, email: e.target.value })} data-testid="staff-email-input" /></Field></div>
            <RolePicker obj={create} set={setCreate} />
          </div>}
          <DialogFooter><Button variant="outline" onClick={() => setCreate(null)}>Cancel</Button><Button className={btnPrimary} disabled={!create?.roles?.length || !create?.email || (create?.name || "").length < 2} onClick={doCreate} data-testid="staff-create-submit">Create account</Button></DialogFooter>
        </DialogContent>
      </Dialog>
      <Dialog open={!!edit} onOpenChange={(o) => !o && setEdit(null)}>
        <DialogContent className="studio-root max-w-xl" data-testid="staff-edit-dialog">
          <DialogHeader><DialogTitle className="st-serif">Roles for {edit?.name}</DialogTitle></DialogHeader>
          {edit && <RolePicker obj={edit} set={setEdit} />}
          <DialogFooter><Button variant="outline" onClick={() => setEdit(null)}>Cancel</Button><Button className={btnPrimary} disabled={!edit?.roles?.length} onClick={doEdit} data-testid="staff-edit-submit">Save roles</Button></DialogFooter>
        </DialogContent>
      </Dialog>
      <ConfirmDialog open={!!confirm} onOpenChange={(o) => !o && setConfirm(null)} destructive={confirm?.[0] !== "revoke"} onConfirm={run} testid="staff-action-dialog"
        title={{ disable: confirm?.[1]?.status === "ACTIVE" ? `Disable ${confirm?.[1]?.name}?` : `Re-enable ${confirm?.[1]?.name}?`, revoke: `Sign ${confirm?.[1]?.name} out everywhere?`, reset: `Reset ${confirm?.[1]?.name}'s password and MFA?` }[confirm?.[0]]}
        description={{ disable: "Disabled staff can't sign in and all their sessions end.", revoke: "All of their active sessions end immediately.", reset: "Use this if they lost their phone. They get a one-time password and must enrol MFA again." }[confirm?.[0]]} />
      <OneTimeSecret value={secret} onClose={() => setSecret(null)} title="One-time password" />
    </>
  );
}

export function Audit() {
  const [q, setQ] = useState("");
  const [outcome, setOutcome] = useState("");
  const [page, setPage] = useState(1);
  const [sel, setSel] = useState(null);
  const dq = useDebounced(q);
  const { data, isLoading, error } = useQuery({ queryKey: ["studio", "audit", dq, outcome, page], placeholderData: keepPreviousData,
    queryFn: () => sapi.get("/studio/audit", { params: { q: dq || undefined, outcome: outcome || undefined, page, page_size: 25 } }).then((r) => r.data) });
  const { data: chain, refetch, isFetching } = useQuery({ queryKey: ["studio", "audit-verify"], queryFn: () => sapi.get("/studio/audit/verify").then((r) => r.data), enabled: false });
  return (
    <>
      <PageHeader overline="Administration" title="Audit Logs" desc="Append-only. There is no edit or delete API, and each record is hash-chained to the previous one so tampering is detectable. Secrets, passwords and codes are never logged."
        actions={<Button variant="outline" onClick={() => refetch()} disabled={isFetching} data-testid="audit-verify-button"><ShieldCheck className="mr-1.5 h-4 w-4" />Verify integrity</Button>} />
      {chain && <div className={`mb-4 flex items-center gap-2 rounded-xl border px-4 py-3 text-[13px] ${chain.intact ? "border-[#C8E6C9] bg-[#F1F8F2] text-[#14532D]" : "border-[#FECACA] bg-[#FEF2F2] text-[#991B1B]"}`} data-testid="audit-verify-result">
        {chain.intact ? <CheckCircle2 className="h-4 w-4" /> : <AlertTriangle className="h-4 w-4" />}{chain.intact ? `All ${chain.records} records verified — chain intact.` : `Chain broken at records ${chain.broken_at.join(", ")}.`}</div>}
      <Panel>
        <Toolbar>
          <SearchBox value={q} onChange={(v) => { setQ(v); setPage(1); }} placeholder="Actor, action or record" testid="audit-search-input" />
          <FilterPills value={outcome} onChange={(v) => { setOutcome(v); setPage(1); }} options={[["", "All"], ["success", "Success"], ["failure", "Failed"], ["denied", "Denied"]]} testid="audit-outcome-filter" />
        </Toolbar>
        <DataTable onRowClick={setSel} loading={isLoading} error={error && apiError(error)} rows={data?.items} empty="No audit events" testid="audit-table" columns={[
          { key: "seq", label: "#", render: (a) => <span className="st-mono text-[12px]">{a.seq}</span> },
          { key: "at", label: "When", render: (a) => when(a.at) },
          { key: "action", label: "Action", render: (a) => <span className="st-mono text-[12.5px] font-medium">{a.action}</span> },
          { key: "actor_email", label: "Actor", render: (a) => a.actor_email || "anonymous" },
          { key: "target", label: "Record", render: (a) => (a.target_id ? <span className="st-mono text-[12px]">{a.target_type}:{a.target_id}</span> : "—") },
          { key: "outcome", label: "Outcome", render: (a) => <Pill>{a.outcome}</Pill> },
          { key: "ip", label: "IP", render: (a) => <span className="st-mono text-[12px]">{a.ip || "—"}</span> },
        ]} />
        <Pager page={page} pageSize={25} total={data?.total} onPage={setPage} />
      </Panel>
      <Sheet open={!!sel} onOpenChange={(v) => !v && setSel(null)}>
        <SheetContent className="studio-root w-full overflow-y-auto sm:max-w-lg" data-testid="audit-detail-sheet">
          <SheetHeader><SheetTitle className="st-serif">Audit record #{sel?.seq}</SheetTitle></SheetHeader>
          {sel && <div className="mt-4 space-y-3 text-[13px]">
            {[["Action", sel.action], ["Outcome", sel.outcome], ["When", when(sel.at)], ["Actor", `${sel.actor_email || "anonymous"} (${(sel.actor_roles || []).join(", ")})`], ["Record", `${sel.target_type}:${sel.target_id}`], ["IP / agent", `${sel.ip} · ${sel.user_agent || ""}`]].map(([k, v]) => <div key={k}><div className="st-overline">{k}</div><div className="break-all">{v}</div></div>)}
            {["before", "after", "meta"].map((k) => sel[k] && <div key={k}><div className="st-overline">{k}</div><pre className="st-mono mt-1 overflow-x-auto rounded-lg bg-[#F2F6F3] p-3 text-[11.5px]">{JSON.stringify(sel[k], null, 2)}</pre></div>)}
            <div><div className="st-overline">Hash</div><div className="st-mono break-all text-[11px] text-[#526359]">{sel.hash}</div></div>
          </div>}
        </SheetContent>
      </Sheet>
    </>
  );
}

export function SettingsPage() {
  const { staff, can, refresh } = useStudio();
  const qc = useQueryClient();
  const [cur, setCur] = useState("");
  const [pw, setPw] = useState("");
  const [code, setCode] = useState("");
  const [codes, setCodes] = useState(null);
  const f = PasswordFields({ value: pw, onChange: setPw, email: staff?.email, testid: "settings-new-password" });
  const { data: sessions } = useQuery({ queryKey: ["studio", "my-sessions"], queryFn: () => sapi.get("/studio/auth/sessions").then((r) => r.data.sessions) });
  const { data: sec } = useQuery({ queryKey: ["studio", "security"], enabled: can("settings.manage"), queryFn: () => sapi.get("/studio/settings/security").then((r) => r.data) });
  const changePw = async () => { try { await sapi.post("/studio/auth/password/change", { current_password: cur, new_password: pw }); toast.success("Password changed. Other sessions were signed out."); setCur(""); setPw(""); refresh(); } catch (e) { toast.error(apiError(e)); } };
  const regen = async () => { try { const { data } = await sapi.post("/studio/auth/recovery-codes", { code }); setCodes(data.recovery_codes); setCode(""); } catch (e) { toast.error(apiError(e)); } };
  const revoke = async (id) => { try { await sapi.delete(`/studio/auth/sessions/${id}`); toast.success("Session ended"); qc.invalidateQueries({ queryKey: ["studio", "my-sessions"] }); } catch (e) { toast.error(apiError(e)); } };
  return (
    <>
      <PageHeader overline="Administration" title="Settings" desc="Your account security, active sessions and the studio's server-side security configuration." />
      <div className="grid gap-5 lg:grid-cols-2">
        <Panel className="p-5" testid="settings-password-panel"><h3 className="st-serif mb-3 text-[17px] font-semibold">Change password</h3>
          <div className="space-y-3"><Field label="Current password"><Input type="password" value={cur} onChange={(e) => setCur(e.target.value)} data-testid="settings-current-password" /></Field>{f.el}
            <Button className={btnPrimary} disabled={!f.ok || !cur} onClick={changePw} data-testid="settings-change-password">Update password</Button></div></Panel>
        <Panel className="p-5" testid="settings-recovery-panel"><h3 className="st-serif mb-1 text-[17px] font-semibold">Recovery codes</h3>
          <p className="mb-3 text-[13px] text-[#4B5E53]">{staff?.recovery_codes_left} unused codes left. Generating new codes invalidates the old ones.</p>
          {codes ? <div className="grid grid-cols-2 gap-2" data-testid="settings-recovery-codes">{codes.map((c) => <div key={c} className="st-mono rounded-md bg-[#F2F6F3] px-2 py-1 text-center text-[12.5px]">{c}</div>)}</div>
            : <div className="space-y-3"><OtpInput value={code} onChange={setCode} autoFocus={false} testid="settings-recovery-otp" /><Button variant="outline" disabled={code.length !== 6} onClick={regen} data-testid="settings-regen-codes">Generate new codes</Button></div>}
        </Panel>
        <Panel className="lg:col-span-2" testid="settings-sessions-panel"><div className="border-b border-[#E5EBE6] px-5 py-3.5"><h3 className="st-serif text-[17px] font-semibold">Your active sessions</h3></div>
          <DataTable rows={sessions} testid="sessions-table" columns={[
            { key: "created_at", label: "Signed in", render: (s) => when(s.created_at) },
            { key: "last_seen_at", label: "Last active", render: (s) => when(s.last_seen_at) },
            { key: "ip", label: "IP", render: (s) => <span className="st-mono text-[12px]">{s.ip}</span> },
            { key: "ua", label: "Device", render: (s) => <span className="line-clamp-1 max-w-xs text-[12px]">{s.user_agent}</span> },
            { key: "a", label: "", render: (s) => (s.current ? <Pill tone="success">This device</Pill> : <Button size="sm" variant="outline" onClick={() => revoke(s.id)} data-testid={`session-revoke-${s.id}`}>End</Button>) },
          ]} /></Panel>
        {sec && <Panel className="p-5 lg:col-span-2" testid="settings-security-panel"><h3 className="st-serif mb-3 text-[17px] font-semibold">Security configuration</h3>
          <div className="grid gap-3 text-[13px] sm:grid-cols-2 lg:grid-cols-4">
            {[["Idle timeout", `${sec.session_idle_minutes} min`], ["Max session", `${sec.session_absolute_hours} h`], ["Lockout", `${sec.max_failed_logins} failures → ${sec.lockout_minutes} min`], ["MFA", "Required for all staff"],
              ["Dual approval above", `₹${sec.refund_dual_approval_threshold}`], ["Razorpay refunds", sec.razorpay_configured ? "Configured" : "Not configured"], ["Razorpay webhook", sec.razorpay_webhook_configured ? "Configured" : "Not configured"], ["Allowed origins", sec.cors_origins.length]].map(([k, v]) =>
              <div key={k} className="rounded-xl border border-[#E5EBE6] p-3"><div className="st-overline">{k}</div><div className="mt-1 font-semibold">{v}</div></div>)}
          </div><p className="mt-3 text-[12px] text-[#6B7D72]">{sec.note}</p></Panel>}
      </div>
    </>
  );
}
