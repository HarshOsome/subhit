const BASE_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8080";

export async function api(path, { method = "GET", body, token } = {}) {
  const headers = {};
  if (body) headers["Content-Type"] = "application/json";
  if (token) headers["Authorization"] = `Bearer ${token}`;

  const res = await fetch(`${BASE_URL}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });

  const text = await res.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = text; // some of our endpoints return plain text
  }

    if (!res.ok) {
    const err = new Error(typeof data === "string" && data ? data : `Request failed (${res.status})`);
    err.status = res.status;
    throw err;
  }
  return data;
}