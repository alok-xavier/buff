// Legs day, abs, and the lateral raise machine. Metres; +Y up, +Z the way the person faces, +X their left. a = start of the rep, b = the other end.
import * as THREE from 'three';
import { V, beam, rod, pad, roller, plate, pulley, stack, bolt, foot, lay, along, seat, overhead, smith, rope } from '../gym.js';
import { rad, mix, lerp, shoulder, bent, SHIN, UPPER } from './kit.js';

/** The 45 degree sled. slats: where the foot plate sits along it; touch: which part of the foot rests on it, and how thick the sole is there. */
function sled(g, slats, touch, sole) {
  const P = along([0, .42, -.1], -48); pad(g, [.40, .085, .60], P(.36, .128), 42); pad(g, [.27, .07, .20], P(.77, .10), 42); pad(g, [.44, .085, .34], [0, .278, .035], -10);
  beam(g, P(-.02, .208), P(.86, .208), .06, .05); for (const s of [-1, 1]) beam(g, [s * .10, .225, -.12], [s * .10, .215, .18], .045);
  for (const s of [-1, 1]) { const x = s * .37; beam(g, [x, .035, -1.02], [x, .035, 1.36], .06, .07); beam(g, [x, .06, 1.36], [x, 1.50, 1.36], .06, .07); beam(g, [x, .06, -.02], [x, 1.47, 1.39], .05, .06); rod(g, [x, .20, .04], [x, 1.50, 1.34], .017); beam(g, [s * .10, .82, -.86], [x, .06, -.96], .05); beam(g, [s * .10, .23, .0], [x, .06, .0], .045);
    beam(g, [s * .20, .222, .06], [s * .33, .222, .06], .035); foot(g, [x, .004, -.98]); foot(g, [x, .004, 1.32]); for (const y of [.12, 1.40]) bolt(g, [x + s * .034, y, 1.36]); }
  beam(g, [-.37, .035, -1.0], [.37, .035, -1.0], .06, .07); beam(g, [-.37, .035, 1.36], [.37, .035, 1.36], .06, .07); beam(g, [-.37, 1.50, 1.38], [.37, 1.50, 1.38], .06, .07); beam(g, [-.12, .82, -.86], [.12, .82, -.86], .05);
  // The sled runs on the rails; the foot plate hangs off it towards the seat. Local Y points up the rails.
  const n = new THREE.Vector3(0, Math.SQRT1_2, Math.SQRT1_2), o = new THREE.Group(), Z = slats; o.rotation.x = Math.PI / 4; g.add(o);
  for (let i = -3; i <= 3; i++) beam(o, [-.29, .012, Z + i * .068], [.29, .012, Z + i * .068], .058, .02);
  for (const s of [-1, 1]) { beam(o, [s * .22, .045, Z - .24], [s * .22, .045, .03], .05); beam(o, [s * .19, .045, 0], [s * .40, .045, 0], .06); rod(o, [s * .40, .045, 0], [s * .62, .045, 0], .0245); rod(o, [s * .37, -.05, 0], [s * .37, .15, 0], .036, 'rubber'); for (const x of [.455, .503]) plate(o, [s * x, .045, 0]); rod(o, [s * .535, .045, 0], [s * .555, .045, 0], .036, 'rubber'); }
  const grips = [1, -1].map(s => [s, rod(g, [0, 0, 0], [0, 1, 0], .013), rod(g, [0, 0, 0], [0, 1, 0], .0185, 'rubber')]);
  return (t, body) => { for (const [s, post, grip] of grips) { const h = body.fist(s > 0 ? 'l' : 'r'), up = Math.sign(h.across.y) || 1, low = h.at.clone().addScaledVector(h.across, -.06 * up), high = h.at.clone().addScaledVector(h.across, .065 * up); lay(post, [s * .315, .222, .06], high); lay(grip, low, high); } const f = touch(body); o.position.set(0, .16, 0).addScaledVector(n, (f.y - .16) * n.y + f.z * n.z + sole); };
}
const RECLINED = { hip: [0, .42, -.1], lean: -48, spine: 6, neck: 16, hands: [.30, .40, .06], elbow: [.6, 0, -1], grip: -60, footPitch: -135, footTurn: -10, knee: [.24, .7, -.7] };
/** Turns with a lever about the x axis: a point given for the lever's rest position. */
const swing = (pivot, p, a) => { const c = Math.cos(a), s = Math.sin(a), y = p[1] - pivot[1], z = p[2] - pivot[2]; return [p[0], pivot[1] + y * c - z * s, pivot[2] + y * s + z * c]; };

export default {
  'squat-machine': {
    name: 'Smith machine squat', tags: .62, peak: 0, angle: ['thigh', 'shin', 'foot'], view: { at: [0, 1.02, .0], from: [2.45, 1.5, 2.35], w: 1.62, h: 2.25 },
    pose(t) { const z = -.05, lean = mix(4, 25, t), y = mix(.888, .435, t), c = Math.cos(lean * rad), s = Math.sin(lean * rad); return { hip: [0, y, z - .515 * s + .095 * c], lean, spine: mix(0, -6, t), neck: mix(0, -16, t), feet: [.15, .09, .08], footTurn: -14, knee: [.30, .1, 1], hold: [.36, y + .515 * c + .095 * s, z], bar: [-1, 0, 0], elbow: [.25, -1, -.35], blade: { protraction: -10 } }; },
    build(g) { const bar = smith(g, -.05, -1); return (t, body) => bar(body); },
  },
  'leg-press': {
    name: 'Leg press', tags: .10, peak: 0, angle: ['thigh', 'shin', 'foot'], view: { at: [0, .74, -.02], from: [3.0, 1.6, .85], w: 1.75, h: 1.6 },
    base: RECLINED, a: { feet: [.15, .98, .46] }, b: { feet: [.15, .72, .20] }, build: g => sled(g, -.25, body => body.where('foot_l').add(body.where('toes_l')).multiplyScalar(.5), .075),
  },
  'calf-raise-on-leg-press': {
    name: 'Calf raise on leg press', tags: .12, peak: 1, angle: ['shin', 'foot', 'toes'], view: { at: [0, .80, .14], from: [3.1, .95, -.35], w: 1.75, h: 1.6 },
    base: { ...RECLINED, feet: [.12, .985, .465] }, a: { footPitch: -153 }, b: { footPitch: -112 }, build: g => sled(g, -.56, body => body.where('toes_l'), .035),
  },
  'hamstring-curl': {
    name: 'Seated hamstring curl', peak: 1, angle: ['thigh', 'shin', 'foot'], view: { at: [0, .90, .10], from: [2.9, 1.0, 1.35], w: 1.65, h: 2.0 },
    pose(t) { const hip = [0, .66, -.02], a = mix(78, -22, t) * rad, K = [.10, .672, .40], A = [.10, K[1] - SHIN * Math.cos(a), K[2] + SHIN * Math.sin(a)]; return { hip, lean: -11, neck: 8, feet: A, knee: [.02, K[1] - (hip[1] + A[1]) / 2 + .02, K[2] - (hip[2] + A[2]) / 2 + .02], footPitch: -a / rad - 4, footTurn: -4, hold: [.13, .925, .25], bar: [-1, 0, 0], elbow: [.8, -1, -.3] }; },
    build(g) { // All of it hangs from one post on the far side, so nothing stands in front of the leg.
      const P = along([0, .66, -.02], -11), X = -.29, K = [0, .672, .40]; pad(g, [.42, .075, .40], [0, .528, .05], -5); pad(g, [.38, .075, .64], P(.37, .125), P.tilt); beam(g, P(.10, .185), P(.64, .185), .05, .04); beam(g, P(.45, .19), [0, .06, -.62], .06);
      beam(g, [0, .478, -.10], [0, .05, -.10], .07); beam(g, [0, .47, .10], [0, .47, -.14], .06, .05); beam(g, [0, .04, .46], [0, .04, -.86], .07, .06); beam(g, [X, .04, .40], [-X, .04, .40], .06); beam(g, [X, .04, .40], [X, .70, .40], .06); beam(g, [0, .455, -.06], [X, .455, -.06], .05); beam(g, [X, .455, -.06], [X, .455, .40], .05); for (const s of [-1, 1]) foot(g, [s * .27, .004, .40]);
      beam(g, [X, .69, .40], [X, .835, .27], .045); beam(g, [X, .835, .27], [.17, .835, .27], .045); pad(g, [.40, .075, .15], [0, .782, .265], 4); for (const s of [-1, 1]) rod(g, [s * .20, .835, .265], [s * .20, .925, .25], .0125); rod(g, [-.215, .925, .25], [.215, .925, .25], .0135); for (const s of [-1, 1]) rod(g, [s * .07, .925, .25], [s * .19, .925, .25], .0185, 'rubber'); beam(g, [.17, .835, .27], [.215, .835, .27], .045);
      pulley(g, [X + .045, K[1], K[2]], .085); const arm = new THREE.Group(); arm.position.set(...K); g.add(arm); rod(arm, [X, 0, 0], [-.21, 0, 0], .02); beam(arm, [-.215, .03, 0], [-.215, -.325, -.085], .04, .05); rod(arm, [-.215, -.325, -.085], [.185, -.325, -.085], .013); roller(arm, [-.18, -.325, -.085], [.18, -.325, -.085], .048);
      const S = stack(g, [0, 0, -.90]); return t => { arm.rotation.x = -mix(78, -22, t) * rad; S.rise(t * .42); };
    },
  },
  'quad-extension': {
    name: 'Quad extension', peak: 1, angle: ['thigh', 'shin', 'foot'], view: { at: [0, .98, .02], from: [2.6, 1.65, 2.0], w: 1.65, h: 2.15 },
    pose(t) { const hip = [0, .66, -.02], a = mix(-10, 80, t) * rad, K = [.10, .672, .40], A = [.10, K[1] - SHIN * Math.cos(a), K[2] + SHIN * Math.sin(a)]; return { hip, lean: -11, neck: 6, feet: A, knee: [.02, K[1] - (hip[1] + A[1]) / 2 + .02, K[2] - (hip[2] + A[2]) / 2 + .02], footPitch: -a / rad + 8, footTurn: -4, hold: [.275, .622, .0], bar: [0, 0, 1], elbow: [.7, .2, -1] }; },
    build(g) {
      const P = seat(g, [0, .66, -.02], -11, { w: .42, l: .46, z: .13, tip: -5, up: .37, back: [.38, .075, .64] }); beam(g, P(.45, .19), [0, .06, -.62], .06); beam(g, [0, .04, .34], [0, .04, -.86], .07, .06); beam(g, [-.28, .04, .34], [.28, .04, .34], .06); beam(g, [0, .47, .14], [0, .47, .33], .06, .05);
      const arm = new THREE.Group(); arm.position.set(0, .672, .40); g.add(arm); beam(g, [-.25, .47, .33], [.25, .47, .33], .05);
      for (const s of [-1, 1]) { foot(g, [s * .26, .004, .34]); beam(g, [s * .245, .47, .33], [s * .245, .672, .40], .045); bolt(g, [s * .275, .672, .40]); beam(arm, [s * .205, 0, 0], [s * .205, -.325, .088], .035, .045); beam(g, [s * .20, .53, .01], [s * .275, .55, .01], .035); rod(g, [s * .275, .55, .01], [s * .275, .622, .01], .013); rod(g, [s * .275, .622, -.065], [s * .275, .622, .085], .0185, 'rubber'); rod(g, [s * .275, .622, -.075], [s * .275, .622, .095], .0135); } rod(arm, [-.23, 0, 0], [.23, 0, 0], .012); rod(arm, [-.205, -.325, .088], [.205, -.325, .088], .013); roller(arm, [-.18, -.325, .088], [.18, -.325, .088], .048);
      const S = stack(g, [0, 0, -.90]); return t => { arm.rotation.x = -mix(-10, 80, t) * rad; S.rise(t * .42); };
    },
  },
  'ab-crunches': {
    name: 'Cable crunch', peak: 1, angle: ['neck_01', 'spine_01', 'thigh'], view: { at: [0, 1.0, .30], from: [2.55, .95, 1.0], w: 1.7, h: 2.2 },
    pose(t) { return { hip: [0, .363, -.12], feet: [.09, .133, -.185], footPitch: 66, toes: 46, footTurn: 0, knee: [.10, -.35, 1], lean: mix(16, 24, t), spine: mix(-12, 56, t), neck: mix(4, 6, t), holdIn: ['head', [.105, 1.645, .185]], bar: [0, -Math.cos(mix(60, 130, t) * rad), -Math.sin(mix(60, 130, t) * rad)], elbow: [.5, -1, mix(.9, -.1, t)] }; },
    build(g) { const S = stack(g, [0, 0, 1.12]), from = overhead(g, 1.12, .56), r = rope(g, from, .33); for (const s of [-1, 1]) beam(g, [s * .205, .035, .88], [s * .205, .035, 1.34], .06, .06); pad(g, [.50, .05, .70], [0, .035, -.02]); return (t, body) => { r(body); S.rise(t * .30); }; },
  },
  'lateral-raise-machine': {
    name: 'Lateral raise machine', peak: 1, angle: ['forearm', 'upper_arm', 'thigh'], view: { at: [0, 1.0, -.10], from: [1.5, 1.75, 3.1], w: 1.45, h: 2.2 },
    pose(t) { const hip = [0, .555, 0], S = shoulder(hip, -5), a = mix(13, 86, t) * rad, E = [S[0] + UPPER * Math.sin(a), S[1] - UPPER * Math.cos(a), S[2]]; return { hip, lean: -5, neck: 3, feet: [.15, .09, .40], knee: [.12, 1, .5], ...bent(S, E, [0, 0, 1]), bar: [-Math.sin(a), Math.cos(a), 0] }; },
    build(g) {
      seat(g, [0, .555, 0], -5, { up: .30, back: [.26, .07, .56] }); beam(g, [0, .04, .34], [0, .04, -.86], .07, .06); beam(g, [-.28, .04, .34], [.28, .04, .34], .06); beam(g, [0, .05, -.36], [0, 1.24, -.36], .07); beam(g, [0, .72, -.36], [0, .72, -.18], .05); beam(g, [-.20, 1.20, -.36], [.20, 1.20, -.36], .06);
      const arms = [1, -1].map(s => { foot(g, [s * .26, .004, .34]); rod(g, [s * .163, 1.062, -.38], [s * .163, 1.062, -.27], .026); beam(g, [s * .163, 1.20, -.36], [s * .163, 1.05, -.36], .05); const a = new THREE.Group(); a.position.set(s * .163, 1.062, -.29); g.add(a);
        beam(a, [0, .02, 0], [s * .09, -.20, 0], .045); beam(a, [s * .09, -.18, -.02], [s * .125, -.20, .27], .04); rod(a, [s * .092, -.115, .25], [s * .092, -.285, .25], .012); roller(a, [s * .092, -.12, .25], [s * .092, -.28, .25], .038); beam(a, [s * .125, -.20, .25], [s * .10, -.245, .50], .028); return [s, a, rod(g, [0, 0, 0], [0, 1, 0], .0185, 'rubber'), rod(g, [0, 0, 0], [0, 1, 0], .012)]; });
      const S = stack(g, [0, 0, -.90]), v = new THREE.Vector3(); return (t, body) => { const a = mix(13, 86, t) * rad; for (const [s, o, grip, link] of arms) { o.rotation.z = s * a; o.updateWorldMatrix(true, false); const f = body.fist(s > 0 ? 'l' : 'r'), p = f.at.clone().addScaledVector(f.across, .065), q = f.at.clone().addScaledVector(f.across, -.065); lay(grip, p, q); lay(link, o.localToWorld(v.set(s * .10, -.245, .50)), q); } S.rise(t * .36); };
    },
  },
};
