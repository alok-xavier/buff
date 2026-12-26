// node bake.mjs <meshoptimizer package folder>  ->  assets/three/body.bin + body.json
// Works out, from rig.glb: a smooth skin around the anatomy, the fibre direction of every muscle, and threads that follow the fibres.
import fs from 'fs'; import path from 'path'; import { pathToFileURL, fileURLToPath } from 'url';
const out = path.join(path.dirname(fileURLToPath(import.meta.url)), '../../app/src/main/assets/three');
const { MeshoptSimplifier } = await import(pathToFileURL(path.join(process.argv[2], 'meshopt_simplifier.js')));
const b = fs.readFileSync(path.join(out, 'rig.glb')), jl = b.readUInt32LE(12), g = JSON.parse(b.slice(20, 20 + jl)), at0 = 28 + jl;
const meta = JSON.parse(fs.readFileSync(path.join(out, 'rig.json')));
const T = { 5126: Float32Array, 5121: Uint8Array, 5123: Uint16Array, 5125: Uint32Array }, N = { VEC4: 4, VEC3: 3, VEC2: 2, SCALAR: 1 };
const read = i => { const a = g.accessors[i], v = g.bufferViews[a.bufferView], n = N[a.type] * a.count, o = at0 + (v.byteOffset || 0) + (a.byteOffset || 0); return new T[a.componentType](b.buffer.slice(b.byteOffset + o, b.byteOffset + o + n * T[a.componentType].BYTES_PER_ELEMENT)); };
const parts = g.meshes[0].primitives.map(p => ({ pos: read(p.attributes.POSITION), uv: read(p.attributes.TEXCOORD_0), j: read(p.attributes.JOINTS_0), w: read(p.attributes.WEIGHTS_0), idx: read(p.indices) }));
const jointName = g.skins[0].joints.map(n => g.nodes[n].name), cellName = Object.fromEntries(Object.entries(meta.cells).map(([k, v]) => [v, k]));
const log = (...a) => console.log(((performance.now()) / 1000).toFixed(1) + 's', ...a);

// ---------- skin ----------
const regionOf = n => { const s = /_l$/.test(n) ? 'L' : /_r$/.test(n) ? 'R' : ''; if (/^head/.test(n)) return 'head'; if (/^(hand|index|middle|ring|little|thumb)/.test(n)) return 'hand' + s; if (/^(foot|toe)/.test(n)) return 'foot' + s; if (/^(upper_arm|forearm|radius)/.test(n)) return 'arm' + s; if (/^(thigh|shin)/.test(n)) return 'leg' + s; return 'torso'; };
const jr = jointName.map(regionOf), REG = { torso: [.022, .0045], head: [.03, .001], armL: [.012, .0035], armR: [.012, .0035], handL: [.0045, .0035], handR: [.0045, .0035], legL: [.016, .004], legR: [.016, .004], footL: [.011, .004], footR: [.011, .004] };
const h = .005, lo = [-.40, -.135, -.09], dim = [161, 372, 74], NV = dim[0] * dim[1] * dim[2], ix = (x, y, z) => x + dim[0] * (y + dim[1] * z);
const INF = 1e9;
function edt(seed) { // squared distance in voxels (Felzenszwalb)
  const f = new Float32Array(NV); for (let i = 0; i < NV; i++) f[i] = seed[i] ? 0 : INF;
  const m = Math.max(...dim), d = new Float64Array(m), v = new Int32Array(m), z = new Float64Array(m + 1), q = new Float64Array(m);
  const line = (o, st, n) => { let any = false; for (let i = 0; i < n; i++) { q[i] = f[o + i * st]; if (q[i] < INF) any = true; } if (!any) return; let k = 0; v[0] = 0; z[0] = -1e20; z[1] = 1e20;
    for (let i = 1; i < n; i++) { let s; do { const r = v[k]; s = (q[i] + i * i - q[r] - r * r) / (2 * i - 2 * r); } while (s <= z[k] && --k >= 0); k++; v[k] = i; z[k] = s; z[k + 1] = 1e20; }
    k = 0; for (let i = 0; i < n; i++) { while (z[k + 1] < i) k++; const r = v[k]; d[i] = (i - r) * (i - r) + q[r]; } for (let i = 0; i < n; i++) f[o + i * st] = d[i]; };
  for (let z = 0; z < dim[2]; z++) for (let y = 0; y < dim[1]; y++) line(ix(0, y, z), 1, dim[0]);
  for (let z = 0; z < dim[2]; z++) for (let x = 0; x < dim[0]; x++) line(ix(x, 0, z), dim[0], dim[1]);
  for (let y = 0; y < dim[1]; y++) for (let x = 0; x < dim[0]; x++) line(ix(x, y, 0), dim[0] * dim[1], dim[2]);
  return f; }
const flood = open => { const seen = new Uint8Array(NV), st = new Int32Array(NV); let n = 0; const push = i => { if (!seen[i] && open(i)) { seen[i] = 1; st[n++] = i; } }; push(0); push(NV - 1);
  while (n) { const i = st[--n], x = i % dim[0], y = Math.floor(i / dim[0]) % dim[1], z = Math.floor(i / dim[0] / dim[1]); if (x) push(i - 1); if (x < dim[0] - 1) push(i + 1); if (y) push(i - dim[0]); if (y < dim[1] - 1) push(i + dim[0]); if (z) push(i - dim[0] * dim[1]); if (z < dim[2] - 1) push(i + dim[0] * dim[1]); } return seen; };
const seeds = Object.fromEntries(Object.keys(REG).map(k => [k, new Uint8Array(NV)]));
parts.forEach((p, pi) => { for (let t = 0; t < p.idx.length; t += 3) { const v = [p.idx[t], p.idx[t + 1], p.idx[t + 2]], regs = new Set(); if (pi === 3) regs.add('head'); else { for (const i of v) for (let k = 0; k < 4; k++) { const rg = jr[p.j[i * 4 + k]]; if (p.w[i * 4 + k] > (/^arm/.test(rg) ? .4 : .04)) regs.add(rg); } if (regs.has('head')) { regs.delete('head'); regs.add('torso'); } }
  const P = v.map(i => [p.pos[i * 3], p.pos[i * 3 + 1], p.pos[i * 3 + 2]]), L = Math.max(...[0, 1, 2].map(i => Math.hypot(...[0, 1, 2].map(c => P[i][c] - P[(i + 1) % 3][c])))), n = Math.max(1, Math.ceil(L / (h * .6)));
  if (pi === 1 && P[0][1] > 1.47) continue; // the head form replaces the skull
  for (let i = 0; i <= n; i++) for (let j = 0; j <= n - i; j++) { const u = i / n, w = j / n, c = [0, 1, 2].map(a => Math.round((P[0][a] * (1 - u - w) + P[1][a] * u + P[2][a] * w - lo[a]) / h)); const id = ix(...c); for (const r of regs) seeds[r][id] = 1; } } });
log('sampled');
let phi = new Float32Array(NV).fill(1), own = new Uint8Array(NV); const names = Object.keys(REG), kS = .014, alone = {};
names.forEach((r, ri) => { const own1 = alone[r] = /^(torso|arm|leg)/.test(r) ? new Float32Array(NV) : null; const [R, t] = REG[r], d1 = edt(seeds[r]), Rv = (R / h) ** 2, outside = flood(i => d1[i] > Rv), d2 = edt(outside);
  for (let i = 0; i < NV; i++) { const s = d2[i] > 0 ? (R - t) - Math.sqrt(d2[i]) * h : (R - t) + Math.min(.05, Math.max(0, Math.sqrt(d1[i]) * h - R)), a = phi[i], hh = Math.max(kS - Math.abs(a - s), 0) / kS; if (own1) own1[i] = s; if (s < a) own[i] = ri; phi[i] = Math.min(a, s) - hh * hh * kS * .25; } });
// Arms and body, and the two thighs, only touch in the rest pose: cut a narrow gap so the skin does not stretch like a web when they part.
for (const [a, q, from, to] of [['armL', 'torso', 1.275, 1.235], ['armR', 'torso', 1.275, 1.235], ['legL', 'legR', .765, .735]]) for (let i = 0; i < NV; i++) { const y = lo[1] + (Math.floor(i / dim[0]) % dim[1]) * h, k = Math.min(1, Math.max(0, (from - y) / (from - to))); const near = Math.min(alone[a][i], alone[q][i]); // distances are capped, so far from both they look equal: only cut where the two really meet
  const w = k * Math.min(1, Math.max(0, (.02 - near) / .01)); if (w) phi[i] = Math.max(phi[i], (.013 * w - Math.abs(alone[a][i] - alone[q][i])) / 2); }
{ const inside = phi, sea = flood(i => inside[i] > 0); for (let i = 0; i < NV; i++) if (inside[i] > 0 && !sea[i]) inside[i] = -.004; }
const blur = f => { let a = f; for (const st of [1, dim[0], dim[0] * dim[1]]) { const c = new Float32Array(NV); for (let i = 0; i < NV; i++) c[i] = i >= st && i < NV - st ? (a[i - st] + 2 * a[i] + a[i + st]) / 4 : a[i]; a = c; } return a; };
phi = blur(phi); log('field');
// surface nets
const vid = new Int32Array(NV).fill(-1), sp = [], sf = [], so = [];
for (let z = 0; z < dim[2] - 1; z++) for (let y = 0; y < dim[1] - 1; y++) for (let x = 0; x < dim[0] - 1; x++) { const c = [0, 0, 0]; let n = 0; const val = (a, b2, c2) => phi[ix(x + a, y + b2, z + c2)];
  const e = (a, q) => { const u = val(...a), w = val(...q); if (u < 0 !== w < 0) { const t = u / (u - w); for (let k = 0; k < 3; k++) c[k] += a[k] + (q[k] - a[k]) * t; n++; } };
  let any = 0; for (let k = 0; k < 8; k++) any |= val(k & 1, k >> 1 & 1, k >> 2) < 0 ? 1 : 2; if (any !== 3) continue;
  for (const [i, j] of [[0, 1], [2, 3], [4, 5], [6, 7], [0, 2], [1, 3], [4, 6], [5, 7], [0, 4], [1, 5], [2, 6], [3, 7]]) e([i & 1, i >> 1 & 1, i >> 2], [j & 1, j >> 1 & 1, j >> 2]);
  vid[ix(x, y, z)] = sp.length / 3; so.push(own[ix(x, y, z)]); sp.push(lo[0] + (x + c[0] / n) * h, lo[1] + (y + c[1] / n) * h, lo[2] + (z + c[2] / n) * h); }
const S = [1, dim[0], dim[0] * dim[1]];
for (let z = 1; z < dim[2] - 1; z++) for (let y = 1; y < dim[1] - 1; y++) for (let x = 1; x < dim[0] - 1; x++) { const i = ix(x, y, z); for (let a = 0; a < 3; a++) { const u = phi[i], w = phi[i + S[a]]; if (u < 0 === w < 0) continue; const s1 = S[(a + 1) % 3], s2 = S[(a + 2) % 3], q = [vid[i - s1 - s2], vid[i - s2], vid[i], vid[i - s1]]; if (u < 0) sf.push(q[0], q[1], q[2], q[0], q[2], q[3]); else sf.push(q[0], q[2], q[1], q[0], q[3], q[2]); } }
let P = Float32Array.from(sp); const F = Uint32Array.from(sf), nS = P.length / 3; log('skin', nS, 'points', F.length / 3, 'faces');
const nb = Array.from({ length: nS }, () => new Set()); for (let t = 0; t < F.length; t += 3) for (let k = 0; k < 3; k++) { nb[F[t + k]].add(F[t + (k + 1) % 3]); nb[F[t + (k + 1) % 3]].add(F[t + k]); } const NB = nb.map(s => [...s]);
const smooth = (V, w, lam, rounds, fixed = () => 1) => { for (let r = 0; r < rounds; r++) { const o = V.slice(); for (let i = 0; i < NB.length; i++) { const k = lam * fixed(i); if (!k) continue; for (let c = 0; c < w; c++) { let s = 0; for (const j of NB[i]) s += o[j * w + c]; V[i * w + c] = o[i * w + c] + (s / NB[i].length - o[i * w + c]) * k; } } } };
const fine = i => /hand|foot|head/.test(names[so[i]]) ? .45 : 1; for (let r = 0; r < 9; r++) { smooth(P, 3, .55, 1, fine); smooth(P, 3, -.57, 1, fine); }
// weights from the anatomy underneath
const cellSize = .02, bins = new Map(), key = (x, y, z) => `${Math.floor(x / cellSize)},${Math.floor(y / cellSize)},${Math.floor(z / cellSize)}`;
parts.forEach((p, pi) => { for (let i = 0; i < p.pos.length / 3; i++) { if (pi === 1 && p.pos[i * 3 + 1] > 1.47) continue; const k = key(p.pos[i * 3], p.pos[i * 3 + 1], p.pos[i * 3 + 2]); (bins.get(k) || bins.set(k, []).get(k)).push([pi, i]); } });
const nJ = jointName.length, W = new Float32Array(nS * nJ), kin = { torso: /torso|arm|leg|head/, head: /head|torso/, arm: /arm|torso|hand/, hand: /hand|arm/, leg: /leg|torso|foot/, foot: /foot|leg/ };
for (let i = 0; i < nS; i++) { const x = P[i * 3], y = P[i * 3 + 1], z = P[i * 3 + 2], me = names[so[i]], side = /[LR]$/.test(me) ? me.slice(-1) : ''; const ok = /^arm/.test(me) && y < 1.235 ? /arm|hand/ : me === 'torso' && y < 1.235 ? /torso|leg/ : kin[me.replace(/[LR]$/, '')]; let found = [];
  for (let r = 1; r < 5 && found.length < 12; r++) { found = []; for (let a = -r; a <= r; a++) for (let c = -r; c <= r; c++) for (let d = -r; d <= r; d++) for (const [pi, v] of bins.get(key(x + a * cellSize, y + c * cellSize, z + d * cellSize)) || []) { const p = parts[pi]; let top = 0; for (let k = 1; k < 4; k++) if (p.w[v * 4 + k] > p.w[v * 4 + top]) top = k; const rg = jr[p.j[v * 4 + top]]; if (!ok.test(rg) || (side && /[LR]$/.test(rg) && rg.slice(-1) !== side)) continue; const dd = (p.pos[v * 3] - x) ** 2 + (p.pos[v * 3 + 1] - y) ** 2 + (p.pos[v * 3 + 2] - z) ** 2; found.push([dd, pi, v]); } }
  found.sort((a, q) => a[0] - q[0]); let sum = 0; for (const [dd, pi, v] of found.slice(0, 14)) { const k = 1 / (dd + 4e-6); sum += k; for (let c = 0; c < 4; c++) W[i * nJ + parts[pi].j[v * 4 + c]] += parts[pi].w[v * 4 + c] * k; } if (sum) for (let c = 0; c < nJ; c++) W[i * nJ + c] /= sum; }
log('weights'); smooth(W, nJ, .6, 14, i => /hand/.test(names[so[i]]) ? .35 : 1); log('weights smoothed');
await MeshoptSimplifier.ready; const [simple, err] = MeshoptSimplifier.simplify(F, P, 3, 34000 * 3, .004, []);
const used = new Map(), sidx = new Uint32Array(simple.length); simple.forEach((v, i) => { if (!used.has(v)) used.set(v, used.size); sidx[i] = used.get(v); }); const keep = [...used.keys()], nK = keep.length;
const nrm = new Float32Array(nS * 3); for (let t = 0; t < F.length; t += 3) { const [a, q, c] = [F[t], F[t + 1], F[t + 2]].map(i => [P[i * 3], P[i * 3 + 1], P[i * 3 + 2]]), u = q.map((v, k) => v - a[k]), w = c.map((v, k) => v - a[k]), n = [u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]]; for (let k = 0; k < 3; k++) for (let e = 0; e < 3; e++) nrm[F[t + k] * 3 + e] += n[e]; }
for (let i = 0; i < nS; i++) { const l = Math.hypot(nrm[i * 3], nrm[i * 3 + 1], nrm[i * 3 + 2]) || 1; for (let k = 0; k < 3; k++) nrm[i * 3 + k] /= l; }
smooth(nrm, 3, .6, 14, i => /hand|foot/.test(names[so[i]]) ? .25 : 1); // calm normals, for clean reflections
const skin = { pos: new Float32Array(nK * 3), nor: new Int8Array(nK * 4), j: new Uint8Array(nK * 4), w: new Uint8Array(nK * 4), zone: new Uint8Array(nK * 4) };
const zoneW = new Float32Array(nS); for (let i = 0; i < nS; i++) zoneW[i] = /hand/.test(names[so[i]]) ? 1 : /foot/.test(names[so[i]]) ? 1 : names[so[i]] === 'head' ? 1 : 0; smooth(zoneW, 1, .6, 4);
keep.forEach((v, i) => { const l = Math.hypot(nrm[v * 3], nrm[v * 3 + 1], nrm[v * 3 + 2]); for (let k = 0; k < 3; k++) { skin.pos[i * 3 + k] = P[v * 3 + k]; skin.nor[i * 4 + k] = Math.round(nrm[v * 3 + k] / l * 127); }
  const top = Array.from({ length: nJ }, (_, c) => [W[v * nJ + c], c]).sort((a, q) => q[0] - a[0]).slice(0, 4), s = top.reduce((a, q) => a + q[0], 0); let left = 255; top.forEach(([w, c], k) => { const q = k === 3 ? left : Math.min(left, Math.round(w / s * 255)); left -= q; skin.j[i * 4 + k] = c; skin.w[i * 4 + k] = q; }); skin.w[i * 4] += left > 0 && skin.w[i * 4 + 3] === 0 ? 0 : 0;
  skin.zone[i * 4] = Math.round(zoneW[v] * 255); skin.zone[i * 4 + 1] = so[v]; });
log('skin kept', nK, sidx.length / 3, 'error', err.toFixed(4));

// ---------- fibres ----------
/** Direction along the surface away from the tip of each structure: its tendon end, or the crown and fingertips on the skin. */
function fibres(pos, idx, group, tipOf) {
  const n = pos.length / 3, weld = new Int32Array(n), seen = new Map(); for (let i = 0; i < n; i++) { const k = group[i] + ':' + [0, 1, 2].map(c => Math.round(pos[i * 3 + c] * 2e4)).join(); if (!seen.has(k)) seen.set(k, i); weld[i] = seen.get(k); }
  const adj = new Map(), link = (a, q) => { if (!adj.has(a)) adj.set(a, new Set()); adj.get(a).add(q); }; for (let t = 0; t < idx.length; t += 3) for (let k = 0; k < 3; k++) { const a = weld[idx[t + k]], q = weld[idx[t + (k + 1) % 3]]; link(a, q); link(q, a); }
  const byGroup = new Map(); for (const i of adj.keys()) { if (!byGroup.has(group[i])) byGroup.set(group[i], []); byGroup.get(group[i]).push(i); }
  const s = new Float32Array(n), dist = (a, q) => Math.hypot(pos[a * 3] - pos[q * 3], pos[a * 3 + 1] - pos[q * 3 + 1], pos[a * 3 + 2] - pos[q * 3 + 2]);
  for (const [gid, all] of byGroup) { const left = new Set(all); while (left.size) { const comp = [], st = [left.values().next().value]; left.delete(st[0]); while (st.length) { const v = st.pop(); comp.push(v); for (const q of adj.get(v)) if (left.delete(q)) st.push(q); }
    const start = tipOf(gid, comp, pos), D = new Map(start.map(v => [v, 0])), done = new Set(), heap = start.map(v => [0, v]);
    while (heap.length) { let m = 0; const top = heap[0], last = heap.pop(); if (heap.length) { heap[0] = last; for (;;) { let c = 2 * m + 1; if (c >= heap.length) break; if (c + 1 < heap.length && heap[c + 1][0] < heap[c][0]) c++; if (heap[c][0] >= heap[m][0]) break; [heap[m], heap[c]] = [heap[c], heap[m]]; m = c; } }
      const [d, v] = top; if (done.has(v)) continue; done.add(v); for (const q of adj.get(v)) { const e = d + dist(v, q); if (e < (D.get(q) ?? 1e9)) { D.set(q, e); let i = heap.push([e, q]) - 1; while (i) { const u = (i - 1) >> 1; if (heap[u][0] <= heap[i][0]) break; [heap[u], heap[i]] = [heap[i], heap[u]]; i = u; } } } }
    for (let r = 0; r < 6; r++) { const o = new Map(D); for (const v of comp) { let a = 0; for (const q of adj.get(v)) a += o.get(q); D.set(v, o.get(v) * .4 + a / adj.get(v).size * .6); } }
    const mx = Math.max(...comp.map(v => D.get(v))) || 1; for (const v of comp) s[v] = D.get(v) / mx; } }
  const dir = new Float32Array(n * 3); for (let t = 0; t < idx.length; t += 3) { const v = [0, 1, 2].map(k => weld[idx[t + k]]), p = v.map(i => [pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]]), e1 = p[1].map((x, k) => x - p[0][k]), e2 = p[2].map((x, k) => x - p[0][k]), N = [e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]], A = N[0] ** 2 + N[1] ** 2 + N[2] ** 2; if (A < 1e-20) continue;
    const cr = (a, q) => [a[1] * q[2] - a[2] * q[1], a[2] * q[0] - a[0] * q[2], a[0] * q[1] - a[1] * q[0]], g1 = cr(e2, N), g2 = cr(N, e1), d1 = s[v[1]] - s[v[0]], d2 = s[v[2]] - s[v[0]], G = [0, 1, 2].map(k => (g1[k] * d1 + g2[k] * d2) / A), l = Math.hypot(...G) || 1, ar = Math.sqrt(A); for (const i of v) for (let k = 0; k < 3; k++) dir[i * 3 + k] += G[k] / l * ar; }
  for (let r = 0; r < 5; r++) { const o = dir.slice(); for (const [v, ns] of adj) { for (let k = 0; k < 3; k++) { let a = 0; for (const q of ns) a += o[q * 3 + k] / (Math.hypot(o[q * 3], o[q * 3 + 1], o[q * 3 + 2]) || 1); dir[v * 3 + k] = o[v * 3 + k] / (Math.hypot(o[v * 3], o[v * 3 + 1], o[v * 3 + 2]) || 1) * .5 + a / ns.size * .5; } } }
  for (let i = 0; i < n; i++) { const w = weld[i], l = Math.hypot(dir[w * 3], dir[w * 3 + 1], dir[w * 3 + 2]) || 1; if (w !== i) s[i] = s[w]; const d = [0, 1, 2].map(k => dir[w * 3 + k] / l); if (w === i) for (let k = 0; k < 3; k++) dir[i * 3 + k] = d[k]; else for (let k = 0; k < 3; k++) dir[i * 3 + k] = d[k]; }
  return { s, dir, weld };
}
const narrowEnd = (gid, comp, pos) => { const c = [0, 0, 0]; for (const v of comp) for (let k = 0; k < 3; k++) c[k] += pos[v * 3 + k] / comp.length; const C = Array(9).fill(0); for (const v of comp) for (let a = 0; a < 3; a++) for (let q = 0; q < 3; q++) C[a * 3 + q] += (pos[v * 3 + a] - c[a]) * (pos[v * 3 + q] - c[q]);
  let ax = [.3, 1, .2]; for (let r = 0; r < 60; r++) { const n = [0, 1, 2].map(a => C[a * 3] * ax[0] + C[a * 3 + 1] * ax[1] + C[a * 3 + 2] * ax[2]), l = Math.hypot(...n) || 1; ax = n.map(x => x / l); }
  const pr = comp.map(v => [ax[0] * (pos[v * 3] - c[0]) + ax[1] * (pos[v * 3 + 1] - c[1]) + ax[2] * (pos[v * 3 + 2] - c[2]), v]).sort((a, q) => a[0] - q[0]), L = pr[pr.length - 1][0] - pr[0][0];
  const spread = set => { const m = [0, 0, 0]; for (const [, v] of set) for (let k = 0; k < 3; k++) m[k] += pos[v * 3 + k] / set.length; let r = 0; for (const [, v] of set) r += [0, 1, 2].reduce((a, k) => a + (pos[v * 3 + k] - m[k]) ** 2, 0); return r / set.length; };
  const A = pr.filter(p => p[0] < pr[0][0] + L * .15), B = pr.filter(p => p[0] > pr[pr.length - 1][0] - L * .15), end = spread(A) < spread(B) ? A : B.reverse(); return end.slice(0, Math.max(1, Math.ceil(end.length * .25))).map(p => p[1]); };
const M = parts[0], mGroup = Array.from({ length: M.pos.length / 3 }, (_, i) => Math.floor(M.uv[i * 2] * 512)), mf = fibres(M.pos, M.idx, mGroup, narrowEnd); log('muscle fibres');
const zg = Array.from({ length: nK }, (_, i) => skin.zone[i * 4] > 100 ? 1000 + skin.zone[i * 4 + 1] : 999), restJ = Object.fromEntries(meta.joints.map(j => [j.name, j.position]));
const sf2 = fibres(skin.pos, sidx, new Array(nK).fill(0), (gid, comp, pos) => { let top = comp[0]; for (const v of comp) if (pos[v * 3 + 1] > pos[top * 3 + 1]) top = v; return [top]; }); log('skin flow');

/** Threads that follow the fibres over the surface, walking from triangle to triangle. */
let seedN = 7; const rnd = () => (seedN = (seedN * 16807) % 2147483647) / 2147483647;
function threads(pos, idx, f, allow, spacing, stepLen, maxLen, minPts) {
  const edge = new Map(), nT = idx.length / 3, w = f.weld; for (let t = 0; t < nT; t++) for (let k = 0; k < 3; k++) { const a = w[idx[t * 3 + k]], q = w[idx[t * 3 + (k + 1) % 3]], K = a < q ? a * 1e6 + q : q * 1e6 + a; if (!edge.has(K)) edge.set(K, []); edge.get(K).push(t); }
  const cum = new Float64Array(nT); let sum = 0; for (let t = 0; t < nT; t++) { const [a, q, c] = [0, 1, 2].map(k => idx[t * 3 + k]).map(i => [pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]]), u = q.map((x, k) => x - a[k]), v = c.map((x, k) => x - a[k]); if (allow(idx[t * 3])) sum += Math.hypot(u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]) / 2; cum[t] = sum; }
  const taken = new Map(), cs = spacing, cn = (gr, x, y, z) => ((gr * 1024 + x + 512) * 1024 + y + 512) * 1024 + z + 512, ck = (p, gr) => cn(gr, ...p.map(x => Math.floor(x / cs))), lines = [], tries = Math.round(sum / (spacing * spacing) * 5);
  const crowded = (p, gr, me) => { const c = p.map(x => Math.floor(x / cs)); for (let a = -1; a <= 1; a++) for (let q = -1; q <= 1; q++) for (let d = -1; d <= 1; d++) for (const [o, id] of taken.get(cn(gr, c[0] + a, c[1] + q, c[2] + d)) || []) if (id !== me && (o[0] - p[0]) ** 2 + (o[1] - p[1]) ** 2 + (o[2] - p[2]) ** 2 < cs * cs * .8) return true; return false; };
  const walk = (t, bc, sign, gr, id) => { const res = []; let left = maxLen, acc = 0;
    for (let guard = 0; guard < 900 && left > 0; guard++) { const v = [0, 1, 2].map(k => idx[t * 3 + k]), p = v.map(i => [pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]]), d = [0, 1, 2].map(k => sign * (f.dir[v[0] * 3 + k] * bc[0] + f.dir[v[1] * 3 + k] * bc[1] + f.dir[v[2] * 3 + k] * bc[2]));
      const e1 = p[1].map((x, k) => x - p[0][k]), e2 = p[2].map((x, k) => x - p[0][k]), dot = (a, q) => a[0] * q[0] + a[1] * q[1] + a[2] * q[2], a11 = dot(e1, e1), a12 = dot(e1, e2), a22 = dot(e2, e2), det = a11 * a22 - a12 * a12; if (det < 1e-18) return res; const r1 = dot(d, e1), r2 = dot(d, e2), du = (a22 * r1 - a12 * r2) / det, dv = (a11 * r2 - a12 * r1) / det, db = [-du - dv, du, dv], len = Math.hypot(...[0, 1, 2].map(k => e1[k] * du + e2[k] * dv)); if (len < .15) return res;
      let tm = Infinity, ex = -1; for (let k = 0; k < 3; k++) if (db[k] < -1e-9) { const q = -bc[k] / db[k]; if (q < tm) { tm = q; ex = k; } } if (ex < 0) return res; const toStep = (stepLen - acc) / len, go = Math.min(tm, toStep); bc = bc.map((x, k) => Math.max(0, x + db[k] * go)); acc += go * len; left -= go * len; const z = bc[0] + bc[1] + bc[2]; bc = bc.map(x => x / z);
      if (toStep <= tm) { acc = 0; const pt = [0, 1, 2].map(k => p[0][k] * bc[0] + p[1][k] * bc[1] + p[2][k] * bc[2]); if (crowded(pt, gr, id)) return res; let m = 0; for (let k = 1; k < 3; k++) if (bc[k] > bc[m]) m = k; res.push([pt, v[m], f.s[v[0]] * bc[0] + f.s[v[1]] * bc[1] + f.s[v[2]] * bc[2]]); continue; }
      const A = v[(ex + 1) % 3], B = v[(ex + 2) % 3], wa = w[A], wb = w[B], ts = edge.get(wa < wb ? wa * 1e6 + wb : wb * 1e6 + wa).filter(x => x !== t); if (!ts.length) return res; const nt = ts[0]; if (!allow(idx[nt * 3])) return res; const nv = [0, 1, 2].map(k => w[idx[nt * 3 + k]]), nb2 = [0, 0, 0]; nb2[nv.indexOf(wa)] = bc[(ex + 1) % 3]; nb2[nv.indexOf(wb)] = bc[(ex + 2) % 3]; const c3 = nv.findIndex(x => x !== wa && x !== wb); if (c3 < 0) return res; nb2[c3] = 1e-6; bc = nb2; t = nt; } return res; };
  for (let n = 0; n < tries; n++) { const r = rnd() * sum; let a = 0, z = nT - 1; while (a < z) { const m = (a + z) >> 1; if (cum[m] < r) a = m + 1; else z = m; } let u = rnd(), v = rnd(); if (u + v > 1) { u = 1 - u; v = 1 - v; } const bc = [1 - u - v, u, v], vi = [0, 1, 2].map(k => idx[a * 3 + k]), p = [0, 1, 2].map(k => vi.reduce((s, i, q) => s + pos[i * 3 + k] * bc[q], 0)), gr = f.group ? f.group[vi[0]] : 0; if (!allow(vi[0]) || crowded(p, gr, -1)) continue;
    const id = lines.length, back = walk(a, bc, -1, gr, id).reverse(), fwd = walk(a, bc, 1, gr, id), line = [...back, [p, vi[0], f.s[vi[0]] * bc[0] + f.s[vi[1]] * bc[1] + f.s[vi[2]] * bc[2]], ...fwd]; if (line.length < minPts) continue; for (const [pt] of line) { const k = ck(pt, gr); if (!taken.has(k)) taken.set(k, []); taken.get(k).push([pt, id]); } lines.push(line); }
  return lines; }
mf.group = mGroup; const TM = threads(M.pos, M.idx, mf, () => true, .0042, .008, .34, 4); log('muscle threads', TM.length, TM.reduce((a, l) => a + l.length, 0));
sf2.group = null; const TS = threads(skin.pos, sidx, sf2, i => skin.zone[i * 4] > 110, .0048, .007, .5, 3); log('skin threads', TS.length, TS.reduce((a, l) => a + l.length, 0));

// ---------- write ----------
const chunks = [], info = {}; let off = 0; const put = (name, arr, size, extra = {}) => { const buf = Buffer.from(arr.buffer, arr.byteOffset, arr.byteLength), pad = (4 - buf.length % 4) % 4; info[name] = { at: off, type: arr.constructor.name, length: arr.length, size, ...extra }; chunks.push(buf, Buffer.alloc(pad)); off += buf.length + pad; };
const q16 = p => { const o = new Uint16Array(p.length / 3 * 4); for (let i = 0; i < p.length / 3; i++) for (let k = 0; k < 3; k++) o[i * 4 + k] = Math.round((p[i * 3 + k] + .5) / 2.5 * 65535); return o; }; // metres = x / 65535 * 2.5 - 0.5
put('skinPos', q16(skin.pos), 4); put('skinNor', skin.nor, 4); put('skinJ', skin.j, 4); put('skinW', skin.w, 4); put('skinIdx', nK < 65536 ? Uint16Array.from(sidx) : sidx, 1);
const flow = (f, n, zone) => { const o = new Int8Array(n * 4); for (let i = 0; i < n; i++) { for (let k = 0; k < 3; k++) o[i * 4 + k] = Math.round(f.dir[i * 3 + k] * 127); o[i * 4 + 3] = Math.round((zone ? zone[i * 4] / 255 : f.s[i]) * 127); } return o; };
put('skinFlow', flow(sf2, nK, skin.zone), 4); put('muscleFlow', flow(mf, M.pos.length / 3), 4);
for (const [name, L] of [['muscle', TM], ['skin', TS]]) { const n = L.reduce((a, l) => a + l.length, 0), pos = new Float32Array(n * 3), ref = new Uint16Array(n), s = new Uint8Array(n), len = Uint16Array.from(L.map(l => l.length)); let i = 0; for (const l of L) for (const [p, v, t] of l) { pos.set(p, i * 3); ref[i] = v; s[i++] = Math.round(Math.min(1, Math.max(0, t)) * 255); } put(name + 'ThreadPos', q16(pos), 4); put(name + 'ThreadRef', ref, 1); put(name + 'ThreadS', s, 1); put(name + 'ThreadLen', len, 1); }
fs.writeFileSync(path.join(out, 'body.bin'), Buffer.concat(chunks)); fs.writeFileSync(path.join(out, 'body.json'), JSON.stringify(info)); log('wrote', (off / 1e6).toFixed(2), 'MB');
