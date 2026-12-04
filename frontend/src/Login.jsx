import { useState } from "react";
import { api } from "./api";

export default function Login({ onLogin }) {
  const [mode, setMode] = useState("login"); // "login" or "signup"
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setError("");
    setLoading(true);
    try {
      if (mode === "signup") {
        await api("/api/auth/signup", { method: "POST", body: { email, password } });
      }
      const data = await api("/api/auth/login", { method: "POST", body: { email, password } });
      onLogin(data.token);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  function switchMode() {
    setError("");
    setMode(mode === "login" ? "signup" : "login");
  }

  return (
    <div className="auth">
      <h1>SubHit</h1>

      <div className="auth-head">
        <h2>{mode === "login" ? "Welcome back" : "Create your account"}</h2>
        <p className="auth-sub">
          {mode === "login"
            ? "Log in to see where your money goes."
            : "Start tracking your subscriptions in a minute."}
        </p>
      </div>

      <form onSubmit={handleSubmit}>
        <input
          type="email"
          placeholder="Email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <input
          type="password"
          placeholder="Password"
          autoComplete={mode === "login" ? "current-password" : "new-password"}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? "Please wait..." : mode === "login" ? "Log in" : "Sign up"}
        </button>

        {/* TODO: point these two links at the real Terms and Privacy pages when they exist */}
        <p className="auth-terms">
          By continuing, you agree to SubHit’s{" "}
          <a href="#" onClick={(e) => e.preventDefault()}>Terms &amp; Conditions</a> and{" "}
          <a href="#" onClick={(e) => e.preventDefault()}>Privacy Policy</a>.
        </p>
      </form>
      {error && <p className="error">{error}</p>}
      <button type="button" onClick={switchMode}>
        {mode === "login" ? "New here? Sign up" : "Have an account? Log in"}
      </button>
    </div>
  );
}