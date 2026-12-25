import { useMemo } from "react";

/** The fine line patterns printed on banknotes. They are drawn from formulas, so there is no picture to load. */
function rosette(petals: number, depth: number, phase: number, size: number) {
  let path = "";
  for (let i = 0; i <= 720; i++) {
    const angle = (i / 720) * Math.PI * 2;
    const radius = size * (1 - depth + depth * Math.cos(petals * angle + phase));
    path += `${i ? "L" : "M"}${(radius * Math.cos(angle)).toFixed(1)} ${(radius * Math.sin(angle)).toFixed(1)}`;
  }
  return path;
}

const layers = [
  { petals: 12, depth: .17, size: 196, lines: 11, spread: Math.PI * 2, turn: "turning" },
  { petals: 9, depth: .24, size: 138, lines: 9, spread: Math.PI * 2, turn: "turning-back" },
  { petals: 6, depth: .3, size: 78, lines: 8, spread: Math.PI * 2, turn: "turning" },
];

export function Rosette({ className = "", lineWidth = .7 }: { className?: string; lineWidth?: number }) {
  const rings = useMemo(() => layers.map(({ petals, depth, size, lines, spread, turn }) => ({
    turn, paths: Array.from({ length: lines }, (_, i) => rosette(petals, depth, (i / lines) * spread, size)),
  })), []);
  return (
    <svg viewBox="-205 -205 410 410" aria-hidden="true" className={`engraved ${className}`} fill="none" stroke="currentColor" strokeWidth={lineWidth}>
      {rings.map((ring, layer) => (
        <g key={layer} className={ring.turn}>
          {ring.paths.map((d, i) => <path key={i} d={d} pathLength={1} style={{ animationDelay: `${layer * 160 + i * 25}ms` }} />)}
        </g>
      ))}
    </svg>
  );
}

function wave(line: number, lines: number) {
  const phase = (line / lines) * Math.PI * 2;
  let path = "";
  for (let x = 0; x <= 1200; x += 6) {
    // A whole number of waves fits in 600, so the band can move by half its width without a jump.
    const angle = (x / 600) * Math.PI * 2;
    const y = 30 + Math.sin(angle * 6 + phase) * (12 + 10 * Math.cos(angle * 2)) + Math.cos(angle * 3) * 5;
    path += `${x ? "L" : "M"}${x} ${y.toFixed(1)}`;
  }
  return path;
}

export function WaveBand({ className = "" }: { className?: string }) {
  const paths = useMemo(() => Array.from({ length: 12 }, (_, i) => wave(i, 12)), []);
  return (
    <div aria-hidden="true" className={`pointer-events-none overflow-hidden ${className}`}>
      <svg viewBox="0 0 1200 60" preserveAspectRatio="none" className="drifting h-full w-[200%] min-w-[1800px] max-w-none" fill="none" stroke="currentColor" strokeWidth={.8}>
        {paths.map((d, i) => <path key={i} d={d} vectorEffect="non-scaling-stroke" />)}
      </svg>
    </div>
  );
}
