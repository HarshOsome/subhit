// Four soft ribbons that sweep from bottom-left to top-right.
// Each is its own <svg> so CSS can blur and gently sway them independently.
export default function AuthWaves() {
  return (
    <div className="auth-bg" aria-hidden="true">
      {/* deep violet, back layer */}
      <svg className="wave w2" viewBox="0 0 1600 900" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="wg2" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0" stopColor="#5b2d91" stopOpacity="0.95" />
            <stop offset="0.6" stopColor="#5b2d91" stopOpacity="0.5" />
            <stop offset="1" stopColor="#5b2d91" stopOpacity="0" />
          </linearGradient>
        </defs>
        <path
          fill="url(#wg2)"
          d="M -100 560 C 200 600, 420 380, 700 340 S 1150 120, 1700 -80 L 1700 100 C 1250 260, 1000 470, 740 520 S 250 760, -100 740 Z"
        />
      </svg>

      {/* Royal Amethyst, the main body */}
      <svg className="wave w1" viewBox="0 0 1600 900" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="wg1" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0" stopColor="#7e49b3" stopOpacity="0.95" />
            <stop offset="0.55" stopColor="#7e49b3" stopOpacity="0.55" />
            <stop offset="1" stopColor="#7e49b3" stopOpacity="0" />
          </linearGradient>
        </defs>
        <path
          fill="url(#wg1)"
          d="M -100 820 C 250 760, 450 560, 760 520 S 1250 300, 1700 40 L 1700 260 C 1300 520, 1050 700, 780 760 S 300 980, -100 1060 Z"
        />
      </svg>

      {/* lighter amethyst, glows where it overlaps */}
      <svg className="wave w3" viewBox="0 0 1600 900" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="wg3" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0" stopColor="#b48be0" stopOpacity="0.7" />
            <stop offset="0.6" stopColor="#b48be0" stopOpacity="0.3" />
            <stop offset="1" stopColor="#b48be0" stopOpacity="0" />
          </linearGradient>
        </defs>
        <path
          fill="url(#wg3)"
          d="M -100 980 C 300 880, 520 700, 860 640 S 1300 440, 1700 300 L 1700 420 C 1330 560, 1100 760, 880 800 S 420 1000, -100 1100 Z"
        />
      </svg>

      {/* Steel Mist, a thin bright highlight */}
      <svg className="wave w4" viewBox="0 0 1600 900" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="wg4" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0" stopColor="#cfcfcf" stopOpacity="0.45" />
            <stop offset="0.6" stopColor="#cfcfcf" stopOpacity="0.2" />
            <stop offset="1" stopColor="#cfcfcf" stopOpacity="0" />
          </linearGradient>
        </defs>
        <path
          fill="url(#wg4)"
          d="M -100 700 C 260 680, 480 470, 800 430 S 1230 250, 1700 90 L 1700 130 C 1250 300, 1020 520, 790 560 S 300 800, -100 790 Z"
        />
      </svg>
    </div>
  );
}