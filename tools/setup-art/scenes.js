// One studio scene per setup step. build(S) sets the stage and returns update(t, i), t in [0, 1).
// Loops either return to their first frame on their own or get a crossfade when encoded
// (`fade` frames, see encode.py).
import * as THREE from 'three';
import { TAU, ease, seg, rbox, cyl, lathe, smoothLathe, mesh, canvasTex, glow, beanGeometry, AMBER } from './studio.js';
import { machine, portafilter, groupHead, displayTexture, knob, beans, MW } from './parts.js';

const lerp = (a, b, t) => a + (b - a) * t;

/** A glass tumbler (open top) and its water. */
function tumbler(S, r, h, level) {
  const g = new THREE.Group();
  g.add(smoothLathe([[0, 0], [r * .92, 0], [r, .6], [r * 1.06, h], [r * .99, h], [r * .93, .9], [0, .9]], S.M.glass, 40, 72));
  let water = null;
  if (level) { water = smoothLathe([[0, .9], [r * .92, .9], [r * (.93 + .06 * level / h), level], [0, level]], S.M.water, 10, 72); g.add(water); }
  return { g, water };
}

/** The water filter cartridge: white body with slots, grey cap with the month dial. */
function cartridge(S, withDial = true) {
  const g = new THREE.Group();
  g.add(smoothLathe([[0, 0], [2.2, 0], [2.5, .4], [2.5, 8.2], [0, 8.2]], S.M.white, 30, 64));
  for (let i = 0; i < 10; i++) {
    const a = (i / 10) * TAU; const s = rbox(.42, 4.6, .3, .14, S.M.plasticGrey); s.position.set(Math.sin(a) * 2.46, 4.0, Math.cos(a) * 2.46); s.rotation.y = a; g.add(s);
  }
  g.add(smoothLathe([[0, 8.2], [2.75, 8.2], [2.9, 8.5], [2.9, 9.8], [2.7, 10.1], [0, 10.1]], S.M.plasticGrey, 20, 64));
  let dial = null;
  if (withDial) {
    const months = ['GEN', 'FEB', 'MAR', 'APR', 'MAG', 'GIU', 'LUG', 'AGO', 'SET', 'OTT', 'NOV', 'DIC'];
    const tex = canvasTex(1024, 1024, (c, w) => {
      c.translate(512, 512); c.fillStyle = '#2a2e33'; c.beginPath(); c.arc(0, 0, 500, 0, TAU); c.fill();
      c.fillStyle = '#dfe3e7'; c.font = '700 64px "DM Sans"'; c.textAlign = 'center'; c.textBaseline = 'middle';
      for (let i = 0; i < 12; i++) { c.save(); c.rotate(i / 12 * TAU); c.fillText(months[i], 0, -392); c.fillRect(-3, -490, 6, 40); c.restore(); }
      c.strokeStyle = 'rgba(255,255,255,.18)'; c.lineWidth = 6; c.beginPath(); c.arc(0, 0, 300, 0, TAU); c.stroke();
    });
    dial = new THREE.Mesh(new THREE.CircleGeometry(2.62, 96), new THREE.MeshPhysicalMaterial({ map: tex, roughness: .4, clearcoat: .6 }));
    dial.rotation.x = -Math.PI / 2; dial.position.y = 10.12; g.add(dial);
    const hub = cyl(1.4, .5, S.M.plasticGrey, 48); hub.position.y = 10.35; g.add(hub);
  }
  return { g, dial };
}

/** Soft smoke texture for steam. */
function steamSprite(S, light) {
  const t = canvasTex(128, 256, (g) => {
    for (let i = 0; i < 40; i++) {
      const x = 64 + Math.sin(i * .7) * 18 + (Math.random() - .5) * 14, y = 240 - i * 5.6, r = 10 + i * .45;
      const gr = g.createRadialGradient(x, y, 0, x, y, r); gr.addColorStop(0, 'rgba(255,255,255,.16)'); gr.addColorStop(1, 'rgba(255,255,255,0)');
      g.fillStyle = gr; g.fillRect(0, 0, 128, 256);
    }
  });
  return new THREE.SpriteMaterial({ map: t, color: light ? 0x9aa3ad : 0xffffff, transparent: true, depthWrite: false, opacity: 0 });
}

function stream(S, r, len) {
  const m = cyl(r, len, S.M.water, 24); m.castShadow = false; return m;
}

export const SCENES = {
  /* 1 · the Luxe, turning slowly */
  machine: {
    build(S) {
      const m = machine(S); S.scene.add(m.g); S.aim(0, 18, 0);
      return (t) => S.look(190, -26 + 16 * Math.sin(t * TAU), 12, 0, 21.5, 0);
    },
  },

  /* 2 · a flat, dry spot: a spirit level settles in front of the machine */
  level: {
    fade: 12,
    build(S) {
      const m = machine(S); S.scene.add(m.g); S.aim(0, 14, 10);
      const lv = new THREE.Group(); lv.position.set(2, 0, 27); lv.rotation.y = .06; S.scene.add(lv);
      const bar = rbox(30, 2.6, 3.4, .5, S.M.steelDark); bar.position.y = 1.3; lv.add(bar);
      const win = rbox(7.4, 1.8, 3.5, .4, S.M.black); win.position.y = 1.4; lv.add(win);
      const vial = cyl(.62, 6.4, new THREE.MeshPhysicalMaterial({ color: 0xffe0a8, transmission: .85, roughness: .05, thickness: 1, ior: 1.33, attenuationColor: new THREE.Color(0xe8a040), attenuationDistance: 2 }), 32);
      vial.rotation.z = Math.PI / 2; vial.position.set(0, 1.5, 1.2); lv.add(vial);
      for (const x of [-.95, .95]) { const l = rbox(.1, 1.5, .1, .04, S.M.amber); l.position.set(x, 1.5, 1.86); lv.add(l); }
      const bubble = mesh(new THREE.SphereGeometry(.42, 24, 16), new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: .05, transmission: .6, thickness: .3 }), false);
      bubble.scale.set(1.5, .75, .75); lv.add(bubble);
      const gl = glow(AMBER, 5, 0); gl.position.set(0, 1.6, 2.2); lv.add(gl);
      return (t) => {
        const p = seg(t, .08, .6), wob = Math.exp(-6 * p) * Math.cos(p * 18);
        const x = 2.4 * (1 - p) * (.4 + .6 * wob) * (t < .6 ? 1 : 0) + 0;
        bubble.position.set(x, 1.95, 1.2);
        gl.material.opacity = seg(t, .55, .7) * .9;
        S.look(205, -18 + 6 * Math.sin(t * TAU), 13, 0, 18, 8);
      };
    },
  },

  /* 3 · unbox: the orange tape strips come off */
  tape: {
    fade: 10,
    build(S) {
      const m = machine(S, { tape: true }); S.scene.add(m.g); S.aim(0, 18, 0);
      const base = m.parts.tape.map((x) => ({ p: x.position.clone(), r: x.rotation.clone() }));
      return (t) => {
        m.parts.tape.forEach((x, i) => {
          const p = seg(t, .12 + i * .14, .42 + i * .14);
          x.position.set(base[i].p.x + p * 6, base[i].p.y + p * 14, base[i].p.z + p * 10);
          x.rotation.set(base[i].r.x - p * 1.4, base[i].r.y + p * .8, base[i].r.z + p * .6);
          x.material.opacity = 1 - seg(t, .3 + i * .14, .5 + i * .14);
          x.visible = x.material.opacity > .01;
        });
        S.look(185, -34 + 10 * Math.sin(t * TAU), 16, 0, 22, 0);
      };
    },
  },

  /* 4 · wash by hand: the filter basket under a running tap */
  wash: {
    build(S) {
      S.aim(0, 8, 0);
      const sink = smoothLathe([[0, 0], [11, 0], [13.5, .8], [14.5, 4.5], [15.4, 5], [15.4, 5.4], [14.2, 5.3], [13.2, 1.6], [10.5, .7], [0, .7]], S.M.steel, 40, 96);
      S.scene.add(sink);
      const pool = cyl(12.2, .5, S.M.water, 96); pool.position.y = 1.0; pool.castShadow = false; S.scene.add(pool);
      // tap: chrome column and arching spout
      const tap = new THREE.Group(); tap.position.set(0, 0, -15); S.scene.add(tap);
      const base = cyl(2.3, 1.6, S.M.chrome, 48); base.position.y = 6; tap.add(base);
      const curve = new THREE.CatmullRomCurve3([new THREE.Vector3(0, 6, 0), new THREE.Vector3(0, 22, 0), new THREE.Vector3(0, 30, 2.5), new THREE.Vector3(0, 30, 9), new THREE.Vector3(0, 25.5, 13.5)]);
      tap.add(mesh(new THREE.TubeGeometry(curve, 80, 1.15, 32, false), S.M.chrome));
      const aer = cyl(1.3, 1.4, S.M.chrome, 32); aer.position.set(0, 25, 13.6); tap.add(aer);
      const lever = rbox(1.2, 1.2, 6, .5, S.M.chrome); lever.position.set(0, 14, -2.5); lever.rotation.x = -.5; tap.add(lever);
      // the basket, tilted, under the stream
      const basket = smoothLathe([[3.75, 2.4], [3.7, 1.7], [3.3, .5], [2.4, -.1], [0, -.15]], S.M.chrome, 40, 72);
      const rim = lathe([[3.7, 2.35], [4.4, 2.35], [4.4, 2.7], [3.7, 2.7]], S.M.chrome, 72);
      const bk = new THREE.Group(); bk.add(basket, rim); bk.position.set(0, 3.0, -1.5); bk.rotation.set(.35, 0, .12); S.scene.add(bk);
      const st = stream(S, .55, 21); st.position.set(0, 10 + 4.5, -1.4); S.scene.add(st);
      // droplets
      const drops = [];
      const dg = new THREE.SphereGeometry(.22, 12, 8);
      for (let i = 0; i < 26; i++) { const d = mesh(dg, S.M.water, false); S.scene.add(d); drops.push({ d, a: i * 2.39, v: 6 + (i % 5) * 2.2, ph: (i * .137) % 1 }); }
      return (t) => {
        st.scale.set(1 + .06 * Math.sin(t * TAU * 6), 1, 1 + .06 * Math.cos(t * TAU * 5));
        bk.rotation.y = t * TAU * .25 + .2 * Math.sin(t * TAU);
        for (const o of drops) {
          const k = (t * 3 + o.ph) % 1, tt = k * .55;
          o.d.position.set(Math.cos(o.a) * o.v * tt * .9, 4.2 + 9 * tt - 30 * tt * tt, -1.4 + Math.sin(o.a) * o.v * tt * .9);
          o.d.visible = o.d.position.y > 1.3;
          o.d.scale.setScalar(1 - k * .5);
        }
        S.look(118, -24 + 8 * Math.sin(t * TAU), 22, 0, 11, -3);
      };
    },
  },

  /* 5 · hardness strip: dip, lift, the pads turn purple */
  strip: {
    fade: 10,
    build(S) {
      S.aim(0, 8, 0);
      const tb = tumbler(S, 4.2, 11.5, 8.6); S.scene.add(tb.g);
      const st = new THREE.Group(); S.scene.add(st);
      const paper = rbox(1.25, 11, .08, .04, S.M.white); paper.position.y = 5.5; st.add(paper);
      const pads = [];
      for (let i = 0; i < 5; i++) {
        const pm = new THREE.MeshPhysicalMaterial({ color: 0xcfe2a6, roughness: .6, clearcoat: .2 });
        const pd = rbox(.95, .95, .16, .08, pm); pd.position.set(0, .9 + i * 1.25, 0); st.add(pd); pads.push(pd);
      }
      const ring = mesh(new THREE.TorusGeometry(1, .05, 8, 64), new THREE.MeshBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0 }), false);
      ring.rotation.x = Math.PI / 2; ring.position.y = 8.65; S.scene.add(ring);
      const green = new THREE.Color(0xcfe2a6), purple = new THREE.Color(0x7c4aa8);
      return (t) => {
        const down = seg(t, .04, .22), up = seg(t, .4, .56);
        st.position.set(.4, 14 - 9.7 * down + 9.7 * up + .3 * Math.sin(t * TAU * 2) * up, 0);
        st.rotation.z = .05 * Math.sin(t * TAU);
        const rp = seg(t, .14, .4); ring.scale.setScalar(1 + rp * 3); ring.material.opacity = (1 - rp) * .5 * (rp > 0 ? 1 : 0);
        pads.forEach((pd, i) => pd.material.color.copy(green).lerp(purple, i < 3 ? seg(t, .58 + i * .06, .7 + i * .06) : 0));
        S.look(98, -16 + 6 * Math.sin(t * TAU), 12, 0, 11.5, 0);
      };
    },
  },

  /* 6 · hd on the machine: the knob turns, the display waits for the number (drawn by the app) */
  hd: {
    build(S) {
      S.aim(0, 36, 10);
      const g = new THREE.Group(); S.scene.add(g);
      const head = rbox(MW, 11.6, 24, 2.0, S.M.steel); head.position.set(0, 36.6, 2.2); g.add(head);
      const panel = new THREE.Group(); panel.position.set(0, 36.6, 14.35); panel.rotation.x = -.07; g.add(panel);
      const glassP = rbox(31.4, 6.6, .6, .3, S.M.blackGlass); glassP.position.y = 2.25; panel.add(glassP);
      const tex = displayTexture(null);
      const disp = new THREE.Mesh(new THREE.PlaneGeometry(30.4, 6.13), new THREE.MeshBasicMaterial({ map: tex, transparent: true, blending: THREE.AdditiveBlending, depthWrite: false }));
      disp.position.set(0, 2.25, .32); panel.add(disp);
      const strip = rbox(31.4, 4.0, .5, .25, S.M.steel); strip.position.set(0, -2.6, -.05); panel.add(strip);
      const big = knob(S, 1.45, 1.5); big.position.set(-1.5, -2.6, .2); panel.add(big);
      for (const x of [-12.6, -9.6, 5.5, 9.0, 12.2]) { const k = knob(S, .8, .8); k.position.set(x, -2.6, .2); panel.add(k); }
      const tower = rbox(MW, 20, 24, 1.8, S.M.steel); tower.position.set(0, 20.6, -6.5); g.add(tower);
      const ring = mesh(new THREE.TorusGeometry(1.75, .06, 8, 64), new THREE.MeshBasicMaterial({ color: AMBER, transparent: true, opacity: .7 }), false);
      ring.position.set(-1.5, -2.6, .3); panel.add(ring);
      const gl = glow(AMBER, 6, .5); gl.position.set(-1.5, -2.6, 1.6); panel.add(gl);
      // where the app writes "hd N": left part of the display
      S._hdAnchor = (dy = 0) => { const v = new THREE.Vector3(-11.4, 2.3 + dy, .35); panel.localToWorld(v); return v; };
      return (t) => {
        big.rotation.z = -.9 * Math.sin(t * TAU) - .3 * Math.sin(t * TAU * 3);
        ring.material.opacity = .35 + .35 * (.5 + .5 * Math.sin(t * TAU * 2));
        S.key.position.set(60 + 30 * Math.sin(t * TAU), 170, 120);
        S.look(78, -10, 4, -5, 35.5, 14);
      };
    },
    meta(S) {
      S.look(78, -10, 4, -5, 35.5, 14); S.camera.updateMatrixWorld();
      // centre of the "hd N" text, and its cap height (2 cm on the glass) as a fraction of the frame height
      const v = S._hdAnchor().project(S.camera), u = S._hdAnchor(1).project(S.camera), d = S._hdAnchor(-1).project(S.camera);
      return { x: (v.x + 1) / 2, y: (1 - v.y) / 2, h: Math.abs(u.y - d.y) / 2 };
    },
  },

  /* 7 · the water filter soaks: it bobs, bubbles rise */
  filter: {
    build(S) {
      S.aim(0, 6, 0);
      const bowl = smoothLathe([[0, 0], [7, 0], [11, 1.5], [13.4, 5], [14.2, 9.5], [13.7, 9.5], [12.9, 5.3], [10.6, 2.1], [6.8, .7], [0, .7]], S.M.glass, 50, 96); S.scene.add(bowl);
      const water = smoothLathe([[0, .7], [6.8, .7], [10.6, 2.1], [12.9, 5.3], [13.4, 7.6], [0, 7.6]], S.M.water, 40, 96); S.scene.add(water);
      const c = cartridge(S); S.scene.add(c.g);
      const bubbles = []; const bg = new THREE.SphereGeometry(.16, 12, 8);
      const bm = new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: .05, transmission: .5, thickness: .2, ior: 1.0, transparent: true, opacity: .9 });
      for (let i = 0; i < 30; i++) { const b = mesh(bg, bm, false); S.scene.add(b); bubbles.push({ b, x: (Math.random() - .5) * 8, z: (Math.random() - .5) * 3, ph: Math.random(), s: .6 + Math.random() * .9 }); }
      return (t) => {
        c.g.position.set(0, .9 + .25 * Math.sin(t * TAU), 0); c.g.rotation.set(.05 * Math.sin(t * TAU + 1), t * TAU * .1, .04 * Math.sin(t * TAU));
        for (const o of bubbles) { const k = (t * 2 + o.ph) % 1; o.b.position.set(o.x * .45 + Math.sign(o.x) * 2.7 + .3 * Math.sin(k * 9 + o.ph * 6), 1.5 + k * 6, o.z * 2); o.b.scale.setScalar(o.s * (k < .95 ? 1 : 0)); }
        S.look(118, -20 + 8 * Math.sin(t * TAU), 20, 0, 6.5, 0);
      };
    },
  },

  /* 8 · the date dial on the cartridge turns two months ahead */
  date: {
    fade: 10,
    build(S) {
      S.aim(0, 10, 0);
      const c = cartridge(S); S.scene.add(c.g);
      const ptr = new THREE.Group(); ptr.position.set(0, 10.65, 0); S.scene.add(ptr);
      const tip = mesh(new THREE.ConeGeometry(.28, .9, 3), S.M.amber, false); tip.rotation.set(-Math.PI / 2, 0, 0); tip.position.set(0, 0, -1.7); ptr.add(tip);
      const stem = rbox(.16, .08, 1.0, .03, S.M.amber); stem.position.set(0, 0, -1.0); ptr.add(stem);
      const gl = glow(AMBER, 3, .7); gl.position.set(0, .1, -1.8); ptr.add(gl);
      return (t) => {
        c.dial.rotation.z = -(TAU / 12) * 2 * seg(t, .2, .62);
        gl.material.opacity = .4 + .5 * seg(t, .6, .68);
        S.look(34, -12 + 5 * Math.sin(t * TAU), 52, 0, 8.6, 0);
      };
    },
  },

  /* 9 · fill the tank to MAX */
  tank: {
    fade: 12,
    build(S) {
      S.aim(0, 15, 0);
      const W = 17, D = 11, H = 27;
      const shell = rbox(W, H, D, 1.6, S.M.glassT); shell.position.y = H / 2 + 1.2; shell.castShadow = false; S.scene.add(shell);
      const foot = rbox(W + .4, 1.4, D + .4, .6, S.M.black); foot.position.y = .7; S.scene.add(foot);
      const lid = rbox(W + .4, 1.4, D + .4, .6, S.M.black); lid.position.y = H + 1.9; S.scene.add(lid);
      const maxY = H - 3;
      const line = rbox(6, .14, .05, .02, S.M.amber); line.position.set(-3, maxY, D / 2 + .05); S.scene.add(line);
      const label = new THREE.Mesh(new THREE.PlaneGeometry(4, 1.6), new THREE.MeshBasicMaterial({ map: canvasTex(256, 100, (g) => { g.fillStyle = '#E8B26A'; g.font = '700 64px "DM Sans"'; g.fillText('MAX', 8, 74); }), transparent: true, depthWrite: false }));
      label.position.set(2.4, maxY + .1, D / 2 + .06); S.scene.add(label);
      const water = rbox(W - 1.2, 1, D - 1.2, 1.0, S.M.water); water.castShadow = false; S.scene.add(water);
      const c = cartridge(S, false); c.g.scale.setScalar(.82); c.g.position.set(4.6, 1.3, -1.6); S.scene.add(c.g);
      const st = stream(S, .7, 1); st.position.x = -2; S.scene.add(st);
      return (t) => {
        const lv = lerp(3, maxY - 1.4, seg(t, .06, .74));
        water.scale.y = lv; water.position.y = 1.4 + lv / 2;
        const on = t > .04 && t < .76;
        st.visible = on; const top = 44; st.scale.y = top - (1.4 + lv); st.position.y = (top + 1.4 + lv) / 2;
        st.scale.x = st.scale.z = 1 - seg(t, .7, .76);
        S.look(115, -30 + 8 * Math.sin(t * TAU), 16, 0, 15.5, 0);
      };
    },
  },

  /* 10 · fill the hopper: beans pour in */
  beans: {
    build(S) {
      S.aim(0, 8, 0);
      const top = rbox(MW, 6, 30, 1.6, S.M.steel); top.position.set(4, -3 + 3, 0); S.scene.add(top);
      for (let i = 0; i < 6; i++) { const r = rbox(13, .55, .9, .27, S.M.chrome); r.position.set(12.8, 6.25, -11 + i * 3.4); S.scene.add(r); }
      const hop = new THREE.Group(); hop.position.set(-4.5, 6, 0); S.scene.add(hop);
      const collar = rbox(14.4, 1.2, 15.4, .5, S.M.black); collar.position.y = .6; hop.add(collar);
      const hb = rbox(14, 9.5, 15, 2.2, S.M.smoke); hb.position.y = 4.75; hb.castShadow = false; hop.add(hb);
      hop.add(beans(S, 300, .62, (i, p, e) => { p.set((Math.random() - .5) * 11.5, .6 + Math.random() * 5.4, (Math.random() - .5) * 12.5); e.set(Math.random() * 6, Math.random() * 6, Math.random() * 6); }));
      const N = 46, geo = beanGeometry();
      const fall = new THREE.InstancedMesh(geo, S.M.bean, N); fall.castShadow = true; S.scene.add(fall);
      const seeds = Array.from({ length: N }, (_, i) => ({ ph: i / N, x: (Math.random() - .5) * 3.2, z: (Math.random() - .5) * 3.2, r: [Math.random() * 6, Math.random() * 6, Math.random() * 6], w: 2 + Math.random() * 4 }));
      const m4 = new THREE.Matrix4(), q = new THREE.Quaternion(), e = new THREE.Euler(), sc = new THREE.Vector3(.62, .62, .62), p = new THREE.Vector3();
      return (t) => {
        seeds.forEach((s, i) => {
          const k = (t * 2 + s.ph) % 1;
          p.set(-4.5 + s.x * (1 + k * .6), 34 - k * k * 24, s.z * (1 + k * .6));
          e.set(s.r[0] + k * s.w, s.r[1] + k * s.w * .7, s.r[2]); q.setFromEuler(e);
          m4.compose(p, q, k > .97 ? new THREE.Vector3(0, 0, 0) : sc); fall.setMatrixAt(i, m4);
        });
        fall.instanceMatrix.needsUpdate = true;
        S.look(98, -26 + 8 * Math.sin(t * TAU), 24, -2, 12, 0);
      };
    },
  },

  /* 11 · lock the portafilter: up, then a turn from the dot to the lock */
  lock: {
    build(S) {
      const m = machine(S, { withPf: false, withCup: false, withJug: false }); S.scene.add(m.g); S.aim(-1.5, 26, 9);
      const gh = m.parts.gh;
      const pf = portafilter(S, { handleLen: 11 }); S.scene.add(pf.g);
      const gl = glow(AMBER, 3.2, 0); S.scene.add(gl);
      return (t) => {
        // 0–.25 rise · .3–.55 turn · hold · .78–.98 unlock and drop
        const up = seg(t, .02, .25) - seg(t, .86, .98), turn = seg(t, .3, .55) - seg(t, .78, .9);
        pf.g.position.set(-1.5, 27.35 - 7 * (1 - up), 9.2);
        pf.g.rotation.y = -.95 * (1 - turn);
        gh.arcMat.emissiveIntensity = 2.2 * turn; gh.lockMat.emissiveIntensity = 3 * seg(t, .5, .56) * (1 - seg(t, .78, .82));
        const lp = new THREE.Vector3(); gh.g.children.at(-1).getWorldPosition(lp); gl.position.copy(lp); gl.material.opacity = .9 * seg(t, .5, .56) * (1 - seg(t, .78, .82));
        S.look(84, -30 + 6 * Math.sin(t * TAU), 10, -1.5, 25.5, 9);
      };
    },
  },

  /* 12 · rinse: CLASSIC · M+, water from the spouts into a big jug */
  flush: {
    fade: 12,
    build(S) {
      const m = machine(S, { withCup: false, digits: null }); S.scene.add(m.g); S.aim(-1.5, 18, 9);
      m.parts.display.material.map = displayTexture(null, (g) => {
        g.fillStyle = '#E8B26A'; g.font = '700 54px "DM Sans"'; g.textAlign = 'center'; g.fillText('CLASSIC', 720, 172); g.fillText('M+', 1080, 172);
      });
      const jug = new THREE.Group(); jug.position.set(-1.5, 6.15, 9.6); m.g.add(jug);
      jug.add(smoothLathe([[0, 0], [4.4, 0], [4.8, .6], [5.0, 11], [4.75, 11], [4.55, .9], [0, .9]], S.M.glassT, 40, 72));
      const hnd = mesh(new THREE.TorusGeometry(2.6, .42, 12, 32, Math.PI), S.M.glassT); hnd.rotation.z = -Math.PI / 2; hnd.position.set(4.9, 6, 0); jug.add(hnd);
      const water = smoothLathe([[0, .9], [4.5, .9], [4.6, 1], [0, 1]], S.M.water, 6, 72); jug.add(water);
      const streams = [-1, 1].map((s) => { const st = stream(S, .26, 1); st.position.x = -1.5 + s * .65; S.scene.add(st); return st; });
      return (t) => {
        const lv = lerp(1, 8.6, seg(t, .12, .8)) * (1 - seg(t, .9, 1)) + seg(t, .9, 1);
        water.scale.y = lv; water.position.y = -(lv - 1) * .9;
        const on = seg(t, .08, .12) * (1 - seg(t, .8, .84));
        const topY = 27.35 - 5.1, bot = 6.15 + .9 * lv + .5;
        streams.forEach((st) => { st.visible = on > .01; st.scale.set(on, Math.max(.01, topY - bot), on); st.position.set(st.position.x, (topY + bot) / 2, 9.6); });
        S.look(150, -24 + 6 * Math.sin(t * TAU), 8, -1.5, 22, 6);
      };
    },
  },

  /* 13 · ready: an espresso with crema, steam rising */
  ready: {
    build(S) {
      S.aim(0, 3, 0);
      const saucer = smoothLathe([[0, 0], [5, 0], [6.6, .45], [7.6, 1.0], [7.5, 1.1], [6.4, .75], [3.2, .55], [0, .55]], S.M.ceramic, 40, 96); S.scene.add(saucer);
      const cup = smoothLathe([[0, .6], [2.2, .6], [2.6, .9], [3.6, 3], [3.9, 5.6], [3.95, 6.4], [3.7, 6.4], [3.6, 5.5], [3.3, 3], [2.3, 1.3], [0, 1.3]], S.M.ceramic, 50, 96); S.scene.add(cup);
      const hnd = mesh(new THREE.TorusGeometry(1.4, .38, 14, 40, Math.PI * 1.25), S.M.ceramic); hnd.rotation.set(0, 0, -Math.PI * .62); hnd.position.set(4.3, 3.9, 0); S.scene.add(hnd);
      const crema = canvasTex(512, 512, (g) => {
        const r = g.createRadialGradient(256, 256, 0, 256, 256, 256); r.addColorStop(0, '#d49a5c'); r.addColorStop(.55, '#b9773d'); r.addColorStop(.9, '#7a4119'); r.addColorStop(1, '#4b2510');
        g.fillStyle = r; g.fillRect(0, 0, 512, 512);
        for (let i = 0; i < 900; i++) { const a = Math.random() * TAU, d = Math.random() * 240; g.fillStyle = `rgba(${Math.random() < .5 ? '255,220,170' : '90,45,15'},${Math.random() * .25})`; g.beginPath(); g.arc(256 + Math.cos(a) * d, 256 + Math.sin(a) * d, Math.random() * 5 + 1, 0, TAU); g.fill(); }
      });
      const top = new THREE.Mesh(new THREE.CircleGeometry(3.62, 96), new THREE.MeshPhysicalMaterial({ map: crema, roughness: .35, clearcoat: .5, clearcoatRoughness: .3 }));
      top.rotation.x = -Math.PI / 2; top.position.y = 5.5; S.scene.add(top);
      const spoon = new THREE.Group(); spoon.position.set(-4.6, .9, 3.6); spoon.rotation.y = .9; S.scene.add(spoon);
      const bowl = smoothLathe([[0, 0], [.7, .15], [.95, .5]], S.M.chrome, 12, 32); bowl.scale.set(1, 1, 1.5); spoon.add(bowl);
      const stick = rbox(.36, .12, 5.2, .05, S.M.chrome); stick.position.set(0, .45, 3.3); stick.rotation.x = -.08; spoon.add(stick);
      S.scene.add(beans(S, 3, .62, (i, p, e) => { p.set(8 + i * 1.6, .45, -3 + i * 2.2); e.set(0, i * 1.7, 0); }));
      const light = S.theme === 'light';
      const steam = [0, 1, 2].map((i) => { const s = new THREE.Sprite(steamSprite(S, light)); s.scale.set(3.4, 7, 1); S.scene.add(s); return { s, ph: i / 3 }; });
      return (t) => {
        for (const o of steam) { const k = (t + o.ph) % 1; o.s.position.set(Math.sin(k * 4 + o.ph * 5) * .6, 6.4 + k * 5.5, 0); o.s.material.opacity = Math.sin(k * Math.PI) * (light ? .9 : .7); o.s.material.rotation = .2 * Math.sin(k * 6); }
        top.rotation.z = t * TAU * .02;
        S.look(48, -22 + 10 * Math.sin(t * TAU), 30, 0, 3.6, 0);
      };
    },
  },
};
