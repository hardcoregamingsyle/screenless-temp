// Illustrated icons on a 64x64 grid (multi-colour) and UI glyphs on a 24x24 grid (single stroke).
const { f, ell, rr, poly, fill, line } = require('./geo');

const ICONS = {};

// ---- charge, streak, currency ----
ICONS.bolt = [
  fill(poly(38, 3, 10, 37, 27, 37, 21, 61, 54, 24, 35, 24), '#FFB800'),
  fill(poly(38, 3, 10, 37, 27, 37, 33, 26, 35, 24), '#FFE066'),
  fill(poly(35, 24, 54, 24, 21, 61, 27, 37, 33, 26), '#FF9F00'),
  fill(poly(38, 3, 31, 12, 36, 12), '#FFFFFF', 0.45),
];
ICONS.flame = [
  fill('M32 3C35 16 52 24 52 41C52 53 43 61 32 61C21 61 12 53 12 41C12 31 19 25 23 14C27 18 28 22 28 25C31 17 31 10 32 3Z', '#FF7A18'),
  fill('M32 27C36 36 45 40 45 49C45 56 39 60 32 60C25 60 19 56 19 49C19 41 28 36 32 27Z', '#FFB52E'),
  fill('M32 41C34 46 38 48 38 52C38 56 35 58 32 58C29 58 26 56 26 52C26 48 30 46 32 41Z', '#FFE98A'),
  fill(ell(20, 36, 2.6, 6, 18), '#FFFFFF', 0.35),
];
ICONS.flameOff = [
  fill('M32 3C35 16 52 24 52 41C52 53 43 61 32 61C21 61 12 53 12 41C12 31 19 25 23 14C27 18 28 22 28 25C31 17 31 10 32 3Z', '#C9D1D9'),
  fill('M32 27C36 36 45 40 45 49C45 56 39 60 32 60C25 60 19 56 19 49C19 41 28 36 32 27Z', '#DDE3E9'),
];
ICONS.gem = [
  fill(poly(16, 8, 48, 8, 61, 24, 32, 59, 3, 24), '#2AA9EB'),
  fill(poly(16, 8, 32, 8, 25, 24, 3, 24), '#8BE3FF'),
  fill(poly(32, 8, 48, 8, 61, 24, 39, 24), '#5CCBFA'),
  fill(poly(25, 24, 39, 24, 32, 8), '#B8F0FF'),
  fill(poly(3, 24, 25, 24, 32, 59), '#1F8FD8'),
  fill(poly(25, 24, 39, 24, 32, 59), '#2AA9EB'),
  fill(poly(39, 24, 61, 24, 32, 59), '#1878C4'),
];
ICONS.star = [
  fill('M32 4L40 23L60 24L44 37L50 58L32 46L14 58L20 37L4 24L24 23Z', '#FFC800'),
  fill('M32 4L40 23L32 30L24 23Z', '#FFE066'),
  fill('M32 30L44 37L50 58L32 46Z', '#F5A000'),
];
ICONS.snow = [
  line('M32 6V58M9.5 19L54.5 45M9.5 45L54.5 19', '#6AD0FF', 5),
  line('M25 12L32 18L39 12M25 52L32 46L39 52M12 28L19 29L18 21M52 36L45 35L46 43M12 36L19 35L18 43M52 28L45 29L46 21', '#6AD0FF', 3.5),
  fill(ell(32, 32, 5, 5), '#FFFFFF'),
];
ICONS.shield = [
  fill('M32 3L56 11V30C56 46 46 56 32 61C18 56 8 46 8 30V11Z', '#25A85A'),
  fill('M32 3L32 61C18 56 8 46 8 30V11Z', '#3DD27A'),
  fill('M32 9L50 15V30C50 42 43 51 32 55C21 51 14 42 14 30V15Z', '#FFFFFF', 0.18),
  line('M21 31L29 39L44 23', '#FFFFFF', 6),
];
ICONS.shieldWarn = [
  fill('M32 3L56 11V30C56 46 46 56 32 61C18 56 8 46 8 30V11Z', '#E8A200'),
  fill('M32 3L32 61C18 56 8 46 8 30V11Z', '#FFC53D'),
  line('M32 20V37', '#FFFFFF', 6), fill(ell(32, 46, 3.6, 3.6), '#FFFFFF'),
];
ICONS.trophy = [
  line('M16 14C6 14 6 30 20 32M48 14C58 14 58 30 44 32', '#E8A200', 5),
  fill('M14 6H50V24C50 36 42 44 32 46C22 44 14 36 14 24Z', '#FFC800'),
  fill('M14 6H32V46C22 44 14 36 14 24Z', '#FFE066'),
  fill(rr(27, 44, 10, 8, 2), '#E8A200'),
  fill(rr(18, 52, 28, 8, 4), '#E8A200'),
  fill(rr(18, 52, 14, 8, 4), '#FFC800'),
  fill('M32 14L35 22L43 22L37 27L39 35L32 30L25 35L27 27L21 22L29 22Z', '#FFFFFF', 0.85),
];
ICONS.moon = [
  fill('M42 5C30 7 22 17 22 30C22 44 32 56 48 58C40 62 28 62 20 54C8 42 10 22 24 12C30 7 36 5 42 5Z', '#9D8CFF'),
  fill('M42 5C30 7 22 17 22 30C22 38 25 45 30 50C20 44 16 32 20 22C24 12 32 6 42 5Z', '#C4B9FF'),
  fill('M50 14L52 20L58 22L52 24L50 30L48 24L42 22L48 20Z', '#FFE066'),
  fill('M54 36L55 39L58 40L55 41L54 44L53 41L50 40L53 39Z', '#FFE066'),
];
ICONS.lock = [
  fill(rr(12, 27, 40, 32, 8), '#8A94A0'),
  fill(rr(12, 27, 40, 14, 8), '#A6AFBA'),
  line('M20 28V20C20 12 25 8 32 8C39 8 44 12 44 20V28', '#6B7683', 7),
  fill(ell(32, 43, 5, 5), '#4A525C'), fill(rr(30, 45, 4, 9, 2), '#4A525C'),
];

// ---- chest and pack ----
ICONS.chest = [
  fill(rr(6, 26, 52, 32, 6), '#8E5BF0'),
  fill(rr(6, 26, 52, 12, 6), '#A57BFF'),
  fill('M6 28C6 14 18 6 32 6C46 6 58 14 58 28Z', '#A57BFF'),
  fill('M6 28C6 14 18 6 32 6V28Z', '#BC9BFF'),
  fill(rr(26, 26, 12, 32, 2), '#FFC800'),
  fill(rr(24, 32, 16, 14, 4), '#FFD84D'),
  fill(ell(32, 38, 3.2, 3.2), '#8E5BF0'), fill(rr(31, 38, 2, 6, 1), '#8E5BF0'),
  fill(rr(6, 46, 52, 4, 1), '#7442D6', 0.5),
];
ICONS.pack = [ // slot colours: main / mainDk / mainLt
  fill('M12 3L16 7L20 3L24 7L28 3L32 7L36 3L40 7L44 3L48 7L52 3V8H12Z', 'mainDk'),
  fill(rr(12, 7, 40, 50, 3), 'main'),
  fill('M12 56L16 60L20 56L24 60L28 56L32 60L36 56L40 60L44 56L48 60L52 56V54H12Z', 'mainDk'),
  fill(rr(12, 7, 14, 50, 3), 'mainLt', 0.28),
  fill(poly(34, 7, 44, 7, 28, 57, 18, 57), '#FFFFFF', 0.14),
  fill('M32 18L36.2 27.4L46.5 28.6L38.8 35.6L41 45.8L32 40.6L23 45.8L25.2 35.6L17.5 28.6L27.8 27.4Z', '#FFFFFF', 0.95),
];

// ---- power emblems (glyph slot = white, glyph2 = tint) ----
const rays = (n, r1, r2, cx = 32, cy = 32, w = 4) => {
  let d = '';
  for (let i = 0; i < n; i++) {
    const a = (i / n) * Math.PI * 2;
    d += `M${f(cx + Math.cos(a) * r1)} ${f(cy + Math.sin(a) * r1)}L${f(cx + Math.cos(a) * r2)} ${f(cy + Math.sin(a) * r2)}`;
  }
  return d;
};
ICONS.solar = [
  line(rays(8, 22, 29), 'glyph', 5), fill(ell(32, 32, 15, 15), 'glyph'), fill(ell(32, 32, 9, 9), 'glyph2', 0.35),
];
ICONS.wind = [
  line('M6 22H38C48 22 50 8 40 8C35 8 33 12 33 14', 'glyph', 5.5),
  line('M6 34H48C58 34 58 48 48 48C43 48 41 44 41 42', 'glyph', 5.5),
  line('M14 46H30', 'glyph', 5, 0.75),
];
ICONS.hydro = [
  fill('M32 4C32 4 12 28 12 40C12 52 21 60 32 60C43 60 52 52 52 40C52 28 32 4 32 4Z', 'glyph'),
  fill(ell(24, 42, 4.5, 8.5, 20), 'glyph2', 0.4),
];
ICONS.terra = [
  fill('M2 56L24 16L36 36L44 24L62 56Z', 'glyph'),
  fill('M24 16L30 26L24 25L18 27Z', 'glyph2', 0.5),
  fill('M44 24L50 34L44 33L38 35Z', 'glyph2', 0.5),
];
ICONS.flora = [
  fill('M10 54C6 28 24 8 56 8C58 38 40 58 10 54Z', 'glyph'),
  line('M10 54C22 42 34 30 46 20', 'glyph2', 3.5, 0.55),
  line('M26 36L22 24M34 28L36 18', 'glyph2', 2.8, 0.5),
];
ICONS.volt = [
  fill(poly(38, 3, 10, 37, 27, 37, 21, 61, 54, 24, 35, 24), 'glyph'),
  fill(poly(38, 3, 10, 37, 27, 37, 33, 26, 35, 24), 'glyph2', 0.28),
];
ICONS.lunar = [
  fill('M42 5C30 7 22 17 22 30C22 44 32 56 48 58C40 62 28 62 20 54C8 42 10 22 24 12C30 7 36 5 42 5Z', 'glyph'),
  fill('M50 14L52 20L58 22L52 24L50 30L48 24L42 22L48 20Z', 'glyph'),
  fill('M54 36L55 39L58 40L55 41L54 44L53 41L50 40L53 39Z', 'glyph', 0.9),
];

// ---- navigation (selected = coloured, unselected = greyed in code) ----
ICONS.navHome = [
  fill('M32 6L58 28V55Q58 59 54 59H10Q6 59 6 55V28Z', '#FFD66B'),
  fill('M32 6L58 28H6Z', '#34C88A'),
  fill('M32 6L32 28H6Z', '#52E0A5'),
  fill(rr(25, 36, 14, 23, 4), '#8A5A3C'),
  fill(rr(12, 34, 9, 9, 2), '#9ADFF8'), fill(rr(43, 34, 9, 9, 2), '#9ADFF8'),
];
ICONS.navCards = [
  fill(rr(8, 14, 32, 44, 6), '#6C8CFF'), // back card
  fill(rr(8, 14, 16, 44, 6), '#8CA6FF', 0.55),
  fill(rr(22, 6, 34, 46, 6), '#FF8AB5'),
  fill(rr(22, 6, 17, 46, 6), '#FFB0CE', 0.55),
  fill('M39 18L42.4 26L51 27L44.6 32.8L46.4 41L39 36.8L31.6 41L33.4 32.8L27 27L35.6 26Z', '#FFFFFF'),
];

// ---- UI glyphs (24x24, stroked) ----
const GLYPHS = {
  check: "M5 12.5L10 17.5L19 7",
  close: "M6 6L18 18M18 6L6 18",
  chevR: "M9 5L16 12L9 19",
  chevL: "M15 5L8 12L15 19",
  chevD: "M5 9L12 16L19 9",
  back: "M19 12H5M11 6L5 12L11 18",
  plus: "M12 5V19M5 12H19",
  lock: "M6 11H18V20H6ZM8 11V8Q8 4 12 4Q16 4 16 8V11",
  eye: "M2 12Q6 5 12 5Q18 5 22 12Q18 19 12 19Q6 19 2 12Z" + ell(12, 12, 3, 3),
  eyeOff: "M2 12Q6 5 12 5Q18 5 22 12Q18 19 12 19Q6 19 2 12ZM4 4L20 20",
  mail: "M3 6H21V18H3ZM3.5 7L12 13.5L20.5 7",
  sliders: "M4 7H20M4 17H20M9 4V10M15 14V20",
  bell: "M6 16V11Q6 5 12 5Q18 5 18 11V16L20 18H4ZM10 20.5Q12 22.5 14 20.5",
  info: ell(12, 12, 9, 9) + "M12 11V17M12 7.5V8",
  clock: ell(12, 12, 9, 9) + "M12 7V12L15.5 14",
  user: ell(12, 8, 4, 4) + "M4.5 20Q4.5 13.5 12 13.5Q19.5 13.5 19.5 20",
  sparkle: "M12 3L14 10L21 12L14 14L12 21L10 14L3 12L10 10Z",
  phone: "M7 3H17Q18 3 18 4V20Q18 21 17 21H7Q6 21 6 20V4Q6 3 7 3ZM10 18H14",
  search: ell(10.5, 10.5, 6.5, 6.5) + "M15.5 15.5L21 21",
};

module.exports = { ICONS, GLYPHS };
