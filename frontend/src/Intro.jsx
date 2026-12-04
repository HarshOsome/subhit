import { useEffect, useRef, useState } from "react";
import { api } from "./api";

// Shown once, right after a user's first login: asks what to call them, then says hello.
export default function Intro({ token, email, onDone, onAuthError }) {
  const [name, setName] = useState("");
  const [step, setStep] = useState("ask"); // "ask", then "hello"
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);
  const savedName = useRef("");

  async function handleSubmit(e) {
    e.preventDefault();
    const clean = name.trim().replace(/\s+/g, " ");
    if (!clean) {
      setError("Type the name you’d like us to use.");
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const saved = await api("/api/profile", { method: "POST", token, body: { displayName: clean } });
      savedName.current = saved.displayName;
      setStep("hello");
    } catch (err) {
      if (err.status === 401 || err.status === 403) onAuthError();
      else setError(err.message || "Couldn’t save that. Try again.");
    } finally {
      setSaving(false);
    }
  }

  // after the greeting has had a moment on screen, hand over to the dashboard
  useEffect(() => {
    if (step !== "hello") return;
    const t = setTimeout(() => onDone(savedName.current), 1900);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [step]);

  return (
    <div className="dx dz-intro">
      <div className="dx-wrap">
        <div className="dx-top">
          {/* same logo markup as the dashboard top bar */}
          <div className="auth-logo dx-logo" role="img" aria-label="SubHit">
            <span className="lg">SUB-HIT</span>
          </div>
        </div>

        <div className="dz-intro-body">
          <div className="dz-intro-ring">
            <div className="dz-orbit dz-intro-orbit" aria-hidden="true" />
            <svg className="dz-ring" viewBox="0 0 260 260" aria-hidden="true">
              <g transform="rotate(-90 130 130)">
                <circle className="track" cx="130" cy="130" r="118" />
                <circle className="dz-draw" cx="130" cy="130" r="118" pathLength="1" />
              </g>
            </svg>
            <p className="dz-intro-word">{step === "ask" ? "Hello" : savedName.current}</p>
          </div>

          {step === "ask" ? (
            <form className="dz-intro-form" onSubmit={handleSubmit} key="ask">
              <h1 className="dz-rise" style={{ "--n": 0 }}>What should we call you?</h1>
              <p className="dz-intro-sub dz-rise" style={{ "--n": 1 }}>
                We’ll use it to greet you, and to show which account is signed in.
              </p>
              <input
                className="dz-name-input dz-rise"
                style={{ "--n": 2 }}
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="Your first name"
                maxLength={40}
                autoComplete="given-name"
                aria-label="Your name"
                autoFocus
              />
              {error && <p className="dz-intro-error">{error}</p>}
              <button className="btn btn-primary dz-rise" style={{ "--n": 3 }} type="submit" disabled={saving}>
                {saving ? "Saving…" : "Continue"}
              </button>
              <p className="dz-intro-who dz-rise" style={{ "--n": 4 }}>Signed in as {email}</p>
            </form>
          ) : (
            <div className="dz-intro-form" key="hello">
              <h1 className="dz-rise" style={{ "--n": 0 }}>Nice to meet you, {savedName.current}.</h1>
              <p className="dz-intro-sub dz-rise" style={{ "--n": 1 }}>Let’s find your subscriptions.</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
