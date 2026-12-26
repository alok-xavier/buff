// Pull day. Metres; +Y up, +Z the way the person faces, +X their left. a = start of the rep, b = the other end.
import * as THREE from 'three';
import { V, beam, rod, pad, roller, plate, pulley, stack, dumbbell, bolt, foot, mesh, lay, barbell, vee, rope, overhead, carriage, smith } from '../gym.js';
import { rad, mix, lerp, through, shoulder, bent } from './kit.js';
const inHands = (g, r, l) => { const two = ['l', 'r'].map(s => [s, dumbbell(g, r, l)]); return (t, body) => { for (const [s, d] of two) { const f = body.fist(s); d.position.copy(f.at); d.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), f.across); } }; };
/** Floor to standing: knees open first, then the hips come through. low: height of the bar at the start. */
const lift = low => t => { const y = mix(low, .860, t), k = low > .3 ? .04 : 0, hip = through([0, .52 + k * 1.6, -.30], [0, .70, -.25], [0, .893, .0], .48, t), lean = through(55 - k * 60, 49, 0, .48, t); return { hip, lean, spine: 0, neck: through(-22, -20, 0, .48, t), feet: [.12, .09, -.03], footTurn: -10, knee: [.22, 0, 1], hold: [.27, y, mix(.105, .125, t)], bar: [-1, 0, 0], elbow: [.5, 0, -1], blade: { protraction: mix(6, -4, t) } }; };

export default {
  'deadlift': {
    name: 'Deadlift', peak: 1, angle: ['spine_04', 'thigh', 'shin'], view: { at: [0, .84, .0], from: [2.35, 1.45, -2.35], w: 1.5, h: 1.8 },
    pose: lift(.225), build(g) { const bar = barbell(g); return (t, body) => bar(body); },
  },
  'smith-machine-deadlift': {
    name: 'Smith machine deadlift', peak: 1, angle: ['spine_04', 'thigh', 'shin'], view: { at: [0, 1.05, .0], from: [2.35, 1.6, -2.45], w: 1.62, h: 2.3 },
    pose: lift(.345),
    build(g) {
      const bar = smith(g, .115, 1); return (t, body) => bar(body);
    },
  },
  'lat-pulldown-machine': {
    name: 'Lat pulldown', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.06, .22], from: [-2.0, 1.75, -2.7], w: 1.25, h: 2.3 },
    base: { hip: [0, .555, 0], feet: [.15, .09, .40], knee: [.1, 1, .5], grip: -150, elbow: [.7, -1, -.15] },
    a: { lean: -4, spine: 0, neck: -8, hands: [.40, 1.56, .13], blade: { elevation: 14 } }, b: { lean: -14, spine: -6, neck: -10, hands: [.40, 1.03, .19], elbow: [.35, -1, -.12], blade: { elevation: -6 } },
    build(g) {
      pad(g, [.36, .07, .38], [0, .425, .03]); beam(g, [0, .385, .04], [0, .06, .04], .07); beam(g, [0, .03, -.30], [0, .03, .96], .07, .06); beam(g, [-.30, .03, -.30], [.30, .03, -.30], .07, .06); for (const x of [-.27, .27]) foot(g, [x, .004, -.30]);
      beam(g, [0, .06, .55], [0, .80, .55], .06); beam(g, [0, .72, .55], [0, .72, .30], .05); rod(g, [-.27, .72, .29], [.27, .72, .29], .014); for (const s of [-1, 1]) roller(g, [s * .05, .72, .29], [s * .26, .72, .29], .055); bolt(g, [.036, .6, .55]);
      const S = stack(g, [0, 0, .96], { top: 2.18 }), from = overhead(g, .96, .13); beam(g, [0, 2.17, .55], [0, 1.95, .94], .04);
      const bar = new THREE.Group(); g.add(bar); rod(bar, [-.34, 0, 0], [.34, 0, 0], .0145); for (const s of [-1, 1]) { rod(bar, [s * .335, 0, 0], [s * .60, -.085, 0], .0145); rod(bar, [s * .37, -.0112, 0], [s * .565, -.0738, 0], .0185, 'rubber'); } rod(bar, [0, .0, 0], [0, .05, 0], .010); mesh(bar, new THREE.TorusGeometry(.017, .004, 10, 24), 'chrome').position.y = .062;
      const cable = rod(g, [0, 1, 0], [0, 2, 0], .0035, 'cable');
      return (t, body) => { const l = body.fist('l').at, r = body.fist('r').at; bar.position.set(0, (l.y + r.y) / 2 + .034, (l.z + r.z) / 2); lay(cable, bar.position.clone().add(V([0, .075, 0])), from); S.rise(t * .50); };
    },
  },
  'cable-pulldown': {
    name: 'Cable pulldown', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.06, .26], from: [2.5, 1.75, -2.4], w: 1.4, h: 2.3 },
    base: { hip: [0, .535, -.03], feet: [.11, .165, -.42], footPitch: 62, toes: 48, knee: [.05, -1, .6], right: { feet: [.13, .09, .39], footPitch: 0, toes: 0, knee: [.1, 1, .5] }, bar: [0, .15, -1] },
    a: { lean: 5, neck: -14, hold: [.055, 1.57, .24], elbow: [.8, -.4, .2], blade: { elevation: 14 } }, b: { lean: -9, spine: -4, neck: -6, hold: [.055, 1.08, .24], elbow: [.7, -1, -.35], blade: { elevation: -6 } },
    build(g) { const S = stack(g, [0, 0, 1.06]), from = overhead(g, 1.06, .42), v = vee(g, from); for (const s of [-1, 1]) beam(g, [s * .205, .035, .84], [s * .205, .035, 1.26], .06, .06); pad(g, [.44, .05, .62], [0, .035, -.22]); return (t, body) => { v(body); S.rise(t * .48); }; },
  },
  'seated-cable-row': {
    name: 'Seated cable row', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, .86, .38], from: [2.6, 1.75, -1.75], w: 1.75, h: 1.75 },
    base: { hip: [0, .505, 0], feet: [.12, .46, .745], footPitch: -72, footTurn: -4, knee: [.1, 1, 0], bar: [0, 1, .1] },
    a: { lean: 18, spine: 4, neck: -16, hold: [.05, .835, .752], elbow: [.5, -1, 0], blade: { protraction: 16 } }, b: { lean: -4, spine: -4, neck: 0, hold: [.05, .775, .20], elbow: [.22, -.55, -1], blade: { protraction: -14 } },
    build(g) {
      pad(g, [.34, .075, .62], [0, .372, .06]); beam(g, [0, .31, -.20], [0, .31, .98], .07, .06); beam(g, [0, .31, -.16], [0, .05, -.16], .06); beam(g, [0, .31, .90], [0, .05, .90], .06); beam(g, [-.26, .04, -.16], [.26, .04, -.16], .06); beam(g, [0, .04, -.16], [0, .04, 1.40], .06); for (const s of [-1, 1]) { foot(g, [s * .24, .004, -.16]); const n = 18 * rad, c = [s * .125, .50, .862]; beam(g, [c[0], c[1] - .14 * Math.cos(n), c[2] - .14 * Math.sin(n)], [c[0], c[1] + .14 * Math.cos(n), c[2] + .14 * Math.sin(n)], .13, .022, 'rubber'); } beam(g, [-.17, .46, .90], [.17, .46, .90], .05); beam(g, [0, .31, .92], [0, .47, .91], .05);
      const S = stack(g, [0, 0, 1.44]), from = carriage(g, 1.44, .74), v = vee(g, from); return (t, body) => { v(body); S.rise(t * .46); };
    },
  },
  'face-pull': {
    name: 'Face pull', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.10, .36], from: [2.1, 1.95, -2.7], w: 1.5, h: 2.15 },
    base: { hip: [0, .885, -.07], lean: -3, neck: 0, feet: [.13, .09, .06], right: { feet: [.13, .09, -.16] }, knee: [.1, 0, 1] },
    a: { hold: [.055, 1.46, .49], bar: [.10, 1, -.25], elbow: [1, -.45, 0], blade: { protraction: 14 } }, b: { hold: [.235, 1.62, .10], bar: [.30, .55, -.85], elbow: [1, .15, -.35], blade: { protraction: -14 } },
    build(g) { const S = stack(g, [0, 0, 1.30]), from = carriage(g, 1.30, 1.55), r = rope(g, from, .19); for (const s of [-1, 1]) beam(g, [s * .205, .035, 1.06], [s * .205, .035, 1.50], .06, .06); return (t, body) => { r(body); S.rise(t * .42); }; },
  },
  'dumbbell-curl': {
    name: 'Dumbbell curl', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.03, .06], from: [2.0, 1.45, 2.7], w: 1.05, h: 1.95 },
    pose(t) { const a = (8 + 124 * t) * rad, drift = .035 * t, y = 1.135 + drift * .3, z = .035 + drift, L = .247; return { hip: [0, .895, 0], lean: 1, neck: 2, feet: [.12, .09, 0], knee: [.1, 0, 1], footTurn: -4, hands: [.215 + .015 * Math.sin(a), y - L * Math.cos(a), z + L * Math.sin(a)], elbow: [.25, -.1, -1], grip: -8 - 6 * t, wrist: 6 }; },
    build: g => inHands(g),
  },
  'hammer-curl': {
    name: 'Hammer curl', peak: 1, angle: ['upper_arm', 'forearm', 'hand'], view: { at: [0, 1.03, .24], from: [2.75, 1.55, 1.9], w: 1.5, h: 2.05 },
    pose(t) { const hip = [0, .89, -.02], S = shoulder(hip, -2), a = mix(16, 128, t) * rad, E = [.205, S[1] - .268, S[2] + mix(.01, .045, t)]; return { hip, lean: -2, neck: 2, feet: [.13, .09, -.02], knee: [.1, 0, 1], ...bent(S, E, [-.22, -Math.cos(a), Math.sin(a)]), bar: [0, Math.sin(a), Math.cos(a)] }; },
    build(g) { const S = stack(g, [0, 0, 1.12]), from = carriage(g, 1.12, .17), r = rope(g, from, .24); for (const s of [-1, 1]) beam(g, [s * .205, .035, .90], [s * .205, .035, 1.32], .06, .06); return (t, body) => { r(body); S.rise(t * .40); }; },
  },
  'dumbbell-romanian-deadlift': {
    name: 'Dumbbell Romanian deadlift', peak: 0, angle: ['spine_04', 'thigh', 'shin'], view: { at: [0, .90, .06], from: [2.9, 1.35, -1.75], w: 1.2, h: 1.9 },
    pose(t) { const hip = lerp([0, .893, 0], [0, .845, -.17], t), lean = 2 + 62 * t, S = [hip[1] + .50 * Math.cos(lean * rad), hip[2] + .50 * Math.sin(lean * rad)]; return { hip, lean, spine: -3 * t, neck: -6 - 16 * t, feet: [.11, .09, -.03], footTurn: -4, knee: [.1, 0, 1], hands: [.205 - .02 * t, S[0] - .505 + .015 * t, Math.max(S[1] - .10 * t, .10 + .05 * t)], elbow: [.4, 0, -1], grip: -120 + 12 * t, blade: { protraction: 4 } }; },
    build: g => inHands(g, .07, .14),
  },
};
