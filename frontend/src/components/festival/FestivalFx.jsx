/**
 * Festival-specific animation layers for the compact banner.
 *
 *   back  — sits UNDER the readability scrim, so fireworks / snow / particles are
 *           automatically dimmed behind the promo copy and bright over the artwork.
 *   sweep — between scrim and copy (New Year light sweep behind the offer).
 *   front — confined to the right 38% of the banner (artwork zone): diyas, sleigh,
 *           lights, kites. The copy + CTA column never reaches it, so nothing
 *           animated can ever overlap the CTA.
 *
 * Pure CSS keyframes (festival.css) on transform/opacity. Positions come from a seeded
 * PRNG so the layout is stable between renders. Elements marked `fb-transient` disappear
 * in the static fallback; the rest stay as static decoration.
 */
const SCALE = { subtle: 0.6, standard: 1, lively: 1.5 };
const rnd = (i, s) => { const x = Math.sin(i * 12.9898 + s * 78.233) * 43758.5453; return x - Math.floor(x); };
const n = (base, intensity) => Math.max(1, Math.round(base * (SCALE[intensity] || 1)));
const range = (a, b, r) => a + (b - a) * r;

function Rising({ count, color, x = [36, 98], y = [35, 95], size = [2, 3.6], dur = [6, 10], o = 0.85, seed = 1, glow }) {
  return Array.from({ length: count }).map((_, i) => {
    const d = range(dur[0], dur[1], rnd(i, seed + 3));
    const s = range(size[0], size[1], rnd(i, seed + 4));
    return (
      <span key={`r${seed}-${i}`} className="fb-dot fb-anim fb-rise fb-transient"
        style={{
          left: `${range(x[0], x[1], rnd(i, seed))}%`, top: `${range(y[0], y[1], rnd(i, seed + 1))}%`,
          width: s, height: s, background: glow ? `radial-gradient(circle, ${color} 0%, ${color} 35%, transparent 72%)` : color,
          animationDuration: `${d}s`, animationDelay: `${-rnd(i, seed + 5) * d}s`,
          "--dx": `${range(-14, 8, rnd(i, seed + 6))}px`, "--o": o,
        }} />
    );
  });
}

function Star({ i, seed, color = "#FDE68A", x = [40, 98], y = [6, 90], size = [6, 10], o = 0.9 }) {
  const s = range(size[0], size[1], rnd(i, seed + 2));
  const d = range(2.6, 4.8, rnd(i, seed + 3));
  return (
    <svg viewBox="0 0 10 10" aria-hidden className="fb-anim fb-twinkle absolute"
      style={{ left: `${range(x[0], x[1], rnd(i, seed))}%`, top: `${range(y[0], y[1], rnd(i, seed + 1))}%`, width: s, height: s,
        opacity: 0.55, animationDuration: `${d}s`, animationDelay: `${-rnd(i, seed + 4) * d}s`, "--o": o }}>
      <path d="M5 0 L6 4 L10 5 L6 6 L5 10 L4 6 L0 5 L4 4 Z" fill={color} />
    </svg>
  );
}
const Stars = ({ count, seed, ...p }) => Array.from({ length: count }).map((_, i) => <Star key={`s${seed}-${i}`} i={i} seed={seed} {...p} />);

function Glow({ x, y, size, color, lo = 0.25, hi = 0.6, dur = 5, delay = 0 }) {
  return (
    <span className="fb-dot fb-anim fb-pulse" aria-hidden
      style={{ left: `${x}%`, top: `${y}%`, width: size, height: size, marginLeft: -size / 2, marginTop: -size / 2, opacity: (lo + hi) / 2,
        background: `radial-gradient(circle, ${color} 0%, transparent 68%)`, animationDuration: `${dur}s`, animationDelay: `${delay}s`, "--lo": lo, "--hi": hi }} />
  );
}

function Firework({ x, y, size, color, dur, delay }) {
  const rays = 12;
  return (
    <span className="absolute fb-transient" style={{ left: `${x}%`, top: `${y}%`, width: size, height: size, marginLeft: -size / 2, marginTop: -size / 2 }} aria-hidden>
      <span className="fb-anim fb-trail absolute left-1/2 top-1/2 block h-[22px] w-[1.5px] -translate-x-1/2"
        style={{ background: `linear-gradient(to top, transparent, ${color})`, animationDuration: `${dur}s`, animationDelay: `${delay}s` }} />
      <svg viewBox="-20 -20 40 40" className="fb-anim fb-burst absolute inset-0 h-full w-full" style={{ animationDuration: `${dur}s`, animationDelay: `${delay}s` }}>
        {Array.from({ length: rays }).map((_, k) => {
          const a = (k / rays) * Math.PI * 2;
          return (
            <g key={k}>
              <line x1={Math.cos(a) * 5} y1={Math.sin(a) * 5} x2={Math.cos(a) * 15} y2={Math.sin(a) * 15} stroke={color} strokeWidth="1.3" strokeLinecap="round" opacity=".9" />
              <circle cx={Math.cos(a) * 18} cy={Math.sin(a) * 18} r="1.1" fill={color} />
            </g>
          );
        })}
        <circle r="2.2" fill="#FFF7D6" />
      </svg>
    </span>
  );
}

function Fireworks({ count, palette, spots }) {
  return spots.slice(0, count).map((s, i) => <Firework key={i} {...s} color={palette[i % palette.length]} />);
}

const DIWALI_SPOTS = [
  { x: 66, y: 26, size: 34, dur: 6.3, delay: 0.4 }, { x: 86, y: 20, size: 40, dur: 8.1, delay: 2.9 },
  { x: 76, y: 44, size: 28, dur: 7.2, delay: 5.2 }, { x: 94, y: 40, size: 30, dur: 9.4, delay: 1.6 },
  { x: 58, y: 18, size: 26, dur: 10.2, delay: 6.8 }, { x: 81, y: 14, size: 32, dur: 6.9, delay: 4.1 },
];
const NEWYEAR_SPOTS = [
  { x: 74, y: 28, size: 42, dur: 7.4, delay: 0.6 }, { x: 90, y: 22, size: 34, dur: 9.1, delay: 3.3 },
  { x: 62, y: 20, size: 30, dur: 8.3, delay: 5.7 }, { x: 84, y: 46, size: 28, dur: 10.6, delay: 2.1 },
  { x: 96, y: 52, size: 26, dur: 6.8, delay: 7.2 },
];

function Diya({ right, delay }) {
  return (
    <svg viewBox="0 0 24 20" aria-hidden className="absolute bottom-[5px] h-[17px] w-[20px]" style={{ right }}>
      <defs>
        <radialGradient id="fbFlame" cx="50%" cy="70%" r="60%"><stop offset="0%" stopColor="#FFF7C2" /><stop offset="55%" stopColor="#FBBF24" /><stop offset="100%" stopColor="#EA580C" /></radialGradient>
      </defs>
      <circle cx="12" cy="9" r="7" fill="#FBBF24" opacity=".22" className="fb-anim fb-pulse" style={{ animationDuration: "2.2s", animationDelay: `${delay}s`, "--lo": 0.15, "--hi": 0.35, transformOrigin: "12px 9px" }} />
      <g className="fb-anim fb-flame" style={{ animationDelay: `${delay}s`, transformOrigin: "12px 12px", transformBox: "view-box" }}>
        <path d="M12 2.5 C14.6 6 15 8.6 12 12 C9 8.6 9.4 6 12 2.5 Z" fill="url(#fbFlame)" />
      </g>
      <path d="M3 12 H21 C20 16.5 16.5 18.5 12 18.5 C7.5 18.5 4 16.5 3 12 Z" fill="#B45309" />
      <path d="M3 12 H21" stroke="#FCD34D" strokeWidth="1" />
    </svg>
  );
}

function Sleigh() {
  return (
    <div className="fb-anim fb-sleigh-track fb-transient absolute inset-x-0 top-[16px] h-[16px]" aria-hidden>
      <svg viewBox="0 0 60 18" className="fb-anim fb-sleigh-bob h-[15px] w-[50px]">
        <g fill="#FFFFFF" opacity=".92">
          {/* two reindeer */}
          <path d="M34 9 q3-3 6-1 l2-3 1 1-1.5 3 q3 .2 3.5 2 l-1 1 -2-.6 -1 4 -1 0 .3-3.5 -4 .2 -1 3.3 -1 0 .4-3.6 q-2-.8-.7-2.8z" />
          <path d="M46 8 q3-3 6-1 l2-3 1 1-1.5 3 q3 .2 3.5 2 l-1 1 -2-.6 -1 4 -1 0 .3-3.5 -4 .2 -1 3.3 -1 0 .4-3.6 q-2-.8-.7-2.8z" />
          {/* sleigh + Santa */}
          <path d="M4 10 h16 q2 0 2 2 v1 h-17 q-3 0-3-2z" />
          <path d="M2 15 h20 q2 0 3-1.5" stroke="#FFFFFF" strokeWidth="1" fill="none" />
          <circle cx="11" cy="6" r="2.4" />
          <path d="M8 10 q1-4 3-4 q2 0 3 4z" />
          <path d="M22 11 L34 10" stroke="#FFFFFF" strokeWidth=".6" />
        </g>
        <circle cx="11" cy="5.6" r="1.2" fill="#EF4444" />
      </svg>
    </div>
  );
}

function Lights() {
  const bulbs = ["#F87171", "#FBBF24", "#34D399", "#60A5FA", "#F87171", "#FBBF24", "#34D399"];
  return (
    <svg viewBox="0 0 100 14" preserveAspectRatio="none" aria-hidden className="absolute inset-x-0 top-0 h-[13px] w-full">
      <path d="M0 2 Q 8 9 16 3 T 33 3 T 50 3 T 67 3 T 84 3 T 100 2" stroke="#1F3B2D" strokeWidth=".8" fill="none" />
      {bulbs.map((c, i) => (
        <ellipse key={i} cx={7 + i * 14} cy={i % 2 ? 6 : 7.5} rx="1.6" ry="2.4" fill={c} className="fb-anim fb-twinkle"
          style={{ animationDuration: `${2.4 + (i % 3) * 0.7}s`, animationDelay: `${-i * 0.45}s`, opacity: 0.85, "--o": 1, transformOrigin: "center", transformBox: "fill-box" }} />
      ))}
    </svg>
  );
}

function Kite({ className = "", style, color = "#EF4444", color2 = "#FDE047" }) {
  return (
    <svg viewBox="0 0 30 46" aria-hidden className={`absolute fb-anim fb-kite ${className}`} style={style}>
      <path d="M15 1 L28 15 L15 30 L2 15 Z" fill={color} />
      <path d="M15 1 L15 30 M2 15 L28 15" stroke={color2} strokeWidth="1.2" />
      <path d="M15 30 q-3 4 0 7 q3 3 0 7" stroke="#FFF7D6" strokeWidth=".9" fill="none" opacity=".85" />
      <path d="M13 34 l2 1.5 2-1.5 M13 40 l2 1.5 2-1.5" stroke={color2} strokeWidth="1.2" fill="none" />
    </svg>
  );
}

/** Returns { back, sweep, front } node lists for a preset. */
export function festivalFx(preset, intensity = "standard") {
  const k = (b) => n(b, intensity);
  switch (preset) {
    case "durga-puja":
      return {
        back: <>
          <Glow x={63} y={36} size={70} color="rgba(253,224,138,.55)" dur={5.5} />
          <Glow x={95} y={28} size={60} color="rgba(251,191,36,.5)" dur={6.5} delay={1.2} />
          <Glow x={80} y={86} size={80} color="rgba(217,154,34,.45)" dur={7} delay={2.4} lo={0.2} hi={0.5} />
          <span className="fb-anim fb-shimmer fb-transient absolute inset-y-0 left-0 w-[34%]" aria-hidden
            style={{ background: "linear-gradient(90deg, transparent, rgba(255,220,140,.32), transparent)" }} />
          <Rising count={k(9)} color="#FDE68A" glow seed={11} size={[2.5, 4.5]} />
          <Stars count={k(3)} seed={12} color="#FCD34D" y={[6, 30]} x={[45, 98]} size={[5, 8]} />
        </>,
      };
    case "diwali":
      return {
        back: <>
          <Fireworks count={k(4)} palette={["#FBBF24", "#F43F5E", "#FDE68A", "#34D399", "#38BDF8"]} spots={DIWALI_SPOTS} />
          <Stars count={k(6)} seed={21} color="#FDE68A" />
          <Rising count={k(6)} color="#FBBF24" glow seed={22} y={[55, 98]} size={[2, 3.5]} dur={[5, 9]} />
        </>,
        front: <>
          <Diya right="6%" delay={0} />
          <Diya right="26%" delay={0.5} />
          <Diya right="46%" delay={1.1} />
        </>,
      };
    case "christmas":
      return {
        back: <>
          {Array.from({ length: k(16) }).map((_, i) => {
            const d = range(6, 11, rnd(i, 33));
            const s = range(2, 4.2, rnd(i, 34));
            return <span key={i} className="fb-dot fb-anim fb-snow fb-transient" aria-hidden
              style={{ left: `${range(0, 100, rnd(i, 31))}%`, top: -6, width: s, height: s, background: "radial-gradient(circle,#fff 40%,rgba(255,255,255,.2) 75%)",
                animationDuration: `${d}s`, animationDelay: `${-rnd(i, 35) * d}s`, "--dx": `${range(6, 24, rnd(i, 36))}px`, "--o": range(0.6, 0.95, rnd(i, 37)) }} />;
          })}
          <Stars count={k(3)} seed={38} color="#FFFFFF" y={[8, 40]} x={[50, 98]} size={[4, 7]} />
        </>,
        front: <><Lights /><Sleigh /></>,
      };
    case "new-year":
      return {
        back: <>
          <Fireworks count={k(3)} palette={["#FCD34D", "#FDE68A", "#FFFFFF", "#F5C46B"]} spots={NEWYEAR_SPOTS} />
          <Stars count={k(10)} seed={41} color="#FDE047" />
          <Rising count={k(5)} color="#FDE68A" glow seed={42} />
        </>,
        sweep: <span className="fb-anim fb-sweep fb-transient absolute inset-y-0 left-0 w-[26%]" aria-hidden
          style={{ background: "linear-gradient(100deg, transparent, rgba(253,224,138,.22), transparent)" }} />,
      };
    case "rath-yatra":
      return {
        back: <>
          <Glow x={82} y={64} size={130} color="rgba(251,191,36,.55)" dur={6} lo={0.22} hi={0.55} />
          <Glow x={66} y={18} size={70} color="rgba(253,186,116,.5)" dur={7.5} delay={1.8} lo={0.2} hi={0.45} />
          <Rising count={k(8)} color="#FCD34D" glow seed={51} size={[2.5, 4.2]} dur={[7, 11]} />
          <Stars count={k(3)} seed={52} color="#FDE68A" y={[6, 28]} size={[5, 8]} />
        </>,
      };
    case "holi": {
      const cols = ["rgba(236,72,153,.75)", "rgba(249,115,22,.75)", "rgba(6,182,212,.7)", "rgba(234,179,8,.75)", "rgba(132,204,22,.7)"];
      return {
        back: <>
          {[["58%", "10%", 150, cols[0], 11, "22px", "-6px"], ["78%", "45%", 170, cols[2], 13, "-18px", "-10px"], ["92%", "-5%", 130, cols[1], 9.5, "-12px", "10px"]].map(([l, t, s, c, d, dx, dy], i) => (
            <span key={i} className="fb-dot fb-anim fb-cloud" aria-hidden
              style={{ left: l, top: t, width: s, height: s, marginLeft: -s / 2, marginTop: -s / 3, opacity: 0.45, background: `radial-gradient(circle, ${c} 0%, transparent 66%)`,
                animationDuration: `${d}s`, animationDelay: `${-i * 2.3}s`, "--dx": dx, "--dy": dy, "--lo": 0.3, "--hi": 0.6 }} />
          ))}
          {Array.from({ length: k(10) }).map((_, i) => {
            const d = range(5, 8.5, rnd(i, 61));
            const s = range(9, 18, rnd(i, 62));
            return <span key={`p${i}`} className="fb-dot fb-anim fb-puff fb-transient" aria-hidden
              style={{ left: `${range(48, 98, rnd(i, 63))}%`, top: `${range(30, 90, rnd(i, 64))}%`, width: s, height: s,
                background: `radial-gradient(circle, ${cols[i % cols.length]} 0%, transparent 70%)`,
                animationDuration: `${d}s`, animationDelay: `${-rnd(i, 65) * d}s`, "--dx": `${range(-10, 26, rnd(i, 66))}px`, "--o": 0.75 }} />;
          })}
        </>,
      };
    }
    case "makar-sankranti":
      return {
        back: <>
          <span className="absolute" style={{ left: "88%", top: "58%", width: 180, height: 180, marginLeft: -90, marginTop: -90 }} aria-hidden>
            <span className="fb-anim fb-rays block h-full w-full rounded-full opacity-25"
              style={{ background: "repeating-conic-gradient(rgba(255,236,170,.55) 0deg 6deg, transparent 6deg 22deg)", WebkitMaskImage: "radial-gradient(circle, #000 20%, transparent 70%)", maskImage: "radial-gradient(circle, #000 20%, transparent 70%)" }} />
          </span>
          <Glow x={88} y={58} size={96} color="rgba(255,214,102,.7)" dur={6} lo={0.35} hi={0.65} />
          <Rising count={k(7)} color="#FDE68A" glow seed={71} size={[2, 3.6]} />
        </>,
        front: <>
          <Kite style={{ left: "10%", top: 4, width: 17, height: 27 }} />
          {intensity !== "subtle" && <Kite className="fb-kite-2" color="#22C55E" color2="#FDE68A" style={{ left: "56%", top: 18, width: 12, height: 19 }} />}
          {intensity === "lively" && <Kite className="fb-kite-2" color="#3B82F6" color2="#FBBF24" style={{ left: "34%", top: 40, width: 10, height: 16, animationDelay: "-3.5s" }} />}
        </>,
      };
    default:
      return {};
  }
}
