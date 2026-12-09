const BASE = (import.meta.env.VITE_API_URL || "http://localhost:8899").replace(/\/$/, "");
const KEY = "spendly-token";

export const getToken = () => {
  try { return localStorage.getItem(KEY); } catch { return null; }
};
export const setToken = (t) => {
  try { t ? localStorage.setItem(KEY, t) : localStorage.removeItem(KEY); } catch { /* private mode */ }
};

export class ApiError extends Error {
  constructor(message, status) { super(message); this.status = status; }
}

export async function api(path, { method = "GET", body, form, raw, token: tokenOverride } = {}) {
  const headers = {};
  const token = tokenOverride ?? getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  let res;
  try {
    res = await fetch(`${BASE}${path}`, { method, headers, body: form || (body !== undefined ? JSON.stringify(body) : undefined) });
  } catch {
    throw new ApiError("Can't reach Spendly right now. Check your connection.", 0);
  }
  if (raw) return res;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    if (res.status === 401 && token && tokenOverride === undefined) {
      setToken(null);
      try { sessionStorage.setItem("spendly-notice", data.error || ""); } catch { /* ignore */ }
      window.dispatchEvent(new Event("spendly:logout"));
    }
    throw new ApiError(data.error || "Something went wrong.", res.status);
  }
  return data;
}

export async function download(path, filename) {
  const res = await api(path, { raw: true });
  if (!res.ok) throw new ApiError("Download failed.", res.status);
  const url = URL.createObjectURL(await res.blob());
  const a = document.createElement("a");
  a.href = url; a.download = filename; a.click();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}
