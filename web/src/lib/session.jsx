import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { api, getToken, setToken } from "./api";
import { firebaseSignOut } from "./firebase";

const Ctx = createContext(null);

/** Signed-in user, their categories, and a version counter that refreshes screens after changes. */
export function SessionProvider({ children }) {
  const [user, setUser] = useState(null);
  const [features, setFeatures] = useState({ ai: false });
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(Boolean(getToken()));
  const [version, setVersion] = useState(0);

  const loadCategories = useCallback(async () => {
    const r = await api("/categories");
    setCategories(r.categories);
  }, []);

  const load = useCallback(async () => {
    if (!getToken()) { setLoading(false); return; }
    try {
      const r = await api("/me");
      setUser(r.user);
      setFeatures(r.features || {});
      await loadCategories();
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, [loadCategories]);

  useEffect(() => { load(); }, [load]);
  useEffect(() => {
    const out = () => { setUser(null); setCategories([]); };
    window.addEventListener("spendly:logout", out);
    return () => window.removeEventListener("spendly:logout", out);
  }, []);

  const value = useMemo(() => ({
    user, features, categories, loading, version,
    currency: user?.currency || "PKR",
    signIn: async (token, u) => { setToken(token); setUser(u); setLoading(true); await load(); },
    signOut: () => { firebaseSignOut(); setToken(null); setUser(null); setCategories([]); },
    setUser,
    refresh: () => setVersion((v) => v + 1),
    reloadCategories: loadCategories,
    categoryById: (id) => categories.find((c) => c.id === id),
  }), [user, features, categories, loading, version, load, loadCategories]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export const useSession = () => useContext(Ctx);

/** Loads data from the API and reloads it whenever the session version changes. */
export function useData(path, deps = []) {
  const { version } = useSession();
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const reload = useCallback(() => {
    let alive = true;
    setState((s) => ({ ...s, loading: true }));
    api(path)
      .then((data) => alive && setState({ data, error: null, loading: false }))
      .catch((error) => alive && setState({ data: null, error, loading: false }));
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [path, version, ...deps]);
  useEffect(() => reload(), [reload]);
  return { ...state, reload };
}
