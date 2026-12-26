// Every exercise in 3D, by the name of its guide file. peak: which end the working muscles are shortest at (0 = a, 1 = b).
// angle: three joints; the angle at the middle one is shown (~ means the joint of the other side). view: what the camera looks at and how much must fit.
import push from './exercises/push.js';
import pull from './exercises/pull.js';
import legs from './exercises/legs.js';
import { mix, lerp } from './exercises/kit.js';
export const EXERCISES = { ...push, ...pull, ...legs };
export function poseAt(ex, t) {
  if (ex.pose) return ex.pose(t); const out = { ...ex.base }, a = { ...ex.base, ...ex.a }, b = { ...a, ...ex.b };
  for (const k of new Set([...Object.keys(ex.a), ...Object.keys(ex.b)])) { const x = a[k], y = b[k]; out[k] = Array.isArray(y) ? lerp(x || y, y, t) : typeof y === 'object' ? Object.fromEntries(Object.keys({ ...x, ...y }).map(n => [n, mix(x?.[n] || 0, y?.[n] || 0, t)])) : mix(x || 0, y, t); } return out;
}
