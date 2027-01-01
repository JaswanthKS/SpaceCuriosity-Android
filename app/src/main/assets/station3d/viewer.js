// The 3D station viewer. The app calls showStation(data) with what Station3d.sceneJson() builds:
// {station, select, credit, items: [{id, title, tag, lines, kind, port, model, module}]}. items[0] is the station itself.
// "station" is any body with a file in models/: a station, a telescope or a probe. "module" is one of its own parts.
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';

const $ = id => document.getElementById(id);
const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const SPIN_MS = 20_000; // the spin stops by itself, to save battery

// Metres in the model's axes: +X forward, +Y away from Earth, +Z starboard.
// at: the docking ring. out: the way the ship points. cam: where the camera looks from. roll: turns the ship about its axis.
const PORTS = {
  iss: {
    'harmony zenith': { at: [11.2, .35, 0], out: [0, 1, 0], cam: [.75, .5, .55], roll: 0 },
    'harmony forward': { at: [16.25, -5.55, 0], out: [1, 0, 0], cam: [.6, .4, .7], roll: 0 },
    'harmony nadir': { at: [11, -7.09, 0], out: [0, -1, 0], cam: [.8, -.25, .55], roll: 90 },
    'unity nadir': { at: [-5, -7.05, 0], out: [0, -1, 0], cam: [.6, -.4, .7], roll: 90 },
    'rassvet nadir': { at: [-11, -11.1, 0], out: [0, -1, 0], cam: [.55, -.25, .8], roll: 90 },
    'zvezda aft': { at: [-36.4, -4.15, 0], out: [-1, 0, 0], cam: [-.5, .45, .75], roll: 45 },
    'poisk zenith': { at: [-23.7, 1, 0], out: [0, 1, 0], cam: [-.6, .45, .65], roll: 90 },
    'prichal nadir': { at: [-23.7, -21.8, 0], out: [0, -1, 0], cam: [-.45, -.1, .9], roll: 90 },
  },
  tiangong: {
    'tianhe forward': { at: [1.95, 0, 0], out: [1, 0, 0], cam: [.75, .5, .45], roll: 90 },
    'tianhe nadir': { at: [0, -1.94, 0], out: [0, -1, 0], cam: [.75, -.3, .6], roll: 90 },
    'tianhe aft': { at: [-14.65, 0, 0], out: [-1, 0, 0], cam: [-.6, .5, .65], roll: 90 },
  },
};
const MODULES = {
  tiangong: {
    'tianhe': { at: [-8, 2, 0], cam: [-.5, .5, .7] },
    'wentian': { at: [0, 2, 9], cam: [.7, .45, .6] },
    'mengtian': { at: [0, 2, -9], cam: [.7, .45, -.6] },
  },
  // Measured on the NASA models after they are centred and scaled (see SCALED). from: the side the label's line comes from.
  webb: {
    'primary mirror': { at: [0, 5.6, 3.6], cam: [-.7, .35, 1], dist: 26 },
    'secondary mirror': { at: [-.2, 2, 16.5], cam: [-1, .35, .5], dist: 22 },
    'instruments': { at: [2.5, 2.6, .8], cam: [.8, .45, -.9], dist: 26 },
    'sunshield': { at: [-6.8, -4.3, 6.7], cam: [-1, .8, .6], dist: 46, from: 1 },
    'solar panels': { at: [-.5, -7.1, -8.9], cam: [.8, -.8, -.5], dist: 32, from: 1 },
    'momentum flap': { at: [-.1, -5, -19.1], cam: [-1, .1, -.7], dist: 26, from: 1 },
  },
  hubble: {
    'aperture door': { at: [.2, 20, .3], cam: [.8, .7, 1], dist: 32 },
    'antenna': { at: [-.6, 11.1, 5], cam: [-.4, .3, 1], dist: 28 },
    'solar panels': { at: [11, -1.6, -1.4], cam: [.8, .8, .6], dist: 38 },
    'instruments': { at: [5.7, -14, 3], cam: [1, .15, .7], dist: 32, from: 1 },
  },
  voyager: {
    'dish': { at: [-2.1, -5.8, -12.1], cam: [.7, .8, .6], dist: 24 },
    'golden record': { at: [2.2, -8.2, -10.3], cam: [1, .05, 0], dist: 11, from: 1 },
    'cameras': { at: [.1, -8.1, -18.9], cam: [.8, .2, -.7], dist: 16 },
    'power source': { at: [.5, -8.3, -.9], cam: [.9, .25, .6], dist: 18, from: 1 },
    'magnetometer boom': { at: [0, 4.8, 9.6], cam: [1, .3, .4], dist: 42 },
  },
};
// Every model but the two stations comes in its own units: centre it and make the longest side this long.
const STATIONS = new Set(['iss', 'tiangong']), LONGEST = 40;
const scaled = name => STATIONS.has(name) ? 0 : LONGEST;
// Where the camera sits for the whole station, on a wide and on a tall screen.
const VIEWS = {
  iss: { wide: [.8, .38, .62], tall: [.42, .5, .8] },
  tiangong: { wide: [.75, .5, .6], tall: [.4, .75, .75] },
  webb: { wide: [-1, .55, 1.1], tall: [-1, .55, 1.1] },
  hubble: { wide: [1, .5, 1.1], tall: [1, .5, 1.1] },
  voyager: { wide: [1, .45, .6], tall: [1, .5, 1] },
};
// The rest are seen from one side on every screen; models not listed here are seen from ANGLE.
const ANGLE = [1, .5, 1.1];
const ANGLES = {
  'ace': [0.5, 0.5, -1.1],
  'carruthers': [-1, 0.5, 1],
  'cassini': [0.4, 0.3, 1.2],
  'chandra': [0.3, 0.5, 1.2],
  'danuri': [-1, 0.5, 1],
  'europa-clipper': [-0.4, -0.5, 1],
  'juno': [0.5, 1, 0.8],
  'lro': [1, 0.5, -1],
  'lucy': [-0.8, 0.3, 1],
  'mars-express': [-1, 0.4, 0.5],
  'mro': [-1, 0.5, 1],
  'new-horizons': [-1, 0.6, 1],
  'orion': [-1, 0.9, 1],
  'parker': [1, 0.3, -1],
  'roman': [-1, 0.35, 1],
  'soho': [0.4, 0.3, 1.2],
  'swfo-l1': [-1, 0.5, 1],
};
// Long thin antennas would leave the body tiny, so those start closer; bulky ones a little further away.
const CLOSER = {
  'cargo-dragon': 0.82, 'carruthers': 0.8, 'cassini': 1.35, 'crew-dragon': 0.82, 'mars-express': 3.4, 'maven': 1.25,
  'mms': 2.8, 'orion': 1.6, 'parker': 0.95, 'starliner': 0.85, 'themis': 3.6, 'wind': 5,
};
const WINGED = new Set(['dream-chaser', 'haolong']); // wings, not solar panels: keep them level
const ICONS = {
  Crew: '<circle cx="12" cy="8" r="3"/><circle cx="5" cy="10" r="2"/><circle cx="19" cy="10" r="2"/><path d="M6 18c0-3.5 2.5-5 6-5s6 1.5 6 5zM1 17c0-2.5 1.5-3.8 4-3.8M23 17c0-2.5-1.5-3.8-4-3.8"/>',
  Cargo: '<path d="M4 4h16v4H4zM5.5 8v12h13V8M10 12h4"/>',
  Telescope: '<path d="M3 15l12-9 4 6-13 6zM12 14l-4 7M13 14l4 7M17 4l4 6"/>',
  Rover: '<path d="M4 9h14v4H4zM15 9V4h4M6 13l-1 3M12 13v3M18 13l1 3"/><circle cx="5" cy="18" r="2"/><circle cx="12" cy="18" r="2"/><circle cx="19" cy="18" r="2"/>',
  Helicopter: '<path d="M1 5h22M3 8h18M12 3v8M9 11h6v5H9zM9 16l-5 5M15 16l5 5"/>',
  Lander: '<path d="M7 5h10l2 8H5zM7 13l-4 7M17 13l4 7M1 20h4M19 20h4M10 13v3h4v-3"/>',
  Probe: '<path d="M4 8c2 7 9 10 15 6zM11 11l5-6M10 15l-3 6h6"/>',
  Station: '<path d="M9 9h6v6H9zM2 7h4v10H2zM18 7h4v10h-4zM6 12h3M15 12h3M12 9V5M12 15v4"/>',
};

const V = a => new THREE.Vector3(...a);
const SVG = 'http://www.w3.org/2000/svg';
let data = null, sent = '', items = [], sel = 0, live = null, labelsOn = true, turn = 0, opened = false;

// ---------------------------------------------------------------- cards

const cookie = (() => {
  let d = '';
  for (let i = 0; i <= 120; i++) {
    const a = i / 120 * Math.PI * 2, r = 46 + 3 * Math.cos(a * 10);
    d += (i ? 'L' : 'M') + (50 + r * Math.cos(a)).toFixed(1) + ' ' + (50 + r * Math.sin(a)).toFixed(1);
  }
  return d + 'Z';
})();
const icon = kind => `<svg width="52" height="52" viewBox="0 0 100 100"><path d="${cookie}" fill="#383838"/></svg>
  <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round">${ICONS[kind] || ICONS.Station}</svg>`;
function el(tag, cls, text) {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text != null) e.textContent = text;
  return e;
}
function drawCards() {
  $('cards').replaceChildren(...items.map((item, i) => {
    const card = el('button', 'card'), pic = el('span', 'ic'), text = el('span');
    card.dataset.i = i;
    pic.innerHTML = icon(item.kind);
    const drawn = !i || item.module || (item.model && PORTS[data.station]?.[(item.port || '').toLowerCase()]);
    const lines = drawn ? item.lines : [...item.lines, 'Not shown in 3D yet'];
    text.append(el('b', '', item.title), ...lines.map(line => el('small', '', line)));
    card.append(pic, text);
    return card;
  }));
  $('dots').replaceChildren(...items.map(() => el('i')));
  $('credit').textContent = data.credit;
  // With nothing but the spacecraft itself there is nothing to step through or label.
  $('steps').hidden = $('tags').hidden = items.length < 2;
}
function mark() {
  [...$('cards').children].forEach((c, i) => c.setAttribute('aria-current', i === sel));
  [...$('dots').children].forEach((c, i) => c.classList.toggle('on', i === sel));
  $('prev').disabled = sel === 0;
  $('next').disabled = sel === items.length - 1;
}
function scrollToCard(smooth) {
  const box = $('cards'), card = box.children[sel];
  if (card) box.scrollTo({ left: card.offsetLeft - (box.clientWidth - card.offsetWidth) / 2, behavior: smooth && !calm ? 'smooth' : 'auto' });
}
function pick(i, scroll = true) {
  sel = Math.max(0, Math.min(items.length - 1, i));
  mark();
  if (scroll) scrollToCard(true);
  go(false);
}
$('cards').onclick = e => { const c = e.target.closest('.card'); if (c) pick(+c.dataset.i); };
$('prev').onclick = () => pick(sel - 1);
$('next').onclick = () => pick(sel + 1);
let settle;
$('cards').addEventListener('scroll', () => {
  clearTimeout(settle);
  settle = setTimeout(() => {
    const box = $('cards'), mid = box.scrollLeft + box.clientWidth / 2;
    let near = 0, best = Infinity;
    [...box.children].forEach((c, i) => {
      const d = Math.abs(c.offsetLeft + c.offsetWidth / 2 - mid);
      if (d < best) { best = d; near = i; }
    });
    if (near !== sel) pick(near, false);
  }, 140);
});

// ---------------------------------------------------------------- scene

const canvas = $('c'), view = canvas.parentElement;
let gl;
try {
  gl = new THREE.WebGLRenderer({ canvas, antialias: true, powerPreference: 'high-performance' });
} catch (e) {
  window.viewerFailed("This phone can't show the 3D view.");
  throw e;
}
gl.setPixelRatio(Math.min(devicePixelRatio, 2));
gl.toneMapping = THREE.ACESFilmicToneMapping;
gl.toneMappingExposure = 1.05;
const scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(38, 1, .5, 3000);
scene.environment = new THREE.PMREMGenerator(gl).fromScene(new RoomEnvironment(), .04).texture;
scene.environmentIntensity = .35;
const sun = new THREE.DirectionalLight(0xffffff, 3.2);
sun.position.set(60, 90, 70);
const earthshine = new THREE.DirectionalLight(0xbfd4ff, .9);
earthshine.position.set(-20, -80, 30);
scene.add(sun, earthshine);
{
  const p = [];
  for (let i = 0; i < 900; i++) {
    const v = new THREE.Vector3().randomDirection().multiplyScalar(1500);
    p.push(v.x, v.y, v.z);
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.Float32BufferAttribute(p, 3));
  scene.add(new THREE.Points(g, new THREE.PointsMaterial({ color: 0x9a9a9a, size: 1.6, sizeAttenuation: false })));
}
const ctl = new OrbitControls(cam, canvas);
ctl.enableDamping = true;
ctl.dampingFactor = .08;
ctl.enablePan = false;
ctl.minDistance = 7;
ctl.maxDistance = 420;
ctl.autoRotateSpeed = .5;

// Each file is read once and kept while the screen is open.
const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder), files = new Map();
function model(name) {
  if (!files.has(name)) {
    const file = loader.loadAsync(`models/${name}.glb`).then(g => g.scene);
    file.catch(() => files.delete(name));
    files.set(name, file);
  }
  return files.get(name);
}
/** One thing that can be dimmed, with its own copy of the materials. */
function part(object) {
  const mats = [];
  object?.traverse(m => {
    if (!m.isMesh) return;
    m.material = Array.isArray(m.material) ? m.material.map(x => x.clone()) : m.material.clone();
    for (const mat of [m.material].flat()) mats.push({ mat, color: mat.color.clone() });
  });
  return { mats, k: 1, to: 1 };
}
async function build(d) {
  const [body, ...ships] = await Promise.all([
    model(d.station),
    ...d.items.slice(1).map(it => it.model ? model(it.model).catch(() => null) : null),
  ]);
  const group = new THREE.Group(), station = body.clone(true), parts = [part(station)], size = scaled(d.station);
  if (size) {
    const box = new THREE.Box3().setFromObject(station), span = box.getSize(new THREE.Vector3()), holder = new THREE.Group();
    station.position.sub(box.getCenter(new THREE.Vector3()));
    holder.add(station);
    holder.scale.setScalar(size / Math.max(span.x, span.y, span.z));
    group.add(holder);
  } else {
    group.add(station);
  }
  d.items.slice(1).forEach((it, i) => {
    const port = PORTS[d.station]?.[(it.port || '').toLowerCase()], module = MODULES[d.station]?.[(it.module || '').toLowerCase()];
    if (module) {
      const at = V(module.at);
      parts.push({
        ...part(null), b: at, a: at.clone().setY(at.y + (module.from ? 2 : -2)), mid: size ? at : at.clone().setY(0),
        cam: V(module.cam).normalize(), dist: module.dist || 34, spot: !!size,
      });
    } else if (port) {
      const at = V(port.at), out = V(port.out), p = part(null);
      let length = 0;
      if (ships[i]) {
        const holder = new THREE.Group(), ship = ships[i].clone(true);
        length = new THREE.Box3().setFromObject(ship).max.x;
        holder.add(ship);
        holder.position.copy(at);
        const roll = (WINGED.has(it.model) ? 0 : port.roll) * Math.PI / 180;
        holder.quaternion.setFromUnitVectors(new THREE.Vector3(1, 0, 0), out)
          .premultiply(new THREE.Quaternion().setFromAxisAngle(out, roll));
        group.add(holder);
        Object.assign(p, part(holder));
      }
      p.ship = length > 0;
      p.a = at;
      p.b = at.clone().addScaledVector(out, length);
      p.mid = at.clone().addScaledVector(out, length * .45);
      p.cam = V(port.cam).normalize();
      p.dist = Math.max(25, length * 3.4);
      parts.push(p);
    } else {
      parts.push(null); // a port this version doesn't know: the card stays, nothing is drawn
    }
  });
  return {
    group, parts, box: new THREE.Box3().setFromObject(group),
    wide: V(VIEWS[d.station]?.wide || ANGLES[d.station] || ANGLE).normalize(),
    tall: V(VIEWS[d.station]?.tall || ANGLES[d.station] || ANGLE).normalize(),
  };
}
/** Frees a telescope or probe that is no longer shown, so looking at many of them doesn't fill the phone's memory. */
function forget(name) {
  const file = files.get(name);
  files.delete(name);
  file?.then(scene => scene.traverse(m => {
    m.geometry?.dispose();
    for (const mat of [m.material].flat()) for (const value of Object.values(mat || {})) if (value?.isTexture) value.dispose();
  }), () => {});
}
function drop(built) {
  scene.remove(built.group);
  built.parts.forEach(p => p?.mats.forEach(m => m.mat.dispose()));
}

// ---------------------------------------------------------------- camera

let W = 1, H = 1, fly = null, dirty = true, raf = 0, last = 0, spinUntil = 0;
const kick = () => { raf ||= requestAnimationFrame(tick); };

/** The nearest distance that keeps the whole station in frame. */
function fit(dir, box) {
  const c = box.getCenter(new THREE.Vector3()), x = new THREE.Vector3(0, 1, 0).cross(dir).normalize(), y = dir.clone().cross(x);
  const t = Math.tan(cam.fov * Math.PI / 360);
  let d = 0;
  for (let i = 0; i < 8; i++) {
    const p = new THREE.Vector3(i & 1 ? box.max.x : box.min.x, i & 2 ? box.max.y : box.min.y, i & 4 ? box.max.z : box.min.z).sub(c);
    d = Math.max(d, p.dot(dir) + Math.abs(p.dot(x)) / (t * cam.aspect), p.dot(dir) + Math.abs(p.dot(y)) / t);
  }
  return { c, d: d * (cam.aspect < 1 ? .86 : .9) };
}
function go(jump) {
  if (!live) return;
  const focus = sel ? live.parts[sel] : null;
  let target, from;
  if (focus) {
    target = focus.mid;
    from = target.clone().addScaledVector(focus.cam, focus.dist * Math.max(1, .95 / cam.aspect));
  } else {
    const dir = cam.aspect < 1 ? live.tall : live.wide, f = fit(dir, live.box);
    target = f.c;
    from = f.c.clone().addScaledVector(dir, f.d / (CLOSER[data.station] || 1));
  }
  live.parts.forEach((p, i) => { if (p) p.to = !focus?.ship || i === sel ? 1 : i ? .45 : .32; });
  if (sel) spin(false);
  if (jump || calm) {
    ctl.target.copy(target);
    cam.position.copy(from);
    fly = null;
  } else {
    fly = {
      t0: ctl.target.clone(), t1: target.clone(), at: performance.now(),
      s0: new THREE.Spherical().setFromVector3(cam.position.clone().sub(ctl.target)),
      s1: new THREE.Spherical().setFromVector3(from.sub(target)),
    };
    const q = fly.s1.theta - fly.s0.theta;
    fly.s1.theta = fly.s0.theta + Math.atan2(Math.sin(q), Math.cos(q)); // the short way round
  }
  dirty = true;
  kick();
}
function spin(on) {
  ctl.autoRotate = on;
  spinUntil = performance.now() + SPIN_MS;
  $('spin').setAttribute('aria-pressed', on);
  kick();
}
function resize() {
  if (!view.clientWidth || !view.clientHeight) return;
  W = view.clientWidth;
  H = view.clientHeight;
  gl.setSize(W, H, false);
  cam.aspect = W / H;
  cam.updateProjectionMatrix();
  dirty = true;
  if (live && !fly) go(true);
  kick();
}
/** Draws only while something moves. */
function tick(now) {
  raf = 0;
  const dt = Math.min(.05, (now - last) / 1000 || .016);
  last = now;
  if (!live) return;
  let more = false;
  if (fly) {
    const u = Math.min(1, Math.max(0, now - fly.at) / 1100), e = u < .5 ? 4 * u ** 3 : 1 - (-2 * u + 2) ** 3 / 2, mix = THREE.MathUtils.lerp;
    ctl.target.lerpVectors(fly.t0, fly.t1, e);
    cam.position.setFromSpherical(new THREE.Spherical(
      mix(fly.s0.radius, fly.s1.radius, e), mix(fly.s0.phi, fly.s1.phi, e), mix(fly.s0.theta, fly.s1.theta, e),
    )).add(ctl.target);
    if (u >= 1) fly = null;
    more = dirty = true;
  }
  for (const p of live.parts) {
    if (!p || p.k === p.to) continue;
    p.k = calm || Math.abs(p.k - p.to) < .01 ? p.to : p.k + (p.to - p.k) * Math.min(1, dt * 6);
    for (const m of p.mats) m.mat.color.copy(m.color).multiplyScalar(p.k);
    more = dirty = true;
  }
  if (ctl.autoRotate && now > spinUntil) spin(false);
  if (ctl.update(dt) || ctl.autoRotate) more = dirty = true;
  if (dirty) {
    gl.render(scene, cam);
    drawLabels();
    dirty = sliding; // a label still on its way needs another frame
    if (sliding) more = true;
  }
  if (more) kick();
}
ctl.addEventListener('change', () => { dirty = true; kick(); });
ctl.addEventListener('start', () => { fly = null; spin(false); });

// ---------------------------------------------------------------- labels and taps

const px = v => { const p = v.clone().project(cam); return { x: (p.x + 1) / 2 * W, y: (1 - p.y) / 2 * H, ok: p.z < 1 }; };
let tags = [], portTag, portSpot = {}, sliding = false;
/**
 * Moves a label's place beside its point a little each frame, so a change of side slides instead of jumping.
 * spot remembers the place between frames; x and y are where the label should end up.
 */
function ease(spot, p, x, y) {
  const dx = x - p.x, dy = y - p.y;
  if (calm || spot.dx == null) { spot.dx = dx; spot.dy = dy; } else {
    spot.dx += (dx - spot.dx) * .2;
    spot.dy += (dy - spot.dy) * .2;
    if (Math.hypot(dx - spot.dx, dy - spot.dy) < .5) { spot.dx = dx; spot.dy = dy; } else sliding = true;
  }
  return { x: p.x + spot.dx, y: p.y + spot.dy };
}
function makeLabels() {
  portTag = el('span', 'lb');
  portSpot = {};
  portTag.hidden = true;
  tags = items.map((item, i) => ({ i, e: el('button', 'lb', item.tag), spot: {} })).filter(t => t.i && live.parts[t.i]);
  $('labels').replaceChildren(...tags.map(t => t.e), portTag);
  tags.forEach(t => { t.e.dataset.i = t.i; t.w = t.e.offsetWidth; });
}
$('labels').onclick = e => { const b = e.target.closest('button'); if (b) pick(+b.dataset.i); };
function drawLabels() {
  const marks = [], placed = [];
  sliding = false;
  const line = (x1, y1, x2, y2, r) => {
    const path = document.createElementNS(SVG, 'path'), dot = document.createElementNS(SVG, 'circle');
    path.setAttribute('d', `M${x1.toFixed(1)} ${y1.toFixed(1)}L${x2.toFixed(1)} ${y2.toFixed(1)}`);
    path.setAttribute('stroke', '#ddd');
    dot.setAttribute('cx', x2.toFixed(1));
    dot.setAttribute('cy', y2.toFixed(1));
    dot.setAttribute('r', r);
    dot.setAttribute('fill', '#fff');
    marks.push(path, dot);
  };
  for (const t of tags.map(t => ({ ...t, p: px(live.parts[t.i].b) })).sort((a, b) => a.p.y - b.p.y)) {
    const { p, w, spot } = t, part = live.parts[t.i];
    // A part on the far side of a telescope has no label: its line would point through the model.
    const faces = !part.spot || part.cam.dot(cam.position.clone().sub(ctl.target)) > 0;
    const shown = labelsOn && !sel && faces && p.ok && p.x > -20 && p.x < W + 20 && p.y > -20 && p.y < H + 20;
    let best = null, cost = Infinity;
    if (shown) {
      // Above or below changes only when the ship clearly points the other way.
      const lean = px(part.a).y - p.y;
      if (spot.up == null || Math.abs(lean) > 14) spot.up = lean > 2;
      const x0 = p.x - w / 2, y0 = p.y + (spot.up ? -86 : 58);
      for (const dx of [0, -.6, .6, -1.1, 1.1]) for (const dy of [0, -38, 38, -76, 76, -114, 114]) {
        const x = Math.max(8, Math.min(W - w - 8, x0 + dx * w)), y = Math.max(6, Math.min(H - 38, y0 + dy));
        if (y < 62 && x + w > W - 170) continue; // the buttons
        if (placed.some(r => x < r.x + r.w + 6 && x + w + 6 > r.x && y < r.y + 38 && y + 38 > r.y)) continue;
        // The place it already has wins unless another is clearly better.
        const c = Math.abs(x - x0) + Math.abs(y - y0) - (spot.pick === dx + ',' + dy ? 45 : 0);
        if (c < cost) { cost = c; best = { x, y, w, pick: dx + ',' + dy }; }
      }
    }
    t.e.style.display = best ? '' : 'none';
    if (!best) { t.spot.dx = null; continue; }
    placed.push({ ...best });
    spot.pick = best.pick;
    Object.assign(best, ease(spot, p, best.x, best.y));
    t.e.style.transform = `translate(${best.x.toFixed(1)}px,${best.y.toFixed(1)}px)`;
    line(Math.max(best.x + 12, Math.min(best.x + w - 12, p.x)), best.y + (best.y + 16 < p.y ? 32 : 0), p.x, p.y, 3);
  }
  const focus = sel ? live.parts[sel] : null, port = items[sel]?.port ? items[sel].port + ' port' : focus?.spot && items[sel].tag;
  portTag.hidden = !(labelsOn && focus && port);
  if (!portTag.hidden) {
    portTag.textContent = port;
    const p = px(focus.spot ? focus.b : focus.a), w = portTag.offsetWidth;
    if (portSpot.of !== sel) portSpot = { of: sel, left: p.x > W / 2 };
    // It stays on its side until there is no room there. The port sits mid-screen, so "nearest side" would flicker.
    if (portSpot.left ? p.x - w - 46 < 8 && p.x + w + 46 < W - 8 : p.x + w + 46 > W - 8 && p.x - w - 46 > 8) portSpot.left = !portSpot.left;
    const { x, y } = ease(portSpot, p,
      portSpot.left ? Math.max(8, p.x - w - 46) : Math.min(W - w - 8, p.x + 46), Math.max(62, Math.min(H - 40, p.y - 16)));
    portTag.style.transform = `translate(${x}px,${y}px)`;
    line(x + w / 2 < p.x ? x + w : x, y + 16, p.x, p.y, 4);
  }
  $('lines').replaceChildren(...marks);
}
// Tapping a ship picks the nearest one within a finger's width.
let down;
canvas.addEventListener('pointerdown', e => { down = [e.clientX, e.clientY]; });
canvas.addEventListener('pointerup', e => {
  if (!live || !down || Math.hypot(e.clientX - down[0], e.clientY - down[1]) > 8) return;
  const r = canvas.getBoundingClientRect(), x = e.clientX - r.left, y = e.clientY - r.top;
  let near = 30, hit = 0;
  live.parts.forEach((part, i) => {
    if (!i || !part || part.spot && part.cam.dot(cam.position.clone().sub(ctl.target)) <= 0) return;
    const p = px(part.a), q = px(part.b), vx = q.x - p.x, vy = q.y - p.y;
    if (!p.ok) return;
    const t = Math.max(0, Math.min(1, ((x - p.x) * vx + (y - p.y) * vy) / (vx * vx + vy * vy || 1)));
    const d = Math.hypot(p.x + vx * t - x, p.y + vy * t - y);
    if (d < near) { near = d; hit = i; }
  });
  if (hit && hit !== sel) pick(hit);
});
$('spin').onclick = () => { fly = null; spin(!ctl.autoRotate); };
$('tags').onclick = () => {
  labelsOn = !labelsOn;
  $('tags').setAttribute('aria-pressed', labelsOn);
  dirty = true;
  kick();
};
$('home').onclick = () => pick(sel);
canvas.addEventListener('webglcontextlost', e => {
  e.preventDefault();
  window.viewerFailed('The phone paused the 3D view. Go back and open it again.');
});

// ---------------------------------------------------------------- the app's side

/** Shows a station, or new docking data for the one on screen. Keeps the view when the station is the same. */
window.showStation = async d => {
  const text = JSON.stringify(d);
  if (text === sent) return;
  sent = text;
  const me = ++turn, same = live && data?.station === d.station, kept = same ? items[sel]?.id : opened ? null : d.select;
  if (!same) {
    $('msg').textContent = 'Loading ' + d.items[0].title;
    $('track').hidden = false;
    $('load').classList.remove('off');
    if (live) { drop(live); live = null; if (scaled(data.station)) forget(data.station); $('labels').replaceChildren(); $('lines').replaceChildren(); }
    data = d;
    items = d.items;
    sel = 0;
    drawCards();
    mark();
  }
  try {
    const next = await build(d);
    if (me !== turn) { drop(next); return; }
    if (live) drop(live);
    live = next;
    opened = true;
    data = d;
    items = d.items;
    sel = Math.max(0, items.findIndex(it => it.id === kept));
    drawCards();
    mark();
    scrollToCard(false);
    scene.add(live.group);
    makeLabels();
    if (same) { go(false); } else { fly = null; resize(); go(true); if (!sel && !calm) spin(true); }
    $('load').classList.add('off');
  } catch (e) {
    console.error(e);
    sent = '';
    if (me === turn) window.viewerFailed("The 3D station couldn't open. Go back and try again.");
  }
};
new ResizeObserver(resize).observe(view);
if (window.stationData) window.showStation(window.stationData);
