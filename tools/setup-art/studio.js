// A small product-photography studio for the setup guide: one camera, a seamless sweep,
// softbox reflections, soft shadows and the app's materials. Units are centimetres.
import * as THREE from 'three';
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js';
import { ParametricGeometry } from 'three/addons/geometries/ParametricGeometry.js';
import { EffectComposer } from 'three/addons/postprocessing/EffectComposer.js';
import { RenderPass } from 'three/addons/postprocessing/RenderPass.js';
import { UnrealBloomPass } from 'three/addons/postprocessing/UnrealBloomPass.js';
import { OutputPass } from 'three/addons/postprocessing/OutputPass.js';

// Output is 660 × 792 (the stage is 300 × 361 dp); rendered 1.5× larger and scaled down.
export const OUT_W = 660, OUT_H = 792, SS = 1.5;

export const THEMES = {
  dark: {
    sweep: 0x1d2024, sweepRough: .85, exposure: 1.0, envTop: '#d4d8dd', envMid: '#25282c', envLow: '#33363b', envBottom: '#0d0e10',
    strips: 1, key: 2.6, rim: .7, fill: .35, shadow: .75, bloom: .07, ink: '#F2EFEA',
  },
  light: {
    sweep: 0xe7e9ec, sweepRough: .9, exposure: 1.0, envTop: '#ffffff', envMid: '#9aa0a7', envLow: '#bfc4ca', envBottom: '#6a7077',
    strips: 1, key: 1.5, rim: .5, fill: .3, shadow: .38, bloom: .12, ink: '#14171a',
  },
};

export const AMBER = 0xE8B26A;

export function makeStudio(theme) {
  const T = THEMES[theme];
  const W = Math.round(OUT_W * SS), H = Math.round(OUT_H * SS);
  const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
  renderer.setPixelRatio(1);
  renderer.setSize(W, H);
  renderer.toneMapping = THREE.ACESFilmicToneMapping;
  renderer.toneMappingExposure = T.exposure;
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = THREE.VSMShadowMap;
  document.body.appendChild(renderer.domElement);

  const scene = new THREE.Scene();
  scene.background = new THREE.Color(T.sweep);

  // Studio environment: graded sweep, a softbox overhead, tall strips left and right.
  const c = document.createElement('canvas'); c.width = 2048; c.height = 1024;
  const g = c.getContext('2d');
  const gr = g.createLinearGradient(0, 0, 0, 1024);
  gr.addColorStop(0, T.envTop); gr.addColorStop(.2, T.envMid); gr.addColorStop(.4, T.envMid); gr.addColorStop(.55, T.envMid); gr.addColorStop(.75, T.envLow); gr.addColorStop(1, T.envBottom);
  g.fillStyle = gr; g.fillRect(0, 0, 2048, 1024);
  const strip = (x, w, a) => {
    const l = g.createLinearGradient(x - w, 0, x + w, 0);
    l.addColorStop(0, 'rgba(255,255,255,0)'); l.addColorStop(.5, `rgba(255,255,255,${a})`); l.addColorStop(1, 'rgba(255,255,255,0)');
    g.fillStyle = l; g.fillRect(x - w, 170, 2 * w, 480);
  };
  strip(330, 90, 1); strip(1220, 60, .85); strip(1720, 140, .5); strip(760, 260, .22); strip(1500, 220, .18);
  g.fillStyle = 'rgba(255,255,255,.35)'; g.fillRect(0, 0, 2048, 70);
  g.fillStyle = 'rgba(255,190,130,.22)'; g.fillRect(760, 560, 520, 50);
  const envTex = new THREE.CanvasTexture(c);
  envTex.mapping = THREE.EquirectangularReflectionMapping; envTex.colorSpace = THREE.SRGBColorSpace;
  const pm = new THREE.PMREMGenerator(renderer);
  scene.environment = pm.fromEquirectangular(envTex).texture;
  scene.environmentIntensity = .9;

  // Seamless sweep: floor curving up into a back wall.
  const R = 70, back = -90, zStart = 420, zCurve = back + R, L1 = zStart - zCurve, L2 = Math.PI * R / 2;
  const sweep = new ParametricGeometry((u, v, out) => {
    const x = (u - .5) * 1400;
    const s = v * (L1 + L2 + 420);
    if (s < L1) out.set(x, 0, zStart - s);
    else if (s < L1 + L2) { const a = (s - L1) / R; out.set(x, R - Math.cos(a) * R, zCurve - Math.sin(a) * R); }
    else out.set(x, R + (s - L1 - L2), back);
  }, 8, 140);
  const sweepMat = new THREE.MeshStandardMaterial({ color: T.sweep, roughness: T.sweepRough, metalness: 0, envMapIntensity: .5 });
  const sweepMesh = new THREE.Mesh(sweep, sweepMat); sweepMesh.receiveShadow = true; scene.add(sweepMesh);
  // A separate shadow catcher keeps contact shadows dark on the light sweep.
  const catcher = new THREE.Mesh(new THREE.PlaneGeometry(600, 600), new THREE.ShadowMaterial({ opacity: T.shadow * .45 }));
  catcher.rotation.x = -Math.PI / 2; catcher.position.y = .02; catcher.receiveShadow = true; scene.add(catcher);

  const key = new THREE.SpotLight(0xfff3e6, T.key, 0, .42, .9, 0);
  key.position.set(60, 170, 120); key.castShadow = true;
  key.shadow.mapSize.set(2048, 2048); key.shadow.radius = 14; key.shadow.blurSamples = 24; key.shadow.bias = -.0004;
  key.shadow.camera.near = 50; key.shadow.camera.far = 500;
  scene.add(key, key.target);
  const rim = new THREE.SpotLight(0xcfe0ff, T.rim, 0, .5, .9, 0);
  rim.position.set(-140, 110, -110); scene.add(rim, rim.target);
  const fill = new THREE.DirectionalLight(0xffe2c4, T.fill); fill.position.set(-60, 40, 160); scene.add(fill);

  const camera = new THREE.PerspectiveCamera(22, W / H, 1, 3000);
  const composer = new EffectComposer(renderer);
  composer.addPass(new RenderPass(scene, camera));
  const bloom = new UnrealBloomPass(new THREE.Vector2(W, H), T.bloom, .4, .96);
  composer.addPass(bloom);
  composer.addPass(new OutputPass());

  const M = materials(theme);
  return {
    THREE, theme, T, renderer, scene, camera, key, rim, fill, M,
    /** Points the key light at a target (shadow frustum stays tight). */
    aim(x, y, z) { key.target.position.set(x, y, z); rim.target.position.set(x, y, z); },
    look(dist, yawDeg, pitchDeg, tx, ty, tz, fov = 22) {
      const yaw = yawDeg * Math.PI / 180, p = pitchDeg * Math.PI / 180;
      camera.fov = fov; camera.updateProjectionMatrix();
      camera.position.set(tx + Math.sin(yaw) * Math.cos(p) * dist, ty + Math.sin(p) * dist, tz + Math.cos(yaw) * Math.cos(p) * dist);
      camera.lookAt(tx, ty, tz);
    },
    render() { composer.render(); return renderer.domElement.toDataURL('image/png'); },
  };
}

/* ---------------- materials ---------------- */

function brushMap(across = false) {
  const c = document.createElement('canvas'); c.width = c.height = 512;
  const g = c.getContext('2d'); g.fillStyle = '#7a7a7a'; g.fillRect(0, 0, 512, 512);
  for (let i = 0; i < 2600; i++) {
    const p = Math.random() * 512, v = 100 + Math.random() * 60;
    g.strokeStyle = `rgba(${v},${v},${v},.28)`; g.lineWidth = Math.random() * 1.4 + .3; g.beginPath();
    if (across) { g.moveTo(p, 0); g.lineTo(p + Math.random() * 3 - 1.5, 512); } else { g.moveTo(0, p); g.lineTo(512, p + Math.random() * 3 - 1.5); }
    g.stroke();
  }
  const t = new THREE.CanvasTexture(c); t.wrapS = t.wrapT = THREE.RepeatWrapping; return t;
}

function materials(theme) {
  const light = theme === 'light';
  const brush = brushMap();
  return {
    steel: new THREE.MeshPhysicalMaterial({ color: 0xd2d6db, metalness: 1, roughness: .26, roughnessMap: brush, anisotropy: .3 }),
    steelDark: new THREE.MeshPhysicalMaterial({ color: 0x9aa0a7, metalness: 1, roughness: .32, roughnessMap: brush, anisotropy: .25 }),
    chrome: new THREE.MeshPhysicalMaterial({ color: 0xe9ecef, metalness: 1, roughness: .07 }),
    blackGlass: new THREE.MeshPhysicalMaterial({ color: 0x07080a, metalness: 0, roughness: .06, clearcoat: 1, clearcoatRoughness: .04 }),
    black: new THREE.MeshPhysicalMaterial({ color: 0x15171a, metalness: 0, roughness: .42, clearcoat: .35, clearcoatRoughness: .3 }),
    rubber: new THREE.MeshStandardMaterial({ color: 0x0b0c0d, roughness: .85 }),
    plasticGrey: new THREE.MeshPhysicalMaterial({ color: 0x6d737a, metalness: 0, roughness: .45, clearcoat: .2 }),
    white: new THREE.MeshPhysicalMaterial({ color: 0xf2f1ee, metalness: 0, roughness: .32, clearcoat: .5, clearcoatRoughness: .2 }),
    ceramic: new THREE.MeshPhysicalMaterial({ color: 0xf6f4f0, metalness: 0, roughness: .18, clearcoat: 1, clearcoatRoughness: .08 }),
    glass: new THREE.MeshPhysicalMaterial({ color: 0xffffff, metalness: 0, roughness: .02, transmission: 1, thickness: .25, ior: 1.5, specularIntensity: 1, envMapIntensity: 1.2, side: THREE.DoubleSide }),
    // a see-through shell that still shows what is inside, transmissive or not
    glassT: new THREE.MeshPhysicalMaterial({ color: 0xffffff, metalness: 0, roughness: .04, transparent: true, opacity: light ? .14 : .09, envMapIntensity: 1.6, side: THREE.DoubleSide, depthWrite: false }),
    smoke: new THREE.MeshPhysicalMaterial({ color: 0xd8dee4, metalness: 0, roughness: .05, transmission: .9, thickness: 1.2, ior: 1.5, attenuationColor: new THREE.Color(0x6f7880), attenuationDistance: 4, envMapIntensity: 1.4, side: THREE.DoubleSide }),
    water: new THREE.MeshPhysicalMaterial({ color: 0xd3e8f8, metalness: 0, roughness: .04, transmission: .88, thickness: 2, ior: 1.33, attenuationColor: new THREE.Color(0x9cc9ef), attenuationDistance: 22, envMapIntensity: 1.1 }),
    coffee: new THREE.MeshPhysicalMaterial({ color: 0x2a160b, metalness: 0, roughness: .2, clearcoat: .6 }),
    bean: new THREE.MeshPhysicalMaterial({ color: 0x4a2a17, metalness: 0, roughness: .42, clearcoat: .55, clearcoatRoughness: .35, sheen: .3, sheenColor: new THREE.Color(0x8a5a3a) }),
    grounds: new THREE.MeshStandardMaterial({ color: 0x3a2416, roughness: 1, bumpScale: 1 }),
    amber: new THREE.MeshStandardMaterial({ color: AMBER, emissive: 0xffa040, emissiveIntensity: light ? 1.2 : 2.4, roughness: .4 }),
    tape: new THREE.MeshPhysicalMaterial({ color: 0xff9a3c, metalness: 0, roughness: .35, clearcoat: .6, transparent: true }),
  };
}

/* ---------------- geometry helpers ---------------- */

export function mesh(geo, mat, shadow = true) {
  const m = new THREE.Mesh(geo, mat); m.castShadow = shadow; m.receiveShadow = true; return m;
}
export function rbox(w, h, d, r, mat, seg = 4) { return mesh(new RoundedBoxGeometry(w, h, d, seg, Math.min(r, w / 2 - .01, h / 2 - .01, d / 2 - .01)), mat); }
/** Lathe around Y from [radius, y] pairs. */
export function lathe(pts, mat, seg = 96) { return mesh(new THREE.LatheGeometry(pts.map((p) => new THREE.Vector2(p[0], p[1])), seg), mat); }
/** Smooth lathe profile: a list of control points made into a Catmull-Rom curve first. */
export function smoothLathe(pts, mat, n = 80, seg = 96) {
  const curve = new THREE.SplineCurve(pts.map((p) => new THREE.Vector2(p[0], p[1])));
  return mesh(new THREE.LatheGeometry(curve.getPoints(n), seg), mat);
}
export function cyl(r, h, mat, seg = 64, r2 = r) { return mesh(new THREE.CylinderGeometry(r2, r, h, seg), mat); }

/** A coffee bean: an ellipsoid with a crease down its flat face. */
export function beanGeometry() {
  const g = new THREE.SphereGeometry(1, 28, 18);
  const p = g.attributes.position, v = new THREE.Vector3();
  for (let i = 0; i < p.count; i++) {
    v.fromBufferAttribute(p, i);
    let y = v.y * .62;
    if (y > 0) y *= .62; // flat face
    const crease = y > .1 ? Math.exp(-(v.x * v.x) / .012) * .2 : 0;
    p.setXYZ(i, v.x * .78, y - crease, v.z * 1.08);
  }
  g.computeVertexNormals();
  return g;
}

/** Canvas texture with the app's fonts already loaded. */
export function canvasTex(w, h, draw) {
  const c = document.createElement('canvas'); c.width = w; c.height = h;
  draw(c.getContext('2d'), w, h);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; t.anisotropy = 8; return t;
}

/** A soft additive glow sprite. */
export function glow(color, size, opacity = 1) {
  const t = canvasTex(128, 128, (g) => {
    const r = g.createRadialGradient(64, 64, 0, 64, 64, 64);
    r.addColorStop(0, 'rgba(255,255,255,1)'); r.addColorStop(.25, 'rgba(255,255,255,.45)'); r.addColorStop(1, 'rgba(255,255,255,0)');
    g.fillStyle = r; g.fillRect(0, 0, 128, 128);
  });
  const s = new THREE.Sprite(new THREE.SpriteMaterial({ map: t, color, transparent: true, opacity, blending: THREE.AdditiveBlending, depthWrite: false }));
  s.scale.set(size, size, 1); return s;
}

export const ease = (t) => (t <= 0 ? 0 : t >= 1 ? 1 : t * t * (3 - 2 * t));
export const seg = (t, a, b) => ease((t - a) / (b - a));
export const TAU = Math.PI * 2;
