// 63 collectible creatures, built from shared parts so they all feel like one family (and like Moss).
const { f, ell, rr, poly, fill, line } = require('./geo');

const POWERS = {
  solar: { c1: '#FFB020', c2: '#E0541B' },
  wind: { c1: '#7FD6F0', c2: '#2F9BD1' },
  hydro: { c1: '#4F8DFF', c2: '#1C3FB8' },
  terra: { c1: '#D39A63', c2: '#7A4B2A' },
  flora: { c1: '#5CD66E', c2: '#14803C' },
  volt: { c1: '#FFE03D', c2: '#9B3DF0' },
  lunar: { c1: '#9D8CFF', c2: '#2B2A7A' },
};

// id: [body, ears, tail, extra, eyes]
const SPEC = {
  sol1: ['bird', 'crest', 'none', 'none', 'big'], sol2: ['round', 'none', 'none', 'rays', 'dot'],
  sol3: ['egg', 'leaves', 'none', 'none', 'big'], sol4: ['round', 'none', 'none', 'petals', 'big'],
  sol5: ['squat', 'none', 'lizard', 'spikes', 'dot'], sol6: ['round', 'round', 'fluff', 'mane', 'big'],
  sol7: ['egg', 'cat', 'lizard', 'wings', 'dot'], sol8: ['bird', 'crest', 'flame', 'wings', 'big'],
  sol9: ['round', 'none', 'none', 'halo', 'star'],
  win1: ['egg', 'none', 'curl', 'none', 'dot'], win2: ['round', 'none', 'none', 'puffs', 'big'],
  win3: ['bird', 'none', 'curl', 'wings', 'dot'], win4: ['bird', 'crest', 'fluff', 'wings', 'big'],
  win5: ['bird', 'horns', 'fluff', 'wings', 'dot'], win6: ['egg', 'none', 'none', 'cape', 'big'],
  win7: ['cloud', 'none', 'none', 'none', 'sleepy'], win8: ['round', 'none', 'curl', 'stars', 'big'],
  win9: ['fish', 'horns', 'fish', 'wings', 'star'],
  hyd1: ['egg', 'none', 'none', 'none', 'big'], hyd2: ['squat', 'round', 'none', 'none', 'big'],
  hyd3: ['fish', 'none', 'fish', 'none', 'dot'], hyd4: ['round', 'none', 'none', 'cape', 'big'],
  hyd5: ['fish', 'crest', 'fish', 'none', 'big'], hyd6: ['squat', 'none', 'none', 'shell', 'sleepy'],
  hyd7: ['bird', 'none', 'fluff', 'wings', 'big'], hyd8: ['egg', 'none', 'curl', 'arms', 'big'],
  hyd9: ['fish', 'none', 'fish', 'halo', 'star'],
  ter1: ['squat', 'none', 'none', 'spikes', 'sleepy'], ter2: ['round', 'round', 'none', 'none', 'dot'],
  ter3: ['squat', 'round', 'none', 'none', 'dot'], ter4: ['egg', 'none', 'none', 'petals', 'big'],
  ter5: ['round', 'horns', 'fluff', 'none', 'big'], ter6: ['gem', 'none', 'none', 'none', 'sleepy'],
  ter7: ['round', 'round', 'fluff', 'none', 'sleepy'], ter8: ['squat', 'horns', 'none', 'spikes', 'dot'],
  ter9: ['squat', 'horns', 'flame', 'halo', 'star'],
  flo1: ['plant', 'leaves', 'none', 'none', 'big'], flo2: ['mush', 'none', 'none', 'none', 'big'],
  flo3: ['egg', 'leaves', 'none', 'none', 'dot'], flo4: ['plant', 'leaves', 'leaf', 'none', 'dot'],
  flo5: ['round', 'none', 'none', 'halo', 'sleepy'], flo6: ['squat', 'none', 'none', 'spikes', 'big'],
  flo7: ['bug', 'none', 'none', 'wings', 'big'], flo8: ['plant', 'leaves', 'none', 'petals', 'sleepy'],
  flo9: ['plant', 'leaves', 'leaf', 'halo', 'star'],
  vol1: ['round', 'cat', 'bolt', 'none', 'big'], vol2: ['cloud', 'round', 'none', 'none', 'dot'],
  vol3: ['egg', 'none', 'bolt', 'none', 'big'], vol4: ['egg', 'none', 'none', 'rays', 'big'],
  vol5: ['round', 'antlers', 'bolt', 'none', 'big'], vol6: ['round', 'cat', 'bolt', 'none', 'dot'],
  vol7: ['round', 'cat', 'fluff', 'none', 'big'], vol8: ['squat', 'cat', 'bolt', 'stripes', 'dot'],
  vol9: ['cloud', 'horns', 'bolt', 'halo', 'star'],
  lun1: ['bug', 'none', 'none', 'wings', 'big'], lun2: ['round', 'none', 'none', 'stars', 'big'],
  lun3: ['bug', 'cat', 'none', 'wings', 'sleepy'], lun4: ['egg', 'none', 'flame', 'none', 'big'],
  lun5: ['egg', 'long', 'fluff', 'none', 'big'], lun6: ['bird', 'crest', 'none', 'wings', 'big'],
  lun7: ['round', 'none', 'flame', 'stars', 'dot'], lun8: ['cloud', 'none', 'none', 'stars', 'star'],
  lun9: ['round', 'none', 'none', 'halo', 'sleepy'],
};
const RARITY = { sol: 0, win: 0, hyd: 0, ter: 0, flo: 0, vol: 0, lun: 0 };
const PREFIX = { sol: 'solar', win: 'wind', hyd: 'hydro', ter: 'terra', flo: 'flora', vol: 'volt', lun: 'lunar' };
const rarityOf = (n) => (n <= 4 ? 'common' : n <= 7 ? 'rare' : n === 8 ? 'epic' : 'mythic');

function hex2(h) { return [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16)); }
function mix(a, b, t) {
  const A = hex2(a), B = hex2(b);
  return '#' + A.map((v, i) => Math.round(v + (B[i] - v) * t).toString(16).padStart(2, '0')).join('');
}
const light = (h, t = 0.35) => mix(h, '#FFFFFF', t);
const dark = (h, t = 0.25) => mix(h, '#000000', t);

// Body boxes: l,r = left/right extents, t = top, b = bottom, fy = face centre y
const BODY = {
  round: { l: 40, r: 160, t: 70, b: 184, fy: 120 },
  egg: { l: 50, r: 150, t: 56, b: 184, fy: 112 },
  squat: { l: 34, r: 166, t: 92, b: 184, fy: 128 },
  bird: { l: 44, r: 156, t: 76, b: 182, fy: 120 },
  fish: { l: 38, r: 150, t: 80, b: 178, fy: 126 },
  bug: { l: 48, r: 152, t: 84, b: 180, fy: 126 },
  plant: { l: 44, r: 156, t: 78, b: 182, fy: 124 },
  mush: { l: 46, r: 154, t: 64, b: 184, fy: 140 },
  cloud: { l: 34, r: 166, t: 80, b: 178, fy: 128 },
  gem: { l: 46, r: 154, t: 62, b: 184, fy: 124 },
};

function bodyLayers(kind, c1, c2) {
  const L = [], B = BODY[kind], lt = light(c1, 0.45), dk = dark(c1, 0.2), cx = 100;
  const belly = (x, y, rx, ry) => fill(ell(x, y, rx, ry), light(c1, 0.6));
  switch (kind) {
    case 'round': L.push(fill(ell(cx, 127, 60, 57), c1), belly(cx, 150, 36, 28), fill(ell(76, 92, 22, 10, -20), '#FFFFFF', 0.2)); break;
    case 'egg': L.push(fill(ell(cx, 122, 50, 64), c1), belly(cx, 150, 32, 30), fill(ell(82, 82, 14, 20, -20), '#FFFFFF', 0.2)); break;
    case 'squat': L.push(fill(ell(cx, 138, 67, 47), c1), belly(cx, 156, 42, 24), fill(ell(72, 112, 22, 9, -16), '#FFFFFF', 0.2)); break;
    case 'bird': L.push(fill(ell(cx, 128, 56, 54), c1), belly(cx, 150, 34, 28), fill('M92 128L108 128L100 142Z', '#FFB300'), fill(ell(76, 94, 18, 8, -20), '#FFFFFF', 0.2)); break;
    case 'fish': L.push(fill(ell(94, 128, 58, 48), c1), belly(90, 148, 34, 22), fill(ell(70, 102, 18, 8, -20), '#FFFFFF', 0.2)); break;
    case 'bug': L.push(fill(ell(cx, 132, 52, 50), c1), fill(ell(cx, 100, 40, 36), light(c1, 0.12)), line('M60 140Q100 152 140 140M64 158Q100 170 136 158', dk, 4, 0.5)); break;
    case 'plant': L.push(fill(ell(70, 118, 34, 34), c1), fill(ell(130, 118, 34, 34), c1), fill(ell(100, 108, 40, 38), light(c1, 0.1)), fill(ell(100, 148, 54, 38), c1), fill(ell(100, 158, 40, 20), light(c1, 0.4))); break;
    case 'mush': L.push(fill(rr(70, 120, 60, 64, 26), light('#F5E6C8', 0)), fill(ell(100, 108, 56, 44), c2), fill(ell(76, 96, 9, 9), '#FFFFFF', 0.85), fill(ell(112, 86, 7, 7), '#FFFFFF', 0.85), fill(ell(130, 104, 8, 8), '#FFFFFF', 0.85)); break;
    case 'cloud': L.push(fill(ell(60, 138, 32, 30), c1), fill(ell(140, 138, 32, 30), c1), fill(ell(78, 112, 34, 34), c1), fill(ell(124, 112, 34, 34), c1), fill(ell(100, 140, 56, 36), c1), belly(100, 150, 34, 14)); break;
    case 'gem': L.push(fill(poly(100, 62, 150, 104, 134, 182, 66, 182, 50, 104), c1), fill(poly(100, 62, 50, 104, 100, 118), light(c1, 0.4)), fill(poly(100, 62, 150, 104, 100, 118), light(c1, 0.15)), fill(poly(50, 104, 66, 182, 100, 118), dark(c1, 0.05)), fill(poly(150, 104, 134, 182, 100, 118), dark(c1, 0.25))); break;
  }
  return L;
}

function earLayers(kind, B, c1, c2) {
  const dk = dark(c1, 0.15), inner = light(c1, 0.6);
  const t = B.t, l = B.l, r = B.r;
  switch (kind) {
    case 'cat': return [fill(poly(l + 10, t + 24, l + 6, t - 18, l + 44, t + 6), dk), fill(poly(r - 10, t + 24, r - 6, t - 18, r - 44, t + 6), dk), fill(poly(l + 16, t + 14, l + 14, t - 6, l + 32, t + 6), inner), fill(poly(r - 16, t + 14, r - 14, t - 6, r - 32, t + 6), inner)];
    case 'round': return [fill(ell(l + 18, t + 12, 17, 17), dk), fill(ell(r - 18, t + 12, 17, 17), dk), fill(ell(l + 18, t + 13, 9, 9), inner), fill(ell(r - 18, t + 13, 9, 9), inner)];
    case 'long': return [fill(ell(78, t - 22, 12, 34, -8), dk), fill(ell(122, t - 22, 12, 34, 8), dk), fill(ell(78, t - 20, 6, 24, -8), inner), fill(ell(122, t - 20, 6, 24, 8), inner)];
    case 'horns': return [fill(poly(l + 26, t + 16, l + 22, t - 22, l + 50, t + 8), '#FFF3D6'), fill(poly(r - 26, t + 16, r - 22, t - 22, r - 50, t + 8), '#FFF3D6'), fill(poly(l + 26, t + 16, l + 22, t - 22, l + 32, t - 4), '#E8D4A8'), fill(poly(r - 26, t + 16, r - 22, t - 22, r - 32, t - 4), '#E8D4A8')];
    case 'antlers': return [line(`M${l + 34} ${t + 8}Q${l + 18} ${t - 14} ${l + 24} ${t - 34}M${l + 26} ${t - 8}Q${l + 12} ${t - 14} ${l + 8} ${t - 26}M${r - 34} ${t + 8}Q${r - 18} ${t - 14} ${r - 24} ${t - 34}M${r - 26} ${t - 8}Q${r - 12} ${t - 14} ${r - 8} ${t - 26}`, '#B98A56', 6)];
    case 'crest': return [fill(ell(100, t - 8, 7, 22), c2), fill(ell(86, t - 2, 6, 18, -24), light(c2, 0.2)), fill(ell(114, t - 2, 6, 18, 24), light(c2, 0.2))];
    case 'leaves': return [fill(ell(86, t - 4, 9, 22, -38), '#4FBF5A'), fill(ell(114, t - 4, 9, 22, 38), '#2F9A44'), line(`M100 ${t + 6}L100 ${t - 8}`, '#2F9A44', 4)];
    default: return [];
  }
}

function tailLayers(kind, B, c1, c2) {
  const r = B.r, b = B.b;
  switch (kind) {
    case 'fluff': return [fill(ell(r + 6, b - 40, 26, 20, -30), light(c1, 0.25)), fill(ell(r + 10, b - 44, 12, 9, -30), '#FFFFFF', 0.4)];
    case 'lizard': return [fill(`M${r - 6} ${b - 22}C${r + 30} ${b - 20} ${r + 44} ${b - 50} ${r + 30} ${b - 74}C${r + 40} ${b - 48} ${r + 20} ${b - 36} ${r - 6} ${b - 40}Z`, dark(c1, 0.12))];
    case 'fish': return [fill(poly(r - 20, b - 54, r + 30, b - 92, r + 22, b - 54, r + 32, b - 16), c2), fill(poly(r - 20, b - 54, r + 16, b - 80, r + 12, b - 54), light(c2, 0.2))];
    case 'flame': return [fill(`M${r - 4} ${b - 30}C${r + 30} ${b - 34} ${r + 40} ${b - 70} ${r + 22} ${b - 96}C${r + 20} ${b - 70} ${r + 6} ${b - 64} ${r - 6} ${b - 62}Z`, '#FF7A18'), fill(`M${r - 2} ${b - 34}C${r + 20} ${b - 40} ${r + 26} ${b - 62} ${r + 18} ${b - 78}C${r + 14} ${b - 62} ${r + 6} ${b - 56} ${r - 2} ${b - 54}Z`, '#FFD23F')];
    case 'leaf': return [fill(ell(r + 14, b - 44, 24, 11, -40), '#4FBF5A'), line(`M${r - 2} ${b - 30}L${r + 26} ${b - 58}`, '#2F9A44', 3)];
    case 'curl': return [line(`M${r - 6} ${b - 30}C${r + 26} ${b - 28} ${r + 34} ${b - 66} ${r + 12} ${b - 70}C${r + 0} ${b - 72} ${r + 2} ${b - 56} ${r + 12} ${b - 56}`, c2, 8)];
    case 'bolt': return [fill(poly(r - 8, b - 50, r + 20, b - 84, r + 14, b - 60, r + 36, b - 64, r + 6, b - 20, r + 10, b - 44), '#FFE03D'), fill(poly(r - 8, b - 50, r + 20, b - 84, r + 14, b - 60), '#FFF3A0')];
    default: return [];
  }
}

function extraBack(kind, B, c1, c2) {
  const l = B.l, r = B.r, t = B.t, b = B.b;
  switch (kind) {
    case 'wings': return [fill(ell(l - 6, 128, 20, 40, 24), light(c1, 0.3)), fill(ell(r + 6, 128, 20, 40, -24), light(c1, 0.3)), fill(ell(l - 8, 132, 10, 24, 24), '#FFFFFF', 0.35), fill(ell(r + 8, 132, 10, 24, -24), '#FFFFFF', 0.35)];
    case 'mane': return [...[0, 40, 80, 120, 160, 200, 240, 280, 320].map((a) => { const q = (a * Math.PI) / 180; return fill(ell(100 + Math.cos(q) * 56, 120 + Math.sin(q) * 54, 24, 24), c2); })];
    case 'petals': return [...[0, 45, 90, 135, 180, 225, 270, 315].map((a) => { const q = (a * Math.PI) / 180; return fill(ell(100 + Math.cos(q) * 62, 112 + Math.sin(q) * 60, 22, 14, a), '#FFD23F'); })];
    case 'rays': return [line(Array.from({ length: 12 }, (_, i) => { const q = (i / 12) * Math.PI * 2; return `M${f(100 + Math.cos(q) * 78)} ${f(120 + Math.sin(q) * 74)}L${f(100 + Math.cos(q) * 96)} ${f(120 + Math.sin(q) * 92)}`; }).join(''), light(c1, 0.2), 7)];
    case 'cape': return [fill(poly(60, 100, 140, 100, 170, 186, 30, 186), c2), fill(poly(100, 100, 140, 100, 170, 186, 100, 186), dark(c2, 0.12))];
    case 'shell': return [fill(ell(100, 120, 72, 62), dark(c1, 0.3)), line('M60 100L140 100M100 60V180M68 140L132 140', dark(c1, 0.45), 4, 0.6)];
    case 'arms': return [...[56, 78, 100, 122, 144].map((x, i) => line(`M${x} 172Q${x + (i % 2 ? 10 : -10)} 188 ${x} 198`, c2, 9))];
    case 'cape2': return [];
    default: return [];
  }
}

function extraFront(kind, B, c1, c2, rar) {
  const t = B.t, l = B.l, r = B.r, b = B.b;
  const star = (x, y, s, c) => fill(`M${x} ${y - s}L${x + s * 0.3} ${y - s * 0.3}L${x + s} ${y}L${x + s * 0.3} ${y + s * 0.3}L${x} ${y + s}L${x - s * 0.3} ${y + s * 0.3}L${x - s} ${y}L${x - s * 0.3} ${y - s * 0.3}Z`, c);
  switch (kind) {
    case 'spikes': return [fill(poly(70, t + 6, 78, t - 14, 88, t + 2), c2), fill(poly(92, t, 100, t - 20, 108, t), c2), fill(poly(112, t + 2, 122, t - 14, 130, t + 6), c2)];
    case 'halo': return [fill(`${ell(100, t - 14, 38, 11)}${ell(100, t - 14, 26, 5.5)}`, '#FFD23F')];
    case 'stars': return [star(36, 74, 9, '#FFE066'), star(166, 60, 12, '#FFE066'), star(150, 168, 7, '#FFFFFF')];
    case 'puffs': return [fill(ell(30, 150, 9, 9), '#FFFFFF', 0.8), fill(ell(172, 100, 7, 7), '#FFFFFF', 0.8), fill(ell(160, 168, 5, 5), '#FFFFFF', 0.8)];
    case 'stripes': return [line('M70 122L82 108M118 108L130 122M64 144L78 134M122 134L136 144', c2, 7, 0.65)];
    default: return [];
  }
}

function faceLayers(eyes, B, c1) {
  const fy = B.fy, cx = 100, ex = 22;
  const L = [];
  const ink = '#2B1B14';
  const eye = (x, r) => [fill(ell(x, fy, r, r * 1.08), '#FFFFFF'), fill(ell(x + 1, fy + 1.5, r * 0.64, r * 0.7), ink), fill(ell(x - r * 0.2, fy - r * 0.25, r * 0.27, r * 0.27), '#FFFFFF')];
  if (eyes === 'big') L.push(...eye(cx - ex, 12), ...eye(cx + ex, 12));
  else if (eyes === 'dot') L.push(fill(ell(cx - ex, fy, 6.5, 7.5), ink), fill(ell(cx + ex, fy, 6.5, 7.5), ink), fill(ell(cx - ex - 2, fy - 2.5, 2.2, 2.2), '#FFFFFF'), fill(ell(cx + ex - 2, fy - 2.5, 2.2, 2.2), '#FFFFFF'));
  else if (eyes === 'sleepy') L.push(line(`M${cx - ex - 9} ${fy}Q${cx - ex} ${fy + 9} ${cx - ex + 9} ${fy}M${cx + ex - 9} ${fy}Q${cx + ex} ${fy + 9} ${cx + ex + 9} ${fy}`, ink, 4));
  else if (eyes === 'star') {
    const st = (x) => fill(`M${x} ${fy - 12}L${x + 4} ${fy - 4}L${x + 12} ${fy}L${x + 4} ${fy + 4}L${x} ${fy + 12}L${x - 4} ${fy + 4}L${x - 12} ${fy}L${x - 4} ${fy - 4}Z`, '#FFFFFF');
    L.push(fill(ell(cx - ex, fy, 13, 13), ink), fill(ell(cx + ex, fy, 13, 13), ink), st(cx - ex), st(cx + ex));
  }
  L.push(fill(ell(cx - ex - 14, fy + 14, 8, 5), '#FF8FA3', 0.55), fill(ell(cx + ex + 14, fy + 14, 8, 5), '#FF8FA3', 0.55));
  L.push(line(`M${cx - 7} ${fy + 14}Q${cx} ${fy + 22} ${cx + 7} ${fy + 14}`, ink, 3.6));
  return L;
}

function aura(rar, c1, c2) {
  if (rar === 'epic') return [fill(ell(100, 120, 92, 88), light(c1, 0.3), 0.22), fill(ell(100, 120, 76, 72), light(c1, 0.5), 0.2)];
  if (rar === 'mythic') {
    const rays = Array.from({ length: 16 }, (_, i) => { const q = (i / 16) * Math.PI * 2; return `M${f(100 + Math.cos(q) * 70)} ${f(120 + Math.sin(q) * 66)}L${f(100 + Math.cos(q) * 98)} ${f(120 + Math.sin(q) * 94)}`; }).join('');
    return [line(rays, '#FFE9A0', 6, 0.55), fill(ell(100, 120, 90, 86), '#FFF3C4', 0.28), fill(ell(100, 120, 72, 68), '#FFFFFF', 0.22)];
  }
  return [];
}

function creature(id) {
  const spec = SPEC[id];
  const pre = id.slice(0, 3), n = +id.slice(3);
  const P = POWERS[PREFIX[pre]];
  const rar = rarityOf(n);
  const [body, ears, tail, extra, eyes] = spec;
  const B = BODY[body];
  let { c1, c2 } = P;
  // variety inside a power: nudge the body colour a little per card
  const nudge = [0.0, 0.1, -0.08, 0.16, -0.14, 0.06, -0.04, 0.0, 0.0][n - 1];
  c1 = nudge >= 0 ? light(c1, nudge) : dark(c1, -nudge);
  const L = [];
  L.push(fill(ell(100, 188, 54, 8), '#000000', 0.14));
  L.push(...aura(rar, c1, c2));
  L.push(...extraBack(extra, B, c1, c2));
  L.push(...tailLayers(tail, B, c1, c2));
  L.push(...earLayers(ears, B, c1, c2));
  L.push(...bodyLayers(body, c1, c2));
  L.push(...faceLayers(eyes, B, c1));
  L.push(...extraFront(extra, B, c1, c2, rar));
  if (rar === 'rare' || rar === 'epic' || rar === 'mythic') {
    L.push(fill('M168 40L171 50L181 53L171 56L168 66L165 56L155 53L165 50Z', '#FFFFFF', 0.9));
  }
  if (rar === 'mythic') {
    L.push(fill('M34 70L36 77L43 79L36 81L34 88L32 81L25 79L32 77Z', '#FFFFFF', 0.9));
  }
  return L;
}

// ---- profile avatars: a different cast from Moss, head-and-shoulders close-ups ----
const AVATARS = [
  { n: "Fox", spec: ["round", "cat", "none", "none", "big"], c1: "#F08A3C", c2: "#C25E1A" },
  { n: "Bunny", spec: ["egg", "long", "none", "none", "big"], c1: "#F3EEF9", c2: "#F29BB8" },
  { n: "Bear", spec: ["round", "round", "none", "none", "dot"], c1: "#B07848", c2: "#7A4B2A" },
  { n: "Frog", spec: ["squat", "round", "none", "none", "big"], c1: "#5CCB6A", c2: "#2F9A44" },
  { n: "Cat", spec: ["round", "cat", "none", "none", "dot"], c1: "#9AA5B1", c2: "#5E6B78" },
  { n: "Chick", spec: ["bird", "crest", "none", "none", "big"], c1: "#FFD23F", c2: "#FF8A3C" },
  { n: "Penguin", spec: ["bird", "none", "none", "none", "dot"], c1: "#3F4F6B", c2: "#FF9F1C" },
  { n: "Octo", spec: ["egg", "none", "none", "arms", "big"], c1: "#A06BF0", c2: "#7A44D0" },
  { n: "Dino", spec: ["squat", "none", "none", "spikes", "dot"], c1: "#4FC08D", c2: "#F5A623" },
  { n: "Pup", spec: ["round", "round", "none", "none", "big"], c1: "#D9B38C", c2: "#8A5A3C" },
  { n: "Bat", spec: ["bug", "cat", "none", "none", "big"], c1: "#6B5B95", c2: "#3D2F66" },
  { n: "Whale", spec: ["fish", "none", "none", "none", "dot"], c1: "#4F9DFF", c2: "#1C5FD6" },
];
function avatar(i) {
  const A = AVATARS[i % AVATARS.length];
  const [body, ears, , extra, eyes] = A.spec;
  const B = BODY[body];
  const L = [];
  L.push(...extraBack(extra, B, A.c1, A.c2));
  L.push(...earLayers(ears, B, A.c1, A.c2));
  L.push(...bodyLayers(body, A.c1, A.c2));
  L.push(...faceLayers(eyes, B, A.c1));
  L.push(...extraFront(extra, B, A.c1, A.c2, "common"));
  return L;
}

module.exports = { creature, avatar, AVATARS, SPEC, POWERS };
