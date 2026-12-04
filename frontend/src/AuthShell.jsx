import AuthWaves from "./AuthWaves.jsx";
export default function AuthShell({ children }) {
  return (
        <div className="auth-shell">
      <AuthWaves />
      <section className="auth-visual">
        <div className="auth-logo" role="img" aria-label="SubHit">
  <span className="lg">S U B - H I T</span>
</div>

        <div className="auth-intro">
          <p className="auth-eyebrow">Track your subscriptions ! </p>
          <h1>Know what you pay for, before it quietly adds up.</h1>
          <p className="auth-lede">
            SubHit finds your recurring payments in your billing emails and puts every subscription in one calm
            view, with monthly and yearly totals.
          </p>

          <ul className="auth-points">
            <li>
              <span className="dot" aria-hidden="true" />
              <div>
                <strong>Every subscription, one view</strong>
                <small>Found in the Gmail inboxes you choose to connect.</small>
              </div>
            </li>
            <li>
              <span className="dot" aria-hidden="true" />
              <div>
                <strong>Recurring spend, made clear</strong>
                <small>Monthly and yearly totals, per currency.</small>
              </div>
            </li>
            <li>
              <span className="dot" aria-hidden="true" />
              <div>
                <strong>
                  Renewal reminders <em className="soon">soon</em>
                </strong>
                <small>Heads-up before the next charge lands.</small>
              </div>
            </li>
          </ul>
        </div>
      </section>

      <section className="auth-panel">
        <div className="auth-card">{children}</div>
      </section>
    </div>
  );
}