// Shared by the looks: drawing into a floating-point picture and finishing it with a full-screen shader, and the floor they stand on.
import * as THREE from 'three';
import { GLSL } from '../body.js';

/** A picture drawn off screen, with smaller copies of itself (mipmaps) that serve as cheap blur and glow. */
export function picture(renderer, { mips = false, samples = 4, filter = THREE.LinearFilter } = {}) {
  const rt = new THREE.WebGLRenderTarget(4, 4, { type: THREE.HalfFloatType, samples, generateMipmaps: mips, minFilter: mips ? THREE.LinearMipmapLinearFilter : filter, magFilter: filter, colorSpace: THREE.NoColorSpace });
  const s = new THREE.Vector2(); return { rt, get texture() { return rt.texture; }, fit() { renderer.getDrawingBufferSize(s); if (rt.width !== s.x || rt.height !== s.y) rt.setSize(s.x, s.y); return s; }, dispose() { rt.dispose(); } };
}
/** Paints over the whole previous frame, colour and depth. Some graphics drivers skip the ordinary clearing, which leaves copies of the moving body behind. */
export function wipe(scene, ...color) {
  const c = { value: new THREE.Vector4(...color) }, mat = new THREE.ShaderMaterial({ uniforms: { c }, depthFunc: THREE.AlwaysDepth, side: THREE.DoubleSide, vertexShader: 'void main(){ gl_Position = vec4(position.xy, 1., 1.); }', fragmentShader: 'uniform vec4 c; void main(){ gl_FragColor = c; }' });
  const m = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), mat); m.frustumCulled = false; m.renderOrder = -99; scene.add(m); return { color: c.value, dispose() { m.removeFromParent(); m.geometry.dispose(); mat.dispose(); } };
}
export function finish(fragment, uniforms, more = {}) {
  const mat = new THREE.ShaderMaterial({ uniforms, depthTest: false, depthWrite: false, vertexShader: 'varying vec2 at; void main(){ at = uv; gl_Position = vec4(position.xy, 0., 1.); }', fragmentShader: `varying vec2 at;\n${fragment}`, ...more });
  const scene = new THREE.Scene(), m = new THREE.Mesh(new THREE.PlaneGeometry(2, 2), mat), cam = new THREE.Camera(); m.frustumCulled = false; scene.add(m); return { mat, draw(r) { r.render(scene, cam); }, dispose() { mat.dispose(); m.geometry.dispose(); } };
}
/** Smooth glow from the mipmaps; the offsets hide their square pixels. */
export const GLOW = `vec4 soft(sampler2D t, vec2 p, float lod) { vec2 o = exp2(lod) / vec2(textureSize(t, 0)); vec4 a = textureLod(t, p, lod) * 2.; a += textureLod(t, p + o * vec2(.7, .3), lod) + textureLod(t, p + o * vec2(-.7, -.3), lod) + textureLod(t, p + o * vec2(-.3, .7), lod) + textureLod(t, p + o * vec2(.3, -.7), lod); return a / 6.; }
float hash(vec2 p) { vec3 q = fract(vec3(p.xyx) * .1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }`;

/** Light the working muscles throw on what is near them: `spill` on dull things, `gleam` on shiny ones. */
export const LAMPS = `uniform vec3 glowAt[2]; uniform float glowOn;
float spill(vec3 p, vec3 n, float near) { float s = 0.; for (int i = 0; i < 2; i++) { vec3 d = glowAt[i] - p; float q = dot(d, d); s += exp(-q * near) * (.3 + .7 * max(0., dot(n, d) / sqrt(q + 1e-4))); } return s * glowOn; }
float gleam(vec3 p, vec3 n, vec3 v, float tight) { float s = 0.; for (int i = 0; i < 2; i++) { vec3 d = glowAt[i] - p; float q = dot(d, d); s += exp(-q * 1.6) * pow(max(0., dot(n, normalize(d / sqrt(q + 1e-4) + v))), tight); } return s * glowOn; }
`;

/** The room upside down, half as sharp: what a polished floor shows. `hide` are things too faint to matter there. */
export function mirror(renderer, scene, camera, hide = []) {
  const pic = new THREE.WebGLRenderTarget(4, 4, { type: THREE.HalfFloatType, generateMipmaps: true, minFilter: THREE.LinearMipmapLinearFilter, colorSpace: THREE.NoColorSpace }), cam = new THREE.PerspectiveCamera(), flip = new THREE.Matrix4().makeScale(1, -1, 1), size = new THREE.Vector2(), gl = renderer.getContext();
  cam.matrixAutoUpdate = cam.matrixWorldAutoUpdate = false; const uniforms = { mirrored: { value: pic.texture }, screen: { value: new THREE.Vector2() } };
  return { uniforms, draw() {
    renderer.getDrawingBufferSize(size); uniforms.screen.value.copy(size); const w = Math.ceil(size.x / 2), h = Math.ceil(size.y / 2); if (pic.width !== w || pic.height !== h) pic.setSize(w, h);
    cam.matrixWorld.multiplyMatrices(flip, camera.matrixWorld); cam.matrixWorldInverse.multiplyMatrices(camera.matrixWorldInverse, flip); cam.projectionMatrix.copy(camera.projectionMatrix); cam.projectionMatrixInverse.copy(camera.projectionMatrixInverse);
    const seen = hide.map(o => o.visible); for (const o of hide) o.visible = false; renderer.shadowMap.needsUpdate = false; renderer.setRenderTarget(pic); gl.cullFace(gl.FRONT); renderer.render(scene, cam); gl.cullFace(gl.BACK); renderer.setRenderTarget(null); hide.forEach((o, i) => { o.visible = seen[i]; }); // seen in a mirror, front faces turn the other way round
  }, dispose() { pic.dispose(); } };
}
/** For the floor's shader: the mirror picture under this point, softened, and how much of it a floor shows at this angle. */
export const MIRROR = `uniform sampler2D mirrored; uniform vec2 screen; vec3 below(float blur) { return soft(mirrored, gl_FragCoord.xy / screen, blur).rgb; } float graze(vec3 at) { return pow(1. - abs(normalize(at - cameraPosition).y), 3.); }`;

/** Shader for the body with skinning done; \`main\` sees vN and vP in camera space, vHeat, vFlow, vCell, vRest and strand(size). */
export function flesh(body, main, more = {}, extra = {}, vertexExtra = '') {
  const { lines, ...rest } = more; return new THREE.ShaderMaterial({ uniforms: { ...body.uniforms, ...extra }, ...rest, defines: lines ? { USE_SKINNING: '' } : {},
    vertexShader: `#include <common>\n#include <skinning_pars_vertex>\n${GLSL.vertexHead}\nvarying vec3 vN; varying vec3 vP; varying vec3 vW;\nvoid main(){\n#include <beginnormal_vertex>\n#include <skinbase_vertex>\n#include <skinnormal_vertex>\n#include <begin_vertex>\n${GLSL.vertexBody}\n#include <skinning_vertex>\nvec4 world = modelMatrix * vec4(transformed, 1.); vW = world.xyz; vec4 mv = viewMatrix * world; vP = mv.xyz; vN = normalMatrix * objectNormal; gl_Position = projectionMatrix * mv;\n${vertexExtra}\n}`,
    fragmentShader: `${GLSL.fragmentHead}\nvarying vec3 vN; varying vec3 vP; varying vec3 vW;\n${main}` });
}
export const threadMaterial = (body, main, more = {}, extra = {}, vertexExtra = '') => flesh(body, main, { transparent: true, depthWrite: false, ...more, lines: true }, { ...body.lineUniforms, ...extra }, vertexExtra);
/** Shader for equipment with the same inputs. */
export const steel = (main, more = {}, uniforms = {}, vertexExtra = '') => new THREE.ShaderMaterial({ uniforms, ...more, vertexShader: `varying vec3 vN; varying vec3 vP; varying vec3 vW;\nvoid main(){ vec4 world = modelMatrix * vec4(position, 1.); vW = world.xyz; vec4 mv = viewMatrix * world; vP = mv.xyz; vN = normalMatrix * normal; gl_Position = projectionMatrix * mv;\n${vertexExtra}\n}`, fragmentShader: `varying vec3 vN; varying vec3 vP; varying vec3 vW;\n${main}` });
export const dress = (rig, pick) => rig.traverse(o => { if (o.isMesh && o.userData.kind) { const m = pick(o.userData.kind, o); if (m) { o.material = m; o.visible = true; } else o.visible = false; } });

/**
 * The floor: a pool of light with the real shadow of the body and the machine in it. `paint` is GLSL that turns
 * pool (0..1), lit (0 in shadow..1) and w (place on the floor) into `vec4 c`; each look paints it in its own way.
 */
export function stage(renderer, scene, camera, rig, paint, extra = {}) {
  renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.PCFShadowMap; renderer.shadowMap.autoUpdate = false;
  const group = new THREE.Group(), sun = new THREE.DirectionalLight('#fff', 1); scene.add(group); group.add(sun, sun.target); sun.castShadow = true; sun.shadow.mapSize.set(1536, 1536); Object.assign(sun.shadow.camera, { left: -1.9, right: 1.9, top: 2.2, bottom: -1.7, near: .5, far: 9 }); sun.shadow.bias = -.0004; sun.shadow.radius = 5;
  const mat = new THREE.ShaderMaterial({ lights: true, transparent: true, depthWrite: false, uniforms: { ...THREE.UniformsUtils.clone(THREE.UniformsLib.lights), ...extra },
    vertexShader: '#include <common>\n#include <shadowmap_pars_vertex>\nvarying vec3 w; void main(){\n#include <beginnormal_vertex>\n#include <defaultnormal_vertex>\n#include <begin_vertex>\n#include <project_vertex>\n#include <worldpos_vertex>\n#include <shadowmap_vertex>\nw = (modelMatrix * vec4(position, 1.)).xyz; }',
    fragmentShader: `#include <common>\n#include <packing>\n#include <lights_pars_begin>\n#include <shadowmap_pars_fragment>\n#include <shadowmask_pars_fragment>\nvarying vec3 w; ${paint.head || ''} void main(){ float r = length(w.xz - vec2(0., .15)), pool = exp(-r * r * .46), lit = getShadowMask(), edge = smoothstep(5.5, 1.2, r); vec4 c; ${paint.main} gl_FragColor = c; }` });
  const floor = new THREE.Mesh(new THREE.CircleGeometry(9, 64), mat); floor.rotation.x = -Math.PI / 2; floor.receiveShadow = true; floor.renderOrder = -3; group.add(floor);
  rig.traverse(o => { if (o.isMesh && o.userData.kind) o.castShadow = true; });
  return { floor, sun, /** Once per frame: the light stays over the viewer's shoulder. */ follow() { const a = Math.atan2(camera.position.x, camera.position.z) - .75; sun.position.set(Math.sin(a) * 3, 4.2, Math.cos(a) * 3); sun.target.position.set(0, .9, .1); renderer.shadowMap.needsUpdate = true; },
    dispose() { group.removeFromParent(); sun.shadow.map?.dispose(); mat.dispose(); floor.geometry.dispose(); renderer.shadowMap.enabled = false; } };
}
