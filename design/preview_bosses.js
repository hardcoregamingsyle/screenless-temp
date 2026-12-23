// node design/preview_bosses.js -> design/boss_preview.html
const fs = require('fs');
const { BOSS_ART, BOSS_IDS } = require('./bosses');
const { svgLayers } = require('./preview_mascot');
const svg = (id, state, size) => `<svg viewBox="-10 -10 220 214" width="${size}" height="${size}">${svgLayers(BOSS_ART[id + '.body'], {})}${svgLayers(BOSS_ART[id + '.' + state], {})}</svg>`;
let h = '<html><body style="margin:0;font:14px sans-serif;background:#dff3ea;padding:12px"><div style="display:grid;grid-template-columns:repeat(4,1fr);gap:12px">';
for (const id of BOSS_IDS) h += `<div style="text-align:center;background:#fff;border-radius:16px;padding:8px">${svg(id, 'pupils', 190)}${svg(id, 'hurt', 80)}<br><b>${id}</b></div>`;
fs.writeFileSync(__dirname + '/boss_preview.html', h + '</div></body></html>');
