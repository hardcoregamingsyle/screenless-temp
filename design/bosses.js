// The Feed's crew: each one is a trick that apps use to keep you. 200x200 grid.
// body = drawn once. pupils = moves, so they can look at Moss. hurt = eyes while being hit. top = drawn over the eyes.
const { f, ell, rr, poly, fill, line } = require('./geo');

const eye = (x, y, r) => fill(ell(x, y, r, r * 1.08), '#FFFFFF');
const pupil = (x, y, r) => [fill(ell(x, y, r, r * 1.1), '#1A1030'), fill(ell(x - r * 0.35, y - r * 0.4, r * 0.32, r * 0.32), '#FFFFFF')];
const cross = (x, y, r) => line(`M${x - r} ${y - r}L${x + r} ${y + r}M${x + r} ${y - r}L${x - r} ${y + r}`, '#1A1030', r * 0.62);
const shine = (cx, cy, rx, ry, deg = -20) => fill(ell(cx, cy, rx, ry, deg), '#FFFFFF', 0.28);
const teeth = (x0, x1, y, h, n, c = '#FFFFFF') => {
  const w = (x1 - x0) / n;
  let d = '';
  for (let i = 0; i < n; i++) d += `M${f(x0 + i * w)} ${f(y)}L${f(x0 + (i + 0.5) * w)} ${f(y + h)}L${f(x0 + (i + 1) * w)} ${f(y)}Z`;
  return fill(d, c);
};

const BOSSES = {
  // Notifications: a fat red dot that never shuts up.
  ping: {
    body: [
      line('M30 70Q16 100 30 132M16 58Q-4 100 16 144', '#FF9AA0', 6, 0.7),
      line('M170 70Q184 100 170 132M184 58Q204 100 184 144', '#FF9AA0', 6, 0.7),
      fill('M78 172Q74 190 60 192H92Q94 182 92 172Z', '#A81E33'), fill('M122 172Q126 190 140 192H108Q106 182 108 172Z', '#A81E33'),
      fill(ell(100, 104, 70, 72), '#D62A42'), fill(ell(100, 98, 68, 68), '#FF4D5E'),
      shine(70, 60, 24, 13, -32),
      fill('M88 34Q86 16 100 14Q114 16 112 34Z', '#FFC21F'), fill(ell(100, 12, 6, 6), '#FFE27A'),
      line('M56 66L86 78M144 66L114 78', '#8E1428', 8),
      fill('M62 118Q100 112 138 118Q134 158 100 158Q66 158 62 118Z', '#4A0A1C'),
      fill(ell(100, 150, 22, 9), '#FF8FA0'), teeth(68, 132, 117, 12, 5),
    ],
    eyes: [[74, 92, 15], [126, 92, 15]],
  },
  // Autoplay: a hungry triangle that starts the next one before you can say no.
  autoplay: {
    body: [
      line('M60 176Q52 188 40 190M112 168Q120 186 134 188', '#5A2FB0', 9),
      fill('M40 34Q40 14 60 24L172 88Q188 100 172 112L60 178Q40 188 40 168Z', '#5B2BC4'),
      fill('M44 32Q46 20 60 28L166 90Q178 99 166 107L60 168Q46 176 46 160Z', '#8A55FF'),
      fill('M56 40Q58 34 66 38L112 65Q80 60 58 84Z', '#FFFFFF', 0.22),
      fill('M52 112Q94 96 140 106Q112 142 58 152Q50 134 52 112Z', '#220A4E'),
      teeth(54, 136, 109, 13, 6), fill('M62 150L70 137L80 146L90 131L100 139L108 126L116 131Q90 146 62 150Z', '#FFFFFF'),
      fill(ell(170, 40, 24, 24), '#FFFFFF'), fill(ell(170, 40, 19, 19), '#FFC21F'),
      line('M170 28V40L179 45', '#5A3A00', 5),
      line('M56 56L82 68M118 74L98 72', '#3B1590', 7),
    ],
    eyes: [[68, 82, 13], [104, 86, 12]],
  },
  // Infinite scroll: a paper worm with no end.
  scroll: {
    body: [
      fill(rr(26, 146, 148, 38, 19), '#B88746'), fill(rr(30, 146, 140, 30, 15), '#E9C98B'),
      line('M52 156H92M106 156H148M60 166H120', '#B88746', 4, 0.7),
      fill('M50 150Q34 120 58 98Q86 74 66 44L134 40Q156 74 136 104Q120 128 146 152Z', '#D9B06B'),
      fill('M56 148Q44 122 66 102Q92 78 76 48L128 46Q146 76 126 102Q110 126 136 150Z', '#FBE6B8'),
      line('M66 126H112M70 138H118M84 114H118', '#D9B06B', 5, 0.8),
      fill(rr(44, 16, 112, 78, 34), '#C2924F'), fill(rr(46, 14, 108, 72, 32), '#FFF0CC'),
      fill(ell(46, 50, 14, 34), '#B88746'), fill(ell(46, 50, 7, 22), '#7A5222'),
      fill(ell(154, 50, 14, 34), '#B88746'), fill(ell(154, 50, 7, 22), '#7A5222'),
      line('M68 26L90 34M132 26L110 34', '#7A5222', 6),
      fill('M76 64Q100 58 124 64Q122 82 100 82Q78 82 76 64Z', '#4A2A0A'), fill('M92 74Q100 66 108 74L104 104Q100 112 96 104Z', '#FF7D8C'),
    ],
    eyes: [[84, 46, 12], [116, 46, 12]],
  },
  // Streak threats: a leech with someone's flame in its belly.
  leech: {
    body: [
      fill('M36 178Q18 150 34 110Q48 40 100 28Q152 40 166 110Q182 150 164 178Q132 194 100 180Q68 194 36 178Z', '#23604A'),
      fill('M44 170Q30 146 44 110Q58 48 100 38Q142 48 156 110Q170 146 156 170Q130 182 100 170Q70 182 44 170Z', '#3E9C78'),
      shine(66, 70, 11, 24, 24),
      fill(ell(100, 134, 40, 34), '#174536'), fill(ell(100, 134, 35, 29), '#0E3226'),
      fill('M100 108C104 120 120 126 120 141C120 152 111 159 100 159C89 159 80 152 80 141C80 132 88 126 91 117C95 120 98 114 100 108Z', '#FF7A18'),
      fill('M100 130C103 137 110 140 110 147C110 153 106 156 100 156C94 156 90 153 90 147C90 140 97 137 100 130Z', '#FFD25E'),
      fill(ell(100, 88, 22, 13), '#10261E'), teeth(82, 118, 80, 9, 5), teeth(84, 116, 97, -8, 4),
      line('M76 34Q64 14 50 16M124 34Q136 14 150 16', '#23604A', 7), fill(ell(48, 16, 8, 8), '#8CF0C4'), fill(ell(152, 16, 8, 8), '#8CF0C4'),
    ],
    eyes: [[78, 60, 12], [122, 60, 12]],
  },
  // Likes: pays you in hearts and keeps count of everything.
  goblin: {
    body: [
      fill('M66 150Q60 186 48 192H84Q90 176 88 160Z', '#B03070'), fill('M134 150Q140 186 152 192H116Q110 176 112 160Z', '#B03070'),
      fill('M30 92Q2 74 4 48Q30 48 48 74Z', '#D94C92'), fill('M170 92Q198 74 196 48Q170 48 152 74Z', '#D94C92'),
      fill('M100 172C40 138 24 108 28 76C32 44 74 32 100 62C126 32 168 44 172 76C176 108 160 138 100 172Z', '#C23A80'),
      fill('M100 162C48 132 33 104 36 78C40 52 76 44 100 72C124 44 160 52 164 78C167 104 152 132 100 162Z', '#FF6FB0'),
      shine(60, 68, 16, 10, -34),
      line('M58 78L86 90M142 78L114 90', '#8E1E58', 7),
      fill('M68 124Q100 136 132 124Q122 152 100 152Q78 152 68 124Z', '#4A0A2C'), teeth(74, 126, 127, 10, 6),
      fill(ell(166, 146, 22, 24), '#7A4B2A'), fill(ell(166, 148, 18, 19), '#A56B3E'), line('M156 126H176', '#FFC21F', 6),
      fill('M166 160C156 153 154 148 156 144C158 140 163 140 166 144C169 140 174 140 176 144C178 148 176 153 166 160Z', '#FF4D5E'),
    ],
    eyes: [[78, 102, 13], [122, 102, 13]],
  },
  // FOMO: a fog full of parties you are missing.
  fomo: {
    body: [
      fill('M28 178Q12 160 24 140Q4 118 26 96Q22 60 60 56Q76 22 112 34Q150 26 158 64Q194 74 184 108Q202 130 180 148Q186 174 158 178Q146 192 128 180Q112 194 96 180Q80 194 64 180Q44 192 28 178Z', '#4B5C8E'),
      fill('M36 168Q24 154 36 138Q18 118 38 100Q34 70 68 66Q82 36 112 46Q142 38 150 72Q180 82 172 108Q186 128 168 142Q172 164 150 166Q138 178 124 168Q110 180 96 168Q80 180 68 168Q48 178 36 168Z', '#7E93CC'),
      shine(72, 84, 18, 10, -28),
      fill(rr(4, 26, 52, 32, 14), '#FFFFFF'), fill(poly(28, 54, 44, 54, 42, 68), '#FFFFFF'), fill(ell(18, 42, 4, 4), '#FF7AA8'), fill(ell(30, 42, 4, 4), '#FFC21F'), fill(ell(42, 42, 4, 4), '#3D9BFF'),
      fill(rr(150, 14, 46, 30, 13), '#FFFFFF'), fill(poly(160, 40, 174, 40, 158, 54), '#FFFFFF'), line('M162 24V32M173 24V32M184 24V32', '#7E93CC', 5),
      line('M66 88Q76 78 88 86M134 88Q124 78 112 86', '#34426E', 6),
      fill('M82 134Q100 118 118 134Q120 154 100 154Q80 154 82 134Z', '#26325A'),
    ],
    eyes: [[78, 106, 14], [122, 106, 14]],
  },
  // The recommendation machine: all eyes, no face.
  algorithm: {
    body: [
      line('M44 150Q20 160 16 188M76 164Q66 180 70 194M124 164Q134 180 130 194M156 150Q180 160 184 188', '#0C1B33', 10),
      line('M44 150Q20 160 16 188M76 164Q66 180 70 194M124 164Q134 180 130 194M156 150Q180 160 184 188', '#2C8FFF', 3, 0.9),
      fill(poly(100, 14, 178, 54, 178, 134, 100, 174, 22, 134, 22, 54), '#0C1B33'),
      fill(poly(100, 22, 170, 58, 100, 94, 30, 58), '#23406E'), fill(poly(28, 64, 97, 99, 97, 166, 28, 131), '#152B50'), fill(poly(172, 64, 103, 99, 103, 166, 172, 131), '#0F2140'),
      line('M40 76V96L56 106M40 120L60 130V146M160 76V96L146 104M160 122L140 132V148M74 44L100 34L126 44', '#2C8FFF', 3, 0.8),
      fill(ell(100, 96, 42, 42), '#081226'), fill(ell(60, 60, 13, 9, -24), '#5CF2FF'), fill(ell(140, 60, 13, 9, 24), '#5CF2FF'),
      fill(ell(60, 60, 5, 7, -24), '#081226'), fill(ell(140, 60, 5, 7, 24), '#081226'),
      fill(ell(48, 114, 9, 11), '#5CF2FF'), fill(ell(48, 114, 3.5, 7), '#081226'), fill(ell(152, 114, 9, 11), '#5CF2FF'), fill(ell(152, 114, 3.5, 7), '#081226'),
    ],
    eyes: [[100, 96, 34]],
  },
  // The one that runs them all.
  feed: {
    body: [
      fill('M22 190Q2 150 20 96Q30 30 100 22Q170 30 180 96Q198 150 178 190Z', '#120824'),
      fill('M32 186Q14 148 30 98Q40 42 100 34Q160 42 170 98Q186 148 168 186Z', '#2E1454'),
      fill(poly(46, 44, 40, 4, 64, 26, 80, 0, 98, 24, 118, 0, 136, 26, 160, 4, 154, 44), '#FFC21F'), fill(poly(46, 44, 44, 30, 156, 30, 154, 44), '#E09B00'),
      fill(ell(100, 38, 6, 6), '#FF4D5E'), fill(ell(68, 38, 4.5, 4.5), '#5CF2FF'), fill(ell(132, 38, 4.5, 4.5), '#5CF2FF'),
      line('M52 66L88 80M148 66L112 80', '#0A0416', 9),
      fill('M36 118Q100 100 164 118Q172 176 100 180Q28 176 36 118Z', '#0A0416'),
      fill('M50 172Q100 146 150 172Q126 180 100 180Q74 180 50 172Z', '#FF3D7F'),
      fill(rr(44, 112, 18, 28, 4), '#5CF2FF'), fill(rr(66, 108, 18, 32, 4), '#FFFFFF'), fill(rr(90, 106, 20, 34, 4), '#FF7AA8'), fill(rr(116, 108, 18, 32, 4), '#FFFFFF'), fill(rr(138, 112, 18, 28, 4), '#FFE27A'),
      line('M48 120H58M48 127H55M70 117H80M70 124H77M95 115H105M95 122H102M120 117H130M120 124H127M142 120H152M142 127H149', '#120824', 2.6, 0.55),
      line('M14 130Q-2 120 2 100M186 130Q202 120 198 100', '#2E1454', 9), fill(ell(2, 96, 9, 9), '#FF3D7F'), fill(ell(198, 96, 9, 9), '#FF3D7F'),
    ],
    eyes: [[70, 88, 15], [130, 88, 15]],
  },
};

// Pupils and hurt marks come from the eye list, so every boss can look around and wince.
const out = {};
for (const [id, b] of Object.entries(BOSSES)) {
  const whites = b.eyes.map(([x, y, r]) => eye(x, y, r));
  out[`${id}.body`] = b.body.concat(whites);
  out[`${id}.pupils`] = b.eyes.flatMap(([x, y, r]) => pupil(x, y, r * 0.55));
  out[`${id}.hurt`] = b.eyes.map(([x, y, r]) => cross(x, y, r * 0.5));
}
module.exports = { BOSS_ART: out, BOSS_IDS: Object.keys(BOSSES) };
