// Moss, the sloth. Everything is built from the helpers in geo.js.
const { f, ell, rr, poly, fill, line } = require('./geo');

const CX = 120;
const X = (dx, s) => f(CX + s * dx); // mirror helper

const PALETTES = {
  brown: { fur: '#A8764C', furDk: '#8C5D38', mask: '#EFDDB8', patch: '#5C3F2E' },
  ash: { fur: '#9AA5B1', furDk: '#7A8794', mask: '#E8EDF2', patch: '#46515E' },
  ginger: { fur: '#E08A3C', furDk: '#BC6A24', mask: '#FBE6C6', patch: '#7B4220' },
  ice: { fur: '#CFDDEB', furDk: '#A9BDD1', mask: '#FFFFFF', patch: '#6D84A0' },
  cocoa: { fur: '#6E4B3A', furDk: '#553729', mask: '#DDC4A2', patch: '#2F1D15' },
  sand: { fur: '#CBA777', furDk: '#AB885A', mask: '#F6EAD0', patch: '#6C5035' },
};
const COMMON = {
  ink: '#2B1B14', white: '#FFFFFF', blush: '#F28C8C', tongue: '#EF6F7C', claw: '#F7ECD4',
  leaf: '#4FBF5A', leafDk: '#2F9A44', leafLt: '#8EE07A', tear: '#5CC8FF', petal: '#FF9EC4', petalDk: '#F06FA4', sun: '#FFD23F',
};

function build() {
  const M = {};

  M.shadow = [fill(ell(120, 252, 74, 8), '#000000', 0.10)];

  // ---- body ----
  M.body = [
    fill('M120 116C172 116 202 156 202 198C202 234 172 252 120 252C68 252 38 234 38 198C38 156 68 116 120 116Z', 'fur'),
    fill(ell(120, 206, 46, 40), 'mask'),
    // soft belly tufts
    line('M100 196Q104 202 108 196M120 206Q124 212 128 206M134 192Q138 198 142 192', 'furDk', 3, 0.25),
  ];
  M.feet = [
    fill(ell(80, 248, 28, 13), 'furDk'),
    fill(ell(160, 248, 28, 13), 'furDk'),
    fill(ell(68, 250, 4, 6, -12), 'claw'), fill(ell(80, 252, 4, 6), 'claw'), fill(ell(92, 250, 4, 6, 12), 'claw'),
    fill(ell(148, 250, 4, 6, -12), 'claw'), fill(ell(160, 252, 4, 6), 'claw'), fill(ell(172, 250, 4, 6, 12), 'claw'),
  ];
  const arm = (s) => [
    fill(
      `M${X(54, s)} 142C${X(78, s)} 146 ${X(88, s)} 172 ${X(78, s)} 200C${X(72, s)} 218 ${X(70, s)} 232 ${X(66, s)} 238` +
        `C${X(60, s)} 246 ${X(46, s)} 244 ${X(44, s)} 234C${X(40, s)} 206 ${X(40, s)} 170 ${X(44, s)} 156C${X(46, s)} 146 ${X(50, s)} 143 ${X(54, s)} 142Z`,
      'furDk',
    ),
    fill(ell(X(52, s), 240, 4.2, 8, s * -14), 'claw'),
    fill(ell(X(60, s), 243, 4.2, 8.5, s * -4), 'claw'),
    fill(ell(X(68, s), 240, 4.2, 8, s * 8), 'claw'),
  ];
  M.armL = arm(-1);
  M.armR = arm(1);

  // ---- head ----
  M.head = [
    fill(ell(34, 90, 17, 17), 'furDk'), fill(ell(206, 90, 17, 17), 'furDk'),
    fill(ell(36, 92, 8, 8), 'mask'), fill(ell(204, 92, 8, 8), 'mask'),
    fill('M120 28C178 28 214 62 214 106C214 148 178 176 120 176C62 176 26 148 26 106C26 62 62 28 120 28Z', 'fur'),
    // forehead highlight
    fill(ell(98, 52, 34, 11, -14), '#FFFFFF', 0.13),
    fill('M120 50C166 50 196 74 196 108C196 140 168 160 120 160C72 160 44 140 44 108C44 74 74 50 120 50Z', 'mask'),
    // eye patches (teardrop sweeps toward the cheeks)
    fill(ell(86, 108, 27, 19, -28), 'patch'),
    fill(ell(154, 108, 27, 19, 28), 'patch'),
    // cheeks
    fill(ell(62, 134, 11, 6.5), 'blush', 0.5),
    fill(ell(178, 134, 11, 6.5), 'blush', 0.5),
    // nose
    fill('M112 119Q120 114 128 119Q128 128 120 131Q112 128 112 119Z', 'ink'),
    fill(ell(117, 120, 3, 1.8, -20), '#FFFFFF', 0.5),
  ];

  // ---- eyes (centres) ----
  const EY = 106, EXL = 88, EXR = 152;
  M.eyeC = { L: [EXL, EY], R: [EXR, EY] };
  const eyeOpen = (cx) => [
    fill(ell(cx, EY, 13.5, 14.5), 'white'),
    fill(ell(cx + 1, EY + 2, 8.6, 9.6), 'ink'),
    fill(ell(cx - 2.5, EY - 3, 3.6, 3.6), 'white'),
    fill(ell(cx + 4, EY + 5, 1.8, 1.8), 'white', 0.85),
  ];
  const eyeClosed = (cx) => [line(`M${cx - 10} ${EY}Q${cx} ${EY + 9} ${cx + 10} ${EY}`, 'white', 4)];
  const eyeSquint = (cx) => [line(`M${cx - 10} ${EY + 5}Q${cx} ${EY - 8} ${cx + 10} ${EY + 5}`, 'white', 4.5)];
  M.eyes = {
    open: { L: eyeOpen(EXL), R: eyeOpen(EXR) },
    closed: { L: eyeClosed(EXL), R: eyeClosed(EXR) },
    squint: { L: eyeSquint(EXL), R: eyeSquint(EXR) },
  };

  // ---- mouths ----
  M.mouths = {
    happy: [line('M120 131V137M104 137Q120 152 136 137', 'ink', 3.6)],
    hype: [
      fill('M100 136Q120 138 140 136Q138 162 120 162Q102 162 100 136Z', 'ink'),
      fill(ell(120, 155, 11, 7), 'tongue'),
      line('M120 131V136', 'ink', 3.6),
    ],
    worried: [line('M120 131V138M105 147Q112.5 139 120 147T135 147', 'ink', 3.6)],
    sad: [line('M120 131V137M105 151Q120 135 135 151', 'ink', 3.6)],
    sleepy: [fill(ell(120, 143, 5.5, 6.5), 'ink'), line('M120 131V136', 'ink', 3.6)],
  };

  // ---- brows ----
  M.brows = {
    happy: [],
    hype: [line('M66 76Q86 68 106 76M134 76Q154 68 174 76', 'furDk', 4.5)],
    worried: [line('M68 86L104 74M172 86L136 74', 'furDk', 4.5)],
    sad: [line('M66 88L104 76M174 88L136 76', 'furDk', 4.5)],
    sleepy: [],
  };

  M.extras = {
    tear: [fill('M60 126Q54 138 60 144Q66 138 60 126Z', 'tear')],
    sweat: [fill('M190 62Q182 76 190 84Q198 76 190 62Z', 'tear'), fill(ell(188, 76, 2, 3), '#FFFFFF', 0.7)],
    zzz: [
      line('M178 54H192L178 68H192', '#8E7BFF', 5),
      line('M196 30H206L196 40H206', '#8E7BFF', 4),
    ],
    sparkle: [
      fill('M44 40L48 52L60 56L48 60L44 72L40 60L28 56L40 52Z', '#FFD23F'),
      fill('M200 32L203 40L211 43L203 46L200 54L197 46L189 43L197 40Z', '#FFD23F'),
    ],
  };

  // ---- sprout on the head, grows with pack tier ----
  const leaf = (x, y, len, w, tilt, c) => {
    // leaf attached at (x,y), pointing at angle tilt (deg from up)
    const r = (tilt * Math.PI) / 180, ux = Math.sin(r), uy = -Math.cos(r), px = Math.cos(r), py = Math.sin(r);
    const tx = x + ux * len, ty = y + uy * len;
    const mx = x + ux * len * 0.5, my = y + uy * len * 0.5;
    return [
      fill(
        `M${f(x)} ${f(y)}C${f(mx + px * w)} ${f(my + py * w)} ${f(tx + px * w * 0.3)} ${f(ty + py * w * 0.3)} ${f(tx)} ${f(ty)}` +
          `C${f(tx - px * w * 0.3)} ${f(ty - py * w * 0.3)} ${f(mx - px * w)} ${f(my - py * w)} ${f(x)} ${f(y)}Z`,
        c,
      ),
      line(`M${f(x)} ${f(y)}L${f(x + ux * len * 0.8)} ${f(y + uy * len * 0.8)}`, 'leafLt', 2.4, 0.7),
    ];
  };
  const stem = (h) => line(`M120 34Q119 ${34 - h * 0.5} 121 ${34 - h}`, 'leafDk', 5);
  M.leaf = {
    // -1 wilted
    wilt: [
      line('M120 34Q121 22 130 18', '#8B7B3A', 5),
      fill('M130 18C142 16 150 24 148 36C138 36 130 30 130 18Z', '#B7A24A'),
    ],
    // 0 seedling
    s0: [stem(14), ...leaf(121, 22, 16, 6, -50, 'leaf'), ...leaf(121, 22, 16, 6, 50, 'leaf')],
    // 1
    s1: [stem(20), ...leaf(121, 16, 26, 9, -52, 'leaf'), ...leaf(121, 16, 26, 9, 52, 'leafLt')],
    // 2
    s2: [stem(24), ...leaf(121, 12, 30, 10, -58, 'leaf'), ...leaf(121, 12, 30, 10, 58, 'leafLt'), ...leaf(121, 12, 34, 9, 0, 'leaf')],
    // 3 bud
    s3: [
      stem(24), ...leaf(121, 14, 30, 10, -62, 'leaf'), ...leaf(121, 14, 30, 10, 62, 'leafLt'),
      fill(ell(121, 2, 9, 12), 'petalDk'), fill(ell(121, 4, 5.5, 8), 'petal'),
    ],
    // 4 bloom
    s4: [
      stem(22), ...leaf(121, 16, 30, 10, -64, 'leaf'), ...leaf(121, 16, 30, 10, 64, 'leafLt'),
      fill(ell(121, 0, 24, 24), '#FFE066', 0.35),
      ...[0, 72, 144, 216, 288].map((a) => {
        const r = (a * Math.PI) / 180;
        return fill(ell(121 + Math.sin(r) * 11, 0 - Math.cos(r) * 11, 8.5, 11, a), 'petal');
      }),
      fill(ell(121, 0, 7, 7), 'sun'),
    ],
  };

  // ---- hats ----
  M.hats = {
    flower: [
      ...[0, 72, 144, 216, 288].map((a) => {
        const r = (a * Math.PI) / 180;
        return fill(ell(182 + Math.sin(r) * 9, 52 - Math.cos(r) * 9, 7, 9, a), 'petal');
      }),
      fill(ell(182, 52, 6, 6), 'sun'),
    ],
    shades: [
      fill(rr(60, 92, 50, 30, 13), '#161616'), fill(rr(130, 92, 50, 30, 13), '#161616'),
      fill(rr(106, 98, 28, 7, 3), '#161616'),
      fill(poly(66, 98, 82, 98, 70, 112, 66, 112), '#FFFFFF', 0.22), fill(poly(136, 98, 152, 98, 140, 112, 136, 112), '#FFFFFF', 0.22),
    ],
    crown: [
      fill('M82 44L90 14L106 30L120 6L134 30L150 14L158 44Z', '#FFC400'),
      fill('M82 44L158 44L158 52Q120 58 82 52Z', '#E39A00'),
      fill(ell(120, 28, 4.5, 4.5), '#FF4D6D'), fill(ell(94, 34, 3, 3), '#4DD0FF'), fill(ell(146, 34, 3, 3), '#4DD0FF'),
    ],
  };
  return M;
}

module.exports = { build, PALETTES, COMMON };
