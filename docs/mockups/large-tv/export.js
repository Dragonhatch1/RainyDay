// Turns the approved mock-up art into the mod's Flat TV textures. Run from the project folder:
//   node docs/mockups/large-tv/export.js
//
// textures/blocks/flat_tv_<style>.png            256x256 sheet: every side of the TV body (layout: see SHEET)
// textures/tv/<style>_<size>_<weather>_<who>.png whole front of a joined TV, 24 frames stacked top to bottom
// textures/tv/<style>_<size>_static.png          the same, for channel changes and "no weather here"
// Each also gets LabPBR maps: _n (bevels, depth) and _s (metal frame, glass, glowing picture).
const fs = require('fs'), path = require('path'), zlib = require('zlib');
require('./art.js'); require('./cabinet.js');
const { FRAMES, draw } = TVArt, { DEPTH, face, screen } = TVCabinet;
const OUT = path.join(__dirname, '../../../src/main/resources/assets/rainyday/textures');
const STYLES = { black: 'slim', silver: 'silver' }, SIZES = { '2x2': 2, '2x3': 'wide', '3x3': 3 };
const PROFILES = ['clear', 'drizzle', 'steady', 'heavy', 'storm', 'hail', 'thundering'];

// ---- PNG, with a palette when there are 256 colours or fewer ----
const T = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (const x of b) c = T[(c ^ x) & 255] ^ (c >>> 8); return ~c >>> 0; };
const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(8 + b.length); o.writeUInt32BE(d.length); b.copy(o, 4); o.writeUInt32BE(crc(b), 4 + b.length); return o; };
function png(w, h, rgba) {
  const pal = new Map(), idx = Buffer.alloc(w * h);
  for (let i = 0; i < w * h && pal.size <= 256; i++) { const c = rgba.readUInt32BE(i * 4); if (!pal.has(c)) pal.set(c, pal.size); idx[i] = pal.get(c); }
  const small = pal.size <= 256, bpp = small ? 1 : 4, src = small ? idx : rgba, raw = Buffer.alloc((w * bpp + 1) * h);
  for (let y = 0; y < h; y++) src.copy(raw, y * (w * bpp + 1) + 1, y * w * bpp, (y + 1) * w * bpp);
  const head = Buffer.alloc(13); head.writeUInt32BE(w); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = small ? 3 : 6;
  const parts = [Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head)];
  if (small) {
    const keys = [...pal.keys()];
    parts.push(chunk('PLTE', Buffer.from(keys.flatMap(c => [c >>> 24, c >>> 16 & 255, c >>> 8 & 255]))));
    if (keys.some(c => (c & 255) !== 255)) parts.push(chunk('tRNS', Buffer.from(keys.map(c => c & 255))));
  }
  return Buffer.concat([...parts, chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

// ---- Images: colour, height (1 = surface, lower = recessed), and what each pixel is made of ----
const METAL = 0, GLASS = 1, LIT = 2;
class Img {
  constructor(w, h) { this.w = w; this.h = h; this.c = Buffer.alloc(w * h * 4, 255); this.z = new Float32Array(w * h).fill(1); this.m = new Uint8Array(w * h); }
  blit(s, x, y) { for (let j = 0; j < s.h; j++) for (let i = 0; i < s.w; i++) { const a = (y + j) * this.w + x + i, b = j * s.w + i; s.c.copy(this.c, a * 4, b * 4, b * 4 + 4); this.z[a] = s.z[b]; this.m[a] = s.m[b]; } }
}
const RECESSED = { slim: ['0f1014', '08090b'], silver: ['2b2e36', '08090b', '3a3d46'] };
function body(id, n, which) {
  const f = face(id, n, which), im = new Img(f.w, f.h), [sx, sy, sw, sh] = screen(id, n);
  for (let i = 0; i < f.w * f.h; i++) {
    const p = f.data.subarray(i * 4, i * 4 + 4), hex = Buffer.from(p.subarray(0, 3)).toString('hex'), x = i % f.w, y = i / f.w | 0;
    im.c.set(p, i * 4);
    if (RECESSED[id].includes(hex)) im.z[i] = .8;
    if (which === 'front') {
      if (x >= sx && y >= sy && x < sx + sw && y < sy + sh) { im.m[i] = GLASS; im.z[i] = .85; }
      if (hex === 'ff5a4a' || hex === '3f7fd0') im.m[i] = LIT; // power light
    }
  }
  return im;
}
/** _n: x/y slope of the heights in R/G, corner shading in B, height in A. Same conventions as the 1x1 TV's maps. */
function normals(im, tile) {
  const o = Buffer.alloc(im.w * im.h * 4), at = (x, y, t) => x < 0 || x >= im.w || y < t || y >= t + tile ? .9 : im.z[y * im.w + x];
  for (let y = 0; y < im.h; y++) for (let x = 0; x < im.w; x++) {
    const t = y - y % tile, z = at(x, y, t), i = (y * im.w + x) * 4, slope = d => Math.round(128 - Math.max(-40, Math.min(40, d * 170)));
    const l = at(x - 1, y, t), r = at(x + 1, y, t), u = at(x, y - 1, t), d = at(x, y + 1, t), low = Math.max(l, r, u, d) - z;
    o[i] = slope((r - l) / 1.5); o[i + 1] = slope((d - u) / 1.5); o[i + 2] = Math.round(255 - Math.max(0, low) * 300); o[i + 3] = Math.round(255 * (.6 + .4 * z));
  }
  return o;
}
/** _s: smoothness in R, reflectance in G (230 = iron), glow in A. */
function specular(im, on) {
  const o = Buffer.alloc(im.w * im.h * 4);
  for (let i = 0; i < im.w * im.h; i++) {
    const m = im.m[i], j = i * 4, lum = (.299 * im.c[j] + .587 * im.c[j + 1] + .114 * im.c[j + 2]) / 255;
    o[j] = m === METAL ? 0x96 : m === GLASS ? 0xeb : 0xaa; o[j + 1] = m === METAL ? 230 : 10;
    o[j + 3] = on && m !== METAL ? Math.min(254, Math.round(20 + 222 * lum)) : 0;
  }
  return o;
}
let files = 0, bytes = 0;
function save(name, im, tile, on) {
  for (const [end, data] of [['', im.c], ['_n', normals(im, tile)], ['_s', specular(im, on)]]) {
    const b = png(im.w, im.h, data); fs.writeFileSync(path.join(OUT, name + end + '.png'), b); files++; bytes += b.length;
  }
}

// ---- The body sheet. Keep in step with FlatTVRenderer: [width in blocks, height in blocks] -> top left pixel ----
const SHEET = {
  front: { 3: [0, 0], wide: [0, 96], 2: [192, 0], 1: [192, 128] }, back: { 3: [96, 0], wide: [96, 96], 2: [192, 64], 1: [224, 128] },
  top: { 3: [0, 160], 2: [96, 160], 1: [160, 160] }, // by width, 12 px tall
  side: { 3: [240, 160], 2: [224, 160], 1: [208, 160] } // by height, 12 px wide
};
fs.mkdirSync(path.join(OUT, 'tv'), { recursive: true });
for (const [style, id] of Object.entries(STYLES)) {
  const sheet = new Img(256, 256), fill = Buffer.from(TVCabinet.STYLES[id].shell + 'ff', 'hex');
  for (let i = 0; i < 65536; i++) fill.copy(sheet.c, i * 4);
  for (const which in SHEET) for (const n in SHEET[which]) sheet.blit(body(id, n === 'wide' ? n : +n, which), ...SHEET[which][n]);
  save('blocks/flat_tv_' + style, sheet, 256, false);

  for (const [size, n] of Object.entries(SIZES)) {
    const front = body(id, n, 'front'), [sx, sy, sw, sh] = screen(id, n);
    const strip = (weather, who) => {
      const im = new Img(front.w, front.h * FRAMES);
      for (let f = 0; f < FRAMES; f++) {
        im.blit(front, 0, f * front.h);
        const d = draw(n, weather, f, who, [sw, sh]).data;
        for (let y = 0; y < sh; y++) im.c.set(d.subarray(y * sw * 4, (y + 1) * sw * 4), ((f * front.h + sy + y) * front.w + sx) * 4);
      }
      return im;
    };
    for (const w of PROFILES) for (const who of ['man', 'woman']) save(`tv/${style}_${size}_${w}_${who}`, strip(w, who), front.h, true);
    save(`tv/${style}_${size}_static`, strip('static', 'man'), front.h, true);
  }
}
console.log(`${files} files, ${(bytes / 1024).toFixed(0)} KB`);
