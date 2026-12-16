const fs = require('fs');
const { build, PALETTES, COMMON } = require('./mascot');
const M = build();

function col(c, pal) {
  if (c[0] === '#') return c;
  return pal[c] || COMMON[c] || '#f0f';
}
function svgLayers(ls, pal) {
  return ls
    .map((l) =>
      l.sw
        ? `<path d="${l.d}" fill="none" stroke="${col(l.c, pal)}" stroke-width="${l.sw}" stroke-linecap="round" stroke-linejoin="round" opacity="${l.a}"/>`
        : `<path d="${l.d}" fill="${col(l.c, pal)}" opacity="${l.a}"/>`,
    )
    .join('');
}

const MOODS = {
  happy: { eyes: 'open', leaf: 's1' },
  hype: { eyes: 'squint', leaf: 's4', extras: ['sparkle'] },
  worried: { eyes: 'open', leaf: 'wilt', extras: ['sweat'] },
  sad: { eyes: 'open', leaf: 'wilt', extras: ['tear'] },
  sleepy: { eyes: 'closed', leaf: 's0', extras: ['zzz'] },
};

function mascotSvg(mood, palName = 'brown', hat = null, leafOverride = null, size = 240) {
  const pal = PALETTES[palName];
  const m = MOODS[mood];
  let s = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 -30 240 292" width="${size}" height="${size * 292 / 240}">`;
  s += svgLayers(M.shadow, pal) + svgLayers(M.body, pal) + svgLayers(M.feet, pal);
  s += svgLayers(M.armL, pal) + svgLayers(M.armR, pal) + svgLayers(M.head, pal);
  s += svgLayers(M.eyes[m.eyes].L, pal) + svgLayers(M.eyes[m.eyes].R, pal);
  s += svgLayers(M.brows[mood], pal) + svgLayers(M.mouths[mood], pal);
  for (const e of m.extras || []) s += svgLayers(M.extras[e], pal);
  if (hat !== 'crown') s += svgLayers(M.leaf[leafOverride || m.leaf], pal);
  if (hat) s += svgLayers(M.hats[hat], pal);
  return s + '</svg>';
}

module.exports = { mascotSvg, svgLayers, col, M, MOODS };

if (require.main === module) {
  let h = `<html><body style="margin:0;background:#fff;font:14px sans-serif;padding:16px">`;
  h += `<h3>Moods</h3><div style="display:flex;flex-wrap:wrap;gap:8px;background:#F4F7FA;padding:12px;border-radius:16px">`;
  for (const mood of Object.keys(MOODS)) h += `<div style="text-align:center">${mascotSvg(mood, 'brown', null, null, 220)}<div>${mood}</div></div>`;
  h += `</div><h3>Leaf growth</h3><div style="display:flex;gap:8px;background:#F4F7FA;padding:12px;border-radius:16px">`;
  for (const l of ['wilt', 's0', 's1', 's2', 's3', 's4']) h += `<div style="text-align:center">${mascotSvg('happy', 'brown', null, l, 140)}<div>${l}</div></div>`;
  h += `</div><h3>Hats and palettes</h3><div style="display:flex;gap:8px;background:#F4F7FA;padding:12px;border-radius:16px">`;
  h += [['brown', 'flower'], ['ash', 'shades'], ['ginger', 'crown'], ['ice', null], ['cocoa', null], ['sand', null]]
    .map(([p, hat]) => `<div style="text-align:center">${mascotSvg('happy', p, hat, null, 140)}<div>${p}</div></div>`).join('');
  h += `</div></body></html>`;
  fs.writeFileSync(__dirname + '/mascot_preview.html', h);
  fs.writeFileSync(__dirname + '/moss.svg', mascotSvg('happy', 'brown', null, 's2', 512));
  console.log('ok');
}
