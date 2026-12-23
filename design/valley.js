// Moss's valley, 400x300. Each piece is lost to a boss and comes back, in colour and moving, when it is beaten.
const { f, ell, rr, poly, fill, line } = require('./geo');

const tree = (x, y, s, leaf, leaf2, dots) => {
  const p = (dx) => x + dx * s, q = (dy) => y + dy * s;
  const ls = [
    fill(`M${f(p(-5))} ${f(q(0))}Q${f(p(-3))} ${f(q(-18))} ${f(p(-4))} ${f(q(-34))}H${f(p(4))}Q${f(p(3))} ${f(q(-18))} ${f(p(6))} ${f(q(0))}Z`, '#8A5A38'),
    fill(ell(p(0), q(-46), 24 * s, 21 * s), leaf), fill(ell(p(-14), q(-36), 15 * s, 13 * s), leaf), fill(ell(p(14), q(-36), 15 * s, 13 * s), leaf),
    fill(ell(p(-6), q(-53), 13 * s, 9 * s, -18), leaf2),
  ];
  for (const [dx, dy] of dots || []) ls.push(fill(ell(p(dx), q(dy), 3.2 * s, 3.4 * s), '#FF5A5F'));
  return ls;
};

const VALLEY = {
  // Always there.
  mountains: [
    fill('M0 150L46 92L78 126L128 62L176 128L214 96L262 146L306 84L356 134L400 104V200H0Z', '#9FC6DA'),
    fill('M128 62L146 87L134 84L126 92L116 82L106 90ZM306 84L322 100L310 98L302 106L294 98L286 104ZM46 92L58 104L46 104L38 110L32 109Z', '#FFFFFF', 0.85),
  ],
  hillsBack: [fill('M0 168Q60 128 130 158Q200 186 262 152Q330 120 400 160V300H0Z', '#8FD6A0'), fill('M0 176Q64 140 130 168Q200 196 268 162Q334 134 400 172V300H0Z', '#7CCB90')],
  hillsFront: [
    fill('M0 214Q90 178 190 208Q300 240 400 200V300H0Z', '#5DBB78'), fill('M0 224Q90 190 190 218Q300 250 400 212V300H0Z', '#4FAE6B'),
    line('M24 246q4 -9 8 0M66 262q4 -9 8 0M318 254q4 -9 8 0M360 268q4 -9 8 0M232 274q4 -9 8 0M150 252q4 -9 8 0', '#3C9A5A', 3),
  ],
  // 1. Ping stole the quiet. The river runs again.
  river: [
    fill('M206 172Q236 186 214 204Q178 226 226 246Q276 268 214 300H318Q344 262 286 240Q244 224 262 206Q276 186 232 170Z', '#4FA9F0'),
    fill('M214 174Q242 186 224 205Q194 226 240 246Q288 268 238 300H262Q306 264 254 243Q212 226 236 205Q250 188 224 172Z', '#8AD0FF', 0.75),
  ],
  // 2. Autoplay stole the endings. The windmill turns at its own pace.
  windmill: [
    fill('M62 178L70 112H94L102 178Z', '#F6E9D2'), fill('M82 112H94L102 178H84Z', '#E2CFAE'),
    fill('M64 114Q82 88 100 114Z', '#D9534F'), fill('M82 101Q94 102 100 114H82Z', '#B83E3B'),
    fill('M76 178V164Q82 156 88 164V178Z', '#7A4B2A'), fill(rr(77, 130, 10, 12, 4), '#5B7FA6'),
  ],
  sails: [
    line('M0 -4V-40M0 4V40M-4 0H-40M4 0H40', '#8A5A38', 3.4),
    fill(rr(1, -39, 11, 29, 2), '#FFFFFF'), fill(rr(-12, 10, 11, 29, 2), '#FFFFFF'), fill(rr(10, 1, 29, 11, 2), '#FFFFFF'), fill(rr(-39, -12, 29, 11, 2), '#FFFFFF'),
    line('M3 -32H11M3 -24H11M3 -16H11M-11 32H-3M-11 24H-3M-11 16H-3M32 3V11M24 3V11M16 3V11M-32 -11V-3M-24 -11V-3M-16 -11V-3', '#D8C8AC', 1.6),
    fill(ell(0, 0, 5, 5), '#7A4B2A'),
  ],
  // 3. The Endless Scroll ate the orchard down to paper.
  orchard: [
    ...tree(136, 200, 0.82, '#54B56A', '#86DB8D', [[-10, -44], [9, -50], [2, -36], [16, -34]]),
    ...tree(172, 206, 1.0, '#46A862', '#7DD489', [[-12, -40], [6, -52], [12, -38], [-2, -30]]),
    ...tree(28, 214, 0.92, '#54B56A', '#86DB8D', [[-10, -46], [8, -40], [-2, -56]]),
  ],
  // 4. The Streak Leech drank the fire.
  camp: [
    fill('M296 236L330 184L364 236Z', '#FF8A3D'), fill('M330 184L364 236H342Z', '#E06A1E'), fill('M318 236L330 200L342 236Z', '#5A2C12'), line('M330 184V176', '#8A5A38', 3),
    line('M268 240L292 232M268 232L292 240', '#8A5A38', 5),
  ],
  // 5. The Like Goblin kept the light for itself.
  lighthouse: [
    fill('M352 152L358 90H378L384 152Z', '#FFFFFF'), fill('M354.5 126L357 104H379L381.5 126Z', '#FF5A5F'), fill('M368 90H378L384 152H370Z', '#000000', 0.08),
    fill(rr(355, 74, 26, 17, 3), '#FFE27A'), fill('M352 75L368 60L384 75Z', '#D9534F'), line('M352 91H384', '#5B6B7C', 3.5),
  ],
  // 6. FOMO covered the sky. Balloons fly again.
  balloon: [
    line('M-9 26L-6 42M9 26L6 42', '#8A5A38', 1.6), fill('M0 -30C22 -30 30 -14 28 0C26 14 12 20 9 27H-9C-12 20 -26 14 -28 0C-30 -14 -22 -30 0 -30Z', '#FF6FB0'),
    fill('M0 -30C10 -30 14 -14 13 0C12 14 5 20 4 27H-4C-5 20 -12 14 -13 0C-14 -14 -10 -30 0 -30Z', '#FFE27A'), fill(ell(-15, -12, 5, 9, 20), '#FFFFFF', 0.35),
    fill(rr(-8, 41, 16, 11, 3), '#A56B3E'), line('M-8 45H8', '#7A4B2A', 1.6),
  ],
  // 7. The Algorithm decided what you looked at. Now you can see the stars and the whale again.
  whale: [
    fill('M-46 2C-44 -18 -14 -26 12 -20C30 -16 38 -6 50 -8C52 -18 60 -24 68 -22C64 -14 64 -10 66 -4C62 6 54 8 46 8C30 24 -40 28 -46 2Z', '#6C7BFF'),
    fill('M-45 6C-20 16 20 14 44 9C28 24 -38 27 -45 6Z', '#C9D2FF'), fill(ell(-30, -3, 2.6, 3), '#1A1030'), line('M-41 6Q-34 11 -27 8', '#1A1030', 1.8),
    fill('M-4 12Q-2 28 12 30Q14 18 8 11Z', '#4F5DE0'), line('M-18 -24Q-20 -34 -28 -34M-18 -24Q-16 -36 -8 -35', '#BFE6FF', 3),
  ],
  // 8. The Feed itself. Its throne was the Elder Tree.
  elder: [
    fill('M276 214Q292 190 288 150Q270 142 262 124L272 128Q282 138 290 138L288 104H304L306 130Q318 126 324 110L332 108Q328 134 308 146Q308 190 326 214Q312 208 302 216Q290 208 276 214Z', '#7A4B2A'),
    fill(ell(296, 78, 58, 38), '#2F9A56'), fill(ell(252, 100, 31, 23), '#2F9A56'), fill(ell(340, 98, 31, 23), '#2F9A56'),
    fill(ell(280, 62, 34, 20, -12), '#5CC678'), fill(ell(326, 80, 20, 12, -10), '#5CC678'), fill(ell(246, 92, 15, 9, -10), '#5CC678'),
    fill(ell(297, 176, 7, 10), '#4A2A14'),
    line('M256 118V130M284 112V128M318 114V128M344 116V127', '#5A3A1E', 1.6),
    fill(ell(256, 135, 5, 6), '#FFD25E'), fill(ell(284, 133, 5, 6), '#FF8FC0'), fill(ell(318, 133, 5, 6), '#8CF0FF'), fill(ell(344, 132, 5, 6), '#FFD25E'),
  ],
};
module.exports = { VALLEY };
