// node prepare.js <folder of a human-muscle-rig release> -> rig.glb (no example clips) and rig.json (joints, muscle groups) in the app's assets/three.
const fs = require('fs'), path = require('path'), dir = process.argv[2], out = path.join(__dirname, '../../app/src/main/assets/three');
const b = fs.readFileSync(path.join(dir, 'human-muscle-rig.glb')), n = b.readUInt32LE(12), g = JSON.parse(b.slice(20, 20 + n)), bin = b.slice(28 + n);
delete g.animations;
// Where a deep muscle lies just beneath, the model gives that patch of the covering muscle a colour cell of its own. Give the patches back to their muscle.
{ const meta = JSON.parse(fs.readFileSync(path.join(dir, 'human-muscle-rig.json'))), cell = Object.fromEntries(meta.structures.map(s => [s.id, s.cell])), to = new Map(meta.patches.map(p => [p.cell, cell[p.covering]]));
  for (const p of g.meshes[0].primitives) { const a = g.accessors[p.attributes.TEXCOORD_0], v = g.bufferViews[a.bufferView], step = v.byteStride || 8; for (let i = 0; i < a.count; i++) { const o = (v.byteOffset || 0) + (a.byteOffset || 0) + i * step, c = Math.floor(bin.readFloatLE(o) * 512); if (to.has(c)) bin.writeFloatLE((to.get(c) + .5) / 512, o); } } }
// Keep only the data that is still referenced, in its order.
const used = new Set(); const acc = new Set();
for (const m of g.meshes) for (const p of m.primitives) { Object.values(p.attributes).forEach(a => acc.add(a)); acc.add(p.indices); }
for (const s of g.skins) acc.add(s.inverseBindMatrices);
const am = new Map(), vm = new Map(), accessors = [], views = [], parts = []; let at = 0;
for (const i of [...acc].sort((x, y) => x - y)) {
  const a = { ...g.accessors[i] };
  if (!vm.has(a.bufferView)) { const v = { ...g.bufferViews[a.bufferView] }, d = bin.slice(v.byteOffset || 0, (v.byteOffset || 0) + v.byteLength); v.byteOffset = at; vm.set(a.bufferView, views.length); views.push(v); const pad = Buffer.alloc((4 - d.length % 4) % 4); parts.push(d, pad); at += d.length + pad.length; }
  a.bufferView = vm.get(a.bufferView); am.set(i, accessors.length); accessors.push(a);
}
for (const m of g.meshes) for (const p of m.primitives) { for (const k in p.attributes) p.attributes[k] = am.get(p.attributes[k]); p.indices = am.get(p.indices); }
for (const s of g.skins) s.inverseBindMatrices = am.get(s.inverseBindMatrices);
delete g.images; delete g.textures; delete g.samplers; g.materials = g.materials.map(m => ({ name: m.name }));
g.accessors = accessors; g.bufferViews = views; g.buffers = [{ byteLength: at }];
let j = Buffer.from(JSON.stringify(g)); j = Buffer.concat([j, Buffer.alloc((4 - j.length % 4) % 4, 32)]);
const h = Buffer.alloc(20); h.write('glTF', 0); h.writeUInt32LE(2, 4); h.writeUInt32LE(28 + j.length + at, 8); h.writeUInt32LE(j.length, 12); h.write('JSON', 16);
const h2 = Buffer.alloc(8); h2.writeUInt32LE(at, 0); h2.write('BIN\0', 4);
fs.writeFileSync(path.join(out, 'rig.glb'), Buffer.concat([h, j, h2, ...parts]));
const m = JSON.parse(fs.readFileSync(path.join(dir, 'human-muscle-rig.json')));
fs.writeFileSync(path.join(out, 'rig.json'), JSON.stringify({ attribution: m.attribution, joints: m.joints.map(({ name, parent, position, dof, ease }) => ({ name, parent, position, dof, ease })), drivers: m.drivers,
  cells: Object.fromEntries(m.structures.map(s => [s.id, s.cell])), surface: Object.fromEntries(m.structures.filter(s => s.surface).map(s => [s.id, s.surface])), groups: Object.fromEntries(m.groups.map(x => [x.id, x.structures])) }));
console.log((fs.statSync(path.join(out, 'rig.glb')).size / 1e6).toFixed(1), 'MB', g.meshes.map(m => m.name + ':' + Object.keys(m.primitives[0].attributes)).join(' '), 'nodes', g.nodes.filter(x => x.mesh != null).map(x => x.name).join());
