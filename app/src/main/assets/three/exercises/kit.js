// Shared by the exercise files: blending between poses, and arms given by their elbow.
export const rad = Math.PI / 180, mix = (a, b, t) => a + (b - a) * t, lerp = (a, b, t) => a.map((v, i) => mix(v, b[i], t));
/** A smooth path through three values: a at 0, m at tm, b at 1. */
export const through = (a, m, b, tm, t) => { const f = (p, q, r) => p * (t - tm) * (t - 1) / tm + q * t * (t - 1) / (tm * (tm - 1)) + r * t * (t - tm) / (1 - tm); return Array.isArray(a) ? a.map((v, i) => f(v, m[i], b[i])) : f(a, m, b); };
export const UPPER = .271, FORE = .247, THIGH = .422, SHIN = .399;
/** Where the left shoulder is for a straight back: hip [x,y,z], lean in degrees. */
export const shoulder = (hip, lean) => [.163, hip[1] + .504 * Math.cos(lean * rad), hip[2] + .504 * Math.sin(lean * rad)];
/** Wrist and elbow direction for an elbow that stays at E while the forearm points along `dir`. */
export const bent = (S, E, dir) => { const n = Math.hypot(...dir), W = E.map((v, i) => v + dir[i] / n * FORE); return { hands: W, elbow: E.map((v, i) => v - (S[i] + W[i]) / 2) }; };
