// Builds gym equipment from real-looking parts. Every mesh says what it is made of (userData.kind); each look decides how that material appears.
// Kinds: frame (painted steel tube), pad (upholstery), iron (plates), chrome (bars, rods), rubber (grips, feet), cable.
import * as THREE from 'three';
export const V = a => a.isVector3 ? a : new THREE.Vector3(...a);
const UP = new THREE.Vector3(0, 1, 0), cache = new Map(), once = (k, f) => cache.get(k) || cache.set(k, f()).get(k);
function mesh(g, geo, kind) { const o = new THREE.Mesh(geo); o.userData.kind = kind; g.add(o); return o; }
export function lay(o, a, b) { const A = V(a), B = V(b), d = B.clone().sub(A); o.position.copy(A).addScaledVector(d, .5); o.scale.set(1, Math.max(d.length(), .001), 1); o.quaternion.setFromUnitVectors(UP, d.normalize()); return o; }
const roundRect = (w, h, r) => { const s = new THREE.Shape(), x = w / 2, y = h / 2; s.moveTo(-x + r, -y); s.lineTo(x - r, -y); s.absarc(x - r, -y + r, r, -Math.PI / 2, 0); s.lineTo(x, y - r); s.absarc(x - r, y - r, r, 0, Math.PI / 2); s.lineTo(-x + r, y); s.absarc(-x + r, y - r, r, Math.PI / 2, Math.PI); s.lineTo(-x, -y + r); s.absarc(-x + r, -y + r, r, Math.PI, Math.PI * 1.5); return s; };

/** Square steel tube from a to b; its w side stays level. */
export function beam(g, a, b, w = .06, h = w, kind = 'frame') {
  const A = V(a), B = V(b), L = A.distanceTo(B), geo = new THREE.ExtrudeGeometry(roundRect(w - .004, h - .004, Math.min(w, h) * .16), { depth: L, bevelSize: .002, bevelThickness: .002, bevelSegments: 1, curveSegments: 4 }), o = mesh(g, geo, kind);
  const z = B.clone().sub(A).normalize(), x = Math.abs(z.y) > .999 ? new THREE.Vector3(1, 0, 0) : new THREE.Vector3().crossVectors(UP, z).normalize(), y = new THREE.Vector3().crossVectors(z, x); o.quaternion.setFromRotationMatrix(new THREE.Matrix4().makeBasis(x, y, z)); o.position.copy(A); return o;
}
export const rod = (g, a, b, r = .012, kind = 'chrome') => lay(mesh(g, once(`rod${r}`, () => new THREE.CylinderGeometry(r, r, 1, 20, 1)), kind), a, b);
/** Upholstered cushion on a board. size: across, thick, along. */
export function pad(g, [w, h, l], at, rx = 0) {
  const o = new THREE.Group(), soft = Math.min(h * .48, .03), sh = roundRect(w - soft * 2, l - soft * 2, Math.min(w, l) * .16), geo = new THREE.ExtrudeGeometry(sh, { depth: h - soft * 2, bevelSize: soft, bevelThickness: soft, bevelSegments: 6, curveSegments: 10 });
  geo.translate(0, 0, -(h - soft * 2) / 2); geo.rotateX(-Math.PI / 2); mesh(o, geo, 'pad'); const board = new THREE.ExtrudeGeometry(roundRect(w * .9, l * .92, Math.min(w, l) * .14), { depth: .014, bevelEnabled: false, curveSegments: 8 }); board.rotateX(-Math.PI / 2); mesh(o, board, 'frame').position.y = -h / 2 - .012;
  o.position.copy(V(at)); o.rotation.x = rx * Math.PI / 180; g.add(o); return o;
}
export function roller(g, a, b, r = .055) { const L = V(a).distanceTo(V(b)), e = .018, pts = [[0, -L / 2], [r - e, -L / 2], [r - e * .3, -L / 2 + e * .3], [r, -L / 2 + e], [r, L / 2 - e], [r - e * .3, L / 2 - e * .3], [r - e, L / 2], [0, L / 2]].map(p => new THREE.Vector2(...p)), o = mesh(g, new THREE.LatheGeometry(pts, 32), 'pad'); lay(o, a, b); o.scale.set(1, 1, 1); return o; }
/** An iron plate lying across the x axis: raised rim, dished middle, hub. */
export function plate(g, at, r = .225, w = .042) { const h = w / 2, half = [[.026, h * .95], [.052, h * .95], [.060, h * .5], [r * .72, h * .5], [r * .78, h], [r - .008, h], [r, h - .008]], pts = [...half.map(([x, y]) => [x, y]).reverse().map(([x, y]) => [x, -y]).reverse().map(p => p)]; const prof = [...half.map(([x, y]) => [x, -y]), ...half.slice().reverse(), [.026, -h * .95]].map(p => new THREE.Vector2(...p));
  const o = mesh(g, once(`plate${r},${w}`, () => new THREE.LatheGeometry(prof, 56)), 'iron'); o.rotation.z = Math.PI / 2; o.position.copy(V(at)); return o; }
export function pulley(g, at, r = .055, axis = 'x') { const w = .013, prof = [[.008, -w], [r, -w], [r, -w * .75], [r - .012, 0], [r, w * .75], [r, w], [.008, w], [.008, -w]].map(p => new THREE.Vector2(...p)), o = new THREE.Group(); mesh(o, once(`pul${r}`, () => new THREE.LatheGeometry(prof, 36)), 'rubber'); mesh(o, once('axle', () => new THREE.CylinderGeometry(.009, .009, .05, 14)), 'chrome'); if (axis === 'x') o.rotation.z = Math.PI / 2; if (axis === 'z') o.rotation.x = Math.PI / 2; o.position.copy(V(at)); g.add(o); return o; }
const bolt = (g, at, axis = 'x') => { const o = mesh(g, once('bolt', () => new THREE.CylinderGeometry(.011, .011, .012, 6)), 'chrome'); if (axis === 'x') o.rotation.z = Math.PI / 2; if (axis === 'z') o.rotation.x = Math.PI / 2; o.position.copy(V(at)); return o; };
const foot = (g, at) => { const o = mesh(g, once('foot', () => new THREE.CylinderGeometry(.036, .042, .016, 24)), 'rubber'); o.position.copy(V(at)); return o; };
/** Weight stack in its tower, facing +-z. The top n plates rise. Returns rise(metres). */
export function stack(g, at, { n = 6, count = 14, top = 2.12, w = .30, turn = 0 } = {}) {
  const all = new THREE.Group(); all.position.copy(V(at)); all.rotation.y = turn; g.add(all); const up = new THREE.Group(); all.add(up); const ph = .036, y0 = .13, hw = w / 2 + .055;
  const geo = once(`sp${w}`, () => { const x = new THREE.ExtrudeGeometry(roundRect(w - .006, .112, .012), { depth: ph - .009, bevelSize: .003, bevelThickness: .003, bevelSegments: 1, curveSegments: 4 }); x.rotateX(-Math.PI / 2); return x; });
  for (let i = 0; i < count; i++) { const lift = i >= count - n, p = mesh(lift ? up : all, geo, 'iron'); p.position.set(0, y0 + i * ph, 0); }
  const topY = y0 + count * ph; rod(up, [0, topY, 0], [0, topY + .07, 0], .016); rod(up, [.0, y0 + (count - n) * ph + ph / 2, -.055], [0, y0 + (count - n) * ph + ph / 2, -.11], .007); { const k = mesh(up, once('knob', () => new THREE.SphereGeometry(.014, 16, 12)), 'rubber'); k.position.set(0, y0 + (count - n) * ph + ph / 2, -.115); }
  for (const x of [-.095, .095]) rod(all, [x, .06, 0], [x, top - .03, 0], .0085);
  for (const x of [-hw, hw]) { beam(all, [x, .0, 0], [x, top, 0], .055, .075); foot(all, [x, .008, 0]); for (const y of [.09, top - .05]) bolt(all, [x + Math.sign(x) * .030, y, 0]); }
  beam(all, [-hw, top - .03, 0], [hw, top - .03, 0], .055, .06); beam(all, [-hw, .05, 0], [hw, .05, 0], .055, .06);
  const c = rod(all, [0, 1, 0], [0, 2, 0], .0035, 'cable'); return { group: all, rise(t) { up.position.y = t; lay(c, [0, topY + .07 + t, 0], [0, top - .09, 0]); } };
}
/** A hex dumbbell along its own Y axis. */
export function dumbbell(g, r = .062, l = .125) { const o = new THREE.Group(); g.add(o); const prof = [[0, 0], [r * .8, 0], [r, .014], [r, l - .014], [r * .8, l], [0, l]].map(p => new THREE.Vector2(...p));
  const hex = once(`hex${r}`, () => { const x = new THREE.LatheGeometry(prof, 6).toNonIndexed(); x.computeVertexNormals(); return x; }); for (const s of [1, -1]) { const m = mesh(o, hex, 'rubber'); m.position.y = s * .068; if (s < 0) m.rotation.x = Math.PI; }
  mesh(o, once('dbh', () => { const p = [[.0, -.07], [.0135, -.07], [.0135, -.05], [.0165, -.02], [.0165, .02], [.0135, .05], [.0135, .07], [0, .07]].map(q => new THREE.Vector2(...q)); return new THREE.LatheGeometry(p, 24); }), 'chrome'); return o; }
export { bolt, foot, mesh };

// ---- Handles. Each returns something that follows the hands every frame. ----
const both = body => { const l = body.fist('l'), r = body.fist('r'); return { l, r, mid: l.at.clone().lerp(r.at, .5) }; };
/** Turns o so its x runs across the body, z towards `to`. */
const face = (o, at, to) => { const z = V(to).clone().sub(at).normalize(), x = new THREE.Vector3(1, 0, 0), y = z.clone().cross(x).normalize(); o.quaternion.setFromRotationMatrix(new THREE.Matrix4().makeBasis(x, y, z)); o.position.copy(at); };
/** A barbell through both fists. grip: half the length between the sleeves. */
export function barbell(g, { grip = .655, end = .97, plates = [[.70, .225], [.745, .18]] } = {}) {
  const b = new THREE.Group(); g.add(b); rod(b, [-grip, 0, 0], [grip, 0, 0], .0145); for (const s of [-1, 1]) { rod(b, [s * grip, 0, 0], [s * end, 0, 0], .025); rod(b, [s * (grip - .008), 0, 0], [s * (grip + .008), 0, 0], .036); for (const [x, r] of plates) plate(b, [s * x, 0, 0], r); const c = plates.at(-1)[0] + .032; rod(b, [s * c, 0, 0], [s * (c + .022), 0, 0], .038, 'rubber'); }
  return body => { b.position.copy(both(body).mid); b.position.x = 0; return b.position; };
}
/** A short straight bar on a cable. */
export function cableBar(g, from, half = .24) {
  const b = new THREE.Group(); g.add(b); rod(b, [-half, 0, 0], [half, 0, 0], .0145); for (const s of [-1, 1]) { rod(b, [s * .07, 0, 0], [s * (half - .01), 0, 0], .0185, 'rubber'); rod(b, [s * half, 0, 0], [s * (half + .012), 0, 0], .02); } rod(b, [0, 0, 0], [0, 0, .055], .010); mesh(b, new THREE.TorusGeometry(.017, .004, 10, 24), 'chrome').position.z = .068; const cable = rod(g, [0, 0, 0], [0, 1, 0], .0035, 'cable');
  return body => { const { mid } = both(body); mid.x = 0; face(b, mid, from); lay(cable, b.localToWorld(V([0, 0, .082]).clone()), from); return mid; };
}
/** Two grips side by side joined at a ring, for rows and close pulldowns. */
export function vee(g, from) {
  const parts = [1, -1].map(s => [s, rod(g, [0, 0, 0], [0, 1, 0], .0175, 'rubber'), rod(g, [0, 0, 0], [0, 1, 0], .009), rod(g, [0, 0, 0], [0, 1, 0], .009)]), ring = mesh(g, new THREE.TorusGeometry(.017, .004, 10, 24), 'chrome'), cable = rod(g, [0, 0, 0], [0, 1, 0], .0035, 'cable');
  return body => { const b = both(body), pull = V(from).clone().sub(b.mid).normalize(), tip = b.mid.clone().addScaledVector(pull, .16); for (const [s, grip, up, low] of parts) { const f = s > 0 ? b.l : b.r, p = f.at.clone().addScaledVector(f.across, .062), q = f.at.clone().addScaledVector(f.across, -.062); lay(grip, p, q); lay(up, p, tip); lay(low, q, tip); } ring.position.copy(tip); lay(cable, tip.clone().addScaledVector(pull, .015), from); return b.mid; };
}
/** A rope with knobs: the ends stick out on the thumb side, the rest runs from the little fingers to the ring. */
export function rope(g, from, reach = .20) {
  const parts = [1, -1].map(s => [s, rod(g, [0, 0, 0], [0, 1, 0], .0135, 'rubber'), rod(g, [0, 0, 0], [0, 1, 0], .0135, 'rubber'), mesh(g, once('ropeEnd', () => new THREE.SphereGeometry(.024, 18, 14)), 'rubber')]), ring = mesh(g, new THREE.SphereGeometry(.02, 16, 12), 'chrome'), cable = rod(g, [0, 0, 0], [0, 1, 0], .0035, 'cable');
  return body => { const b = both(body), pull = V(from).clone().sub(b.mid).normalize(), tip = b.mid.clone().addScaledVector(pull, reach); for (const [s, grip, strand, knob] of parts) { const f = s > 0 ? b.l : b.r, p = f.at.clone().addScaledVector(f.across, .075), q = f.at.clone().addScaledVector(f.across, -.055); lay(grip, p, q); lay(strand, q, tip); knob.position.copy(p); } ring.position.copy(tip); lay(cable, tip, from); return b.mid; };
}

// ---- Frames several machines share. ----
/** The top of a cable machine: the cable leaves the stack at z = zs and comes down at zd. Returns where it hangs from. */
export function overhead(g, zs, zd) { const s = Math.sign(zs - zd); beam(g, [0, 2.19, zd - s * .11], [0, 2.19, zs + s * .04], .06, .075); for (const z of [zd, zs - s * .04]) { pulley(g, [0, 2.09, z], .058); for (const x of [-1, 1]) beam(g, [x * .024, 2.17, z], [x * .024, 2.07, z], .008, .04); } rod(g, [0, 2.148, zd], [0, 2.148, zs - s * .04], .0035, 'cable'); return V([0, 2.05, zd - s * .058]); }
/** A post in front of the stack with a pulley that can sit at any height. Returns where the cable leaves it. */
export function carriage(g, zs, y) { const z = zs - .17; beam(g, [0, .04, z], [0, 2.12, z], .055); beam(g, [0, 2.09, z], [0, 2.09, zs], .05); beam(g, [0, y - .09, z], [0, y + .09, z], .078, .078); for (const x of [-1, 1]) beam(g, [x * .022, y, z - .03], [x * .022, y, z - .12], .008, .05); pulley(g, [0, y, z - .10], .05); const k = rod(g, [.04, y, z], [.085, y, z], .006); const b = mesh(g, once('knob', () => new THREE.SphereGeometry(.014, 16, 12)), 'rubber'); b.position.set(.09, y, z); return V([0, y, z - .152]); }
/** A Smith machine: its bar runs up and down at z, the posts stand behind it (s = -1) or in front (1). Returns something that follows the hands. */
export function smith(g, z, s) {
  const X = .70, at = (x, y, d) => [x, y, z + s * d]; for (const k of [-1, 1]) { const x = k * X; beam(g, at(x, .04, -.635), at(x, .04, .505), .07, .06); beam(g, at(x, .04, .285), at(x, 2.16, .285), .07); beam(g, at(x, 2.13, .285), at(x, 2.13, -.04), .06); beam(g, at(x, 1.75, .285), at(x, 2.10, .02), .04); rod(g, at(x, .07, 0), at(x, 2.10, 0), .0155); for (let i = 0; i < 9; i++) rod(g, at(x, .30 + i * .19, .25), at(x, .30 + i * .19, .185), .008); foot(g, at(x, .004, -.615)); foot(g, at(x, .004, .485)); rod(g, at(x, .16, 0), at(x, .215, 0), .034, 'rubber'); }
  for (const y of [.05, 2.13]) beam(g, at(-X, y, .285), at(X, y, .285), .06);
  const bar = barbell(g, { grip: .785, end: 1.0, plates: [[.835, .225], [.880, .18]] }), slides = [-1, 1].map(k => [k, rod(g, [0, 0, 0], [0, 1, 0], .034)]); return body => { const p = bar(body); p.z = z; for (const [k, o] of slides) lay(o, [k * X, p.y - .055, z], [k * X, p.y + .055, z]); };
}
/** Points on a leaning body: along the back from the hip joint, and out behind it. Also the tilt a pad needs to lie against it. */
export function along(hip, lean) { const c = Math.cos(lean * Math.PI / 180), s = Math.sin(lean * Math.PI / 180), P = (a, off, x = 0) => [x, hip[1] + a * c + off * s, hip[2] + a * s - off * c]; P.tilt = 90 + lean; return P; }
/** A seat on a post, with a back rest against the body. */
export function seat(g, hip, lean, { back = [.34, .07, .62], up = .36, w = .36, l = .38, z = .06, tip = -4 } = {}) { const P = along(hip, lean), y = hip[1] - .132; pad(g, [w, .075, l], [0, y, hip[2] + z], tip); beam(g, [0, y - .05, hip[2] + z], [0, .05, hip[2] + z], .06); if (back) { pad(g, back, P(up, .125), P.tilt); beam(g, P(up - back[2] * .42, .182), P(up + back[2] * .42, .182), .05, .04); } return P; }
