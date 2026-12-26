// Push day. Metres; +Y up, +Z the way the person faces, +X their left. a = start of the rep, b = the other end.
import * as THREE from 'three';
import { V, beam, rod, pad, roller, plate, pulley, stack, dumbbell, bolt, foot, lay, barbell, cableBar, overhead, along, seat } from '../gym.js';
import { rad, mix, lerp, shoulder, bent, UPPER } from './kit.js';
const SEAT = { hip: [0, .555, 0], feet: [.15, .09, .40], knee: [.12, 1, .5] };

export default {
  'incline-bench-press': {
    name: 'Incline bench press', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, .84, -.12], from: [2.5, 2.0, 2.0], w: 1.75, h: 1.45 },
    base: { hip: [0, .545, 0], lean: -55, neck: 4, feet: [.23, .09, .40], knee: [.35, 1, .5], footTurn: -16, bar: [-1, 0, 0], blade: { protraction: -8 } },
    a: { hold: [.36, .905, -.205], elbow: [.7, -1, .15] }, b: { hold: [.33, 1.375, -.36], elbow: [.8, -.7, .15] },
    build(g) {
      const P = along([0, .545, 0], -55); pad(g, [.29, .07, .88], P(.375, .125), P.tilt); pad(g, [.29, .07, .34], [0, .405, .10], -8); beam(g, P(-.02, .185), P(.74, .185), .06, .05); beam(g, P(.60, .20), [0, .06, -.62], .055); beam(g, [0, .37, .12], [0, .06, .12], .055); beam(g, [0, .04, .30], [0, .04, -.82], .06); beam(g, [-.26, .04, .30], [.26, .04, .30], .06); beam(g, [-.56, .04, -.82], [.56, .04, -.82], .06);
      for (const s of [-1, 1]) { const x = s * .54; beam(g, [x, .04, -.82], [x, 1.36, -.66], .06); foot(g, [x, .004, -.82]); foot(g, [s * .24, .004, .30]); beam(g, [x, 1.22, -.65], [x, 1.22, -.575], .045, .03); beam(g, [x, 1.21, -.575], [x, 1.275, -.575], .045, .02); bolt(g, [x + s * .034, 1.30, -.667]); } beam(g, [-.54, .62, -.75], [.54, .62, -.75], .05);
      const bar = barbell(g); return (t, body) => bar(body);
    },
  },
  'shoulder-press-machine': {
    name: 'Shoulder press machine', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.02, -.22], from: [2.1, 1.75, 2.9], w: 1.5, h: 2.15 },
    pose(t) { const a = mix(1, 35, t) * rad; return { ...SEAT, lean: -8, neck: 4, hold: [.31, 1.10 + .80 * Math.sin(a), -.75 + .80 * Math.cos(a)], bar: [-1, 0, 0], elbow: lerp([.8, -1, .1], [1, -.4, .2], t) }; },
    build(g) {
      seat(g, SEAT.hip, -8); beam(g, [0, .04, .34], [0, .04, -1.02], .07, .06); beam(g, [-.28, .04, .34], [.28, .04, .34], .06); beam(g, [0, .72, -.75], [0, .72, -.20], .05); for (const s of [-1, 1]) { foot(g, [s * .25, .004, .34]); beam(g, [s * .13, .04, -.75], [s * .13, 1.14, -.75], .06); bolt(g, [s * .165, 1.10, -.75]); } beam(g, [-.13, .10, -.75], [.13, .10, -.75], .06);
      const S = stack(g, [0, 0, -1.05]), from = overhead(g, -1.05, -.80); rod(g, [-.40, 1.10, -.75], [.40, 1.10, -.75], .022); pulley(g, [0, 1.10, -.75], .11);
      const arms = new THREE.Group(); arms.position.set(0, 1.10, -.75); g.add(arms); for (const s of [-1, 1]) { beam(arms, [s * .42, 0, -.06], [s * .42, 0, .80], .05, .06); rod(arms, [s * .42, 0, .80], [s * .20, 0, .80], .0145); rod(arms, [s * .385, 0, .80], [s * .235, 0, .80], .0185, 'rubber'); rod(arms, [s * .385, 0, 0], [s * .45, 0, 0], .034, 'chrome'); } const cable = rod(g, [0, 0, 0], [0, 1, 0], .0035, 'cable'); lay(cable, [0, 1.12, -.64], from.clone().setZ(-.742));
      return t => { arms.rotation.x = -mix(1, 35, t) * rad; S.rise(t * .42); };
    },
  },
  'seated-chest-press-machine': {
    name: 'Seated chest press machine', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, .98, .06], from: [1.55, 1.6, 3.2], w: 1.5, h: 2.05 },
    pose(t) { const a = mix(-12, 13, t) * rad; return { ...SEAT, lean: -6, neck: 4, hold: [.27, 1.76 - .80 * Math.cos(a), .335 + .80 * Math.sin(a)], bar: [-1, 0, 0], elbow: lerp([.9, -.75, -.5], [1, -.6, 0], t), blade: { protraction: mix(-10, 6, t) } }; },
    build(g) {
      seat(g, SEAT.hip, -6); beam(g, [0, .04, .34], [0, .04, -.52], .07, .06); beam(g, [-.30, .04, .34], [.30, .04, .34], .06); beam(g, [-.40, .04, -.50], [.40, .04, -.50], .07, .06); beam(g, [0, .70, -.46], [0, .70, -.19], .05); beam(g, [0, 1.05, -.46], [0, 1.05, -.21], .05); beam(g, [0, .06, -.46], [0, 1.80, -.46], .07);
      beam(g, [-.36, 1.80, -.46], [.36, 1.80, -.46], .07); rod(g, [-.42, 1.76, .335], [.42, 1.76, .335], .021);
      const arms = [1, -1].map(s => { foot(g, [s * .27, .004, .34]); foot(g, [s * .37, .004, -.50]); beam(g, [s * .27, 1.80, -.46], [s * .27, 1.80, .37], .06); beam(g, [s * .27, 1.55, -.46], [s * .27, 1.77, .02], .04); const a = new THREE.Group(); a.position.set(0, 1.76, .335); g.add(a); rod(a, [s * .345, 0, 0], [s * .405, 0, 0], .036); beam(a, [s * .375, .05, 0], [s * .375, -.83, 0], .05, .06); rod(a, [s * .375, -.80, 0], [s * .17, -.80, 0], .0145); rod(a, [s * .345, -.80, 0], [s * .195, -.80, 0], .0185, 'rubber'); rod(a, [s * .39, -.36, 0], [s * .55, -.36, 0], .0245); for (const x of [.435, .480]) plate(a, [s * x, -.36, 0], .165); return a; });
      return t => { for (const a of arms) a.rotation.x = -mix(-12, 13, t) * rad; };
    },
  },
  'cable-fly': {
    name: 'Cable fly', peak: 1, angle: null, view: { at: [0, 1.10, .1], from: [1.15, 1.65, 3.4], w: 1.85, h: 2.1 },
    base: { hip: [0, .885, 0], lean: 9, feet: [.13, .09, .16], right: { feet: [.13, .115, -.22], footPitch: 22, toes: 22 }, knee: [.1, 0, 1], grip: -60, elbow: [.5, -.35, -1], neck: -6 },
    a: { hands: [.63, 1.36, .20], blade: { protraction: -8 } }, b: { hands: [.085, 1.24, .56], elbow: [1, -.35, -.15], blade: { protraction: 14 } },
    build(g) {
      const X = 1.02, back = -.16, L = stack(g, [X + .02, 0, back], { turn: Math.PI / 2, n: 5, w: .26 }), R = stack(g, [-X - .02, 0, back], { turn: -Math.PI / 2, n: 5, w: .26 }); beam(g, [-X, 2.13, back], [X, 2.13, back], .06, .08); rod(g, [-.42, 2.03, back + .1], [.42, 2.03, back + .1], .015); for (const s of [-1, 1]) { beam(g, [s * .42, 2.12, back], [s * .42, 2.03, back + .1], .03); beam(g, [s * X, .03, back - .30], [s * X, .03, back + .34], .06, .06); }
      const sides = [1, -1].map(s => { const c = new THREE.Group(); g.add(c); rod(g, [s * (X - .12), .10, back + .02], [s * (X - .12), 2.10, back + .02], .021); c.position.set(s * (X - .12), 1.74, back + .02); rod(c, [0, -.07, 0], [0, .07, 0], .032, 'frame'); beam(c, [0, 0, .02], [0, 0, .09], .03); pulley(c, [0, 0, .10], .042, 'z');
        const h = new THREE.Group(); g.add(h); rod(h, [0, -.062, 0], [0, .062, 0], .0165, 'rubber'); for (const q of [-1, 1]) { rod(h, [0, q * .062, 0], [0, q * .070, 0], .02, 'chrome'); } return { s, h, straps: [rod(g, [0, 0, 0], [0, 1, 0], .0055, 'rubber'), rod(g, [0, 0, 0], [0, 1, 0], .0055, 'rubber')], cable: rod(g, [0, 0, 0], [0, 1, 0], .0035, 'cable'), from: V([s * (X - .12), 1.74, back + .12]) }; });
      return (t, body) => { for (const { s, h, straps, cable, from } of sides) { const f = body.fist(s > 0 ? 'l' : 'r'); h.position.copy(f.at); h.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), f.across); const pull = from.clone().sub(f.at).normalize(), ring = f.at.clone().addScaledVector(pull, .15); straps.forEach((o, i) => lay(o, f.at.clone().addScaledVector(f.across, i ? .068 : -.068), ring)); lay(cable, ring, from); } L.rise(t * .42); R.rise(t * .42); };
    },
  },
  'dumbbell-lateral-raise': {
    name: 'Dumbbell lateral raise', peak: 1, angle: ['forearm', 'upper_arm', 'thigh'], view: { at: [0, .98, 0], from: [1.0, 1.5, 3.4], w: 1.62, h: 1.95 },
    pose(t) { const a = mix(9, 87, t) * rad, S = shoulder([0, .895, 0], 2); return { hip: [0, .895, 0], lean: 2, neck: 0, feet: [.13, .09, 0], knee: [.1, 0, 1], hands: [S[0] + .488 * Math.sin(a), S[1] - .488 * Math.cos(a), S[2] + .09], bar: [0, .05, 1], elbow: [.15, mix(0, .35, t), -1] }; },
    build(g) { const two = ['l', 'r'].map(s => [s, dumbbell(g, .055, .105)]); return (t, body) => { for (const [s, d] of two) { const f = body.fist(s); d.position.copy(f.at); d.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), f.across); } }; },
  },
  'triceps-pushdown': {
    name: 'Triceps pushdown', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.08, .34], from: [3.1, 1.7, -1.15], w: 1.45, h: 2.25 },
    pose(t) { const hip = [0, .89, -.03], S = shoulder(hip, 8), a = mix(112, 14, t) * rad, E = [.20, S[1] - .262, S[2] + .035]; return { hip, lean: 8, neck: -2, feet: [.12, .09, .03], right: { feet: [.12, .09, -.10] }, knee: [.1, 0, 1], ...bent(S, E, [-.10, -Math.cos(a), Math.sin(a)]), bar: [-1, 0, 0], wrist: -6 }; },
    build(g) { const S = stack(g, [0, 0, 1.02]), from = overhead(g, 1.02, .44), bar = cableBar(g, from, .25); for (const s of [-1, 1]) beam(g, [s * .205, .035, .78], [s * .205, .035, 1.22], .06, .06); return (t, body) => { bar(body); S.rise(t * .40); }; },
  },
};
