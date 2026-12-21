# SATURN_PIPELINE — how the Saturn 3D shots are built

Everything here is procedural Blender Python: no textures are downloaded, no image files are
used as input. The planet bands, the rings, the star field, the ice debris, the polar hexagon
and Titan's atmosphere are all generated in code, so the film can be re-rendered at any
resolution without hunting for source material.

Written 21 Dec 2026 by the Blender task agent, after the Saturn orbit shot (frames 1-175)
and three new shots were built, rendered and inspected.

---

## RULE 1 — MANDATORY for every future planet: a ring system is never a solid disc

Do not build a ring system as a flat annulus with a near-opaque material. It renders as a grey
slab, the planet's shadow lands on it like paint, and the whole shot reads as fake from the
first frame. This was the actual fault in the Saturn shots, and it is the rule that replaces it.

**What went wrong, measured.** In `mat_rings()` the alpha ramp (`ALPHA_RAMP`) sits at
**0.86-0.96 across most of the disc**, with only two narrow gaps (0.045 at radial 0.70-0.755,
0.02 at 0.943). That is a solid plate. The shadow defect it caused was measured and cleared as
*correct* geometry: the sun sits **8.56 deg above the ring plane**, so the planet's shadow on the
ring plane is an ellipse with semi-major **6.72 planet radii** and semi-minor **1.00**
(eccentricity **0.989**), whose edges deviate from a straight line by only **2.6 px and 1.8 px**
over 963 px and 843 px. The straight-edged wedge was real Saturn, not a polygon. The lesson is
not the shadow. The lesson is that a solid ring makes a correct shadow look painted on.

**What every future planet's rings must have, all four:**

1. **Low alpha.** Mean ring alpha under **0.35**, and varying per band, so the planet and the
   stars show through the rings.
2. **Real gaps, not uniform noise.** Named structure at the right radii: C ring (faint), B ring
   (brightest), Cassini division (wide, nearly empty), A ring, Encke gap. A gap means alpha
   near 0 over a real radial width, not a dip in a noise texture.
3. **Density that varies with radius and with a noise mask**, so no two arcs of the ring are
   the same brightness.
4. **Transmission and thickness** in the BSDF (IOR about 1.3), not only surface alpha, so light
   passes through the sheet instead of being cut by it.

**How to verify, without trusting the eye:** render the same frame twice, once with the ring
material's alpha forced to 0.0. If the planet is still hidden behind the rings, the rings are
opaque and the rule is not met. Measure the mean brightness of the planet's disc through the
ring band: it must drop by less than 60 percent.

---

## 0. Start here if you are picking this up cold

You need nothing from me to run this. Follow these five steps in order.

1. **Get Blender 4.5.18** (the version everything was tested on):
   ```bash
   wget https://download.blender.org/release/Blender4.5/blender-4.5.18-linux-x64.tar.xz
   tar -xf blender-4.5.18-linux-x64.tar.xz -C /tmp
   /tmp/blender-4.5.18-linux-x64/blender --version
   ```
2. **Get the three files** from the Drive folder in section 8: `p12lib.py`,
   `saturn_shots.py`, `SATURN_PIPELINE.md`. Put `p12lib.py` and `saturn_shots.py` in the
   **same folder** — `saturn_shots.py` imports `p12lib` by path.
3. **On Colab, mount Drive before anything else.** `drive.mount('/content/drive')` opens a
   Colab permission dialog; click **Connect to Google Drive**, then a Google popup tab opens
   with **two** consent screens ("You're signing back in to Google Drive for desktop" and
   "Google Drive for desktop wants access to your Google Account"). You must click
   **Continue** on both. If you skip either, the mount raises `ValueError` and the VM cannot
   read or write Drive at all — this wasted a whole session once.
4. **Turn the GPU on.** `p12lib.enable_gpu()` sets `compute_device_type` and enables the
   device. See the trap in section 6.
5. **Render** (commands in section 2) and copy each finished frame to Drive as it appears
   (section 9).

## 1. Files

| file | what it is |
|---|---|
| `p12lib.py` | The shader + geometry library, extracted from `planet_v12.py` lines 1-566. Contains `mat_saturn()`, `mat_rings()`, `mat_haze()`, `mat_moon()`, `make_rings()`, `build_band_tex()`, `build_star_map()`, `build_stars()`, `enable_gpu()`, `node()`. **Import this; do not rewrite the shaders.** |
| `saturn_shots.py` | The three new shots: `rings`, `hex`, `titan`. Builds on `p12lib`. |
| `planet_v12.py` | The original orbit shot (the one that produced frames 1-175). Renders an animation with a camera sweep; `--fstart/--fend` for frame ranges. |

**Provenance of `p12lib.py`:** it is not a hand-written library. It is the first 566 lines of
`planet_v12.py` with two edits: `A = parse_args()` was replaced by a small defaults object
(`A.engine`, `A.device`), and `A.haze` was replaced by the module constant `HAZE_STRENGTH`.
Everything else is byte-identical, which is why the look matches the orbit shot exactly.

## 2. Run it

```bash
# three stills (preview)
blender -b --python saturn_shots.py -- --shot rings --w 540 --h 960 --samples 24 --outdir ./shots
blender -b --python saturn_shots.py -- --shot hex   --w 540 --h 960 --samples 24 --outdir ./shots
blender -b --python saturn_shots.py -- --shot titan --w 540 --h 960 --samples 24 --outdir ./shots

# the orbit shot, frames 100-192 at final quality
blender -b --python planet_v12.py -- --engine cycles --size 0.66 --samples 48 --fill 0.35 \
        --fstart 100 --fend 192 --outdir /content/out
```

`saturn_shots.py` renders a single still per run. To turn one into a shot, wrap the render in
a frame loop and move the camera between frames — a 1-degree orbit per frame at 24 fps gives
the same drift as `planet_v12.py`. Each run also writes `band.exr` and `starmap.exr` into the
output folder; they are regenerated every run, so do not edit them by hand.

## 3. Scene setup (identical across shots)

- **Planet**: UV sphere, 192 segments x 96 rings, radius 1.0, scaled `(1, 1, 0.902)` for the
  real polar flattening. Shade smooth. Material `mat_saturn()`.
- **Haze shell**: sphere at radius 1.012, same flattening, `visible_shadow = False`,
  material `mat_haze()`. Strength constant `HAZE_STRENGTH` in `p12lib.py` (default 0.12).
- **Rings**: `make_rings(r_in=1.20, r_out=2.29, segs=720, radial=520)` — a flat annulus in
  the planet's equatorial plane, material `mat_rings()`.
- **Star field**: two layers. A 4096x2048 environment EXR (`build_star_map`) on the world,
  plus about 4200 emissive star objects at radius 420 for parallax.
- **Rig**: planet, haze and rings are all parented to one empty (`SaturnRig`) whose Y rotation
  is the axial tilt. Rotate the rig, never the children.
- **Colour**: AgX view transform, look `AgX - Medium High Contrast`. This is what gives the
  current film look; do not switch to Standard.

## 4. Lighting

One sun lamp, deliberately — it is the only light source in the real scene.

- `energy = 6.0`, `angle = radians(0.53)` (the real angular diameter of the Sun, which is what
  makes the shadows on the rings soft rather than razor sharp).
- Optional fill: a second sun with `use_shadow = False`, energy `--fill` (0.35 was the value
  that killed the black rectangle on the rings without flattening the terminator).
- Sun direction per shot is in `saturn_shots.py`; the orbit shot uses `(-0.776, -0.517, 0.362)`.

## 5. The three shots

### rings — camera inside the ring plane (the selling shot)
- Camera at radius 2.10, 4 degrees above the ring plane (`z = 0.055`), 18 mm lens, f/2.4,
  focus 0.60. Looks across the ring surface with the planet rising above the horizon.
- `debris()` scatters 2600 ice chunks between r 1.18 and 2.34, `z` within ±0.012, sizes
  0.0012-0.020, each randomly rotated and non-uniformly scaled, material `ice_mat()`
  (base 0.78/0.76/0.70, roughness 0.42, transmission 0.25).
- `dust_plane()` adds a second ring annulus with a noise-driven alpha (scale 260, detail 6) so
  the plane reads as a granular sheet rather than an empty gap.

### hex — the north polar hexagon
- Same planet, tilt 12 degrees, camera at `(0.15, -1.05, 1.72)` looking at `(0, 0, 0.86)`, 50 mm.
- The hexagon is a mesh band between r 0.255 and 0.315 whose vertices are projected onto the
  ellipsoid (`z = 0.902 * sqrt(1 - r²)`) and jittered with two sine harmonics so the edge is
  not a perfect polygon. Material: dark grey-brown, roughness 0.85.
- Real fact to hang the narration on: the hexagon is a real jet stream at Saturn's north pole,
  about 30,000 km across, first seen by Voyager and imaged in detail by Cassini.

### titan — the moon with its atmosphere
- Titan sphere radius 0.185 at `(2.05, 0.30, 0.12)`; body material is a noise ramp (scale 9,
  detail 8) between (0.35, 0.17, 0.05) and (0.85, 0.55, 0.24) — the orange tholin haze.
- Atmosphere: a second sphere at 1.06x the radius, `visible_shadow = False`, a mix of
  Transparent and Emission (colour 0.95/0.55/0.22, strength 1.6) driven by
  `Layer Weight > Facing ^ 4`. That gives the bright limb without volumetrics.
- Camera at `(3.30, 0.42, 0.30)`, 62 mm, sun behind Titan so the rim lights and the moon casts
  a shadow onto Saturn's cloud tops.

## 6. Measured render times

| where | resolution | samples | scene | seconds/frame |
|---|---|---|---|---|
| Colab T4, Cycles GPU | 1080x1920 | 48 | Saturn orbit (`planet_v12`) | **51** |
| Colab T4, Cycles GPU | 1080x1920 | 16 | character benchmark (different scene) | 48 |
| 1-core CPU container, Cycles | 480x854 | 12 | rings | 48 |
| 1-core CPU container, Cycles | 480x854 | 12 | hex | 38 |
| 1-core CPU container, Cycles | 480x854 | 12 | titan | 51 |

Scene build is about 1 s. The first frame of a session also pays CUDA kernel compilation
(about 4.5 s at 16 samples), which is why frame 1 always reads slower than frames 2-3.

**Budget for a 5-second shot at 24 fps = 120 frames:** at 51 s/frame on a T4 that is about
**1.7 hours per shot**. Three shots is about 5 hours of GPU.

**The GPU trap (cost a whole measurement once):** `scene.cycles.device = 'GPU'` alone does
nothing. Cycles also needs `prefs.compute_device_type = 'CUDA'` (or `'OPTIX'`) and the device
enabled via `d.use = True`, or it silently renders on the CPU — about **5x slower**, with no
error and no warning. On the T4 this was the difference between 240 s/frame and 48 s/frame on
the same scene. `p12lib.enable_gpu()` does it correctly; call it before rendering.

**Second trap:** `nvidia-smi` reports `0 %` utilisation on this Colab instance even while the
GPU is genuinely rendering (memory allocated, 5x faster). Do not use the utilisation column to
decide whether Cycles is on the GPU — check allocated memory and the frame time instead.

## 7. Known gaps — what is wrong with the current shots

These are composition and realism problems, not render quality. All three were inspected and
called out, and none of them is fixed yet.

1. **The rings are opaque.** Real rings are translucent and the planet shows through them. Add
   transmission (IOR about 1.3), a thickness, and per-band roughness variation to
   `mat_rings()`. This is the single biggest realism fix, and it is now written as **RULE 1** at
the top of this document: low alpha, real gaps (Cassini division and the rest), radius-varying
density, transmission. Do not build another planet's rings before applying it.

2. **The rings-inside shot reads as "eggs on a frozen lake".** The ice chunks are all
   near-identical white spheres of near-identical size, sitting on a flat grey surface. What
   is missing: sizes from a grain of sand to a mountain (not uniform), irregular fractured
   shapes instead of spheres, and varying density — dense clusters with real empty gaps
   between them, not an even scatter. Replace the `debris()` prototype with fractured
   geometry and a power-law size distribution; drive density with a noise mask.

3. **The hexagon reads as a grey sticker.** Its edge is sharp, its colour is uniform, and it
   does not follow the curvature of the planet convincingly, so it looks pasted onto a flat
   surface. It must read as a **cloud**: soft, bleeding edges, internal motion/turbulence, and
   shading that follows the sphere. The right implementation is a texture mask in the planet
   material (polar coordinates + hexagonal distance field + turbulence), not a separate mesh
   band.

4. **Titan reads as a clay ball.** One flat colour with no surface detail, and the atmosphere
   is a thin white ring like a sticker outline. Needs visible surface variation and an
   atmosphere that scatters — a real limb glow with falloff, not a uniform rim. A volume
   scatter shell costs roughly 2x render time.

5. **No rotation or turbulence animation** in the bands yet. The orbit shot gets its motion
   from the camera only.

## 8. Where the output lives

- Frames, shots and these scripts: Google Drive `instinct-saturn` → `frames/`
  https://drive.google.com/drive/folders/1mroI77iYhJwdBPf5H_KxyFjUndTvW8Da
- `SATURN_PIPELINE.md` — `1l0LbDT-l55QmLBM_n4zOStv2c63chB3J`
- `saturn_shots.py` — `1exHgraiiD9RCJigL6nbb-nfie3MidHe_`
- `p12lib.py` — `10-AVyTQ-JgaJyNeOkD2P9csGnxybNlvC`
- `shot_rings.png` — `1BHA8JllCQw0CI0REE7uatcNr5Tp87kjI`
- `shot_hex.png` — `1WW751XXFf4PE_YrnXxhxMC1rU496ZYi_`
- `shot_titan.png` — `1ulLl6Q8hcBlkrNY58YaTDwB1GXMmCDCh`
- The orbit shot assembled: `saturn_175f_24fps.mp4`, `saturn_175f_24fps_sound.mp4`
  (`1zYJZsPfnm6sN7hx18-0XFuTBz4Ubk9HH`, `1YIAXU5FQQc3fSWqguufnmwp7uwDxD5hR`)
- Thumbnail: `thumb_saturn_1080x1920.png` (`1Ya1JjQSVQZdmZyYHPP4JgcfJPEesJMEC`)

## 9. State of the orbit shot (read this before rendering anything)

The orbit shot is **175 of 192 frames**. What exists and what does not:

- **Frames 1-175 exist.** Frames **176-192 are missing** (17 frames). Do not re-render them
  without approval — the GPU session that was producing them is gone.
- **Frames 140-144 on Drive are from an older render (19 Dec)**, not from the 21 Dec run.
  They were verified compatible: mean brightness within 0.4 of the neighbouring frames, and the
  frame-to-frame pixel delta at the 140/145 boundary (0.60 and 0.54) sits inside the normal
  per-frame range (0.52-0.62). So the sequence is continuous; they are not a different scene.
- **`f_0107.png` on Drive is truncated** (933,888 bytes, will not decode). It was written while
  the VM was dying. The assembled mp4 uses a duplicate of frame 106 in its place — invisible at
  24 fps, but re-render it if a clean master is ever needed.
- **Shipping frames to Drive:** the loop used `if not os.path.exists(target): copy` — which is
  why the five 19 Dec frames survived inside the new run. Use an overwrite or a date check if
  you want a single consistent run.

## 10. If you get a GPU session

Order that works:

1. Connect the Colab GPU runtime, then mount Drive (section 0, step 3).
2. Push the scripts into the VM (base64 through a notebook cell works and needs no Drive).
3. `p12lib.enable_gpu()` — confirm it prints the T4 as the active device.
4. Render frames **176-192** of the orbit shot first (17 frames, about 15 minutes).
5. Then the three shots at 1080x1920 / 48 samples, after fixing the gaps in section 7.
6. Copy every frame to Drive the moment it finishes, and touch the browser session every
   ~20 minutes: an idle cloud browser lease expires after 30 minutes and takes the VM with it.
