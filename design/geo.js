// Tiny geometry helpers. Everything outputs plain SVG path strings (M L C Q Z only, no arcs),
// so the exact same strings work in the browser preview and in Compose's PathParser.
const f = (n) => +(+n).toFixed(1);
const K = 0.5522847498;

function rot(px, py, cx, cy, deg) {
  const r = (deg * Math.PI) / 180, c = Math.cos(r), s = Math.sin(r);
  const dx = px - cx, dy = py - cy;
  return [cx + dx * c - dy * s, cy + dx * s + dy * c];
}

// Ellipse as four cubic curves, optionally rotated.
function ell(cx, cy, rx, ry, deg = 0) {
  const P = (x, y) => rot(x, y, cx, cy, deg).map(f).join(' ');
  return (
    `M${P(cx + rx, cy)}` +
    `C${P(cx + rx, cy + K * ry)} ${P(cx + K * rx, cy + ry)} ${P(cx, cy + ry)}` +
    `C${P(cx - K * rx, cy + ry)} ${P(cx - rx, cy + K * ry)} ${P(cx - rx, cy)}` +
    `C${P(cx - rx, cy - K * ry)} ${P(cx - K * rx, cy - ry)} ${P(cx, cy - ry)}` +
    `C${P(cx + K * rx, cy - ry)} ${P(cx + rx, cy - K * ry)} ${P(cx + rx, cy)}Z`
  );
}

// Rounded rectangle.
function rr(x, y, w, h, r) {
  r = Math.min(r, w / 2, h / 2);
  const k = r * (1 - K);
  return (
    `M${f(x + r)} ${f(y)}H${f(x + w - r)}C${f(x + w - k)} ${f(y)} ${f(x + w)} ${f(y + k)} ${f(x + w)} ${f(y + r)}` +
    `V${f(y + h - r)}C${f(x + w)} ${f(y + h - k)} ${f(x + w - k)} ${f(y + h)} ${f(x + w - r)} ${f(y + h)}` +
    `H${f(x + r)}C${f(x + k)} ${f(y + h)} ${f(x)} ${f(y + h - k)} ${f(x)} ${f(y + h - r)}` +
    `V${f(y + r)}C${f(x)} ${f(y + k)} ${f(x + k)} ${f(y)} ${f(x + r)} ${f(y)}Z`
  );
}

// Polygon from [x,y,...] pairs.
function poly(...p) {
  let d = '';
  for (let i = 0; i < p.length; i += 2) d += (i ? 'L' : 'M') + f(p[i]) + ' ' + f(p[i + 1]);
  return d + 'Z';
}

// Layer constructors. c = palette slot or '#hex'.
const fill = (d, c, a = 1) => ({ d, c, a, sw: 0 });
const line = (d, c, sw, a = 1) => ({ d, c, a, sw });

module.exports = { f, ell, rr, poly, rot, fill, line, K };
