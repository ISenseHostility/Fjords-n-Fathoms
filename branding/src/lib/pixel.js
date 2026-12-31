/*
 * Fjords & Fathoms: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator.
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#0b1420',        // outlines

    // Everything blue, from the deepest sea to a cold morning sky.
    r0: '#0c1826',
    r1: '#102336',
    r2: '#153147',
    r3: '#1c4258',
    r4: '#28596c',
    r5: '#3b7686',
    r6: '#5a98a3',
    r7: '#8dbcc0',
    r8: '#c3dcd8',
    dawn: '#f0dcb4',
    dawnDeep: '#e2b98c',

    // Rock and snow.
    a0: '#18202a',
    a1: '#26303b',
    a2: '#384450',
    a3: '#4d5b67',
    a4: '#667581',
    a5: '#84939d',
    a6: '#a8b5bc',
    a7: '#cad5d8',
    a8: '#e8f0ef',
    a9: '#ffffff',

    white: '#ffffff',

    // The sail.
    ember: '#c9412f',
    emberLight: '#ee6e52',
    emberDark: '#8f2a28',
    emberDeep: '#5a1c22',

    // Lanterns and signal fires.
    lamp: '#ffc25c',
    lampLight: '#ffe3a0',
    lampCore: '#fff7dc',
    lampDark: '#c97f2c',
    lampDeep: '#8a4f22',

    // What glows in the deep.
    glow: '#3fcfae',
    glowLight: '#a5f7de',
    glowDark: '#1c7f78',

    // The antique map.
    paper: '#e6cf9c',
    paperLight: '#f7ebca',
    paperDark: '#c39f64',
    paperDeep: '#7a5531',

    wood: '#8a5a35',
    woodLight: '#b67d4a',
    woodDark: '#5c3a22',
    woodDeep: '#3a2416',

    iron: '#5c6572',
    ironLight: '#8b96a3',
    ironDark: '#39414c',

    grass: '#5f8a45',
    grassLight: '#8bb558',
    grassDark: '#3d6238',
    heather: '#b77bcf',
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i, y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  /** Draws a sprite onto its own canvas, scaled by `s`. */
  function spriteCanvas(spr, s) {
    const c = canvas(spr.w, spr.h);
    draw(c.getContext('2d'), spr, 0, 0);
    return scaled(c, s);
  }

  // ------------------------------------------------------------- textures
  /** The mod's own textures, relative to the pages in branding/src. */
  const TEX = '../../src/shared/resources/assets/fjords_and_fathoms/textures/';

  /**
   * Loads one of the mod's textures (e.g. 'item/fathomite') as a sprite.
   * Needs Chromium started with --allow-file-access-from-files (render.js does).
   */
  function texture(name) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        const c = canvas(img.width, img.height);
        const ctx = c.getContext('2d');
        ctx.drawImage(img, 0, 0);
        const d = ctx.getImageData(0, 0, img.width, img.height).data;
        const data = [];
        for (let y = 0; y < img.height; y++) {
          const row = [];
          for (let x = 0; x < img.width; x++) {
            const i = (y * img.width + x) * 4;
            row.push(d[i + 3] < 128 ? null : '#' + [d[i], d[i + 1], d[i + 2]].map((v) => v.toString(16).padStart(2, '0')).join(''));
          }
          data.push(row);
        }
        resolve({ w: img.width, h: img.height, data });
      };
      img.onerror = () => reject(new Error('missing texture ' + name));
      img.src = TEX + name + '.png';
    });
  }

  /** Loads a picture that lies next to the pages, as a sprite. */
  function picture(file) {
    return texture('../../../../../../branding/src/' + file.replace(/\.png$/, ''));
  }

  /** Cuts a part out of a sprite. */
  function cut(spr, x, y, w, h) {
    return { w, h, data: spr.data.slice(y, y + h).map((row) => row.slice(x, x + w)) };
  }

  /** Loads several textures at once: resolves to { name: sprite }. */
  function textures(names) {
    return Promise.all(names.map(texture)).then((list) => Object.fromEntries(names.map((n, i) => [n, list[i]])));
  }

  /** Mixes two hex colours: 0 gives `a`, 1 gives `b`. */
  function mix(a, b, t) {
    return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t)
      .toString(16).padStart(2, '0')).join('');
  }

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  S.star = () => mask([
    '....#....',
    '....#....',
    '...###...',
    '..#####..',
    '#########',
    '..#####..',
    '...###...',
    '....#....',
    '....#....',
  ], { fill: C.lamp, light: C.lampLight, dark: C.lampDark, outline: C.ink });

  S.question = () => mask([
    '.#####.',
    '###.###',
    '##...##',
    '....###',
    '...###.',
    '..###..',
    '..##...',
    '.......',
    '..##...',
    '..##...',
  ], { fill: C.a8, light: C.a9, dark: C.a5, outline: C.ink });

  S.gear = (d = 13, turned = 0) => {
    const c = d / 2;
    const inside = (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c;
      const r = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) + Math.PI / 8 - turned;
      const tooth = ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5;
      if (r < d * 0.16) return false;
      return r <= d * 0.36 || (r <= d * 0.5 && tooth);
    };
    return bevel(d, d, inside, { fill: C.ember, light: C.emberLight, dark: C.emberDark, outline: C.ink });
  };

  S.puzzle = () => mask([
    '....####........',
    '...######.......',
    '...######.......',
    '....####........',
    '############....',
    '############....',
    '############....',
    '############.##.',
    '..##############',
    '..##############',
    '..##############',
    '..##############',
    '############.##.',
    '############....',
    '############....',
    '############....',
  ], { fill: C.lamp, light: C.lampLight, dark: C.lampDark, outline: C.ink });

  S.bubble = (typed = 3) => {
    const inside = (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      const inRect = (X >= 1 && X <= 14 && Y >= 0 && Y <= 9) && !(
        (X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8));
      const tail = Y > 9 && Y <= 12 && X >= 3 && X <= 3 + (12 - Y) * 1.4 + 0.5;
      return inRect || tail;
    };
    const dots = [[4, 4], [5, 4], [4, 5], [5, 5], [7, 4], [8, 4], [7, 5], [8, 5], [10, 4], [11, 4], [10, 5], [11, 5]].slice(0, typed * 4);
    return bevel(15, 12, inside, {
      fill: C.a8, light: C.a9, dark: C.a5, outline: C.ink,
      paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.r2 : null),
    });
  };

  S.hammer = () => {
    const head = mask([
      '.##########.',
      '############',
      '############',
      '.##########.',
    ], { fill: C.a5, light: '#a1958a', dark: C.a3, outline: C.ink });
    const handle = mask(['##', '##', '##', '##', '##', '##', '##', '##'],
      { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  S.arrow = () => mask([
    '..#####..',
    '..#####..',
    '..#####..',
    '..#####..',
    '#########',
    '.#######.',
    '..#####..',
    '...###...',
    '....#....',
  ], { fill: C.ember, light: C.emberLight, dark: C.emberDark, outline: C.ink });

  S.tray = () => mask([
    '#.........#',
    '#.........#',
    '###########',
  ], { fill: C.a8, light: C.a9, dark: C.a5, outline: C.ink });

  S.next = () => mask([
    '....#...',
    '....##..',
    '#######.',
    '########',
    '#######.',
    '....##..',
    '....#...',
  ], { fill: C.a8, light: C.a9, dark: C.a5, outline: C.ink });

  S.craftingTable = () => sprite([
    'oooooooooooooooo',
    'oTtTtTtTTtTtTtTo',
    'otDtttDttttDtttO',
    'oTDDDDDDDDDDDDTo',
    'otttDtttDtttDtto',
    'oDDDDDDDDDDDDDDo',
    'oWwwwwwwWwwwwwwo',
    'oWwsswwwWwwhhwwo',
    'oWwsSswwWwwhHwwo',
    'oWwwsSswWwwlhwwo',
    'oWwwwsSwWwwlwwwo',
    'oWwwwwswWwwlwwwo',
    'oWwwwwwwWwwlwwwo',
    'oWwwwwwwWwwwwwwo',
    'oWWWWWWWWWWWWWWo',
    'oooooooooooooooo',
  ], {
    o: C.ink, O: C.ink, T: '#d8a86a', t: '#c08550', D: C.woodDark,
    W: C.woodDark, w: C.wood, s: C.a5, S: '#b8aea2', h: C.a4, H: C.a5, l: C.woodLight,
  });

  /** A small lantern: iron cap and base around a warm glow. */
  S.lantern = (lit = true) => sprite(breathe([
    '...ooo...',
    '...o.o...',
    '..ooooo..',
    '.olmmmdo.',
    'ommmmmmmo',
    'olyhhhydo',
    'olhwwhhdo',
    'olhwwhhdo',
    'olyhhhydo',
    'ommmmmmmo',
    '.ooooooo.',
  ], lit ? flicker() : 0, 'yhw'), {
    o: C.ink, l: C.ironLight, m: C.iron, d: C.ironDark,
    y: lit ? C.lamp : C.a3, h: lit ? C.lampLight : C.a4, w: lit ? C.lampCore : C.a5,
  });

  /** A calendar page with a tick, for the supported versions. */
  S.calendar = (ticked = 14) => sprite([
    '..oo.....oo..',
    '.oeeo...oeeo.',
    'oEEEEEEEEEEEo',
    'oeeeeeeeeeeeo',
    'owwwwwwwwwwwo',
    'owwwwwwwwggwo',
    'owwwwwwwggwwo',
    'owggwwwggwwdo',
    'owwggwggwwwdo',
    'owwwgggwwwwdo',
    'owwwwgwwwwwdo',
    'owddddddddddo',
    '.ooooooooooo.',
  ].map((row) => [...row].map((ch, x) => (ch === 'g' && x - 2 >= ticked ? 'w' : ch)).join('')), { o: C.ink, E: C.emberLight, e: C.ember, w: C.a8, d: C.a6, g: '#4d8a3c' });

  /** A signed sheet, for the license. */
  S.scroll = () => sprite([
    '.oooooooooooo.',
    'oBwwwwwwwwwwBo',
    'owwwwwwwwwwwdo',
    'owwkkkwkkkkwdo',
    'owwwwwwwwwwwdo',
    'owwkkkkkwkkwdo',
    'owwwwwwwwwwwdo',
    'owwkkwkkkkkwdo',
    'owwwwwwwwwwwdo',
    'owwkkkwwweewdo',
    'owwwwwwwweewdo',
    'oBddddddddddBo',
    '.oooooooooooo.',
  ], { o: C.ink, B: C.a6, w: C.a8, d: C.a6, k: C.a4, e: C.ember });

  // ------------------------------------------------------------- movement
  /** Where the loop is: frame `at` of `frames`. `show` sets it and everything that moves reads it. A PNG is frame 0. */
  const clock = { at: 0, frames: 24 };

  /** A sine wave from -1 to 1 that fits `times` whole periods into 24 frames. It is 0 on the first frame. */
  function sway(times = 1) {
    return Math.sin(2 * Math.PI * clock.at * times / 24);
  }

  /** How far (0..1) something is on its way that starts over `times` times per loop. It is `phase` on the first frame. */
  function loop(times = 1, phase = 0) {
    return ((clock.at * times / clock.frames + phase) % 1 + 1) % 1;
  }

  /** A flame that breathes: -1 low, 0 as on the PNG, 1 high. */
  function flicker() {
    return Math.round(0.9 * sway() + 0.9 * sway(3));
  }

  /** A shine that sweeps over a sprite once per loop, from the top left. `t` is how far it is. */
  function glint(spr, t = loop(), color = '#ffffff', keep = C.ink) {
    const at = Math.round(t * 2.2 * (spr.w + spr.h)) - 3;
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => (
      c && c !== keep && at > 0 && x + y >= at && x + y < at + 3 ? mix(c, color, x + y === at + 1 ? 0.6 : 0.3) : c))) };
  }

  /** Turns a sprite around its upright axis: 1 is as drawn, 0 is seen from the side, -1 is mirrored. Only the top `rows` turn. */
  function turn(spr, k, rows = spr.h) {
    const mid = (spr.w - 1) / 2, wide = Math.max(0.12, Math.abs(k)) * (k < 0 ? -1 : 1);
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => {
      if (y >= rows) return c;
      const from = Math.round(mid + (x - mid) / wide);
      return from >= 0 && from < spr.w ? row[from] : null;
    })) };
  }

  /** Paints the art `scale` times as big into `into`, and lets the renderer ask for every other frame of the loop. */
  function show(w, h, scale, paint, frames = 1, into = document.getElementById('art')) {
    const big = canvas(w * scale, h * scale), out = big.getContext('2d');
    out.imageSmoothingEnabled = false;
    into.prepend(big);
    global.FRAMES = frames;
    global.renderFrame = (at) => {
      clock.at = at;
      clock.frames = frames;
      const art = canvas(w, h);
      paint(art.getContext('2d', { willReadFrequently: true }));
      out.clearRect(0, 0, big.width, big.height);
      out.drawImage(art, 0, 0, big.width, big.height);
    };
    global.renderFrame(0);
    ready();
  }

  // ------------------------------------------------------------- scenery
  /** Blocky heightmap: steps of random width, flat across `flats` ([x0, x1, y]). */
  function heights(w, seed, base, spread, step, flats = []) {
    const rand = rng(seed), h = [];
    let cur = base, run = 0;
    for (let x = 0; x < w; x++) {
      const flat = flats.find(([a, b]) => x >= a && x <= b);
      if (flat) { cur = flat[2]; run = 0; } else if (run-- <= 0) {
        cur = Math.max(base - spread, Math.min(base + spread, cur + Math.round((rand() - 0.5) * 2 * step)));
        run = 2 + Math.floor(rand() * 6);
      }
      h.push(cur);
    }
    return h;
  }

  /**
   * Rock texture: sprinkles darker and lighter specks over whatever is there,
   * where `mask` allows. `cols` are [dark, light].
   */
  function grain(ctx, x0, y0, w, h, seed, density, cols, mask) {
    const rand = rng(seed);
    for (let y = y0; y < y0 + h; y++) {
      for (let x = x0; x < x0 + w; x++) {
        const r = rand();
        if (r >= density || (mask && !mask(x, y))) continue;
        px(ctx, x, y, r < density * 0.6 ? cols[0] : cols[1]);
      }
    }
  }

  /** Rounded-rectangle frame: clears the corners and draws a 1px outline. */
  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }


  /** Blends everything inside a rectangle towards a colour, like fog in front of it. `t` may depend on (x, y). */
  function haze(ctx, x0, y0, w, h, color, t, mask) {
    const img = ctx.getImageData(x0, y0, w, h), d = img.data;
    const to = [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16));
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const i = (y * w + x) * 4;
        if (!d[i + 3] || (mask && !mask(x0 + x, y0 + y))) continue;
        const f = typeof t === 'function' ? t(x0 + x, y0 + y) : t;
        for (let k = 0; k < 3; k++) d[i + k] = Math.round(d[i + k] * (1 - f) + to[k] * f);
      }
    }
    ctx.putImageData(img, x0, y0);
  }

  /** Lets a flame breathe: every pixel of the glass takes over a brighter (up) or darker neighbour. Brightest last. */
  function breathe(rows, up, levels = 'gGhw') {
    if (!up) return rows;
    const level = (x, y) => levels.indexOf(rows[y] && rows[y][x]);
    return rows.map((row, y) => [...row].map((ch, x) => {
      if (level(x, y) < 1) return ch; // the frame, and the dark corners of the glass
      const near = [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]].map(([i, j]) => level(x + i, y + j)).filter((l) => l > 0);
      return levels[up > 0 ? Math.max(...near) : Math.min(...near)];
    }).join(''));
  }

  /** Smoke: puffs from (x0, y0) drifting to (x1, y1), growing on the way. */
  function plume(ctx, x0, y0, x1, y1, r0, r1, seed, mask, cols = [C.a1, C.a2, C.a3, C.a4], drift = 4) {
    const rand = rng(seed), n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) / 2.4);
    const rough = Array.from({ length: n + 1 + drift }, () => [rand(), rand(), rand()]);
    const puffs = [];
    // In one loop every puff takes over the place of the one `drift` further on. New ones swell up at the source.
    for (let k = -drift; k <= n; k++) {
      const at = k + drift * clock.at / clock.frames;
      if (at <= -1 || at >= n + 1) continue;
      const i = Math.max(0, Math.floor(at)), part = Math.max(0, at - i), swell = Math.min(1, at + 1, n + 1 - at);
      const [a, b, size] = rough[i].map((v, j) => v + ((rough[i + 1] || rough[i])[j] - v) * part);
      const t = Math.max(0, Math.min(1, at / n)), bend = 1 - (1 - t) ** 2.2;
      const r = r0 + (r1 - r0) * t ** 0.8;
      puffs.push([x0 + (x1 - x0) * t + (a - 0.5) * r * 0.9, y0 + (y1 - y0) * bend + (b - 0.5) * r * 0.7, r * (0.75 + size * 0.45) * swell, t]);
    }
    const lo = Math.floor(Math.min(x0, x1) - r1 * 1.5), hi = Math.ceil(Math.max(x0, x1) + r1 * 1.5);
    const up = Math.floor(Math.min(y0, y1) - r1 * 1.5), down = Math.ceil(Math.max(y0, y1) + r1 * 1.5);
    for (let y = up; y <= down; y++) {
      for (let x = lo; x <= hi; x++) {
        if (mask && !mask(x, y)) continue;
        let best = null;
        for (const [cx, cy, r, t] of puffs) {
          const dx = (x + 0.5 - cx) / r, dy = (y + 0.5 - cy) / r, d = dx * dx + dy * dy;
          if (d <= 1) { const z = Math.sqrt(1 - d); if (!best || z * r > best.z) best = { z: z * r, l: -dx * 0.45 - dy * 0.8 + z * 0.35, t }; }
        }
        if (!best) continue;
        if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < Math.max(0, (best.t - 0.55) / 0.45) * 0.95) continue; // thins out downwind
        const f = Math.max(0, Math.min(0.999, best.l * 0.62 + 0.36)) * (cols.length - 1), i = Math.floor(f);
        px(ctx, x, y, dither(x, y, f - i, cols[i], cols[i + 1]));
      }
    }
  }

  // ------------------------------------------------------------ the Skerries
  /** What the sea looks like from the surface down. */
  const SEA = ['#3f979c', '#2c7d8a', '#1f6376', '#184d63', '#133b50', '#0f2c40', '#0c2032', '#0a1828'];

  /**
   * A mountain that comes straight out of the sea: shoulders in steps with grass on them, and a bare horn with snow in the
   * middle. Light falls from the left. `far` (0..1) blends it into `air`.
   */
  function peak(ctx, cx, base, height, half, seed, mask, { far = 0, air = C.r7, snow = 0.62, step = 4, horn = 0.5 } = {}) {
    const rand = rng(seed), x0 = Math.round(cx - half), x1 = Math.round(cx + half), tops = [], streaks = [];
    let rough = 0, streak = 0;
    for (let x = x0; x <= x1; x++) {
      const t = Math.max(0, 1 - Math.abs(x + 0.5 - cx) / (half + 0.5));
      if (rand() < 0.4) rough = (rand() - 0.5) * height * 0.13;
      if (rand() < 0.55) streak = rand();
      let h = height * ((1 - horn) * t ** 0.5 + horn * t ** 3.2) + (t < 0.93 ? rough : 0);
      if (step && h < height * 0.68) h = Math.round(h / step) * step + (t > 0.2 && rand() < 0.2 ? 1 : 0);
      tops.push(Math.max(1, Math.round(h)));
      streaks.push(streak);
    }
    const put = (x, y, c) => { if (!mask || mask(x, y)) px(ctx, x, y, far ? mix(c, air, far) : c); };
    let bend = 0;
    const ridge = Array.from({ length: Math.ceil(height) + 2 }, (_, k) => { if (rand() < 0.5) bend += rand() < 0.5 ? -1 : 1; return Math.round(bend * 0.7 + (k < height * 0.5 ? half * 0.12 : 0)); });
    for (let x = x0; x <= x1; x++) {
      const i = x - x0, top = tops[i], left = tops[i - 1] || 0, right = tops[i + 1] || 0;
      for (let k = 0; k < top; k++) {
        const y = base - 1 - k, lit = x < cx + ridge[k], down = top - 1 - k, edge = k >= left || (lit && down === 0);
        const s = streaks[i];
        let c = lit ? (edge ? C.a6 : s < 0.35 ? C.a4 : dither(x, y, 0.35, C.a5, C.a4)) : (s < 0.4 ? C.a2 : dither(x, y, 0.4, C.a3, C.a2));
        // Layers of darker rock run through the whole mountain.
        if ((k + Math.floor(s * 2)) % 9 === 3) c = lit ? C.a4 : C.a2;
        const high = k / height;
        if (snow && high > snow + s * 0.16 && (down < 4 + s * 5 || high > 0.86)) c = lit ? (down < 2 ? C.a9 : C.a8) : dither(x, y, 0.4, C.a7, C.a6);
        else if (step && high < 0.68 && down < 2 && (top <= right || top <= left)) c = down === 0 ? (lit ? C.grassLight : C.grass) : C.grassDark;
        put(x, y, c);
      }
    }
    return (x) => base - (tops[x - x0] || 0);
  }

  /** Conifers: `n` pixels tall, with its foot on `ground`. */
  function spruce(ctx, x, ground, n = 6, mask) {
    const put = (a, b, c) => { if (!mask || mask(a, b)) px(ctx, a, b, c); };
    put(x, ground - 1, C.woodDark);
    for (let k = 1; k < n; k++) {
      const wide = k === n - 1 ? 0 : (n - k) % 2 ? Math.min(2, Math.ceil((n - k) / 2)) : Math.max(0, Math.ceil((n - k) / 2) - 1);
      for (let i = -wide; i <= wide; i++) put(x + i, ground - 1 - k, i < 0 ? '#4b7a52' : i ? '#22463a' : '#2f5c44');
    }
  }

  /** Open water from `level` down, with waves on top. */
  function sea(ctx, x0, x1, level, h, mask, colors = SEA) {
    const deep = canvas(x1 - x0, h - level);
    vGradient(deep.getContext('2d'), 0, 0, x1 - x0, h - level, colors);
    ctx.drawImage(deep, x0, level);
  }

  /** The surface: crests that roll to the right, one wave length per loop of 24 frames. */
  function waves(ctx, x0, x1, level, mask, length = 16) {
    for (let x = x0; x < x1; x++) {
      const swell = Math.sin(2 * Math.PI * (x / length - clock.at / 24)) + 0.45 * Math.sin(2 * Math.PI * (x / (length * 0.625) + clock.at / 24) + 1);
      const top = level + (swell > 0.75 ? -1 : 0);
      if (mask && !mask(x, top)) continue;
      px(ctx, x, top, swell > 0.75 ? C.a8 : swell > -0.1 ? '#8fd0cb' : '#5fb0b2');
      if (swell > 0.75) px(ctx, x, top + 1, '#5fb0b2');
      if (swell < -0.9) px(ctx, x, level + 2, '#4ba3a6');
    }
  }

  /** The sea floor. `points` are [x, y] along it. Rock near the surface is still grey, and deep down everything turns blue. */
  function seabed(ctx, points, level, h, seed, mask) {
    const rand = rng(seed), tops = [];
    let rough = 0;
    for (let x = points[0][0]; x <= points[points.length - 1][0]; x++) {
      const i = Math.max(1, points.findIndex(([a]) => a >= x)), [ax, ay] = points[i - 1], [bx, by] = points[i];
      if (rand() < 0.45) rough = Math.round((rand() - 0.5) * 3);
      tops[x] = Math.round(ay + (by - ay) * (x - ax) / Math.max(1, bx - ax)) + rough;
    }
    for (let x = points[0][0]; x <= points[points.length - 1][0]; x++) {
      for (let y = Math.max(level, tops[x]); y < h; y++) {
        if (mask && !mask(x, y)) continue;
        const k = y - tops[x], t = (y - level) / (h - level), rock = k === 0 ? C.a6 : k === 1 ? C.a4 : dither(x, y, Math.min(1, k / 14), C.a3, C.a1);
        const at = 1 + t * (SEA.length - 2.01), tint = dither(x, y, at % 1, SEA[Math.floor(at)], SEA[Math.floor(at) + 1]);
        px(ctx, x, y, mix(rock, tint, 0.36 + 0.3 * t));
      }
    }
    return (x) => tops[x];
  }

  /** Kelp that swings with the waves. */
  function kelp(ctx, x, ground, n, mask) {
    for (let k = 0; k < n; k++) {
      const bend = Math.round(1.1 * (k / n) * Math.sin(2 * Math.PI * clock.at / 24 + x + k * 0.5)), y = ground - 1 - k;
      if (mask && !mask(x + bend, y)) continue;
      px(ctx, x + bend, y, k % 2 ? '#2f7a5c' : '#3f946a');
      if (k % 3 === 1) px(ctx, x + bend + (k % 2 ? 1 : -1), y, '#2f7a5c');
    }
  }

  /** Lanternweed: small lights on the sea floor. */
  function lanternweed(ctx, x, ground, mask, tall = 4) {
    glow(ctx, x + 0.5, ground - tall, 5 + 0.7 * Math.sin(2 * Math.PI * clock.at / 24 + x), ['#1a5265', '#23696f'], mask);
    for (let k = 1; k < tall; k++) px(ctx, x + (k === 2 ? 1 : 0), ground - k, '#2b8a72');
    px(ctx, x, ground - tall, C.lampLight);
    px(ctx, x + 1, ground - tall, C.lamp);
    px(ctx, x - 1, ground - tall + 2, C.lamp);
  }

  /** A drowned hall with a light still burning inside. `x` is its middle. */
  function hall(ctx, x, ground, mask) {
    const stone = { fill: '#2c5563', light: '#4b8290', dark: '#1c3b4a' }, roof = { fill: '#1d3f50', light: '#356a7a', dark: '#142d3c' };
    glow(ctx, x + 0.5, ground - 7, 17 + 0.9 * flicker(), ['#1a5265', '#1f6470', '#28797c'], mask);
    const spr = shaded([
      '..........r..........',
      '.........rrr.........',
      '........rrrrr........',
      '.......rrrrrrr.......',
      '......rrrrrrrrr......',
      '.....rrrrsssrrrr.....',
      '....rrrrsssssrrrr....',
      '...rrrrssswwsssrrr...',
      '..rrrrsssswwsssssrr..',
      '.rrrsssssssssssssrrr.',
      '...ssssssssssssss....',
      '...sswwssswssswws....',
      '...sswwsswwwsswws....',
      '...sswwsswwwsswws....',
      '...ssssssswwwssss....',
      '...ssssssswwwssss....',
    ], { r: roof, s: stone, w: { fill: flicker() > 0 ? '#c9fff0' : C.glowLight } }, { flat: 'w', outline: '#0a1a28' });
    draw(ctx, spr, x - 11, ground - 17);
  }

  /** Bubbles on their way up from a vent. */
  function bubbles(ctx, x, ground, level, seed, mask, n = 9) {
    const rand = rng(seed);
    for (let k = 0; k < n; k++) {
      const start = rand(), wide = (rand() - 0.5) * 5, up = loop(1, start), y = Math.round(ground - 1 - up * (ground - level - 3));
      const at = Math.round(x + wide * (0.4 + up) + Math.sin(up * 9 + k) * 0.8);
      if (mask && !mask(at, y)) continue;
      px(ctx, at, y, up > 0.5 ? '#bfeee8' : '#7cc7c8');
      if (k % 3 === 0) { px(ctx, at + 1, y, '#7cc7c8'); px(ctx, at, y + 1, '#5aa7b0'); px(ctx, at + 1, y + 1, '#4a93a0'); }
    }
  }

  /** A few fish that cross the picture once per loop. */
  function shoal(ctx, x0, x1, y, seed, mask, n = 5, from = 0.4) {
    const rand = rng(seed), wide = x1 - x0 + 30;
    for (let k = 0; k < n; k++) {
      const at = Math.round(x0 - 15 + ((loop(1, from) * wide + k * 8 + rand() * 4) % wide)), up = Math.round(y + (rand() - 0.5) * 13 + 0.8 * Math.sin(2 * Math.PI * clock.at / 24 + k));
      [[0, 0, '#6db3bb'], [1, 0, '#8ccdd0'], [2, 0, '#6db3bb'], [-1, clock.at % 4 < 2 ? -1 : 0, '#4b8d9b'], [-1, clock.at % 4 < 2 ? 1 : 0, '#4b8d9b']].forEach(([i, j, c]) => {
        if (!mask || mask(at + i, up + j)) px(ctx, at + i, up + j, c);
      });
    }
  }

  /** A longship under sail, 26 wide. */
  S.ship = () => sprite([
    '............o.............',
    '......ooooooooooooo.......',
    '.....oRWWRRWWRRWWRRo......',
    '.....orwwrrwwrrwwrro......',
    '....orrwwrrwwrrwwrro......',
    '....orrwwrrwwrrwwrro......',
    '....orrwwrrwwrrwwrro......',
    '.....odWWddWWddWWddo......',
    '......ooooooooooooo....oo.',
    'oo..........o.........oLLo',
    'oLo.........o.........oLoo',
    'olo.........o........oLo..',
    '.oLo.......ooo......oLo...',
    '.olLoooooooooooooooolLo...',
    '..olsSslgGglsSslgGgllo....',
    '..olllllllllllllllllo.....',
    '...oddddddddddddddoo......',
    '....oooooooooooooo........',
  ], { o: C.ink, R: C.emberLight, r: C.ember, d: C.emberDark, W: C.white, w: '#dfe6e2', L: C.woodLight, l: C.wood, s: C.lampDark, S: C.lampLight, g: C.ironLight, G: C.white });

  /** The same ship far away, or on a small icon. */
  S.boat = () => sprite([
    '....o....',
    '.ooooooo.',
    '.orwrwro.',
    '.orwrwro.',
    '.ooooooo.',
    'o...o...o',
    'oLoooooLo',
    '.olllllo.',
    '..ooooo..',
  ], { o: C.ink, r: C.ember, w: C.white, L: C.woodLight, l: C.wood });

  /** A signal fire on a heap of stones, 9 wide. */
  S.signal = () => sprite([
    ['....h....', '...hy....', '....yh...'][(flicker() + 3) % 3],
    '...yhy...',
    '..yhwhy..',
    '..eywye..',
    '.oDddDdo.',
    '.osSssSo.',
    'osSssSsso',
    'ooooooooo',
  ], { o: C.ink, h: C.lampLight, w: C.lampCore, y: C.lamp, e: C.emberLight, D: C.wood, d: C.woodDark, S: C.a5, s: C.a3 });

  /** A compass rose. `turned` moves the needle, in radians. */
  S.compass = (d = 15, turned = 0) => {
    const mid = d / 2;
    return bevel(d, d, (x, y) => Math.hypot(x + 0.5 - mid, y + 0.5 - mid) <= mid, {
      fill: C.paper, light: C.woodLight, dark: C.woodDark, outline: C.ink,
      paint: (x, y, c) => {
        const dx = x + 0.5 - mid, dy = y + 0.5 - mid, r = Math.hypot(dx, dy);
        if (r > mid - 1.4) return c === C.paper ? C.wood : null;
        const along = dx * Math.sin(turned) - dy * Math.cos(turned), across = Math.abs(dx * Math.cos(turned) + dy * Math.sin(turned));
        if (across < 1.5 - Math.abs(along) * 0.27 && Math.abs(along) < mid - 2) return along > 0 ? C.ember : C.a3;
        return (Math.round(dx) === 0 || Math.round(dy) === 0) && r > mid - 3 ? C.paperDeep : null;
      },
    });
  };

  /** A framed picture of a fjord, for the screenshots. */
  S.painting = () => sprite([
    'oooooooooooooooo',
    'oLLLLLLLLLLLLLWo',
    'oLooooooooooooWo',
    'oLoddddddddddoWo',
    'oLoddmdddddddoWo',
    'oLoddMmddddddoWo',
    'oLodMMmdddMddoWo',
    'oLodMmmmdMmmdoWo',
    'oLoMMmmmMMmmmoWo',
    'oLossssssssssoWo',
    'oLosSssssSsssoWo',
    'oLooooooooooooWo',
    'oWWWWWWWWWWWWWWo',
    'oooooooooooooooo',
  ], { o: C.ink, L: C.woodLight, W: C.woodDark, d: C.r7, m: C.a3, M: C.a6, s: '#2c7d8a', S: '#8fd0cb' });

  /** Two peaks over the sea, for the introduction. */
  S.peaks = () => sprite([
    '.......o........',
    '......oWo.......',
    '.....oWwo.......',
    '.....oWwmo..o...',
    '....oLWmmo.oWo..',
    '....oLlmmooWwo..',
    '...oLLlmmmoLmmo.',
    '..oGLlmmmmoLmmo.',
    '..oLllmmmgLlmmmo',
    '.oLLllmmmmLlmmmo',
    'oooooooooooooooo',
    'ossSSsssssSSssso',
    'odddddssSsddddso',
    '.oddddddddddddo.',
    '..oooooooooooo..',
  ], { o: C.ink, W: C.a9, w: C.a7, L: C.a6, l: C.a5, m: C.a3, G: C.grassLight, g: C.grass, s: '#2c7d8a', S: '#8fd0cb', d: '#184d63' });

  /** A pickaxe on the tint of `colors` (light, fill, dark). */
  S.pickaxe = ([light, fill, dark], handle = [C.woodLight, C.wood, C.woodDark]) => sprite([
    '.....ooooo......',
    '....olllffo.....',
    '....offfffdoo...',
    '.....ooodffhoo..',
    '.......ohHdfo...',
    '......ohHodffo..',
    '.....ohHo.odfo..',
    '....ohHo..odfo..',
    '...ohHo...odfo..',
    '..ohHo....oddo..',
    '.ohHo......oo...',
    'ohHo............',
    'okoo............',
    '.oo.............',
  ], { o: C.ink, l: light, f: fill, d: dark, h: handle[0], H: handle[1], k: handle[2] });

  /** A cut gem on the tint of `colors`. */
  S.gem = ([light, fill, dark, white]) => shaded([
    '..#######..',
    '.#w#######.',
    '#w##h###d##',
    '##hhhhhdddd',
    '.##hhhddd#.',
    '..##hhdd#..',
    '...##hd#...',
    '....###....',
    '.....#.....',
  ], { '#': { fill, light, dark }, h: { fill: light }, d: { fill: dark }, w: { fill: white } }, { flat: 'hdw' });

  /** A bank of fog that never stands still. */
  function fogBank(ctx, x0, x1, base, height, seed, mask, colors = ['#9db7bf', '#c3d5d8', '#e3edec', C.a9]) {
    const rand = rng(seed), puffs = [];
    for (let x = x0; x <= x1; x += 3) {
      const t = (x - x0) / (x1 - x0), arch = Math.sin(Math.PI * Math.min(1, Math.max(0, t))) ** 0.5, phase = rand() * 6.3;
      for (let level = 0; level < 2; level++) {
        const r = (0.34 + rand() * 0.24) * height * (0.45 + 0.55 * arch);
        puffs.push([x + (rand() - 0.5) * 5 + 1.6 * Math.sin(2 * Math.PI * clock.at / clock.frames + phase), base - r * 0.6 - level * height * 0.4 * arch * rand() + 0.6 * Math.sin(4 * Math.PI * clock.at / clock.frames + phase), r]);
      }
    }
    for (let y = Math.floor(base - height * 1.4); y < base; y++) {
      for (let x = x0 - height; x <= x1 + height; x++) {
        if (mask && !mask(x, y)) continue;
        let best = null;
        for (const [cx, cy, r] of puffs) {
          const dx = (x + 0.5 - cx) / r, dy = (y + 0.5 - cy) / r, d = dx * dx + dy * dy;
          if (d <= 1) { const z = Math.sqrt(1 - d); if (!best || z * r > best[0]) best = [z * r, -dx * 0.35 - dy * 0.75 + z * 0.3]; }
        }
        if (!best) continue;
        const f = Math.max(0, Math.min(0.999, best[1] * 0.6 + 0.42)) * (colors.length - 1), i = Math.floor(f);
        px(ctx, x, y, dither(x, y, f - i, colors[i], colors[i + 1]));
      }
    }
  }

  /** Gulls, each two strokes that beat. */
  function gulls(ctx, spots, mask) {
    spots.forEach(([x, y], k) => {
      const up = Math.sin(2 * Math.PI * (clock.at / 12) + k * 2) > 0 ? 1 : 0, dx = Math.round(1.4 * Math.sin(2 * Math.PI * clock.at / clock.frames + k));
      [[-2, -up], [-1, 0], [0, up ? 1 : 0], [1, 0], [2, -up]].forEach(([i, j]) => { if (!mask || mask(x + dx + i, y + j)) px(ctx, x + dx + i, y + j, C.a8); });
    });
  }

  /** Northern lights: curtains that wander. */
  function aurora(ctx, x0, x1, top, h, mask) {
    const t = 2 * Math.PI * clock.at / clock.frames;
    for (let x = x0; x < x1; x++) {
      const low = top + h * (0.55 + 0.2 * Math.sin(x * 0.045 + t) + 0.12 * Math.sin(x * 0.11 - 2 * t));
      const power = 0.45 + 0.35 * Math.sin(x * 0.075 - t + 1) + 0.2 * Math.sin(x * 0.31 + 2 * t);
      for (let k = 0; k < h * 0.75; k++) {
        const y = Math.round(low - k), t2 = power * (1 - k / (h * 0.75)) * 0.8;
        if (t2 <= 0 || (BAYER4[y & 3][x & 3] + 0.5) / 16 > t2 || (mask && !mask(x, y))) continue;
        px(ctx, x, y, k < 2 ? '#4fc39a' : k < h * 0.3 ? '#2d8a83' : k < h * 0.5 ? '#2a6278' : '#3a4a78');
      }
    }
  }

  function stars(ctx, x0, y0, w, h, seed, n, mask) {
    const rand = rng(seed);
    for (let k = 0; k < n; k++) {
      const x = x0 + Math.floor(rand() * w), y = y0 + Math.floor(rand() * h), phase = rand() * 6.3, bright = Math.sin(2 * Math.PI * clock.at / 24 + phase) > 0.4;
      if (!mask || mask(x, y)) px(ctx, x, y, bright ? C.a9 : C.r7);
    }
  }

  /** The 32×32 mod icon: an island with a horn, and how far it goes on below the water. */
  function icon() {
    const W = 32, H = 32, level = 18, sub = canvas(W, H), c = sub.getContext('2d', { willReadFrequently: true });
    const inside = (x, y) => !((x < 1 || x > W - 2) && (y < 3 || y > H - 4)) && !((y < 1 || y > H - 2) && (x < 3 || x > W - 4)) && x >= 0;
    const inner = (x, y) => x > 0 && y > 0 && x < W - 1 && y < H - 1;
    vGradient(c, 0, 0, W, level + 1, [C.r4, C.r5, C.r6, C.r7, C.dawn]);
    glow(c, 24, level, 13, [C.r7, C.r8, C.dawn, '#fff3d6'], (x, y) => inner(x, y) && y < level);
    sea(c, 0, W, level, H, inner, ['#3f979c', '#1f6376', '#133b50', '#0c2032']);
    draw(c, outline(sprite([
      '.......W.........',
      '......WWw........',
      '......WWw........',
      '.....WWWwd.......',
      '.....lWlwd.......',
      '....llllddd......',
      '....lllmddw......',
      '...Gllmmdddd.....',
      '...glllmdddGg....',
      '..lllllmddddd....',
      '..llllmmddddd....',
      '.GGlllmmddddGGg..',
      '.gglllmdddddggd..',
      '.lllllmddddddddd.',
      'lllllmmddddddddd.',
    ], { W: C.a9, w: C.a7, l: C.a5, m: C.a4, d: C.a3, G: C.grassLight, g: C.grass })), 2, 3);
    // Below the water it only gets wider for a bit, and then falls away.
    const sides = [[2, 20], [2, 20], [2, 21], [3, 21], [3, 20], [4, 20], [4, 19], [5, 19], [6, 18], [6, 17], [7, 17], [8, 16], [9, 15]];
    glow(c, 11, 26, 12 + 0.7 * flicker(), ['#1a5a6a', '#237478', '#2d8f86'], (x, y) => inner(x, y) && y > level + 2);
    sides.forEach(([a, b], k) => {
      for (let x = a; x <= b; x++) {
        const y = level + k, lit = x < 11 - k * 0.2, rock = x === a ? C.a6 : lit ? dither(x, y, 0.3, C.a5, C.a4) : dither(x, y, 0.3, C.a3, C.a2);
        if (inner(x, y)) px(c, x, y, mix(rock, k < 5 ? '#1f6376' : '#123a50', 0.3 + k * 0.022));
      }
    });
    // Fathomite, glowing in the rock.
    const bright = flicker() > 0;
    [[8, 24], [9, 23], [9, 24], [9, 25], [10, 24], [14, 26], [15, 26], [15, 27], [14, 21], [15, 21]].forEach(([x, y], k) => px(c, x, y, k === 2 || k === 6 || (bright && k < 5) ? '#d8fff4' : C.glow));
    [[10, 25], [8, 25], [14, 27], [16, 27], [15, 22]].forEach(([x, y]) => px(c, x, y, C.glowDark));
    waves(c, 1, W - 1, level, (x, y) => inner(x, y) && x > 20, 9);
    draw(c, S.boat(), 21, level - 8 + (sway() > 0.5 ? -1 : 0));
    // The frame, lit from above.
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!inside(x, y)) c.clearRect(x, y, 1, 1);
      else if (!inner(x, y) || !inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(c, x, y, C.ink);
      else if (y === 1) px(c, x, y, C.r7);
      else if (y === H - 2) px(c, x, y, C.r0);
    }
    return sub;
  }

  /** Marks the page as finished once fonts are loaded (the renderer waits on this). */
  function ready() {
    document.fonts.ready.then(() => requestAnimationFrame(() => { document.body.dataset.ready = '1'; }));
  }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }

  global.PX = {
    C, SEA, rng, canvas, px, rect, scaled, shade, mix, dither, vGradient, glow, sprite, bevel, mask, draw, compose, outline, shaded,
    spriteCanvas, texture, textures, picture, cut, S, heights, grain, frame, haze, plume, peak, spruce, sea, waves, seabed, kelp, lanternweed, hall,
    bubbles, shoal, fogBank, gulls, aurora, stars, icon, clock, sway, loop, flicker, glint, turn, show, ready, param,
  };
})(window);
