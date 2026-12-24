// size: 2 (2x2), 3 (3x3) or 'wide' (3 wide, 2 tall).
// Flat-screen TV bodies, 6 of a block's 16 pixels deep. 32 px per block, so that is 12 px here.
// TVCabinet.face(style, size, 'front' | 'side' | 'top' | 'back') -> {w, h, data}; TVCabinet.screen(style, size) -> [x, y, w, h]
(function (root) {
  const DEPTH = 12;
  const STYLES = {
    slim: { name: 'Slim black', edge: 2, foot: 5, hi: '4a4d57', base: '1c1d23', lo: '0c0d10', shell: '26282f', slot: '0f1014', line: '34363f' },
    silver: { name: 'Silver soundbar', edge: 3, foot: 9, hi: 'eef0f3', base: 'b9bec7', lo: '7f8591', shell: '565b66', slot: '2b2e36', line: '6d727e' }
  };
  const size = n => n === 'wide' ? [96, 64] : [n * 32, n * 32];
  const screen = (id, n) => { const s = STYLES[id], [W, H] = size(n); return [s.edge, s.edge, W - 2 * s.edge, H - s.edge - s.foot]; };
  function face(id, n, which) {
    const s = STYLES[id], [W, H] = size(n), L = new root.TVArt.Layer(which === 'side' ? DEPTH : W, which === 'top' ? DEPTH : H);
    if (which === 'front') {
      const [x, y, w, h] = screen(id, n), fy = y + h, mid = W >> 1;
      L.rect(0, 0, W, H, s.base); L.rect(0, 0, W, 1, s.hi); L.rect(0, 0, 1, H, s.hi); L.rect(W - 1, 1, 1, H - 1, s.lo); L.rect(1, H - 1, W - 1, 1, s.lo);
      if (s.edge > 2) L.rect(x - 1, y - 1, w + 2, h + 2, id === 'silver' ? '23252b' : '15161a');
      L.rect(x, y, w, h, '0b0c10'); // switched off, with a soft reflection
      for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const d = i + j; if (d > w * .55 && d < w * .8) L.px(x + i, y + j, '14161c'); if (d > w * .86 && d < w * .92) L.px(x + i, y + j, '14161c'); }
      if (id === 'slim') { L.rect(mid - 4, fy + 2, 8, 1, '7b808c'); L.rect(W - 6, fy + 2, 2, 1, 'ff5a4a'); }
      if (id === 'silver') { L.rect(5, fy + 3, W - 10, 4, '3a3d46'); for (let i = 6; i < W - 6; i += 2) { L.px(i, fy + 4, '6d727e'); L.px(i + 1, fy + 5, '6d727e'); } L.rect(mid - 5, fy + 3, 10, 4, 'b9bec7'); L.rect(mid - 1, fy + 4, 2, 2, '3f7fd0'); }
    }
    if (which === 'side') { // left = front edge of the TV, right = the wall
      L.rect(0, 0, DEPTH, H, s.shell); L.rect(0, 0, 3, H, s.base); L.rect(0, 0, 1, H, s.hi); L.rect(3, 0, 1, H, s.slot);
      L.rect(4, 0, 8, 1, s.line); L.rect(4, H - 1, 8, 1, s.slot); L.rect(10, 1, 1, H - 2, s.slot); L.rect(11, 1, 1, H - 2, s.line);
      for (let y = 8; y < H / 2; y += 4) L.rect(5, y, 4, 2, s.slot);
      for (const y of [H - 20, H - 14]) { L.rect(5, y, 4, 3, s.line); L.rect(6, y + 1, 2, 1, '08090b'); } // input sockets
    }
    if (which === 'top') { // top row = the wall, bottom row = front edge
      L.rect(0, 0, W, DEPTH, s.shell); L.rect(0, 0, W, 1, s.line); L.rect(0, 1, W, 1, s.slot); L.rect(0, 8, W, 1, s.slot); L.rect(0, 9, W, 3, s.base); L.rect(0, 11, W, 1, s.hi);
      for (let x = 8; x < W - 8; x += 4) L.rect(x, 3, 2, 4, s.slot);
    }
    if (which === 'back') {
      L.rect(0, 0, W, H, s.base); L.rect(2, 2, W - 4, H - 4, s.shell); L.rect(2, 2, W - 4, 1, s.line); L.rect(2, 2, 1, H - 4, s.line);
      for (let x = 8; x < W - 8; x += 4) L.rect(x, 7, 2, 7, s.slot);
      const m = W >> 1, r = H * 7 >> 5, t = (H >> 1) - r; L.rect(m - r, t + 4, 2 * r, 2 * r, s.slot); L.rect(m - r + 1, t + 5, 2 * r - 2, 2 * r - 2, '6d727e'); L.rect(m - r + 3, t + 7, 2 * r - 6, 2 * r - 6, s.shell); // wall bracket
      for (const a of [m - r + 1, m + r - 3]) for (const b of [t + 5, t + 2 * r + 1]) L.rect(a, b, 2, 2, 'd5d8de');
      if (n === 1) return { w: L.w, h: L.h, data: L.d }; // no room for the label and sockets
      L.rect(6, H - 10, 12, 5, 'e6e2d2'); L.rect(7, H - 9, 7, 1, '6d727e'); L.rect(7, H - 7, 10, 1, '6d727e');
      for (let x = W - 20; x < W - 6; x += 5) { L.rect(x, H - 9, 3, 3, '08090b'); L.rect(x, H - 9, 3, 1, '8b909c'); }
    }
    return { w: L.w, h: L.h, data: L.d };
  }
  root.TVCabinet = { DEPTH, STYLES, screen, face };
})(typeof window === 'undefined' ? globalThis : window);
