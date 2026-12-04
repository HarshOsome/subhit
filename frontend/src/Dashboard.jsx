import { useEffect, useRef, useState } from "react";
import { api } from "./api";
import "./dashboard3.css";
import Intro from "./Intro";

// Reads ?gmail=connected or ?gmail=error from the URL after Google sends the user back
function bannerFromUrl() {
  const result = new URLSearchParams(window.location.search).get("gmail");
  if (result === "connected") {
    return { type: "ok", text: "Gmail connected. Hit Scan to find your subscriptions." };
  }
  if (result === "error") {
    return { type: "error", text: "Gmail connection failed. Try again." };
  }
  return null;
}

function formatMoney(amount, currency) {
  const n = Number(amount);
  const digits = Number.isInteger(n) ? 0 : 2;
  // the AI sometimes returns no real currency (e.g. "NONE"), so show just the number then
  if (!currency || !/^[A-Za-z]{3}$/.test(currency)) {
    return n.toLocaleString("en-IN", { minimumFractionDigits: digits, maximumFractionDigits: digits });
  }
  try {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency,
      minimumFractionDigits: digits,
    }).format(n);
  } catch {
    return `${currency} ${amount}`;
  }
}

function formatDate(iso) {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
}

function formatShort(iso) {
  return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short" });
}

function formatDateTime(iso) {
  return new Date(iso).toLocaleString("en-IN", {
    day: "numeric", month: "short", year: "numeric", hour: "numeric", minute: "2-digit",
  });
}

const STATUS_HINTS = {
  ACTIVE: "A charge was seen within the last billing cycle.",
  LAPSED: "No charge seen in the last billing cycle. It may be cancelled, or paid somewhere we can’t see.",
  CANCELLED: "A cancellation email arrived after the last charge.",
  UNKNOWN: "Not enough information to tell.",
};

const STATUS_LABEL = { ACTIVE: "Active", LAPSED: "Lapsed", CANCELLED: "Cancelled", UNKNOWN: "Unknown" };
const STATUS_ORDER = { ACTIVE: 0, LAPSED: 1, UNKNOWN: 2, CANCELLED: 3 };

// what's still billing comes first, then most recent charge first (used by the table)
function sortSubs(list) {
  return [...list].sort((a, b) => {
    const byStatus = (STATUS_ORDER[a.status] ?? 9) - (STATUS_ORDER[b.status] ?? 9);
    if (byStatus !== 0) return byStatus;
    return new Date(b.lastChargeAt ?? 0) - new Date(a.lastChargeAt ?? 0);
  });
}

// ---------- layout of the floating cards ----------

// Cards sit on the upper half of the orbit, listed left to right (x, y in percent of the stage, r = tilt).
// Each card count has its own symmetric arch, so the top never looks lopsided.
const LAYOUTS = {
  1: [{ x: 50, y: 16, r: -2 }],
  2: [{ x: 34, y: 24, r: -3 }, { x: 66, y: 24, r: 3 }],
  3: [{ x: 16, y: 50, r: -3 }, { x: 50, y: 14, r: 2 }, { x: 84, y: 50, r: 3 }],
  4: [{ x: 16, y: 54, r: -3 }, { x: 35, y: 22, r: 2 }, { x: 65, y: 22, r: -2 }, { x: 84, y: 54, r: 3 }],
  5: [{ x: 15, y: 56, r: -3 }, { x: 21, y: 32, r: 2 }, { x: 50, y: 11, r: -2 }, { x: 79, y: 32, r: 3 }, { x: 85, y: 56, r: -2 }],
};
const MAX_CARDS = 5;

function slotsFor(n) {
  return LAYOUTS[Math.min(Math.max(n, 1), MAX_CARDS)];
}

// --sx / --sy / --i feed the deal-in and shuffle animations in the CSS
function slotVars(slot, i) {
  return { left: `${slot.x}%`, top: `${slot.y}%`, "--i": i, "--sx": slot.x, "--sy": slot.y };
}

const RING_R = 118;
const RING_LEN = 2 * Math.PI * RING_R;

function monthlyEquivalent(s) {
  const a = Number(s.amount);
  switch (s.billingCycle) {
    case "WEEKLY": return (a * 52) / 12;
    case "QUARTERLY": return a / 3;
    case "YEARLY": return a / 12;
    default: return a; // MONTHLY
  }
}

// last charge + one billing cycle. Only an estimate, the backend doesn't store a next-due date.
function nextCharge(s) {
  if (!s.lastChargeAt) return null;
  const d = new Date(s.lastChargeAt);
  switch (s.billingCycle) {
    case "WEEKLY": d.setDate(d.getDate() + 7); break;
    case "MONTHLY": d.setMonth(d.getMonth() + 1); break;
    case "QUARTERLY": d.setMonth(d.getMonth() + 3); break;
    case "YEARLY": d.setFullYear(d.getFullYear() + 1); break;
    default: return null;
  }
  return d;
}

function untilText(date) {
  const days = Math.ceil((date - new Date()) / 86400000);
  if (days <= 0) return "due now";
  if (days === 1) return "tomorrow";
  return `in ${days} days`;
}

// the ring around the centre: one arc per active subscription, sized by its share of the monthly total
function buildSegments(activeSubs, currency) {
  const items = activeSubs
    .filter((s) => s.currency === currency)
    .map((s) => ({ id: s.id, name: s.merchantName, value: monthlyEquivalent(s) }))
    .filter((x) => x.value > 0)
    .sort((a, b) => b.value - a.value);

  const total = items.reduce((t, x) => t + x.value, 0);
  const gap = items.length > 1 ? 5 : 0;
  let offset = 0;

  return items.map((x, i) => {
    const len = (x.value / total) * RING_LEN;
    const seg = {
      ...x,
      share: x.value / total,
      dash: `${Math.max(len - gap, 1)} ${RING_LEN}`,
      offset: -offset,
      color: `hsl(272 46% ${Math.max(72 - i * 10, 34)}%)`,
    };
    offset += len;
    return seg;
  });
}

// Where to send someone who wants to cancel. SubHit can't cancel for them (read-only Gmail),
// so this only opens the service's own page. Check these links now and then, they change.
const CANCEL_PAGES = [
  { match: "netflix", url: "https://www.netflix.com/cancelplan" },
  { match: "google play", url: "https://play.google.com/store/account/subscriptions" },
  { match: "youtube", url: "https://www.youtube.com/paid_memberships" },
  { match: "spotify", url: "https://www.spotify.com/account/subscription/" },
];

function cancelLink(name) {
  const n = name.toLowerCase();
  const hit = CANCEL_PAGES.find((p) => n.includes(p.match));
  return hit ? hit.url : `https://www.google.com/search?q=${encodeURIComponent(`how to cancel ${name} subscription`)}`;
}

// ---------- small pieces ----------

function Logo() {
  // same logo as the login page; swap the text/markup here if you changed it
  return (
    <div className="auth-logo dx-logo" role="img" aria-label="SubHit">
      <span className="lg">SUB-HIT</span>
    </div>
  );
}

// who is signed in: the name they chose, with their email under it
function Who({ profile }) {
  if (!profile?.displayName) return null;
  return (
    <div className="dz-who" title={profile.email}>
      <span className="dz-avatar">{profile.displayName.charAt(0).toUpperCase()}</span>
      <span className="dz-who-text">
        <strong>{profile.displayName}</strong>
        <small>{profile.email}</small>
      </span>
    </div>
  );
}

function Ring({ segments = [], spinning = false }) {
  return (
    <>
      <svg className="dz-ring" viewBox="0 0 260 260" aria-hidden="true">
        <g transform="rotate(-90 130 130)">
          <circle className="track" cx="130" cy="130" r={RING_R} />
          {segments.map((g) => (
            <circle
              key={g.id}
              cx="130"
              cy="130"
              r={RING_R}
              stroke={g.color}
              strokeDasharray={g.dash}
              strokeDashoffset={g.offset}
            />
          ))}
        </g>
      </svg>
      {spinning && (
        <svg className="dz-ring dz-spinner" viewBox="0 0 260 260" aria-hidden="true">
          <circle cx="130" cy="130" r={RING_R} strokeDasharray={`70 ${RING_LEN}`} />
        </svg>
      )}
    </>
  );
}

// empty placeholder cards: they deal in when the page opens and shuffle while we wait
function GhostCards({ count = 5, moving = false }) {
  return (
    <>
      {slotsFor(count).map((slot, i) => (
        <div
          key={i}
          className={`dz-slot dz-ghost dz-deal${moving ? " is-shuffling" : ""}`}
          style={slotVars(slot, i)}
          aria-hidden="true"
        >
          <div className="dz-card" style={{ "--r": `${slot.r}deg`, "--d": `${-i * 1.4}s`, "--t": `${6.5 + (i % 3)}s` }}>
            <span className="dz-card-top">
              <span className="dz-avatar dz-avatar-ghost" />
              <span className="dz-bar w60" />
            </span>
            <span className="dz-bar w80" />
            <span className="dz-bar w40" />
          </div>
        </div>
      ))}
    </>
  );
}

export default function Dashboard({ token, onLogout }) {
  const [summary, setSummary] = useState(null);
  const [subscriptions, setSubscriptions] = useState([]);
  const [connections, setConnections] = useState([]);
  const [filter, setFilter] = useState(null); // null = all inboxes, otherwise a connection id
  const [loading, setLoading] = useState(true);
  const [scanTarget, setScanTarget] = useState(null); // null = idle, "all" or a connection id while scanning
  const [banner, setBanner] = useState(bannerFromUrl);
  const [openSub, setOpenSub] = useState(null); // the subscription whose detail card is open
  const [deal, setDeal] = useState(0); // bump it and the cards deal in again
  const [profile, setProfile] = useState(null); // { email, displayName }, displayName is null until chosen
  const [profileReady, setProfileReady] = useState(false);
  const [justConnected] = useState(
    () => new URLSearchParams(window.location.search).get("gmail") === "connected"
  );
  const autoScanned = useRef(false);

  const scanning = scanTarget !== null;

  function handleError(err) {
    if (err.status === 401 || err.status === 403) {
      onLogout(); // login expired or invalid
    } else {
      setBanner({ type: "error", text: err.message });
    }
  }

  // returns the connections it loaded (or null if the load failed)
  async function loadAll(activeFilter = filter) {
    const q = activeFilter ? `?connectionId=${activeFilter}` : "";
    try {
      const [sum, subs, conns] = await Promise.all([
        api(`/api/subscriptions/summary${q}`, { token }),
        api(`/api/subscriptions${q}`, { token }),
        api("/api/email/connections", { token }),
      ]);
      setSummary(sum);
      setSubscriptions(subs);
      setConnections(conns);
      return conns;
    } catch (err) {
      handleError(err);
      return null;
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    window.history.replaceState({}, "", "/"); // clean ?gmail=... out of the address bar
    api("/api/profile", { token })
      .then((p) => setProfile(p))
      .catch(() => {}) // a backend without /api/profile just skips the name step
      .finally(() => setProfileReady(true));
    loadAll().then((conns) => {
      // first Gmail just connected: start the first scan right away instead of showing an empty screen
      if (justConnected && conns && conns.length === 1 && !autoScanned.current) {
        autoScanned.current = true;
        handleScan();
      }
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Escape closes the detail card
  useEffect(() => {
    if (!openSub) return;
    function onKey(e) {
      if (e.key === "Escape") setOpenSub(null);
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [openSub]);

  function handleFilter(id) {
    setFilter(id);
    loadAll(id).then(() => setDeal((d) => d + 1));
  }

  // hint (an email address) pre-selects that account on Google's screen, used by "Reconnect"
  async function handleConnect(hint) {
    try {
      const q = typeof hint === "string" && hint ? `?hint=${encodeURIComponent(hint)}` : "";
      const url = await api(`/api/email/connect${q}`, { token });
      window.location.href = url; // off to Google's account chooser + consent screen
    } catch (err) {
      handleError(err);
    }
  }

  // connectionId = scan just that inbox; nothing = scan all of them
  async function handleScan(connectionId = null) {
    setScanTarget(connectionId ?? "all");
    setBanner(null);
    try {
      const q = connectionId ? `?connectionId=${connectionId}` : "";
      const result = await api(`/api/email/scan${q}`, { token });
      const reconnect = result.reconnect ?? [];
      let text = "";
      if (result.scanned === 0 && reconnect.length === 0) {
        text =
          (result.alreadyRead ?? 0) > 0
            ? `No new billing emails. ${result.alreadyRead} already read earlier.`
            : "No billing emails found in this inbox (we look back one year).";
      } else if (result.scanned > 0) {
        text =
          result.changed === 0
            ? `Read ${result.scanned} new emails. No subscriptions in them.`
            : `Read ${result.scanned} new emails. ${result.changed} subscription(s) added or updated.`;
      }
      if (result.failed > 0) text += ` ${result.failed} email(s) couldn’t be read. Scan again to retry them.`;
      if (reconnect.length > 0) text += ` ${reconnect.join(", ")} needs reconnecting: Google expired its access.`;
      setBanner({ type: reconnect.length > 0 ? "error" : "ok", text: text.trim() });
      await loadAll();
      setDeal((d) => d + 1); // fresh results: deal the cards in again
    } catch (err) {
      handleError(err);
    } finally {
      setScanTarget(null);
    }
  }

  async function handleDisconnect(c) {
    const name = c.googleEmail ?? "this Gmail";
    const sure = window.confirm(
      `Disconnect ${name}?\n\nSubscriptions found in this inbox will be removed from SubHit. You can reconnect any time.`
    );
    if (!sure) return;

    try {
      await api(`/api/email/connections/${c.id}`, { method: "DELETE", token });
      setBanner({ type: "ok", text: `${name} disconnected.` });
      const nextFilter = filter === c.id ? null : filter; // don't keep filtering by a deleted inbox
      setFilter(nextFilter);
      await loadAll(nextFilter);
      setDeal((d) => d + 1);
    } catch (err) {
      // not using handleError here: the backend currently answers "not found" with a 403,
      // which would wrongly log the user out. Only a 401 means the login really expired.
      if (err.status === 401) onLogout();
      else setBanner({ type: "error", text: "Couldn’t disconnect that Gmail. Try again." });
    }
  }

  // ---- loading: the real layout with shuffling placeholder cards, not a blank "Loading…" ----
  if (loading || !profileReady) {
    return (
      <div className="dx">
        <div className="dx-wrap">
          <div className="dx-top"><Logo /></div>
          <div className="dz-grid">
            <section className="dz-main">
              <div className="dz-stage">
                <div className="dz-orbit" aria-hidden="true" />
                <div className="dz-core">
                  <Ring spinning />
                  <div className="dz-core-text">
                    <p className="dz-core-label">Loading your subscriptions</p>
                  </div>
                </div>
                <GhostCards count={5} moving />
              </div>
            </section>
            <aside className="dz-rail" aria-hidden="true">
              {[0, 1, 2].map((i) => (
                <div className="dx-panel" key={i}>
                  <span className="dz-bar w40" />
                  <span className="dz-bar w80" />
                  <span className="dz-bar w60" />
                </div>
              ))}
            </aside>
          </div>
        </div>
      </div>
    );
  }

  // first login: ask what to call them before showing anything else
  if (profile && !profile.displayName) {
    return (
      <Intro
        token={token}
        email={profile.email}
        onDone={(name) => setProfile({ ...profile, displayName: name })}
        onAuthError={onLogout}
      />
    );
  }

  if (!summary) {
    return (
      <div className="dx">
        <div className="dx-wrap">
          <p className="dx-note error">{banner?.text ?? "Could not load your data."}</p>
          <button className="btn" onClick={onLogout}>Log out</button>
        </div>
      </div>
    );
  }

  // ---- first visit: no inbox yet, so start with connecting one ----
  if (connections.length === 0) {
    return (
      <div className="dx">
        <div className="dx-wrap">
          <div className="dx-top">
            <Logo />
            <div className="dx-top-actions">
              <Who profile={profile} />
            <button className="btn btn-quiet" onClick={onLogout}>Log out</button>
            </div>
          </div>

          {banner && <p className={`dx-note ${banner.type}`}>{banner.text}</p>}

          <section className="dz-welcome">
            <div className="dz-stage dz-stage-welcome">
              <div className="dz-orbit" aria-hidden="true" />
              <div className="dz-core">
                <Ring />
                <div className="dz-core-text">
                  <p className="dz-core-label">Welcome to SubHit</p>
                  <p className="dz-core-hint">Connect a Gmail inbox and we’ll find your subscriptions.</p>
                  <button className="btn btn-primary" onClick={handleConnect}>Connect Gmail</button>
                </div>
              </div>
              <GhostCards count={5} />
            </div>

            <ol className="dz-steps">
              <li>
                <strong>Connect Gmail</strong>
                <span>Google asks you for read-only access. SubHit never sees your password.</span>
              </li>
              <li>
                <strong>We scan billing emails</strong>
                <span>Only emails that look like receipts, renewals or cancellations are read.</span>
              </li>
              <li>
                <strong>See where your money goes</strong>
                <span>Every subscription in one view, with monthly and yearly totals.</span>
              </li>
            </ol>

            <p className="dz-trust">
              The text of those billing emails is sent to an AI service (Groq) to pull out the amount and date. We keep
              those details, not the emails. Disconnect any time to remove everything we found.
            </p>
          </section>
        </div>
      </div>
    );
  }

  const rows = sortSubs(subscriptions);
  const multi = connections.length > 1;

  // the latest charges become the floating cards (newest on the left)
  const cardSubs = [...subscriptions]
    .sort((a, b) => new Date(b.lastChargeAt ?? 0) - new Date(a.lastChargeAt ?? 0))
    .slice(0, MAX_CARDS);
  const slots = cardSubs.length > 0 ? slotsFor(cardSubs.length) : [];

  const totals = summary.monthlyByCurrency;
  const primary = totals[0] ?? null;
  const otherTotals = totals.slice(1);
  const activeSubs = subscriptions.filter((s) => s.status === "ACTIVE");
  const segments = primary ? buildSegments(activeSubs, primary.currency) : [];

  const upcoming = activeSubs
    .map((s) => ({ sub: s, date: nextCharge(s) }))
    .filter((x) => x.date)
    .sort((a, b) => a.date - b.date)
    .slice(0, 4);

  const insights = [];
  if (segments.length > 1) {
    insights.push(`${segments[0].name} is ${Math.round(segments[0].share * 100)}% of your monthly spend.`);
  }
  if (summary.lapsedCount > 0) {
    insights.push(
      `${summary.lapsedCount} ${summary.lapsedCount === 1 ? "subscription looks" : "subscriptions look"} lapsed. Check they are really cancelled.`
    );
  }
  if (summary.cancelledCount > 0) {
    insights.push(`${summary.cancelledCount} cancelled, so no longer counted in your total.`);
  }

  const countParts = [`${summary.activeCount} active`];
  if (summary.lapsedCount > 0) countParts.push(`${summary.lapsedCount} lapsed`);
  if (summary.cancelledCount > 0) countParts.push(`${summary.cancelledCount} cancelled`);

  return (
    <div className="dx">
      <div className="dx-wrap">
        {/* ---- top bar ---- */}
        <div className="dx-top">
          <Logo />

          <div className="dx-top-actions">
            <button
              className={`btn btn-primary${scanTarget === "all" ? " is-busy" : ""}`}
              onClick={() => handleScan()}
              disabled={scanning}
            >
              {scanTarget === "all" ? "Scanning…" : multi ? "Scan all inboxes" : "Scan inbox"}
            </button>
            <Who profile={profile} />
            <button className="btn btn-quiet" onClick={onLogout}>Log out</button>
          </div>
        </div>

        {banner && <p className={`dx-note ${banner.type}`}>{banner.text}</p>}

        <div className="dz-grid">
          <section className="dz-main">
            {multi && (
              <div className="dx-tabs dz-tabs" role="tablist">
                <button
                  role="tab"
                  aria-selected={filter === null}
                  className={`dx-tab${filter === null ? " on" : ""}`}
                  onClick={() => handleFilter(null)}
                >
                  All inboxes
                </button>
                {connections.map((c) => (
                  <button
                    key={c.id}
                    role="tab"
                    aria-selected={filter === c.id}
                    className={`dx-tab${filter === c.id ? " on" : ""}`}
                    onClick={() => handleFilter(c.id)}
                  >
                    {c.googleEmail ?? "Gmail account"}
                  </button>
                ))}
              </div>
            )}

            {/* ---- the stage: ring + total in the middle, latest charges floating on the upper arch ---- */}
            <div className="dz-stage">
              <div className="dz-orbit" aria-hidden="true" />

              <div className="dz-core">
                <Ring segments={segments} spinning={scanning} />

                <div className="dz-core-text">
                  {primary ? (
                    <>
                      <p className="dz-core-label">Monthly recurring</p>
                      <p className="dz-core-amt">{formatMoney(primary.monthlyTotal, primary.currency)}</p>
                      <p className="dz-core-sub">{formatMoney(primary.yearlyTotal, primary.currency)} a year</p>
                      {otherTotals.map((t) => (
                        <p className="dz-core-sub" key={t.currency}>
                          plus {formatMoney(t.monthlyTotal, t.currency)} a month
                        </p>
                      ))}
                      <p className="dz-core-count">{scanning ? "Scanning…" : countParts.join(", ")}</p>
                    </>
                  ) : scanning ? (
                    <>
                      <p className="dz-core-label">Scanning your inbox</p>
                      <p className="dz-core-hint">Reading billing emails. This can take a minute.</p>
                    </>
                  ) : (
                    <>
                      <p className="dz-core-label">{rows.length > 0 ? "Nothing active" : "Nothing found yet"}</p>
                      {rows.length === 0 && (
                        <button className="btn btn-primary" onClick={() => handleScan()}>
                          Scan inbox
                        </button>
                      )}
                    </>
                  )}
                </div>
              </div>

              {cardSubs.length === 0 && scanning && <GhostCards count={5} moving />}

              {cardSubs.map((s, i) => {
                const slot = slots[i];
                const status = s.status.toLowerCase();
                return (
                  <div
                    className={`dz-slot dz-deal${scanning ? " is-shuffling" : ""}`}
                    key={`${deal}-${s.id}`}
                    style={slotVars(slot, i)}
                  >
                    <button
                      className="dz-card"
                      style={{ "--r": `${slot.r}deg`, "--d": `${-i * 1.4}s`, "--t": `${6.5 + (i % 3)}s` }}
                      onClick={() => setOpenSub(s)}
                      aria-label={`${s.merchantName}, open details`}
                    >
                      <span className="dz-card-top">
                        <span className="dz-avatar">{s.merchantName.charAt(0).toUpperCase()}</span>
                        <span className="dz-card-name">{s.merchantName}</span>
                      </span>
                      <span className="dz-card-amt">
                        {formatMoney(s.amount, s.currency)}
                        <em> / {s.billingCycle.toLowerCase()}</em>
                      </span>
                      <span className="dz-card-foot">
                        <i className={`dot ${status}`} />
                        {s.lastChargeAt ? `Charged ${formatShort(s.lastChargeAt)}` : STATUS_LABEL[s.status]}
                      </span>
                    </button>
                  </div>
                );
              })}
            </div>

            {/* ---- full list, for when you want every row ---- */}
            <div className="dx-section-head">
              <h2>All subscriptions</h2>
              <span>{rows.length}</span>
            </div>

            {rows.length === 0 ? (
              <p className="dx-empty">Nothing found yet. Run a scan to look through your billing emails.</p>
            ) : (
              <table className="dx-table dz-table">
                <thead>
                  <tr>
                    <th>Subscription</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Last charge</th>
                    {multi && <th>Account</th>}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((s) => (
                    <tr key={s.id} onClick={() => setOpenSub(s)}>
                      <td className="merchant">{s.merchantName}</td>
                      <td>
                        {formatMoney(s.amount, s.currency)}
                        <span className="dx-muted"> / {s.billingCycle.toLowerCase()}</span>
                      </td>
                      <td>
                        <span className={`dx-status ${s.status.toLowerCase()}`} title={STATUS_HINTS[s.status]}>
                          <i className={`dot ${s.status.toLowerCase()}`} />
                          {STATUS_LABEL[s.status] ?? s.status}
                        </span>
                      </td>
                      <td className="dx-muted">{s.lastChargeAt ? formatDate(s.lastChargeAt) : "—"}</td>
                      {multi && (
                        <td>
                          <span className="dx-src" title={s.sourceEmail ?? ""}>{s.sourceEmail ?? "—"}</span>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </section>

          <aside className="dz-rail">
            <div className="dx-panel">
              <h2>Insights</h2>
              {insights.length === 0 ? (
                <p className="dx-note-text">Insights show up after your first scan.</p>
              ) : (
                <ul className="dz-insights">
                  {insights.map((t) => (
                    <li key={t}>{t}</li>
                  ))}
                </ul>
              )}
              <p className="dz-footnote">Spending trends will appear here once SubHit keeps a history of each charge.</p>
            </div>

            <div className="dx-panel">
              <h2>Coming up</h2>
              {upcoming.length === 0 ? (
                <p className="dx-note-text">No upcoming charges to estimate yet.</p>
              ) : (
                <ul className="dz-upcoming">
                  {upcoming.map(({ sub, date }) => (
                    <li key={sub.id}>
                      <div>
                        <span className="dz-up-name">{sub.merchantName}</span>
                        <span className="dz-up-when">{untilText(date)}, around {formatShort(date)}</span>
                      </div>
                      <span className="dz-up-amt">{formatMoney(sub.amount, sub.currency)}</span>
                    </li>
                  ))}
                </ul>
              )}
              <p className="dz-footnote">Estimated from the last charge and the billing cycle.</p>
            </div>

            <div className="dx-panel">
              <h2>Inboxes</h2>

              <ul className="dx-inboxes">
                {connections.map((c) => (
                  <li className="dx-inbox" key={c.id}>
                    <div>
                      <span className="dx-inbox-email">{c.googleEmail ?? "Gmail account"}</span>
                      <span className="dx-inbox-meta">
                        {c.needsReconnect
                          ? "Needs reconnecting"
                          : c.lastSyncedAt
                            ? `Scanned ${formatDateTime(c.lastSyncedAt)}`
                            : "Not scanned yet"}
                      </span>
                    </div>
                    <div className="dx-inbox-actions">
                      {c.needsReconnect ? (
                        <button
                          className="btn btn-link btn-reconnect"
                          onClick={() => handleConnect(c.googleEmail)}
                          disabled={scanning}
                        >
                          Reconnect
                        </button>
                      ) : (
                        <button className="btn btn-link" onClick={() => handleScan(c.id)} disabled={scanning}>
                          {scanTarget === c.id ? "Scanning…" : "Scan"}
                        </button>
                      )}
                      <button
                        className="btn btn-link btn-danger"
                        onClick={() => handleDisconnect(c)}
                        disabled={scanning}
                      >
                        Disconnect
                      </button>
                    </div>
                  </li>
                ))}
              </ul>

              <button className="btn btn-block" onClick={handleConnect} disabled={scanning}>
                Add another Gmail
              </button>
            </div>
          </aside>
        </div>
      </div>

      {/* ---- detail card: opens over a blurred, translucent backdrop ---- */}
      {openSub && (
        <div className="dz-overlay" onClick={() => setOpenSub(null)} role="presentation">
          <div
            className="dz-detail"
            role="dialog"
            aria-modal="true"
            aria-label={`${openSub.merchantName} details`}
            onClick={(e) => e.stopPropagation()}
          >
            <button className="dz-close" onClick={() => setOpenSub(null)} aria-label="Close">×</button>

            <div className="dz-detail-head">
              <span className="dz-avatar dz-avatar-lg">{openSub.merchantName.charAt(0).toUpperCase()}</span>
              <div>
                <h3>{openSub.merchantName}</h3>
                <span className={`dx-status ${openSub.status.toLowerCase()}`}>
                  <i className={`dot ${openSub.status.toLowerCase()}`} />
                  {STATUS_LABEL[openSub.status] ?? openSub.status}
                </span>
              </div>
            </div>

            <p className="dz-detail-amt">
              {formatMoney(openSub.amount, openSub.currency)}
              <em> / {openSub.billingCycle.toLowerCase()}</em>
            </p>

            <dl className="dz-facts">
              <div>
                <dt>Last charge</dt>
                <dd>{openSub.lastChargeAt ? formatDate(openSub.lastChargeAt) : "Not seen"}</dd>
              </div>
              {openSub.status === "ACTIVE" && nextCharge(openSub) && (
                <div>
                  <dt>Next charge (estimate)</dt>
                  <dd>{formatDate(nextCharge(openSub))}</dd>
                </div>
              )}
              {openSub.cancelledAt && (
                <div>
                  <dt>Cancellation email</dt>
                  <dd>{formatDate(openSub.cancelledAt)}</dd>
                </div>
              )}
              <div>
                <dt>Cost per year</dt>
                <dd>{formatMoney(monthlyEquivalent(openSub) * 12, openSub.currency)}</dd>
              </div>
              <div>
                <dt>Found in</dt>
                <dd>{openSub.sourceEmail ?? "—"}</dd>
              </div>
            </dl>

            <p className="dz-detail-hint">{STATUS_HINTS[openSub.status]}</p>

            {openSub.status !== "CANCELLED" && (
              <div className="dz-cancel">
                <a className="btn" href={cancelLink(openSub.merchantName)} target="_blank" rel="noopener noreferrer">
                  How to cancel
                </a>
                <p>
                  SubHit can’t cancel for you. This opens the service’s own page. If you pay by UPI AutoPay, you can
                  also stop it from your UPI app.
                </p>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
