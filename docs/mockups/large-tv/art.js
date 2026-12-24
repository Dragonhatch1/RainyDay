// Pixel art for the 2x2 and 3x3 Weather TVs, drawn at texture resolution (32 px per block).
// Works in a browser (index.html) and in Node (export.js). TVArt.draw(size, weather, frame, 'man' | 'woman', [w, h]) -> {w, h, data}
// With [w, h] only the picture is drawn, at that size, for the flat screens in cabinet.js.
(function (root) {
  const FRAMES = 24;
  const WEATHER = ['clear', 'cloudy', 'drizzle', 'steady', 'heavy', 'storm', 'hail', 'thundering', 'static'];
  const LABEL = { clear: 'CLEAR', cloudy: 'CLOUDY', drizzle: 'DRIZZLE', steady: 'STEADY RAIN', heavy: 'HEAVY RAIN', storm: 'STORM', hail: 'HAIL', thundering: 'THUNDER', static: 'NO SIGNAL' };
  const SKY = {
    clear: ['3f7fd0', '7fb6ee'], cloudy: ['6d8fb5', 'a9bfd4'], drizzle: ['5f7c9c', '93a9bd'], steady: ['4a6080', '74889f'],
    heavy: ['2c3a58', '4a5c7c'], storm: ['171d33', '343f60'], hail: ['4d6484', '8ba3bd'], thundering: ['2a2540', '5b4a6e']
  };
  const CLOUD = {
    cloudy: ['f4f6f8', 'cfd6de', 'a7b1bd'], drizzle: ['dfe4ea', 'b7c0cb', '8f9aa8'], steady: ['b4bdc8', '8f99a7', '6d7786'],
    heavy: ['8b94a3', '697282', '4c5464'], storm: ['6b7284', '4d5366', '353a4b'], hail: ['e3e9ef', 'b5c0cc', '8a97a6'], thundering: ['8a8198', '675f78', '474058']
  };
  // 3x5 letters, one digit per row (N is 4 wide, or it reads as M)
  const wide = ch => ch === 'N' ? 4 : 3, textWidth = s => [...s].reduce((n, ch) => n + wide(ch) + 1, -1);
  const FONT = { A: '25755', B: '65656', C: '34443', D: '65556', E: '74647', F: '74644', G: '34553', H: '55755', I: '72227', K: '55655', L: '44447', M: '57755', N: '9db99', O: '75557', R: '65655', S: '34216', T: '72222', U: '55557', V: '55552', W: '55775', Y: '55222', Z: '71247', ' ': '00000' };

  const rgb = h => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)];
  const hash = n => { const s = Math.sin(n * 127.1 + 11.7) * 43758.5453; return s - Math.floor(s); };

  class Layer {
    constructor(w, h) { this.w = w; this.h = h; this.d = new Uint8ClampedArray(w * h * 4); this.clip = [0, 0, w, h]; }
    px(x, y, c) {
      x = Math.round(x); y = Math.round(y); const k = this.clip;
      if (x < k[0] || y < k[1] || x >= k[2] || y >= k[3]) return;
      const i = (y * this.w + x) * 4, v = rgb(c); this.d[i] = v[0]; this.d[i + 1] = v[1]; this.d[i + 2] = v[2]; this.d[i + 3] = 255;
    }
    rect(x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.px(x + i, y + j, c); }
    disc(cx, cy, r, c) { for (let y = Math.floor(cy - r); y <= cy + r; y++) for (let x = Math.floor(cx - r); x <= cx + r; x++) if ((x - cx) ** 2 + (y - cy) ** 2 <= r * r + 0.4) this.px(x, y, c); }
    line(x0, y0, x1, y1, c, t = 1) { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1); for (let i = 0; i <= n; i++) this.rect(Math.round(x0 + (x1 - x0) * i / n), Math.round(y0 + (y1 - y0) * i / n), t, t, c); }
    text(s, x, y, c) { for (const ch of s) { const g = FONT[ch] || FONT[' '], n = wide(ch); for (let r = 0; r < 5; r++) for (let b = 0; b < n; b++) if (parseInt(g[r], 16) >> (n - 1 - b) & 1) this.px(x + b, y + r, c); x += n + 1; } }
    sky(x, y, w, h, a, b) { const p = rgb(a), q = rgb(b), n = 7; for (let j = 0; j < h; j++) { const t = Math.floor(j / h * n) / (n - 1); this.rect(x, y + j, w, 1, p.map((v, i) => Math.round(v + (q[i] - v) * t).toString(16).padStart(2, '0')).join('')); } }
    alpha(x, y) { return x >= 0 && y >= 0 && x < this.w && y < this.h ? this.d[(y * this.w + x) * 4 + 3] : 0; }
    stamp(l, outline) { // paste another layer, with a dark outline so it reads on any sky
      const put = (x, y, r, g, b) => this.px(x, y, [r, g, b].map(v => v.toString(16).padStart(2, '0')).join(''));
      for (let y = 0; y < l.h; y++) for (let x = 0; x < l.w; x++) {
        const i = (y * l.w + x) * 4;
        if (l.d[i + 3]) put(x, y, l.d[i], l.d[i + 1], l.d[i + 2]);
        else if (outline && (l.alpha(x - 1, y) || l.alpha(x + 1, y) || l.alpha(x, y - 1) || l.alpha(x, y + 1))) this.px(x, y, outline);
      }
    }
  }

  const flashing = (w, f) => w === 'storm' ? [5, 6, 8, 17, 18].includes(f) : w === 'thundering' ? [10, 11, 13].includes(f) : false;

  function sun(L, cx, cy, r, f) {
    const long = f % 12 < 6;
    for (let k = 0; k < 8; k++) { const a = k * Math.PI / 4, e = (k % 2 === 0) === long ? 5 : 3; for (let d = r + 2; d < r + 2 + e; d++) L.px(cx + Math.cos(a) * d, cy + Math.sin(a) * d, 'ffd84a'); }
    L.disc(cx, cy, r, 'f2b92e'); L.disc(cx - 0.6, cy - 0.6, r - 1, 'ffd84a'); L.disc(cx - r * .3, cy - r * .3, r * .45, 'fff0a0');
  }
  function cloud(L, cx, cy, s, c) {
    const puffs = [[-8, 2, 4], [-3, -2, 5.6], [4, -1, 5], [9, 2.4, 3.6]];
    const body = (dx, dy, col, cut) => { for (const [x, y, r] of puffs) L.disc(cx + (x + dx) * s, cy + (y + dy) * s, (r - cut) * s, col); };
    body(0, 0, c[2], 0); L.rect(Math.round(cx - 9 * s), Math.round(cy + 2 * s), Math.round(19 * s), Math.round(4 * s), c[2]);
    body(-.3, -.8, c[1], .5); body(-.8, -1.7, c[0], 1.7);
  }
  function bolt(L, x, y, s, c) { const p = [[3, 0], [0, 6], [3, 6], [0, 13]]; for (let i = 0; i < 3; i++) L.line(x + p[i][0] * s, y + p[i][1] * s, x + p[i + 1][0] * s, y + p[i + 1][1] * s, c, 2); }
  function rain(L, box, n, len, slant, loops, cols, f) {
    const [x, y, w, h] = box, old = L.clip; L.clip = [x, y, x + w, y + h];
    for (let i = 0; i < n; i++) {
      const H = h + len, py = (hash(i + 3) * H + loops * H * f / FRAMES) % H - len, bx = Math.floor((i + hash(i + 60) * .8) / n * w);
      for (let k = 0; k < len; k++) L.px(x + ((bx - Math.floor((py + k) * slant)) % w + w) % w, y + Math.floor(py) + k, cols[i % cols.length]);
    }
    L.clip = old;
  }
  function hail(L, box, n, f) {
    const [x, y, w, h] = box, old = L.clip; L.clip = [x, y, x + w, y + h];
    for (let i = 0; i < n; i++) { const H = h + 3, py = Math.floor((hash(i + 9) * H + 2 * H * f / FRAMES) % H) - 3, bx = Math.floor((i + .2 + hash(i) * .5) / n * w); L.rect(x + bx, y + py, 2, 2, 'ffffff'); L.px(x + bx + 1, y + py + 1, 'b9cbe0'); }
    L.clip = old;
  }

  /** Extra clouds behind the main one. Hail has a second cloud of its own size instead (twin). */
  const EXTRA = { steady: 1, heavy: 2, storm: 3 };

  /** The weather itself: icon centred on cx,cy, with anything falling kept inside box. */
  function weather(L, w, cx, cy, s, box, f, extra = 0, twin = 0) {
    const sway = Math.round(Math.sin(f / FRAMES * Math.PI * 2)), c = CLOUD[w], blue = ['a6d3ff', '6fa8ea'];
    if (w === 'clear') return sun(L, cx, cy + 1, Math.round(7 * s), f);
    if (w === 'cloudy') { sun(L, cx + 6 * s, cy - 3 * s, Math.round(5 * s), f); return cloud(L, cx - 1 + sway, cy + 3 * s, s, c); }
    const under = [box[0], Math.round(cy + 4 * s), box[2], box[1] + box[3] - Math.round(cy + 4 * s)];
    const area = box[2] / 22;
    if (w === 'drizzle') rain(L, under, Math.round(6 * area), 2, 0, 1, blue, f);
    if (w === 'steady') rain(L, under, Math.round(11 * area), 3, 0, 2, blue, f);
    if (w === 'heavy') rain(L, under, Math.round(20 * area), 4, .25, 3, blue, f);
    if (w === 'storm') rain(L, under, Math.round(20 * area), 4, .7, 3, blue, f);
    if (w === 'hail') hail(L, under, Math.round(8 * area), f);
    if (flashing(w, f)) bolt(L, cx - 2 * s, cy + 5 * s, s, 'fff3a0'); else if (w === 'storm' || w === 'thundering') bolt(L, cx - 2 * s, cy + 5 * s, s, 'e8b830');
    // smaller, darker clouds behind the main one: left, then right, then high up in the middle
    const back = flashing(w, f) ? ['c3cadb', '9aa3ba', '767f99'] : [c[1], c[2], { steady: '5a6474', heavy: '363d4d' }[w] || '262a38'], far = flashing(w, f) ? ['a3adc4', '858fa8', '6c758d'] : ['3a4053', '2b3042', '202433'];
    for (const [dx, dy, k, col] of [[-15, -3, .75], [12.5, -4, .7], [3, -8, .8, far]].slice(0, extra).reverse()) cloud(L, cx + dx * s - sway, cy + dy * s, s * k, col || back);
    if (twin) cloud(L, cx + twin + sway, cy - 1, s, ['c6d0da', '9facba', '7a8898']); // a second cloud, 1 px higher and tucked behind the main one
    cloud(L, cx + (w === 'storm' ? 0 : sway), cy, s, flashing(w, f) ? ['ffffff', 'd5dbea', '9aa3ba'] : c);
  }

  /** Umbrella with its canopy centred on the handle, and the hand that holds it. */
  function brolly(L, cx, top, by, skin) {
    const ux = cx - 8, uy = top - 8; L.line(ux, uy + 5, ux, by + 5, '6a4a2c'); L.rect(ux - 1, by + 1, 3, 3, skin); L.px(ux, uy - 1, '6a4a2c');
    for (let j = 0; j < 7; j++) { const q = [3, 6, 8, 9, 10, 11, 11][j]; for (let i = -q; i <= q; i++) if (j < 6 || (i + 14) % 7 !== 0) L.px(ux + i, uy + j, Math.floor((i / q + 1) * 2.49) % 2 ? 'f2f2ee' : '2f8f9d'); }
  }

  /** The weatherman. cx = middle of his head, top = top of his hair. full = legs and pointer stick too. */
  function man(W, H, cx, top, w, f, full, clip) {
    const L = new Layer(W, H); L.clip = clip;
    const coat = full && (w === 'heavy' || w === 'storm'), [J, Jd, Jl] = coat ? ['f0c22e', 'c4931c', 'ffe07a'] : ['9c3345', '702231', 'bb4a5c'];
    const skin = 'e8b48c', shade = 'c98f68', hair = '5a3620', hairL = '7a4d2e', nod = f % 12 < 6 ? 0 : 1, x = cx - 6, y = top, by = top + 15;
    if (full) { // legs
      L.rect(cx - 6, by + 17, 12, 4, '2b2f45'); L.rect(cx - 6, by + 21, 5, 10, '2b2f45'); L.rect(cx + 1, by + 21, 5, 10, '2b2f45'); L.rect(cx - 6, by + 21, 1, 10, '3e4461');
      L.rect(cx - 7, by + 31, 6, 2, coat ? '3f8f5a' : '15161c'); L.rect(cx + 1, by + 31, 7, 2, coat ? '3f8f5a' : '15161c');
    }
    // body
    L.rect(cx - 9, by + 1, 18, 17, J); L.rect(cx - 7, by, 14, 1, J); L.rect(cx - 9, by + 2, 1, 16, Jl); L.rect(cx + 6, by + 5, 3, 13, Jd);
    if (coat) { L.rect(cx, by + 1, 1, 17, Jd); for (let k = 4; k < 17; k += 4) L.px(cx + 1, by + k, '5a4410'); }
    else { for (let k = 0; k < 9; k++) { const q = Math.max(0, 4 - (k >> 1)); L.rect(cx - q, by + k, q * 2, 1, 'f3f3ee'); } L.rect(cx - 1, by, 2, 2, 'e0a52a'); L.rect(cx - 1, by + 2, 2, 7, 'ffcb45'); L.px(cx, by + 4, 'e0a52a'); L.px(cx, by + 7, 'e0a52a'); L.rect(cx - 1, by + 10, 1, 8, Jd); L.rect(cx + 3, by + 8, 3, 1, 'f3f3ee'); }
    // far arm: hangs down, or holds the umbrella
    const umbrella = full && ['drizzle', 'steady', 'heavy'].includes(w);
    if (umbrella) { L.line(cx - 10, by + 3, cx - 11, by + 9, Jd, 3); L.line(cx - 11, by + 8, cx - 9, by + 4, J, 2); }
    else { L.rect(cx - 12, by + 2, 4, 12, Jd); L.rect(cx - 12, by + 2, 1, 11, J); L.rect(cx - 12, by + 14, 3, 3, skin); }
    // head
    L.rect(cx - 2, by - 2, 4, 3, shade);
    L.rect(x, y + 3, 12, 9, skin); L.rect(x + 1, y + 12, 10, 1, skin); L.rect(x + 2, y + 13, 8, 1, shade); L.rect(x + 11, y + 6, 1, 6, shade); L.rect(x - 1, y + 7, 1, 2, shade);
    L.rect(x, y + 1, 12, 3, hair); L.rect(x + 1, y, 10, 1, hair); L.rect(x, y + 4, 1, 3, hair); L.rect(x + 11, y + 4, 1, 3, hair); L.rect(x + 2, y + 1, 5, 1, hairL); L.rect(x + 1, y + 4, 3, 1, hair);
    if (w === 'clear') { L.rect(x + 1, y + 6, 10, 1, '15161c'); L.rect(x + 2, y + 7, 4, 2, '15161c'); L.rect(x + 7, y + 7, 4, 2, '15161c'); L.px(x + 3, y + 7, '6d86a8'); L.px(x + 8, y + 7, '6d86a8'); }
    else {
      const worried = ['storm', 'hail', 'thundering'].includes(w), blink = f === 3 || f === 15;
      L.rect(x + 3, y + (worried ? 4 : 5), 2, 1, hair); L.rect(x + 8, y + (worried ? 4 : 5), 2, 1, hair);
      if (blink) { L.rect(x + 3, y + 7, 2, 1, shade); L.rect(x + 8, y + 7, 2, 1, shade); }
      else for (const e of [3, 8]) { L.rect(x + e, y + 6, 2, 2, 'ffffff'); L.rect(x + e + 1, y + 6, 1, 2, '1e2a44'); }
    }
    L.px(x + 6, y + 8, shade); L.px(x + 7, y + 9, shade);
    L.rect(x + 3, y + 10, 7, 1, hair); // moustache
    if (f % 6 < 3) L.rect(x + 5, y + 11, 3, 1, '8c3b34'); else L.rect(x + 5, y + 11, 3, 2, '6b221f');
    if (w === 'hail') { L.rect(x - 1, y + 3, 14, 1, 'd9a51c'); L.rect(x, y, 12, 3, 'ffcf3a'); L.rect(x + 2, y - 2, 8, 2, 'ffcf3a'); L.rect(x + 5, y - 2, 2, 5, 'ffe58a'); }
    if (w === 'storm') { if (coat) { L.rect(x, y - 1, 12, 4, J); L.rect(x + 2, y - 2, 8, 1, Jl); L.rect(x - 3, y + 3, 17, 1, Jd); } else for (let k = 0; k < 4; k++) L.rect(x - 2 - (f + k) % 2, y + k, 3, 1, hair); }
    if (w === 'thundering') for (let k = 0; k < 5; k++) L.rect(x + 1 + k * 2 + (flashing(w, f) ? 0 : k % 2), y - 2, 1, 2, hair); // hair on end
    // pointing arm
    const hx = cx + (full ? 16 : 15), hy = by + (full ? 0 : 1) + nod;
    L.line(cx + 7, by + 3, hx - 3, hy + 1, Jd, 4); L.line(cx + 7, by + 2, hx - 3, hy, J, 3); L.rect(hx - 1, hy, 1, 4, 'f3f3ee'); L.rect(hx, hy, 3, 3, skin); L.px(hx + 2, hy + 2, shade);
    if (full) { const r = umbrella ? 6 : 11, u = umbrella ? 4 : 6; L.line(hx + 3, hy, hx + r, hy - u, 'd9c08a'); L.rect(hx + r, hy - u - 1, 2, 2, 'f04a3c'); } else L.rect(hx + 3, hy, 3, 1, skin);
    if (umbrella) brolly(L, cx, top, by, skin);
    return L;
  }

  /** The weatherwoman: same spot, same pose and same kinds of gear as the weatherman. */
  function woman(W, H, cx, top, w, f, full, clip) {
    const L = new Layer(W, H); L.clip = clip;
    const coat = full && (w === 'heavy' || w === 'storm'), [J, Jd, Jl] = coat ? ['f0c22e', 'c4931c', 'ffe07a'] : ['e9788a', 'c2566b', 'f6a3ae'];
    const skin = 'f3cda8', shade = 'd9a27c', night = !full && ['heavy', 'storm', 'thundering'].includes(w), hair = night ? '3a3558' : '1d1a26', hairL = night ? '6c6596' : '4a4560', nod = f % 12 < 6 ? 0 : 1, x = cx - 6, y = top, by = top + 15;
    const umbrella = full && ['drizzle', 'steady', 'heavy'].includes(w), windy = w === 'storm', blow = windy ? 1 + Math.floor(f / 3) % 2 : 0;
    // long straight hair behind the shoulders
    L.rect(x - 1, y + 3, 14, 15, hair); L.rect(x - 1, y + 5, 1, 12, hairL);
    if (windy) for (let k = 0; k < 9; k++) L.rect(x - 2 - Math.min(4, (k >> 1) + blow), y + 7 + k, 6, 1, k % 4 === 1 ? hairL : hair);
    if (full) { // legs, shoes, skirt
      for (const lx of [cx - 5, cx + 1]) { L.rect(lx, by + 24, 4, 8, skin); L.rect(lx + 3, by + 24, 1, 8, shade); if (coat) { L.rect(lx, by + 27, 4, 5, '3f8f5a'); L.rect(lx, by + 27, 1, 5, '5fb57b'); } L.rect(lx, by + 31, 5, 2, coat ? '2f7046' : '2b2f45'); }
      L.rect(cx - 6, by + 15, 12, 4, '2f3a66'); L.rect(cx - 7, by + 18, 14, 7, '2f3a66'); L.rect(cx - 7, by + 18, 1, 7, '4a5890'); L.rect(cx - 2, by + 19, 1, 6, '222a4c'); L.rect(cx + 3, by + 19, 1, 6, '222a4c');
    }
    // jacket, nipped in at the waist
    const len = full ? 16 : 18; L.rect(cx - 7, by, 14, 1, J);
    for (let k = 1; k < len; k++) { const q = k < 6 ? 8 : k < 12 ? 7 : 8; L.rect(cx - q, by + k, q * 2, 1, J); L.px(cx - q, by + k, Jl); L.rect(cx + q - 2, by + k, 2, 1, Jd); }
    if (coat) { L.rect(cx, by + 1, 1, len - 1, Jd); for (let k = 4; k < len; k += 4) L.px(cx + 1, by + k, '5a4410'); }
    else { for (let k = 0; k < 7; k++) { const q = Math.max(1, 4 - (k >> 1)); L.rect(cx - q, by + k, q * 2, 1, 'ffffff'); } L.rect(cx - 2, by, 4, 1, skin); L.rect(cx - 1, by + 1, 2, 1, skin); L.rect(cx, by + 7, 1, len - 7, Jd); L.px(cx + 1, by + 9, 'fff3d0'); L.px(cx + 1, by + 12, 'fff3d0'); L.rect(cx + 4, by + 4, 2, 2, 'ffd84a'); }
    if (!windy) { L.rect(x - 1, by, 2, 5, hair); L.rect(x + 11, by, 2, 4, hair); L.px(x - 1, by + 2, hairL); } // hair over the shoulders
    // far arm: hangs down, or holds the umbrella
    if (umbrella) { L.line(cx - 9, by + 3, cx - 10, by + 9, Jd, 3); L.line(cx - 10, by + 8, cx - 9, by + 4, J, 2); }
    else { L.rect(cx - 11, by + 2, 3, 12, Jd); L.rect(cx - 11, by + 2, 1, 12, J); L.rect(cx - 11, by + 14, 3, 3, skin); }
    // head: face, straight fringe, locks either side
    L.rect(cx - 2, by - 2, 4, 3, shade);
    L.rect(x + 1, y + 3, 10, 8, skin); L.rect(x + 2, y + 11, 8, 1, skin); L.rect(x + 3, y + 12, 6, 1, skin); L.rect(x + 4, y + 13, 4, 1, shade);
    L.rect(x + 1, y, 10, 1, hair); L.rect(x, y + 1, 12, 4, hair); L.rect(x, y + 5, 1, 8, hair); L.rect(x + 11, y + 5, 1, 8, hair); L.px(x + 1, y + 5, hair); L.px(x + 10, y + 5, hair);
    L.rect(x + 2, y + 2, 6, 1, hairL); L.px(x + 8, y + 3, hairL);
    if (w === 'clear') { L.rect(x + 1, y + 6, 10, 1, '15161c'); L.rect(x + 2, y + 7, 4, 2, '15161c'); L.rect(x + 7, y + 7, 4, 2, '15161c'); L.px(x + 3, y + 7, '6d86a8'); L.px(x + 8, y + 7, '6d86a8'); }
    else {
      if (f === 3 || f === 15) for (const e of [3, 8]) L.rect(x + e, y + 7, 2, 1, hair);
      else for (const e of [3, 8]) { L.rect(x + e, y + 6, 2, 2, 'ffffff'); L.rect(x + e + 1, y + 6, 1, 2, '2a1c1a'); L.rect(x + e, y + 5, 2, 1, hair); }
      L.px(x + 2, y + 9, 'f0a898'); L.px(x + 10, y + 9, 'f0a898');
    }
    L.px(x + 6, y + 8, shade);
    if (f % 6 < 3) L.rect(x + 5, y + 10, 3, 1, 'c8435a'); else { L.rect(x + 5, y + 10, 3, 1, 'c8435a'); L.rect(x + 5, y + 11, 3, 1, '7a2433'); }
    if (w === 'hail') { L.rect(x - 1, y + 3, 14, 1, 'd9a51c'); L.rect(x, y, 12, 3, 'ffcf3a'); L.rect(x + 2, y - 2, 8, 2, 'ffcf3a'); L.rect(x + 5, y - 2, 2, 5, 'ffe58a'); }
    if (windy && coat) { L.rect(x, y - 1, 12, 4, J); L.rect(x + 2, y - 2, 8, 1, Jl); L.rect(x - 3, y + 3, 17, 1, Jd); }
    if (w === 'thundering') for (let k = 0; k < 5; k++) L.rect(x + 1 + k * 2 + (flashing(w, f) ? 0 : k % 2), y - 2, 1, 2, hair);
    // pointing arm
    const hx = cx + (full ? 16 : 15), hy = by + (full ? 0 : 1) + nod;
    L.line(cx + 6, by + 3, hx - 3, hy + 1, Jd, 3); L.line(cx + 6, by + 2, hx - 3, hy, J, 3); L.rect(hx - 1, hy, 1, 3, coat ? Jl : 'ffffff'); L.rect(hx, hy, 3, 3, skin); L.px(hx + 2, hy + 2, shade);
    if (full) { const r = umbrella ? 6 : 11, u = umbrella ? 4 : 6; L.line(hx + 3, hy, hx + r, hy - u, 'd9c08a'); L.rect(hx + r, hy - u - 1, 2, 2, 'f04a3c'); } else L.rect(hx + 3, hy, 3, 1, skin);
    if (umbrella) brolly(L, cx, top, by, skin);
    return L;
  }

  function cabinet(L, S, sw, sh) {
    L.rect(0, 0, S, S, '1e1f24'); L.rect(1, 1, S - 2, S - 2, '34363c'); L.rect(1, 1, S - 2, 2, '4e515a'); L.rect(1, 1, 2, S - 2, '4e515a'); L.rect(S - 3, 3, 2, S - 4, '2c2e34'); L.rect(3, S - 3, S - 4, 2, '2c2e34');
    L.rect(4, 4, sw + 2, sh + 2, '15161a'); const y = 5 + sh + 3;
    L.rect(6, y, 4, 2, 'c83c3c'); L.px(6, y, 'ff7a6e');
    for (let x = 16; x < S - 24; x += 3) L.rect(x, y - 1, 1, 4, '1e1f24'); // speaker
    for (const x of [S - 18, S - 11]) { L.rect(x, y - 1, 4, 4, '5a5e68'); L.rect(x, y - 1, 4, 1, '7b808c'); L.px(x + 2, y, '1e1f24'); }
  }
  function noise(L, x, y, w, h, f) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const v = Math.floor(40 + hash((i >> 1) + (j >> 1) * 91 + (f % 8) * 733) * 190).toString(16).padStart(2, '0'); L.px(x + i, y + j, v + v + v); } }
  function ticker(L, x, y, w, h, s) { L.rect(x, y, w, h, 'f4f2ea'); L.rect(x, y, w, 1, 'c83c3c'); L.text(s, x + Math.round((w - textWidth(s)) / 2), y + Math.ceil((h - 4) / 2), '1c2438'); }

  /** 2x2: close-up. He stands in front of the sky itself and points with his hand. */
  function tv2(w, f, person, g) {
    const [sw, sh] = g || [54, 45], sx = g ? 0 : 5, sy = sx, L = g ? new Layer(sw, sh) : new Layer(64, 64), ex = sw - 54, ey = sh - 45; if (!g) cabinet(L, 64, sw, sh);
    const all = [sx, sy, sx + sw, sy + sh]; L.clip = all;
    if (w === 'static') { noise(L, sx, sy, sw, sh, f); return L; }
    const h = sh - 9, sky = flashing(w, f) ? ['7f88a8', 'b4bcd4'] : SKY[w]; L.sky(sx, sy, sw, h, ...sky);
    L.clip = [sx, sy, sx + sw, sy + h];
    const twin = w === 'hail' ? -16 : 0, s = twin ? .8 : EXTRA[w] ? .9 : g ? 1.1 : .95;
    weather(L, w, sx + 39 + Math.round(ex * .6) + (twin ? 5 : 0), sy + 12 + Math.round(ey * .4), s, [sx + 26, sy, sw - 26, h], f, EXTRA[w], twin);
    L.stamp(person(L.w, L.h, sx + 13 + (g ? 1 : 0), sy + 5 + ey, w, f, false, L.clip), '1b1d2b');
    L.clip = all; ticker(L, sx, sy + h, sw, 9, LABEL[w]); return L;
  }

  /** 3x3: the whole studio. Weather map on the wall, pointer stick, and an outfit to suit the weather. */
  function tv3(w, f, person, g) {
    const [sw, sh] = g || [86, 77], sx = g ? 0 : 5, sy = sx, L = g ? new Layer(sw, sh) : new Layer(96, 96), ex = sw - 86, ey = sh - 77; if (!g) cabinet(L, 96, sw, sh);
    const all = [sx, sy, sx + sw, sy + sh]; L.clip = all;
    if (w === 'static') { noise(L, sx, sy, sw, sh, f); const bx = sx + (ex >> 1), by = sy + (ey >> 1), b = ['e8e8e8', 'd8c840', '45c0c8', '48b050', 'b84fb0', 'c83c3c', '3c50c0']; b.forEach((c, i) => L.rect(bx + 15 + i * 8, by + 22, 8, 22, c)); L.rect(bx + 15, by + 44, 56, 11, '15161a'); L.text(LABEL.static, bx + 26, by + 47, 'f4f2ea'); return L; }
    L.rect(sx, sy, sw, 60 + ey, '24506b'); for (let x = 0; x < sw; x += 8) L.rect(sx + x, sy, 1, 60 + ey, '1d4259'); // studio wall
    L.rect(sx, sy + ey + 59, sw, 9, '7a5638'); L.rect(sx, sy + ey + 59, sw, 1, '9a714c'); for (let x = 4; x < sw; x += 14) L.rect(sx + x, sy + ey + 60, 1, 8, '644429'); // floor
    // weather map
    const mx = sx + 33, my = sy + 4, mw = 50 + ex, mh = 51 + ey; L.rect(mx - 2, my - 2, mw + 4, mh + 4, '15161a'); L.rect(mx - 1, my - 1, mw + 2, mh + 2, 'c9ced8');
    L.sky(mx, my, mw, mh, ...(flashing(w, f) ? ['7f88a8', 'b4bcd4'] : SKY[w])); L.clip = [mx, my, mx + mw, my + mh];
    const dark = ['heavy', 'storm', 'thundering'].includes(w), G = dark ? ['3d6b45', '56835a', '2b4d63'] : ['5da04c', '86c065', '3f7fb8'];
    for (let y = 33 + ey; y < mh; y++) for (let x = 0; x < mw; x++) { const top = 36 + ey + Math.sin(x * .19) * 2 + Math.sin(x * .47) * 1; if (y >= top) L.px(mx + x, my + y, y < top + 1.2 ? G[1] : Math.abs(x - 30 - Math.sin(y * .5) * 3) < 1.6 ? G[2] : (x * 7 + y * 13) % 23 === 0 ? G[1] : G[0]); }
    for (const [hx, hy] of [[14, 41 + ey], [39, 42 + ey]]) { L.rect(mx + hx, my + hy, 6, 4, 'd8c49a'); L.rect(mx + hx - 1, my + hy - 1, 8, 1, 'a04436'); L.rect(mx + hx, my + hy - 2, 6, 1, 'a04436'); L.rect(mx + hx + 2, my + hy + 2, 2, 2, '5a3c24'); L.px(mx + hx + 4, my + hy + 1, dark ? 'ffd84a' : '6fa8ea'); }
    const twin = w === 'hail' ? -22 : 0, s = twin ? 1.1 : EXTRA[w] ? 1.25 : 1.45;
    weather(L, w, mx + 27 + (ex >> 1) + (twin ? 9 : 0), my + 14 + Math.round(ey * .55), s, [mx, my, mw, mh], f, EXTRA[w], twin);
    L.clip = [sx, sy, sx + sw, sy + ey + 68]; const px = sx + (['drizzle', 'steady', 'heavy'].includes(w) ? 20 : 15); L.rect(px - 10, sy + ey + 64, 21, 2, '5a3c26'); // steps right to fit the umbrella
    L.stamp(person(L.w, L.h, px, sy + ey + 16, w, f, true, L.clip), '14161f');
    L.clip = all; ticker(L, sx, sy + ey + 68, sw, 9, LABEL[w]);
    return L;
  }
  /** 3 wide, 2 tall: the news desk. The presenter stands behind a desk, with a city under the weather. */
  function tvWide(w, f, person, g) {
    const [sw, sh] = g, L = new Layer(sw, sh), h = sh - 9;
    if (w === 'static') { noise(L, 0, 0, sw, sh, f); const bx = (sw >> 1) - 28, by = (sh >> 1) - 15; ['e8e8e8', 'd8c840', '45c0c8', '48b050', 'b84fb0', 'c83c3c', '3c50c0'].forEach((c, i) => L.rect(bx + i * 8, by, 8, 19, c)); L.rect(bx, by + 19, 56, 11, '15161a'); L.text(LABEL.static, bx + 10, by + 22, 'f4f2ea'); return L; }
    L.rect(0, 0, sw, h, '4a2f4f'); for (let y = 0; y < h; y += 6) L.rect(0, y, sw, 1, '3d2642'); // studio wall
    const mx = 37, my = 3, mw = sw - 40, mh = h - 6, dark = ['heavy', 'storm', 'thundering'].includes(w), base = my + mh;
    L.rect(mx - 2, my - 2, mw + 4, mh + 4, '15161a'); L.rect(mx - 1, my - 1, mw + 2, mh + 2, 'c9ced8');
    L.sky(mx, my, mw, mh, ...(flashing(w, f) ? ['7f88a8', 'b4bcd4'] : SKY[w])); L.clip = [mx, my, mx + mw, base];
    const far = dark ? '2f3a55' : '7f97b5', near = dark ? '1f2740' : '56708f', lit = dark ? 'ffd84a' : 'b9d4ec';
    for (let x = 0, i = 0; x < mw; i++) { const bw = 4 + Math.floor(hash(i + 5) * 4), bh = 9 + Math.floor(hash(i + 31) * 6); L.rect(mx + x, base - bh, bw, bh, far); x += bw; }
    for (let x = 0, i = 0; x < mw; i++) { const bw = 6 + Math.floor(hash(i + 71) * 4), bh = 5 + Math.floor(hash(i + 90) * 6); L.rect(mx + x, base - bh, bw, bh, near); for (let y = base - bh + 1; y < base - 1; y += 2) for (let k = 1; k < bw - 1; k += 2) if (hash(i * 50 + y * 3 + k) > .45) L.px(mx + x + k, y, lit); x += bw + 1; }
    const twin = w === 'hail' ? -19 : 0;
    weather(L, w, mx + (twin ? 38 : 30), my + (mh > 38 ? 13 : 11), twin ? .95 : 1.15, [mx, my, mw, mh], f, EXTRA[w], twin);
    L.clip = [0, 0, sw, h];
    const px = ['drizzle', 'steady', 'heavy'].includes(w) ? 20 : 14, dy = h - 11;
    L.stamp(person(sw, sh, px, px === 20 ? Math.max(h - 37, 10) : h - 37, w, f, true, L.clip), '14161f');
    L.rect(0, dy - 1, 37, 1, '14161f'); L.rect(36, dy, 1, 11, '14161f'); L.rect(0, dy, 36, 2, 'd9a86c'); L.rect(0, dy + 2, 36, 9, '8a5a36'); L.rect(0, dy + 2, 36, 1, '6a4226'); L.rect(3, dy + 4, 30, 5, '24506b'); L.disc(18, dy + 6, 1.5, 'ffd84a'); // desk
    L.rect(29, dy - 4, 4, 4, 'f4f2ea'); L.px(33, dy - 3, 'f4f2ea'); L.px(33, dy - 2, 'f4f2ea'); L.rect(29, dy - 2, 4, 1, 'c83c3c'); // mug
    L.clip = [0, 0, sw, sh]; ticker(L, 0, h, sw, 9, LABEL[w]); return L;
  }
  root.TVArt = { FRAMES, WEATHER, LABEL, Layer, draw: (size, w, f, who, screen) => { const l = (size === 'wide' ? tvWide : size === 2 ? tv2 : tv3)(w, f % FRAMES, who === 'woman' ? woman : man, screen); return { w: l.w, h: l.h, data: l.d }; } };
})(typeof window === 'undefined' ? globalThis : window);
