import { useState } from "react";
import Login from "./Login";
import Dashboard from "./Dashboard";
import AuthShell from "./AuthShell";

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem("token"));

  function handleLogin(newToken) {
    localStorage.setItem("token", newToken);
    setToken(newToken);
  }

  function handleLogout() {
    localStorage.removeItem("token");
    setToken(null);
  }

    if (!token) {
    return (
      <AuthShell>
        <Login onLogin={handleLogin} />
      </AuthShell>
    );
  }

      return <Dashboard token={token} onLogout={handleLogout} />;
}