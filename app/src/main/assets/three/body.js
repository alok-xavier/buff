// A posable body: anatomy from rig.glb, plus the skin, fibre directions and threads from body.bin (see design/three/bake.mjs).
// Poses are given as places for hands, feet and hips; joint angles are worked out from them.
import * as THREE from 'three';
import { GLTFLoader } from './lib/GLTFLoader.js';
const V = (x, y, z) => new THREE.Vector3(x, y, z), D = Math.PI / 180, v3 = a => V(...a), clamp = (x, a, b) => Math.min(b, Math.max(a, x));

/** Our muscle names -> structure ids in the model (without the side). */
export const MUSCLES = {
  Chest: ['pectoralis_major_clavicular', 'pectoralis_major_sternocostal', 'pectoralis_major_abdominal'], Lats: ['latissimus_dorsi'],
  'Upper back': ['trapezius_upper', 'trapezius_middle', 'trapezius_lower', 'rhomboids', 'teres_major'], 'Lower back': ['erector_spinae', 'thoracolumbar_fascia'],
  'Front shoulders': ['deltoid_anterior'], 'Side shoulders': ['deltoid_lateral'], 'Rear shoulders': ['deltoid_posterior', 'infraspinatus', 'teres_minor'],
  Biceps: ['biceps_brachii_long', 'biceps_brachii_short', 'brachialis'], Triceps: ['triceps_long', 'triceps_lateral', 'triceps_medial'],
  Forearms: ['brachioradialis', 'flexor_carpi_radialis', 'flexor_carpi_ulnaris', 'flexor_digitorum_superficialis', 'extensor_digitorum', 'extensor_carpi_radialis_longus', 'palmaris_longus', 'pronator_teres'],
  Abs: ['rectus_abdominis'], Glutes: ['gluteus_maximus', 'gluteus_medius'], Quads: ['rectus_femoris', 'vastus_lateralis', 'vastus_medialis', 'vastus_intermedius'],
  Hamstrings: ['biceps_femoris_long', 'biceps_femoris_short', 'semitendinosus', 'semimembranosus'], Calves: ['gastrocnemius_medial', 'gastrocnemius_lateral', 'soleus'],
};

/** GLSL every look shares: `heat` (how hard each muscle works), the bulge of a working muscle, and strands that run along its fibres. */
export const GLSL = {
  vertexHead: `
attribute vec4 flow; varying vec3 vRest; varying vec4 vFlow; varying vec2 vCell; varying float vHeat; uniform sampler2D heat; uniform float squeeze;`,
  vertexBody: `
vRest = position; vFlow = flow; vCell = uv; vHeat = texture2D(heat, vec2(uv.x, .5)).r;
transformed += objectNormal * (.008 * squeeze * vHeat * sin(3.1416 * clamp(flow.w, 0., 1.)));`,
  fragmentHead: `
varying vec3 vRest; varying vec4 vFlow; varying vec2 vCell; varying float vHeat; uniform mediump sampler3D grain;
float strand(float size) { vec3 d = normalize(vFlow.xyz + 1e-5), p = vRest / (size * 32.); float a = 0.; for (int i = -4; i <= 4; i++) a += texture(grain, p + d * float(i) * .045).r; return clamp((a / 9. - .5) * 3.2 + .5, 0., 1.); }`,
};

export async function loadBody(base = '.') {
  const get = async (f, as) => { const r = await fetch(`${base}/${f}`); if (!r.ok) throw Error(`${f}: ${r.status}`); return r[as](); };
  const [meta, dir, bin, glb] = await Promise.all([get('rig.json', 'json'), get('body.json', 'json'), get('body.bin', 'arrayBuffer'), get('rig.glb', 'arrayBuffer')]);
  const gltf = await new GLTFLoader().parseAsync(glb, '');
  const baked = n => { const i = dir[n]; return new globalThis[i.type](bin, i.at, i.length); };
  const metres = q => { const n = q.length / 4, o = new Float32Array(n * 3); for (let i = 0; i < n; i++) for (let k = 0; k < 3; k++) o[i * 3 + k] = q[i * 4 + k] / 65535 * 2.5 - .5; return o; };
  const group = new THREE.Group(), bones = new Map(), info = new Map(meta.joints.map(j => [j.name, j])), skinned = [];
  gltf.scene.traverse(o => { if (o.isBone) bones.set(o.name, o); if (o.isSkinnedMesh) skinned.push(o); });
  const { skeleton, bindMatrix, parent } = skinned[0]; group.add(gltf.scene); skinned.forEach(m => m.removeFromParent());
  const attr = (a, n, norm = false) => new THREE.BufferAttribute(a, n, norm);
  const [muscles, bone, connective, head] = skinned.map(m => m.geometry), geo = { muscles, bone, connective, head };
  { // The tendon sheets down the outer thigh and over the lower back would hide the muscles there; leave them out.
    const hide = new Set([meta.cells.iliotibial_tract_l, meta.cells.iliotibial_tract_r, meta.cells.thoracolumbar_fascia, meta.cells.thoracolumbar_fascia_l, meta.cells.thoracolumbar_fascia_r]), uv = connective.attributes.uv, i = connective.index; connective.setIndex(Array.from({ length: i.count / 3 }, (_, t) => [0, 1, 2].map(k => i.getX(t * 3 + k))).filter(t => !hide.has(Math.floor(uv.getX(t[0]) * 512))).flat());
  }
  muscles.setAttribute('flow', attr(baked('muscleFlow'), 4, true));
  for (const g of [bone, connective, head]) g.setAttribute('flow', attr(new Int8Array(g.attributes.position.count * 4), 4, true));
  { // skin; its flow.w says how much a point belongs to the head, hands or feet
    const g = geo.skin = new THREE.BufferGeometry(), pos = metres(baked('skinPos')), n = pos.length / 3;
    g.setAttribute('position', attr(pos, 3)); g.setAttribute('normal', attr(baked('skinNor'), 4, true)); g.setAttribute('uv', attr(new Float32Array(n * 2).fill(511.5 / 512), 2));
    g.setAttribute('skinIndex', attr(baked('skinJ'), 4)); g.setAttribute('skinWeight', attr(baked('skinW'), 4, true)); g.setAttribute('flow', attr(baked('skinFlow'), 4, true)); g.setIndex(attr(baked('skinIdx'), 1));
  }
  function threads(name, src) { // polylines on a surface; each point borrows normal, weights and muscle from the nearest corner of that surface
    const pos = metres(baked(name + 'ThreadPos')), ref = baked(name + 'ThreadRef'), s = baked(name + 'ThreadS'), len = baked(name + 'ThreadLen'), n = ref.length, g = new THREE.BufferGeometry();
    const take = (key, size, Out, scale = 1, norm = false) => { const a = src.attributes[key], o = new Out(n * size); for (let i = 0; i < n; i++) for (let k = 0; k < size; k++) o[i * size + k] = a.getComponent(ref[i], k) * scale; g.setAttribute(key, attr(o, size, norm)); };
    g.setAttribute('position', attr(pos, 3)); take('normal', 3, Int8Array, 127, true); take('skinIndex', 4, Uint8Array); take('skinWeight', 4, Uint8Array, 255, true); take('uv', 2, Float32Array);
    const flow = new Uint8Array(n * 4), index = new Uint32Array((n - len.length) * 2); let at = 0, w = 0;
    len.forEach((l, li) => { const seed = (li * 97) % 256; for (let k = 0; k < l; k++) { flow[(at + k) * 4] = seed; flow[(at + k) * 4 + 1] = Math.round(255 * Math.min(1, k / 3, (l - 1 - k) / 3)); flow[(at + k) * 4 + 3] = s[at + k]; if (k) { index[w++] = at + k - 1; index[w++] = at + k; } } at += l; });
    g.setAttribute('flow', attr(flow, 4, true)); g.setIndex(attr(index, 1)); return g; // flow: x = its own random number, y = fade at the ends, w = place along the muscle
  }
  geo.muscleThreads = threads('muscle', muscles); geo.skinThreads = threads('skin', geo.skin);

  const heatData = new Uint8Array(512 * 4), heat = new THREE.DataTexture(heatData, 512, 1); heat.magFilter = heat.minFilter = THREE.NearestFilter;
  const nd = new Uint8Array(32 ** 3); { let s = 9; for (let i = 0; i < nd.length; i++) { s = (s * 48271) % 2147483647; nd[i] = s & 255; } }
  const grain = new THREE.Data3DTexture(nd, 32, 32, 32); Object.assign(grain, { format: THREE.RedFormat, wrapS: THREE.RepeatWrapping, wrapT: THREE.RepeatWrapping, wrapR: THREE.RepeatWrapping, magFilter: THREE.LinearFilter, minFilter: THREE.LinearMipmapLinearFilter, generateMipmaps: true, unpackAlignment: 1, needsUpdate: true });
  skeleton.computeBoneTexture();
  /** Uniforms shared by every look; `squeeze` goes 0 to 1 as the main muscles shorten. */
  const uniforms = { heat: { value: heat }, grain: { value: grain }, squeeze: { value: 0 }, time: { value: 0 }, fine: { value: 1 }, glowAt: { value: [new THREE.Vector3(), new THREE.Vector3()] }, glowOn: { value: 0 } }; // fine: how much room each thread has on this screen, 1 = plenty; glowAt, glowOn: the working muscles as lamps, in camera space
  const lineUniforms = { bindMatrix: { value: bindMatrix }, bindMatrixInverse: { value: bindMatrix.clone().invert() }, boneTexture: { get value() { return skeleton.boneTexture; } } };

  let added = [];
  /** Puts part of the body on stage: muscles, bone, connective, head, skin, muscleThreads, skinThreads. */
  function add(part, material, order = 0, shadow = false) {
    const lines = /Threads$/.test(part), o = lines ? new THREE.LineSegments(geo[part], material) : new THREE.SkinnedMesh(geo[part], material);
    if (!lines) o.bind(skeleton, bindMatrix); o.frustumCulled = false; o.renderOrder = order; o.castShadow = o.receiveShadow = shadow; parent.add(o); added.push(o); return o;
  }
  function clear() { for (const o of added) { o.removeFromParent(); o.material.dispose(); } added = []; }

  // ---- posing ----
  const root = bones.get('root'), restRoot = root.position.clone(), q = new THREE.Quaternion(), q2 = new THREE.Quaternion();
  const turn = (name, angles) => { const j = info.get(name), r = new THREE.Quaternion(); for (const [k, axis] of Object.entries(j.dof || {})) if (angles[k]) r.multiply(q.setFromAxisAngle(v3(axis), angles[k] * D)); return r; };
  const where = name => bones.get(name).getWorldPosition(V()), facing = name => bones.get(name).getWorldQuaternion(new THREE.Quaternion()), rest = name => v3(info.get(name).position);
  const basis = (u, h) => { const y = u.clone().normalize(), z = h.clone().addScaledVector(y, -h.dot(y)).normalize(), x = y.clone().cross(z); return new THREE.Quaternion().setFromRotationMatrix(new THREE.Matrix4().makeBasis(x, y, z)); };
  const bends = new Map(); for (const n of ['forearm_l', 'forearm_r', 'shin_l', 'shin_r']) { const s = n.slice(-2), [top, end] = /forearm/.test(n) ? ['upper_arm', 'hand'] : ['thigh', 'foot'], a = rest(n).sub(rest(top + s)), b = rest(end + s).sub(rest(n)), axis = v3(info.get(n).dof.flexion); bends.set(n, { a, b, axis, table: Array.from({ length: 333 }, (_, i) => b.clone().applyAxisAngle(axis, (i / 2 - 8) * D).angleTo(a)) }); }
  /** Two bones and a hinge: puts `end` on `target` with the middle joint leaning towards `pole`. */
  function limb(top, mid, target, pole) {
    const { a, b, axis, table } = bends.get(mid), S = where(top), d = target.clone().sub(S), l1 = a.length(), l2 = b.length(), dist = clamp(d.length(), .05, (l1 + l2) * .998), u = d.normalize();
    const x = (l1 * l1 - l2 * l2 + dist * dist) / (2 * dist), h = Math.sqrt(Math.max(0, l1 * l1 - x * x)), side = pole.clone().addScaledVector(u, -pole.dot(u)).normalize();
    const E = S.clone().addScaledVector(u, x).addScaledVector(side, h), a1 = E.clone().sub(S), b1 = S.clone().addScaledVector(u, dist).sub(E), want = basis(a1, a1.clone().cross(b1)).multiply(basis(a, axis).invert()), bend = a1.angleTo(b1);
    let i = 16; while (i < table.length - 2 && table[i + 1] < bend) i++; const f = clamp((bend - table[i]) / ((table[i + 1] - table[i]) || 1), 0, 1);
    bones.get(top).quaternion.copy(facing(bones.get(top).parent.name).invert().multiply(want)); bones.get(mid).quaternion.setFromAxisAngle(axis, ((i + f) / 2 - 8) * D); bones.get(top).updateWorldMatrix(false, true);
  }
  const missed = {}; // how far each fist is from where it should be, for checks
  function rhythm(s) { // the shoulder blade follows a raised arm
    const r = meta.drivers.shoulder_rhythm, arm = where(`forearm_${s}`).sub(where(`upper_arm_${s}`)).applyQuaternion(facing('spine_05').invert()).normalize(), f = x => clamp((x - r.from) * r.share, 0, r.limit);
    return f(Math.acos(clamp(-arm.y, -1, 1)) / D) - 2 * f(Math.max(0, Math.asin(clamp(-arm.z, -1, 1)) / D));
  }
  /** Where a closed fist holds something: the middle of the grip, and the line through it towards the thumb. */
  function fist(s) { const w = n => where(`${n}_${s}`); return { across: w('index_01').sub(w('little_01')).normalize(), at: w('middle_02').lerp(w('middle_01'), .30).lerp(w('middle_03'), .30) }; }
  /** How far to turn about `axis` so that `a` points along `b` as well as it can, in degrees. */
  const twist = (axis, a, b) => { const flat = v => v.clone().addScaledVector(axis, -v.dot(axis)).normalize(), x = flat(a), y = flat(b); return Math.atan2(axis.dot(x.clone().cross(y)), x.dot(y)) / D; };
  /** Moves with the body: a point given for the standing rest pose, carried by one of the bones. */
  const carried = (name, at) => at.clone().sub(rest(name)).applyQuaternion(facing(name)).add(where(name));
  /**
   * pose: { hip:[x,y,z], lean (deg, + forward), spine, neck, hands:[x,y,z] for the left, elbow: pole, feet:[x,y,z], knee: pole, footPitch, grip (forearm turn), wrist, blade }
   * Instead of `hands` (the wrist) give `hold`: where the middle of the fist goes; or `holdIn: [bone, point]` for something that moves with the body.
   * Instead of `grip` give `bar`: the direction of what is held, towards the left thumb.
   * Everything is mirrored to the right side unless `right` overrides it.
   */
  function pose(p) {
    for (const b of bones.values()) if (b !== root) b.quaternion.identity();
    root.quaternion.copy(turn('root', { flexion: p.lean || 0, rotation: p.turn || 0 }));
    ['spine_01', 'spine_02', 'spine_03', 'spine_04', 'spine_05'].forEach(n => bones.get(n).quaternion.copy(turn(n, { flexion: (p.spine || 0) / 5 })));
    ['neck_01', 'neck_02', 'head'].forEach(n => bones.get(n).quaternion.copy(turn(n, { flexion: (p.neck || 0) / 3 })));
    root.position.copy(restRoot); group.updateMatrixWorld(true); root.position.add(v3(p.hip).sub(where('thigh_l').add(where('thigh_r')).multiplyScalar(.5))); group.updateMatrixWorld(true);
    for (const s of ['l', 'r']) {
      const k = s === 'l' ? 1 : -1, o = { ...p, ...(s === 'r' ? p.right : null) }, to = a => V(a[0] * k, a[1], a[2]);
      for (const f of ['index', 'middle', 'ring', 'little']) [64, 84, 50].forEach((a, i) => { const n = `${f}_0${i + 1}_${s}`; bones.get(n).quaternion.copy(turn(n, { flexion: a * (o.fist ?? 1) })); });
      [20, 30, 30].forEach((a, i) => { const n = `thumb_0${i + 1}_${s}`, j = info.get(n); bones.get(n).quaternion.copy(turn(n, Object.fromEntries(Object.keys(j.dof || {}).slice(0, 1).map(x => [x, a * (o.fist ?? 1)])))); });
      const goal = o.hold ? to(o.hold) : o.holdIn ? carried(o.holdIn[0], to(o.holdIn[1])) : null, wrist = goal ? goal.clone() : to(o.hands), radius = bones.get(`radius_${s}`), hand = bones.get(`hand_${s}`), along = o.bar && to(o.bar).normalize();
      const setHand = () => { radius.quaternion.copy(turn(radius.name, { supination: along ? 0 : o.grip ?? -75 })); hand.quaternion.copy(turn(hand.name, { flexion: o.wrist || 0, deviation: o.deviation || 0 })); radius.updateWorldMatrix(true, true); if (!along) return;
        let a = twist(v3(info.get(radius.name).dof.supination).applyQuaternion(facing(radius.name)), fist(s).across, along); if (a > 90) a -= 360; a = clamp(a, -180, 25); radius.quaternion.setFromAxisAngle(v3(info.get(radius.name).dof.supination), a * D); radius.updateWorldMatrix(false, true);
        const d = clamp(twist(v3(info.get(hand.name).dof.deviation).applyQuaternion(facing(hand.name)), fist(s).across, along), -(o.give ?? 18), o.give ?? 18); hand.quaternion.multiply(q.setFromAxisAngle(v3(info.get(hand.name).dof.deviation), d * D)); hand.updateWorldMatrix(false, true); };
      for (let n = 0; n < (goal ? 6 : 3); n++) { const sc = bones.get(`scapula_${s}`); sc.quaternion.copy(turn(`scapula_${s}`, { upward: n ? rhythm(s) : 0, ...(o.blade || {}) })); sc.updateWorldMatrix(false, true); limb(`upper_arm_${s}`, `forearm_${s}`, wrist, to(o.elbow)); if (goal) { setHand(); wrist.add(goal).sub(fist(s).at); } }
      const fol = meta.drivers.follow[0], pt = V(Math.abs(fol.point[0]) * k, fol.point[1], fol.point[2]), sr = rest(`scapula_${s}`), c0 = rest(`clavicle_${s}`), moved = pt.clone().sub(sr).applyQuaternion(bones.get(`scapula_${s}`).quaternion).add(sr);
      bones.get(`clavicle_${s}`).quaternion.setFromUnitVectors(pt.clone().sub(c0).normalize(), moved.sub(c0).normalize());
      setHand(); missed[s] = goal ? fist(s).at.distanceTo(goal) : 0;
      limb(`thigh_${s}`, `shin_${s}`, to(o.feet), to(o.knee));
      const foot = bones.get(`foot_${s}`); q2.copy(facing(foot.parent.name)).invert(); foot.quaternion.copy(q2.multiply(new THREE.Quaternion().setFromEuler(new THREE.Euler((o.footPitch || 0) * D, (o.footTurn ?? -8) * k * D, 0))));
      if (o.toes) bones.get(`toes_${s}`).quaternion.copy(turn(`toes_${s}`, { extension: o.toes }));
    }
    for (const j of meta.joints) if (j.ease) bones.get(j.name).quaternion.identity().slerp(bones.get(j.ease.of).quaternion, j.ease.share);
    group.updateMatrixWorld(true); skeleton.update();
  }
  /** levels: muscle name -> 0..1 */
  function light(levels) {
    heatData.fill(0); for (const [name, v] of Object.entries(levels)) for (const id of MUSCLES[name] || []) for (const s of ['', '_l', '_r']) { const c = meta.cells[id + s]; if (c != null) heatData[c * 4] = Math.max(heatData[c * 4], Math.round(v * 255)); } heat.needsUpdate = true;
  }
  /** A point on the surface of a muscle, for labels: call the result each frame. */
  const probe = new THREE.SkinnedMesh(muscles); probe.bind(skeleton, bindMatrix);
  function anchor(name, side) {
    const cells = new Set((MUSCLES[name] || []).slice(0, 3).flatMap(id => [meta.cells[`${id}_${side}`]])), uv = muscles.attributes.uv, flow = muscles.attributes.flow, pos = muscles.attributes.position, pick = []; const c = V(0, 0, 0);
    for (let i = 0; i < uv.count; i++) if (cells.has(Math.floor(uv.getX(i) * 512)) && (name !== 'Lower back' || pos.getY(i) < 1.05)) { // higher up it lies under other muscles
      pick.push(i); c.add(V(pos.getX(i), pos.getY(i), pos.getZ(i))); } c.divideScalar(pick.length || 1);
    let best = pick[0], bd = -9; for (const i of pick) { const p = V(pos.getX(i), pos.getY(i), pos.getZ(i)), d = -p.distanceTo(c) + Math.abs(p.x) * .35; if (d > bd) { bd = d; best = i; } }
    return out => { out.fromBufferAttribute(pos, best); return probe.applyBoneTransform(best, out); };
  }
  return { group, geo, add, clear, pose, light, where, facing, fist, carried, missed, anchor, uniforms, lineUniforms, bones };
}
