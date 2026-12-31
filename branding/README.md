# Branding

Everything here is rendered from code: small HTML pages draw pixel art on a canvas and scale it up without smoothing. The images are ready to use, so you only need this if you want to change them.

| File | Size | Used for |
| --- | --- | --- |
| [`icon.gif`](icon.gif) | 512×512 | Project icon on CurseForge. A 256×256 copy of `icon.png` is the mod's icon in the game |
| [`logo.gif`](logo.gif) | 1569×300 | Icon and name side by side, on a transparent background |
| [`banner.gif`](banner.gif) | 1600×720 | Top of the README and the CurseForge page |
| [`map.gif`](map.gif) | 1600×560 | How the atlas fills up |
| [`progression.gif`](progression.gif) | 1600×336 | The way to diamonds |
| [`footer.gif`](footer.gif) | 1600×240 | Bottom of the README and the CurseForge page |
| [`headers/`](headers) | 1600×160 | Section headers |
| [`badges/`](badges) | 80 high, shown at 40 | Loaders, Minecraft LTS versions, license, dependency and links |
| [`items/`](items), [`landmarks/`](landmarks) | 64×64, shown at 32 | Items, blocks and marks on the map, straight from the in-game textures |
| [`screenshots/`](screenshots) | 1280×720 | Photos from the game. These aren't rendered by the script |

Every GIF has a PNG of the same name next to it: its first frame, for places that don't show GIFs.

The README links to these images by path, and [`curseforge.html`](../curseforge.html) loads them from the `main` branch on GitHub. Keep the file names when you change an image, and both pages pick up the new one.

## Rendering

You need Node.js.

```bash
cd branding
npm install
npx playwright install chromium
node render.js
```

`node render.js header` renders only the files with "header" in their path, and `node render.js .gif` only what moves. Rendering `icon.png` also updates the mod's own icon in `src/`.

To add a section header or a badge, add a line to the lists at the top of [`render.js`](render.js).

## The map

[`map.gif`](map.gif) shows a real chart. [`src/chart.png`](src/chart.png) is what the mod draws for the world with the seed 1, and the icons and the frame are the mod's own textures. If the terrain or the look of the atlas changes, draw it again from the project folder, cut out the part from 90, 180 to 490, 320, and put it in the same place:

```bash
tools/preview/run.sh atlas build/chart.png -6467378160175308932 200 0 130
```

## Movement

A page that moves hands its drawing to `show` in [`pixel.js`](src/lib/pixel.js), which draws one frame at a time. `clock` holds the current frame, and everything that moves reads it, mostly through `sway`, `loop` and `flicker`. A frame takes 80 ms.

- The first frame is also the PNG, so it has to work as a picture on its own.
- Use a multiple of 24 frames, so that everything is back in its place at the end of the loop.
- To add movement to a page, list it with `moving` in [`render.js`](render.js).

## Palette

| | Colors |
| --- | --- |
| Sea and sky | `#0c1826` `#102336` `#153147` `#1c4258` `#28596c` `#3b7686` `#5a98a3` `#8dbcc0` `#c3dcd8` |
| Rock and snow | `#18202a` `#26303b` `#384450` `#4d5b67` `#667581` `#84939d` `#a8b5bc` `#cad5d8` `#e8f0ef` `#ffffff` |
| Glow of the deep | `#23958b` `#3fcfae` `#a5f7de` |
| Lamps and paper | `#cf9a4c` `#ffc25c` `#ffe3a0` `#fff4d2` |
| Outlines | `#0b1420` |

## Credits

- Fonts: [Jersey 10](https://fonts.google.com/specimen/Jersey+10), [Pixelify Sans](https://fonts.google.com/specimen/Pixelify+Sans) and [Silkscreen](https://fonts.google.com/specimen/Silkscreen), under the [SIL Open Font License](src/fonts/OFL.txt).
- The CurseForge and GitHub glyphs come from [Simple Icons](https://simpleicons.org/) (CC0). The names and logos belong to their owners.
- The drawing engine is shared with [Ashfalls](https://github.com/ISenseHostility/Ashfalls), under the MIT License.
