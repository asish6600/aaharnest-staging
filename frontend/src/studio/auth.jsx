import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { sapi, setStudioCsrf } from "@/studio/api";

const Ctx = createContext(null);

export function StudioAuthProvider({ children }) {
  const qc = useQueryClient();
  const [state, setState] = useState({ ready: false, session: null });

  const apply = useCallback((payload) => {
    setStudioCsrf(payload?.csrf || "");
    setState({ ready: true, session: payload || null });
  }, []);

  const refresh = useCallback(async () => {
    try {
      const { data } = await sapi.get("/studio/auth/me");
      apply(data);
    } catch {
      apply(null);
    }
  }, [apply]);

  useEffect(() => { refresh(); }, [refresh]);

  useEffect(() => {
    const onUnauth = () => { qc.clear(); apply(null); };
    window.addEventListener("studio:unauthorized", onUnauth);
    return () => window.removeEventListener("studio:unauthorized", onUnauth);
  }, [qc, apply]);

  const logout = useCallback(async () => {
    try { await sapi.post("/studio/auth/logout"); } catch { /* session may already be gone */ }
    qc.clear();
    apply(null);
  }, [qc, apply]);

  const staff = state.session?.staff;
  const perms = new Set(staff?.permissions || []);
  const can = (...p) => p.length === 0 || p.some((x) => perms.has(x));

  return (
    <Ctx.Provider value={{ ...state, staff, stage: state.session?.stage, can, apply, refresh, logout }}>
      {children}
    </Ctx.Provider>
  );
}

export const useStudio = () => useContext(Ctx);
