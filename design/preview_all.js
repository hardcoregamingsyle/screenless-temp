const fs = require('fs');
const { ICONS, GLYPHS } = require('./icons');
const { creature, SPEC, POWERS } = require('./creatures');
const { svgLayers } = require('./preview_mascot');

const iconSvg = (name, size, pal = {}) =>
  `<svg viewBox="0 0 64 64" width="${size}" height="${size}">${svgLayers(ICONS[name], pal)}</svg>`;
const glyphSvg = (d, size, c = '#4B5563') =>
  `<svg viewBox="0 0 24 24" width="${size}" height="${size}"><path d="${d}" fill="none" stroke="${c}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>`;

let h = `<html><body style="margin:0;background:#fff;font:12px sans-serif;padding:12px">`;
h += `<h3>Icons</h3><div style="display:flex;flex-wrap:wrap;gap:10px;background:#F4F7FA;padding:10px;border-radius:14px">`;
for (const n of Object.keys(ICONS)) {
  const pal = n === 'pack' ? { main: '#34C88A', mainDk: '#1E9A66', mainLt: '#7BE8BB' } : { glyph: '#FFFFFF', glyph2: '#000000' };
  const bg = ['solar', 'wind', 'hydro', 'terra', 'flora', 'volt', 'lunar'].includes(n) ? '#5B7CFA' : 'transparent';
  h += `<div style="text-align:center;width:72px"><div style="background:${bg};border-radius:12px">${iconSvg(n, 64, pal)}</div>${n}</div>`;
}
h += `</div><h3>Glyphs</h3><div style="display:flex;flex-wrap:wrap;gap:10px;background:#F4F7FA;padding:10px;border-radius:14px">`;
for (const [n, d] of Object.entries(GLYPHS)) h += `<div style="text-align:center;width:56px">${glyphSvg(d, 32)}<br>${n}</div>`;
h += `</div><h3>Creatures</h3>`;
for (const p of Object.keys(POWERS)) {
  const pre = p.slice(0, 3);
  h += `<div style="display:flex;gap:6px;background:#F4F7FA;padding:8px;border-radius:14px;margin-bottom:8px">`;
  for (let i = 1; i <= 9; i++) {
    const id = pre + i;
    h += `<div style="text-align:center"><svg viewBox="0 0 200 200" width="104" height="104">${svgLayers(creature(id), {})}</svg><div>${id}</div></div>`;
  }
  h += `</div>`;
}
fs.writeFileSync(__dirname + '/art_preview.html', h + '</body></html>');
console.log('ok');
