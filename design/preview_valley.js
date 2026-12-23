// node design/preview_valley.js -> design/valley_preview.html
const fs = require('fs');
const { VALLEY: V } = require('./valley');
const { BOSS_ART } = require('./bosses');
const { svgLayers, mascotSvg } = require('./preview_mascot');
const g = (k, t = '') => `<g transform="${t}">${svgLayers(V[k], {})}</g>`;
const ghost = (on, x) => (on ? x : `<g opacity=".28" filter="url(#g)">${x}</g>`);
function scene(n, boss) {
  let s = `<svg viewBox="0 0 400 300" width="600" height="450" style="border-radius:20px;display:block"><defs><filter id="g"><feColorMatrix type="saturate" values="0"/></filter><linearGradient id="s${n}" x2="0" y2="1"><stop offset="0" stop-color="${n > 6 ? '#2B2A7A' : '#7CC8FF'}"/><stop offset="1" stop-color="${n > 6 ? '#FF9E7A' : '#E4F6FF'}"/></linearGradient></defs><rect width="400" height="300" fill="url(#s${n})"/>`;
  s += ghost(n > 6, g('whale', 'translate(120 46)')) + g('mountains') + ghost(n > 4, g('lighthouse')) + g('hillsBack') + ghost(n > 0, g('river'));
  s += ghost(n > 7, g('elder')) + ghost(n > 1, g('windmill') + g('sails', 'translate(82 116) rotate(20)')) + g('hillsFront') + ghost(n > 0, g('river'));
  s += ghost(n > 2, g('orchard')) + ghost(n > 3, g('camp')) + ghost(n > 5, g('balloon', 'translate(212 52)'));
  if (boss) s += `<g transform="translate(226 122) scale(.62)">${svgLayers(BOSS_ART[boss + '.body'], {})}${svgLayers(BOSS_ART[boss + '.pupils'], {})}</g>`;
  s += `<g transform="translate(20 168) scale(.42)">${mascotSvg('happy')}</g>`;
  return s + '</svg>';
}
fs.writeFileSync(__dirname + '/valley_preview.html', `<html><body style="margin:0;background:#fff;padding:10px;display:grid;grid-template-columns:1fr 1fr;gap:10px">${scene(0, 'ping')}${scene(4, 'goblin')}${scene(8, null)}${scene(7, 'feed')}</body></html>`);
