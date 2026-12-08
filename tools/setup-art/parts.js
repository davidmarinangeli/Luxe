// The machine and its parts, modelled after the ES601EU (front faces +z, floor at y = 0, cm).
import * as THREE from 'three';
import { rbox, cyl, lathe, smoothLathe, mesh, canvasTex, beanGeometry, glow, AMBER } from './studio.js';

export const MW = 34, MD = 37, MH = 42.4; // overall machine size

/** The display glass: faint icons and labels, bright digits (no logo). */
export function displayTexture(digits = ['12', '12'], extra = null) {
  return canvasTex(1240, 250, (g, w, h) => {
    g.clearRect(0, 0, w, h);
    g.fillStyle = 'rgba(255,255,255,.34)'; g.font = '500 22px "DM Sans"'; g.textAlign = 'center';
    const lab = [['grind', 120], ['espresso', 420], ['coffee', 720], ['froth', 1080]];
    for (const [t, x] of lab) { g.beginPath(); g.arc(x, 44, 13, 0, Math.PI * 2); g.lineWidth = 2.4; g.strokeStyle = 'rgba(255,255,255,.4)'; g.stroke(); g.fillText(t, x, 92); }
    g.strokeStyle = 'rgba(255,255,255,.16)'; g.lineWidth = 2;
    for (const x of [270, 960]) { g.beginPath(); g.moveTo(x, 40); g.lineTo(x, 210); g.stroke(); }
    if (digits) {
      g.fillStyle = 'rgba(255,255,255,.96)'; g.font = '500 88px "DM Sans"';
      g.fillText(digits[0], 80, 192); g.fillText(digits[1], 190, 192);
      g.fillStyle = 'rgba(255,255,255,.36)'; g.font = '500 16px "DM Sans"'; g.fillText('current', 80, 222); g.fillText('recommended', 190, 222);
    }
    if (extra) extra(g, w, h);
  });
}

/** Knurled knob along +z: chrome face, fine ridges. */
export function knob(S, r, depth) {
  const grp = new THREE.Group();
  const ridges = new THREE.CylinderGeometry(r, r, depth, 72, 1);
  const p = ridges.attributes.position, v = new THREE.Vector3();
  for (let i = 0; i < p.count; i++) {
    v.fromBufferAttribute(p, i);
    const a = Math.atan2(v.z, v.x), k = 1 + .035 * Math.cos(a * 36);
    p.setXYZ(i, v.x * k, v.y, v.z * k);
  }
  ridges.computeVertexNormals();
  const body = mesh(ridges, S.M.chrome); body.rotation.x = Math.PI / 2; body.position.z = depth / 2; grp.add(body);
  const face = lathe([[0, depth + .08], [r * .82, depth + .02], [r * .96, depth - .1], [r * .96, depth - .2]], S.M.chrome, 72);
  face.rotation.x = Math.PI / 2; grp.add(face);
  const mark = rbox(r * .12, r * .55, .1, .04, S.M.black); mark.position.set(0, r * .42, depth + .05); grp.add(mark);
  return grp;
}

export function groupHead(S) {
  const g = new THREE.Group();
  g.add(lathe([[0, 2.6], [4.0, 2.6], [4.35, 2.3], [4.35, .3], [4.2, 0], [0, 0]], S.M.steel));
  const gasket = lathe([[0, -.15], [3.6, -.15], [3.6, .05], [0, .05]], S.M.rubber); g.add(gasket);
  const screen = cyl(2.6, .1, S.M.steelDark, 48); screen.position.y = -.12; g.add(screen);
  // printed "insert → lock" arrow on the collar and the orange dot
  const R = 4.37, a0 = -1.0, a1 = -.2;
  const pts = []; for (let i = 0; i <= 40; i++) { const a = a0 + (a1 - a0) * i / 40; pts.push(new THREE.Vector3(Math.sin(a) * R, 1.0, Math.cos(a) * R)); }
  const arcMat = new THREE.MeshStandardMaterial({ color: 0x1a1c1f, emissive: AMBER, emissiveIntensity: 0, roughness: .5 });
  const arc = mesh(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 60, .045, 6, false), arcMat, false); g.add(arc);
  const head = mesh(new THREE.ConeGeometry(.16, .4, 12), arcMat, false);
  head.position.copy(pts[40]); head.lookAt(pts[40].clone().add(pts[40].clone().sub(pts[38]))); head.rotateX(Math.PI / 2); g.add(head);
  const dot = mesh(new THREE.SphereGeometry(.2, 20, 14), S.M.amber, false); dot.position.set(Math.sin(a0 - .12) * R, 1.0, Math.cos(a0 - .12) * R); g.add(dot);
  // lock glyph
  const lockMat = new THREE.MeshStandardMaterial({ color: 0x24272b, emissive: AMBER, emissiveIntensity: 0, roughness: .5 });
  const lk = new THREE.Group(); const la = a1 + .14; lk.position.set(Math.sin(la) * (R + .02), 1.05, Math.cos(la) * (R + .02)); lk.rotation.y = la;
  lk.add(mesh(new THREE.BoxGeometry(.5, .38, .05), lockMat, false));
  const sh = mesh(new THREE.TorusGeometry(.15, .045, 8, 20, Math.PI), lockMat, false); sh.position.y = .19; lk.add(sh);
  g.add(lk);
  return { g, arcMat, lockMat, a0, a1, R };
}

export function portafilter(S, { grounds = true, handleLen = 12 } = {}) {
  const g = new THREE.Group();
  g.add(smoothLathe([[0, -2.7], [2.2, -2.7], [3.3, -2.2], [3.85, -1.2], [4.0, 0], [4.0, .25]], S.M.steel));
  g.add(lathe([[3.55, .25], [4.25, .25], [4.25, .55], [3.55, .55]], S.M.chrome));
  const basket = smoothLathe([[3.5, .5], [3.45, -.2], [3.1, -1.5], [2.3, -2.1], [0, -2.15]], S.M.chrome); basket.material = S.M.chrome; g.add(basket);
  if (grounds) { const gr = cyl(3.4, .1, S.M.grounds, 64); gr.position.y = -.2; g.add(gr); }
  for (const s of [-1, 1]) { const e = rbox(1.2, .35, .9, .12, S.M.steel); e.position.set(s * 4.35, .38, 0); g.add(e); }
  const spout = smoothLathe([[0, -4.4], [.85, -4.4], [1.0, -3.6], [1.25, -2.7], [0, -2.7]], S.M.chrome, 40, 48); g.add(spout);
  for (const s of [-1, 1]) { const n = cyl(.28, .9, S.M.chrome, 24, .22); n.position.set(s * .65, -4.7, 0); g.add(n); }
  const dot = mesh(new THREE.SphereGeometry(.2, 20, 14), S.M.amber, false); dot.position.set(0, .38, 4.28); g.add(dot);
  // handle: steel neck, black grip with a steel end cap
  const h = new THREE.Group(); h.position.set(0, -.5, 3.9); h.rotation.x = .14; g.add(h);
  const neck = smoothLathe([[0, 0], [.95, 0], [.85, 1.6], [.95, 2.6], [0, 2.6]], S.M.steel, 30, 48); neck.rotation.x = Math.PI / 2; h.add(neck);
  const grip = smoothLathe([[0, 2.5], [1.0, 2.5], [1.12, 4], [1.2, handleLen - 1.5], [1.05, handleLen - .3], [0, handleLen]], S.M.black, 40, 64); grip.rotation.x = Math.PI / 2; h.add(grip);
  const ring = mesh(new THREE.TorusGeometry(1.02, .1, 12, 48), S.M.chrome); ring.position.z = 2.55; h.add(ring);
  return { g, dot };
}

export function beans(S, n, spread, place) {
  const geo = beanGeometry();
  const im = new THREE.InstancedMesh(geo, S.M.bean, n); im.castShadow = true; im.receiveShadow = true;
  const m = new THREE.Matrix4(), q = new THREE.Quaternion(), e = new THREE.Euler(), sc = new THREE.Vector3(), p = new THREE.Vector3();
  for (let i = 0; i < n; i++) {
    place(i, p, e);
    q.setFromEuler(e); const k = spread * (.9 + Math.random() * .25); sc.set(k, k, k);
    m.compose(p, q, sc); im.setMatrixAt(i, m);
  }
  return im;
}

/** The ES601EU, simplified: brushed body, black glass display, knobs, group, hopper, tray, jug. */
export function machine(S, { digits = ['12', '12'], withCup = true, withPf = true, withJug = true, tape = false } = {}) {
  const M = S.M, g = new THREE.Group(), parts = {};
  const plinth = rbox(MW, 2.4, MD, .9, M.steelDark); plinth.position.set(0, 1.2, 0); g.add(plinth);
  const tower = rbox(MW, 32, 24, 1.8, M.steel); tower.position.set(0, 18.4, -6.5); g.add(tower);
  const head = rbox(MW, 11.6, 33, 2.0, M.steel); head.position.set(0, 36.6, -2.2); g.add(head);
  // control panel: black glass over a brushed strip, tilted back a little
  const panel = new THREE.Group(); panel.position.set(0, 36.6, 14.35); panel.rotation.x = -.07; g.add(panel);
  const glassP = rbox(31.4, 6.6, .6, .3, M.blackGlass); glassP.position.y = 2.25; panel.add(glassP);
  const disp = new THREE.Mesh(new THREE.PlaneGeometry(30.4, 6.13), new THREE.MeshBasicMaterial({ map: displayTexture(digits), transparent: true, blending: THREE.AdditiveBlending, depthWrite: false }));
  disp.position.set(0, 2.25, .32); panel.add(disp); parts.display = disp;
  const strip = rbox(31.4, 4.0, .5, .25, M.steel); strip.position.set(0, -2.6, -.05); panel.add(strip);
  const big = knob(S, 1.45, 1.5); big.position.set(-1.5, -2.6, .2); panel.add(big); parts.knob = big;
  for (const x of [-12.6, -9.6, 5.5, 9.0, 12.2]) { const k = knob(S, .8, .8); k.position.set(x, -2.6, .2); panel.add(k); }
  // side columns
  const left = rbox(9.5, 22.5, 14, 1.2, M.steel); left.position.set(-12.25, 13.6, 6.4); g.add(left);
  const right = rbox(2.4, 26, 10, .9, M.steel); right.position.set(15.8, 15.4, 4.5); g.add(right);
  // group head + portafilter
  const gh = groupHead(S); gh.g.position.set(-1.5, 27.6, 9.2); g.add(gh.g); parts.gh = gh;
  const neck = rbox(11, 3.2, 8, .8, M.steel); neck.position.set(-1.5, 31.3, 7.5); g.add(neck);
  if (withPf) { const pf = portafilter(S, { handleLen: 11 }); pf.g.position.set(-1.5, 27.35, 9.2); pf.g.rotation.y = -.05; g.add(pf.g); parts.pf = pf; }
  // drip tray and grate
  const tray = rbox(21.5, 3.4, 13.5, .9, M.steelDark); tray.position.set(-1.0, 4.1, 11.0); g.add(tray);
  const grate = rbox(20.2, .3, 12.2, .15, M.black); grate.position.set(-1.0, 5.85, 11.0); g.add(grate);
  for (let i = 0; i < 9; i++) { const b = rbox(19.2, .18, .55, .09, M.steelDark); b.position.set(-1.0, 6.05, 5.9 + i * 1.28); g.add(b); }
  if (withCup) {
    const cup = new THREE.Group(); cup.position.set(-1.5, 6.15, 9.6); g.add(cup); parts.cup = cup;
    cup.add(smoothLathe([[0, 0], [2.0, 0], [2.85, 1.2], [3.05, 3.5], [3.0, 6.2], [2.75, 6.2], [2.8, 3.6], [2.55, 1.6], [1.6, .9], [0, .9]], M.glass, 60, 64));
    const coffee = smoothLathe([[0, 1.0], [1.6, 1.0], [2.5, 1.8], [2.7, 3.4], [0, 3.4]], M.coffee, 30, 48); cup.add(coffee);
  }
  // hopper: clear tapered body full of beans, smoked lid
  const hop = new THREE.Group(); hop.position.set(-8.4, 42.4, -6.5); g.add(hop); parts.hopper = hop;
  const hb = rbox(14, 9.5, 15, 2.2, M.smoke); hb.position.y = 4.75; hb.castShadow = false; hop.add(hb);
  const collar = rbox(14.4, 1.2, 15.4, .5, M.black); collar.position.y = .6; hop.add(collar);
  hop.add(beans(S, 260, .62, (i, p, e) => { p.set((Math.random() - .5) * 11.5, .6 + Math.random() * 6.2, (Math.random() - .5) * 12.5); e.set(Math.random() * 6, Math.random() * 6, Math.random() * 6); }));
  const lid = rbox(14.6, 1.6, 15.6, .75, M.smoke); lid.position.y = 10.2; hop.add(lid); parts.lid = lid;
  const lidKnob = rbox(3.2, .7, 1.8, .3, M.black); lidKnob.position.set(0, 11.2, 0); hop.add(lidKnob);
  // cup warmer ribs
  for (let i = 0; i < 6; i++) { const r = rbox(13, .55, .9, .27, M.chrome); r.position.set(8.4, 42.6, -13.5 + i * 3.4); g.add(r); }
  // steam wand and jug
  const wand = cyl(.42, 12, M.chrome, 24); wand.position.set(11.8, 24.5, 11.5); g.add(wand);
  const wandGrip = cyl(.75, 3.2, M.black, 32); wandGrip.position.set(11.8, 30.2, 11.5); g.add(wandGrip);
  if (withJug) {
    const jug = new THREE.Group(); jug.position.set(10.6, 2.4, 9.2); g.add(jug);
    jug.add(smoothLathe([[0, 0], [4.3, 0], [4.55, .4], [4.55, 13.6], [4.4, 13.6], [4.4, .5], [0, .5]], M.steel, 30, 72));
    const hnd = mesh(new THREE.TorusGeometry(2.6, .5, 14, 32, Math.PI), M.steel); hnd.rotation.z = -Math.PI / 2; hnd.position.set(4.5, 8, 0); jug.add(hnd);
  }
  if (tape) {
    parts.tape = [];
    const mk = (w, d, x, y, z, ry = 0) => { const t = rbox(w, .12, d, .05, M.tape.clone()); t.position.set(x, y, z); t.rotation.y = ry; t.castShadow = false; g.add(t); parts.tape.push(t); return t; };
    mk(2.2, 16, -8.4, 53.4, -6.5);
    mk(2.2, 14, -1.0, 6.3, 11.0, Math.PI / 2);
    const side = rbox(2.2, 14, .12, .05, M.tape.clone()); side.position.set(10.6, 9, 13.85); g.add(side); parts.tape.push(side);
  }
  return { g, parts };
}
