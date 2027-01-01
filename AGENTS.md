# GL Debug Harness — Agent Knowledge Base

**Module**: `gl-debug-harness/`  
**Purpose**: Standalone LWJGL 3 debug harness (GLFW, the newest OpenGL core context the driver grants, 4.6 down to 3.3) for CrystalGraphics, running outside Minecraft to test font rendering, FBO pipelines, atlas generation, and shader behavior in isolation.

---

## Launch with `CrystalGraphics/tools/devbuild/harness.py`, not Gradle

From CrystalGUI's root. java starts the scene, and `--build` compiles with javac.

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop --rhi=vulkan --seconds=5   # after editing Java
python -I CrystalGraphics/tools/devbuild/harness.py --mode=cgui-desktop --rhi=vulkan --seconds=5           # what is built already
python -I CrystalGraphics/tools/devbuild/harness.py --check                                                # does it compile?
python -I CrystalGraphics/tools/devbuild/harness.py -Dcrystalgraphics.harness.background=true -Xlog:gc --mode=cgui-gallery --seconds=5
```

| | |
|---|---|
| `--build` | needed after a **Java** change only: it compiles what changed, in seconds, and runs Gradle only for a build file change. Without it what was last built runs, and a newer source file is named |
| `--check` | the same build without a launch: use it instead of `gradlew compileJava` |
| Shaders, stylesheets, other assets | **no build**: read from the source `resources` folders and hot reloaded, so save while the window is open |
| Arguments | `-D`, `-X` and agents go to the JVM; `-P` (`cgExample`, `harness.assetRoots`) to Gradle, and builds; the rest to the scene |
| Builds beside it | safe: it runs from its own copy and takes Gradle's output locks while copying |
| VFX kits | the engine's `gokukit` (with its actor prefabs) and the kit folders: mounted only for a scene whose descriptor says `.playsKits()`; `gokukit` alone with `.usesEngineKit()` |
| UI scenes | a descriptor's `.uiOnly()` keeps the loading screen up for the UI alone; the engine's 3D work follows it (`-Dcrystalgraphics.harness.uiOnly=false` to compare) |
| Still `runHarness` | `-Pharness.downlevel=...` with `--no-configuration-cache` |
| A scene that is about its UI | declare `.uiOnly()`, and `.usesEngineKit()` for Goku; `.playsKits()` mounts the big VFX kits |

**`./gradlew :gl-debug-harness:runHarness` is refused to an agent** (`-Pharness.downlevel` excepted): it costs minutes
and slows every other session. If `harness.py` itself fails, say what it did, then add `-Pharness.gradle`.

## ⏱ `--seconds=N` — ALWAYS use this for an unattended run

**An interactive scene runs until its window is closed. If nothing is going to close it, it never returns.**
Every scene accepts `--seconds=N`, and any agent or script launching one should pass it.

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-3d --seconds=5
```

| | |
|---|---|
| Applies to | **every scene**, interactive and managed — it is enforced by the runner, not by scene code, so a scene cannot omit it and a new scene gets it for free |
| Timed from | the loading screen's hide (below), so context creation, the scene's init and warming are not counted against it |
| Values | any positive number; fractional is fine (`--seconds=0.5` is enough to prove a scene draws) |
| Exit code | **0**. Reaching the cap is the requested outcome, not a failure — a non-zero code would make every timed run a red build |
| Default | absent = run until closed, which is the right default for a human at the keyboard |

**An unattended run that someone may be working beside: `-Dcrystalgraphics.harness.background=true`.** The window is
made and never shown, so no white first frame is raised over the user's window; scenes draw into the harness's own
target and read back from it, so verdicts and captures are the same. Gate sets and sweeps run this way.

**Every interactive scene starts behind the loading screen** (`CgLoadingScreen`, the engine's logo over a bar): the
scene's `init` runs behind its first frame, then the world stages fire with no scene content until pipelines, assets
and effects are warm and a hold of quiet frames passes. Input is eaten and nothing paces those frames. The scene's
frame 1, `captureAt`, `keyAt`, profiles and benches all count from the hide; `[loading]` lines log why it shows.
`-Dcrystalgraphics.loading.screen=never` skips it, for a scene measuring its own loading. The window's title is the
scene and its device: `skinned-play [vk]`.

**Linked programs are kept between runs** in `crystalgraphics/cache/glprogram`, so only the first run after a shader
changed compiles it. Delete the folder to time a first launch.

## `--rhi=gl|vulkan` — the device the engine runs on

The harness is a host: only `HarnessWindow` (the context, the swap) and `PlatformServiceHarness` (the device, the
host section) touch GL; the rest names no `CgGL` and no `org.lwjgl.opengl`, which `cggl-uses.txt` enforces at
compile. Scenes draw through the engine and `CgRHI`; a scene's verdict reads `DeviceErrors` and
`PlatformServiceHarness.validationErrors()`.

- **`gl`** (the default) — the driver's context, with the GL device (`CgGLDevice`) beside it on a 4.5 context.
  `-Dcrystalgraphics.harness.glDevice=false` runs without it.
- **`vulkan`** — **`CgVulkanDevice`** on its own device (`OwnedVulkanHost`), presenting to the window, which then
  has no GL context; the engine's remaining GL runs on the tracked backend over it, and the device's counts print at
  the end (`[Harness] device:`). The Khronos validation layer is on whenever it is installed (the LunarG SDK);
  `-Dcrystalgraphics.harness.vulkanValidation=false` turns it off for a timing run, since it checks every
  command. Its messages print as `[vulkan] ERROR ...`, and their count ends the `device:` line. **Vulkan timings
  run unvalidated**: validated, a descriptor push costs 10 µs where it costs 0.6 (bench-arena), so every profile
  passes the flag; `bench.py --rhi vulkan` does, and a validated profile prints a warning.
  `-Dcrystalgraphics.vulkan.syncValidation=true` adds its synchronization checks, with the shader-access analysis
  they need to see what a shader reads and writes through pushed descriptors: a missing barrier between passes
  is then an error. `--mode=compute-seam` is the scene that proves it fires
  (`-Dcrystalgraphics.harness.computeSeam.skipBarriers=true` must fail). It also runs
  `harness:shaders/compute_seam.compute` through the graph, its buffer and image read back against the same CPU
  reference: the gate for `.compute` on each device; `-Dcrystalgraphics.compute.emulateSubgroups=true` runs every
  kernel's subgroups emulated. `--mode=compute-graph` is the frame graph's: kernels, a
  history and an indirect dispatch recorded and built on a worker; with `-Dcrystalgraphics.graph.barriers=false` it
  must fail under synchronization validation. `--mode=indirect-draw` is the indirect draws': counts a kernel wrote,
  drawn in every mode and matched against direct draws, in a graph and through the world renderer, a draw of a command a
  record (`indirectEach`), and a draw of object records a kernel wrote (`objects()`); it must fail the same way with the barriers off. `--mode=material-buffer` is a material's: a kernel's records compacted on the GPU,
  each live one placed and coloured by a material's `Buffers { }` through one indirect draw, in a graph and through the
  world renderer; it must fail the same way too. `--mode=animated-pictures` is pictures playing: a GIF, an APNG, a
  WebP and a streamed one through the canvas, a kept layer, a brush, materials and the world, and 1,000 quads each at
  its own time, every pixel against the decoded frame; run it on `--rhi=gl` and `vulkan`. `--mode=raster-levels` is raster passes into mip levels: a chain drawn
  level by level in one texture, each level reading the one above through a level view, every texel checked against
  Java. `--mode=raster-layers` is raster passes into array layers: 2 to 5 layers of one array drawn each frame and
  summed through a `sampler2DArray`, every layer and the sum checked, the array on one storage throughout.
  `--mode=skinned-mesh` is skinned meshes': a bar of three bones bent at both joints, skinned on the GPU from a
  palette beside its CPU-skinned twin (`CgSkinning`), positions and normals matched; PASS at G43, G40, G33
  and on `vulkan`. `--mode=skinned-bench` is its cost, profiled with `.skinned.static=true` as the static comparison.
  `--mode=skinned-play` is to look at and play with: Goku (the kit) and Kurama (NSUNS4) playing their clips through
  `CgAnimation`; Tab picks one, N/B change clip with a cross-fade, P pauses, `,` `.` step a frame, U/I change rate, O cycles the outline's edge tests, E Goku's kit look on and off (its tone, bloom and the arena's character colour; on at start). Unattended, `-Dcrystalgraphics.harness.skinnedPlay.cutAfter=3` presses X 3 s after Goku's kit is ready, and `.exitAfter=4` ends the run 4 s after the shot plays out; with `keyAt=1:V` for the bystander and `fixedDelta`, the cut runs the same however long the kit takes to load.
  `--mode=vfx-hashes` is the spawn hash's: `fx_rand` bit for bit against the Java an emitter's books draw by, PASS at
  every forced tier and on `vulkan`.
  `--mode=vfx-world` is the world on the GPU's (X4): a world of its own behind `CgWorldQuery` in the voxel window,
  debris stepped onto its stairs and overhang resting on the half-block floor below each, a blast at a cave's mouth lit
  from the window by Range, and after part of the roof breaks the distance field, flooded again around it, matching a
  brute-force distance to solid; it prints the flood's GPU time. PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-events` is particle events' (X5): debris that report landing, an age and death, landing and the age each
  spawning dust in a second pool fed by two slots, every row heard once and every child where Java puts it from its
  row. PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-sequence` is particle-played clips' (G2.1): one particle playing a clip, its part photographed where its
  node is (stepped up, then left) and gone once its opacity keys to 0, a node's event row at the node facing its +Y,
  and the clip's burst and stream spawning children a force carries, each dying into two grandchildren, every id and
  place checked against Java. PASS at G43, G40, G33, on `mac41` and on `vulkan`.
  `--mode=vfx-collide` is collisions' and repeating events' (X6): debris bounced off a ground and a wall by a kind given
  as GLSL text over the window's distance field, each fast impact a collision spawning dust under its firing's key, a
  rate reporting each debris every period, the fourth collision killing it; every firing heard once and numbered, every
  child where Java puts it, nothing inside the solid. PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-cascade-collide` is a collider's Cascade response through the engine's `CollideWorld`: per-axis damping
  rolled per particle against Java to 1e-4 with its turn scaled, freezing after 3 collisions, halting after a count rolled
  from 1 to 2 and falling through, and killing at the first contact past a delay of half its life. PASS at G43, G40, G33
  and on `vulkan`.
  `--mode=vfx-mesh-facing` is mesh particles' facing (`CgVfxMeshFacing`): seven facings in one pool, Niagara's modes and
  locked axis and Cascade's ups, rolls and pre-rotations, each mesh's axes against Java, and the camera-position mesh's x
  on the eye. PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-spawn-from` is particles born on another emitter's (`CgVfxSpawnFrom`): three sources at tier 0 publishing
  seeded particles, each read by an emitter at tier 1 bursting once; a random reader on still sources, every one exactly
  on a source particle; a sequential reader taking each moving source particle's half velocity once; an empty source's
  readers left at their origin; followers (`follow`) on the moving source particle of their id every step, its
  place, velocity, age and life, and gone with it. PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-fields` is force fields': each of Chaos's node kinds the GPU evaluates, a turned and a world-oriented
  placement and the four targets applied (`linear_force`, `linear_velocity`, `orbit`, `kill`), a station a group, 512
  particles seeded and stepped once, each one's change held to `CgFieldEval`, and a neighbour reading no group left as
  it was. PASS at G43, G33 and on `vulkan`.
  `--mode=vfx-stack` is shared pools' (`CgVfxShapeCoalescing`: stacked shapes, a pool's spawn shapes, its texture
  sets): nine definitions, six whose module stacks are some of one wide stack in order on six spawn shapes, two of one
  shape on different vector fields, a force stacked under those, a burst stepped twice, every particle written by id to
  `-Dcrystalgraphics.harness.vfxStack.out`; matched against a run with `-Dcrystalgraphics.vfx.stackShapes=false
  -Dcrystalgraphics.harness.vfxStack.apart=true`, each definition in a pool of its own. Matched on `gl`, G33 and
  `vulkan`, 9 pools to 2.
  `--mode=vfx-forms` is module inputs in forms (P6.3, P6.6): an emitter compiled from its file a form (ranges, a pick,
  curves by age, the particle's age, its speed, a random draw, its id and the loop, arrays by age, id and a random draw,
  `random_range` and `add` over forms, a binding to its age) giving `acceleration`,
  particles of known state stepped once, each one's change of velocity the form's Java evaluation, every lane; and
  spawn values in forms (P6.4): a lifetime as a pick and by id, a skewed size, a speed by a random draw and a swept
  radius, an orbit's rate by the loop and its offset picked, 512 spawned at a known loop time, each one's life, size, speed or distance the form's Java evaluation. PASS at
  G43, G40, G33 and on `vulkan`.
  `--mode=vfx-beams` is beams': Cascade's beam modules in twelve cases (straight, a Hermite under a turned effect, a far
  end travelling and arriving, noise re-picked each step, at a lock time, smoothed, oscillating, by distance,
  tessellated, on interpolation points, on the target), stepped 14 times beside a Java simulation of them, each beam's
  record, its run and the points the strip factory's `fx_beam_point` draws matched against it. PASS at G43, G40, G33
  and on `vulkan`.
  `--mode=lights-grid` is the world's point lights' (`CgWorldLights`): 150 lights added from the CPU and 250 appended
  by a kernel each frame, 50 of them clustered so cells pass the 32-light cap, the list and the light grid read back
  and held to Java (the CPU's in order, the kernel's as a set, every cell Unreal's sphere-against-box binning). PASS at
  G43, G40, G33 and on `vulkan`. `--mode=lights-bench` is their cost: `crystalgraphics.harness.lights` (1,000)
  lights over the floor through the list, to profile: 1,000 drawn as spheres, one draw each, were 0.323 ms of GPU on gl.
  `--mode=lights-sun` and `--mode=lights-torch` are Minecraft's own light shadowed by our objects: a box of ours over
  the host's ground at noon and beside a torch at night, the ground behind it darkened, the open ground unchanged
  (`docs/LIGHTS.md` §7). PASS on `gl` and `vulkan`.
  `--mode=lights-casters` is our meshes' distance fields: our box's shadow on the host's ground, our ball's on our slab,
  the ground beside kept, every shadowed pixel within 3 of the exact shadow (from above, with the camera swinging and
  bobbing as Minecraft's walking camera, under a lamp of ours at night, and from eye height across our slab), and the
  side sun's edge across the ball steady as the camera turns half a degree. PASS on
  `gl` and `vulkan`.
  `--mode=lights-demo` is the lights demo (`CgLightsDemo`, `CgRenderDemo`'s `lights` in Minecraft) playing live on the
  harness world's white ground at night, to fly round: O shadows, R MegaLights' resolution, Z quality, F9 day and night,
  Y / Shift+Y time faster / slower (the world's time dilation, 0 to 1), Tab pause or play.
  `--mode=lights-demo-steady` is the same demo to profile: every pass on, the show held at one moment, running until
  closed; with `-Dcrystalgraphics.demo.lightsSweep=<n>` and `.lightsSweepKind=exact|shadowed|scatter` the demo adds n
  lights of that kind over its arena, to measure what a light costs each pass
  (`plan/crystalgraphics/lights-300fps-notes.md`). `-Dcrystalgraphics.harness.lightsDemo.look=down` stands at eye height
  looking straight down at the lit floor, every pixel lit ground, the show's dearest frame; `.downAt=<x>,<z>` says where
  (inside the carousel unless given; `-20,-12` under a firework); `.sway=<degrees>` turns the view that far either way
  about a second, as a hand on the mouse (MegaLights' temporal pass costs the same still or swaying).
  `--mode=lights-air-quality` measures the lit air's look rather than gating it: the lights demo's searchlight in its
  haze, its base's per-pixel deviation over 30 frames with the history on and off, the same six blocks from the live
  demo's searchlight, and its beam over the haze side-on from 10 and 40 blocks; run it with `fixedDelta`.
  `--mode=lit-spheres` is `ShadingModel DefaultLit` under them: a translucent ball lit by its own walk of its grid
  cell, eight point light components clustered on one side adding clearly more than four (where the four nearest
  alone would add the same), its far side dark.
  `--mode=lights-shadow` is their shadows': a light beside a wall of blocks in a world of its own, the light it adds
  behind the wall gone and in the open the same as with `shadowed(false)`. PASS on `gl` and on `vulkan`.
  `--mode=vfx-renderers` is an emitter's renderers': a sprite, an arc, trails, a ribbon and a `#type spatial`
  material drawn as sprites (no vertex data) from material definitions over 100 effects, each renderer one particle
  set of every instance; PASS at G43, G40, G33 and on
  `vulkan`.
  `--mode=vfx-kit-play` plays a kit's systems from its files by id (Kakarot's Kamehameha unless
  `-Dcrystalgraphics.harness.kit.systems` names others) and PASSes once each holds particles with no compile, sync
  load or texture load after its bundle is ready. `--mode=vfx-kamehameha` is the same Kamehameha for watching: a lane
  per system side by side, N/Shift+N between them, M every lane, R replay, the HUD naming the system and its beat in the game.
  `--mode=kit-cues` is a mod's hits without Minecraft: a kit's cues (`.kitCues.namespace`, `.kitCues.kit` its folder,
  `.kitCues.cues` paths under its `cues/`, every cue it declares without) fired at a dummy on the harness world's ground, which writes depth, through the client world's
  cue manager and the engine's sequencer (systems, post volumes, colour regions, shakes), under the kit's look and VFX Lab's sky. ` fires
  again, N/B change cue, Left Alt opens the desktop, with the cue picker in its launcher, a tree a namespace (a click plays a cue, folds a folder), Y/Shift+Y slow time and Tab pauses or plays it, Z/X step a frame back or forward, C the kit's colour grade; `.kitCues.regions=false` leaves the
  colour regions out, `.kitCues.capture=<n>` photographs n frames of play and exits. Its javadoc has Dragon Forge's s0.
  `--mode=anim-demo` is the engine's animation demo (`CgAnimDemo`, `CgRenderDemo`'s `anim` in Minecraft) on the
  harness's floor, to play with: a station per feature of the engine's animation, each on its own set, the engine's
  humanoids beside every mounted kit character: CrystalGraphics' own `kk` namespace (Goku), which a dev run mounts from
  its source tree. No flags: 1-9 move the camera to a station, and the station nearest the camera
  takes the arrow keys, `` ` `` and `\` (the HUD lists them); P pauses, `,` `.` step a frame back and on, U/I the
  rate, for every station.
  `--mode=kit-shading` is a kit's shading models drawing: its `shading.yaml` registered under
  `-Dcrystalgraphics.harness.kit.namespace`, the material `.kit.material` compiled from the kit folder `.kit` through its
  parent chain and drawn, its model's keyword on, no GL error; the kit's files reached with `-Pharness.assetRoots` (a root
  holding `assets/<kit>`). PASS at G43, G33 and on `vulkan` for Goku's body as `kakarot:cell_tone`.
  `--mode=vfx-inputs` is what a kind samples besides the window (X6): a 3D vector field setting velocity, a 2D
  heightfield stopping a fall, and a depth pyramid of a wall and a floor under a turned camera that particles strike,
  once each, along the reconstructed normal; each against Java, the depth test replayed per pixel. PASS at G43, G40,
  G33 and on `vulkan`.
  `--mode=readback` is `CgRecording.readback`'s: kernel-written words, a float target, an unaligned byte target
  and a mip level read back every frame, each delivery checked against the frame that recorded it.
  `--mode=compute-check` is checked mode's (run it with `-Dcrystalgraphics.compute.checked=true`): a write past a
  buffer, an add past one and a texel past an image each reported once at its `.compute` line, and a kernel inside its
  buffer never.
  `--mode=async-compute` is `CgComputePass.async()`'s: blurs beside fill-bound drawing, timed alone, in order, async,
  and async with the drawing recorded after the blur's reader (the builder must move it ahead), every output compared
  byte for byte; on `vulkan` each async frame must save a quarter of the drawing, elsewhere it runs in order. `--mode=gpu-groups` is GPU groups': one timed pass of three materials costing
  1 : 2 : 4, split by `crystalgraphics.gpu.groups`, the groups summing to the pass within 5%, then the pass with the
  channel off. `--mode=overdraw-count` is the overdraw view's: planes in front of and behind a wall, one discarding
  half, each quadrant's count read back and checked exactly. `--mode=distortion` is the distortion pass's: quads
  bending a backdrop whose colour is its own coordinates, every pixel checked against where it should have sampled
  (overlaps adding, hidden by a wall, mirrored, the leak guard, the split, the after-distortion queue).
  `--mode=multi-draw` is joined draws': 78 instances of 76 meshes, with indices
  and without, drawn joined into multi-draws and then a call a draw, the pictures compared byte for byte and the calls
  counted. `--mode=sampler-binding` is a sampler per binding's: one texture, one upload, sampled wrapped, clamped,
  mirrored and as its own in one pass, each read where its address mode decides; PASS on `gl`, both downlevel
  contexts and `vulkan`. `--mode=cooked-texture` is cooked textures': one image from its PNG and its BC7 `.cgtex`,
  colour and alpha, magnified and on a lower mip, every cooked quad matched to its PNG twin; blocks where the context
  has BPTC, decoded to RGBA8 on `mac41`. `--mode=second-layer` is a mesh's second UV and colour: a glTF quad drawn
  through `SPATIAL` at its first UV and, under `SECOND_LAYER`, its second; PASS on `gl`, `mac41` and `vulkan`.
  `--mode=flipbook` is a flipbook's frames (`CgVfxFlipbook`, `lib/vfx/particle.glsl`): a rect table looped at 30 a second, a
  grid over a life, a range looped, random frames against `CgRng` and a blend, each particle's frame checked against
  Java; PASS on `gl`, `mac41` and `vulkan`. `--mode=global-parameters` is a `CgParameterCollection`'s: one value set
  once, read by two materials through the world renderer (one in its vertex stage too) and ignored by a third, each
  quad's colour checked; PASS on `gl`, `mac41` and `vulkan`. `--mode=property-table` is a material's `vec4[64]` read on the GPU, 64 quads each its own element's
  colour across the table's four chunks; PASS at G43, G40, G33 and on `vulkan`.
  `--mode=vfx-sort-group` is a `CgVfxSortGroup`'s: two effects in one group, the layer of the higher hint drawn last
  whichever is nearer, and an ungrouped pair sorted by distance; PASS on `gl`, `mac41` and `vulkan`.
  `--mode=vfx-precache` is programs precached on load: a move's looks (the Kamehameha, the explosion, heat haze) precached
  together, played once `ready()`, their first 1200 frames adding no `CgMaterialShader.compileWaits()`;
  `-Dcrystalgraphics.harness.precache.skip=true` is the control, unprecached, which must wait. PASS on `gl`, `mac41` and
  `vulkan`. `--mode=vfx-nova` is the same from files: the Nova Cannon kit scanned (the plan repository's
  `examples/novamod`, a resource root the build adds when `plan/` is checked out; elsewhere
  `-Dcrystalgraphics.harness.nova.kit=<root>/assets/novamod -Pharness.assetRoots=<root>`), its systems' bundle loaded to `READY`, then played from
  their refs, its first 600 frames adding no compile wait, sync load or texture load; PASS on `gl` and `vulkan`.
  With `-Dcrystalgraphics.harness.nova.reload=true` it plays a copy of the kit and saves the charge's file twice while
  it plays: a spawn rate must reach it with its emitters kept, a module added must restart it at its age.
  `.nova.hold=true` plays the plan's kit until the window closes, for editing its files by hand: each save that reaches
  a playing system prints `[vfx-nova] <system> took a newer definition`, in place or restarted at its age.
  `--mode=vfx-prefab` is a prefab played as an effect (`CgVfxPrefabEffect`): 458 nodes a ball each, a subtree cut by an
  opacity of 0 and a chain dimmed by 0.2, every check a pixel, and `CgPrefabPose.evaluate()` timed (about 8 µs, at most
  50), played at `HERO` scalability once its look's kernels are compiled; PASS on `gl`, `mac41` and `vulkan`.
  `--mode=scene-prefab` is a prefab spawned into a scene of its own as
  components, a node riding its parent, and the base surface material unlit, masked, translucent two-sided, lit and as a
  decal, each a pixel of its view's picture. `--mode=scene-capture` is render targets and scene capture: a monitor
  whose material samples the render target asset `harness:textures/capture/monitor`, which a capture fills on demand
  (held after its subject is swapped) and then every frame; a second capture copying the view's camera, its pixels the
  view's own (`BP_CopyCameraCapture`'s shape); a target cleared and a material drawn into it with no scene, every read
  an async readback. `--mode=post-transitions` is the post chain's transitions: a `CgPostMaterial` at weights 1, 0.5 and 0, one of
  three passes through targets at half and a quarter size, a fade halfway to red in the composite's blend form (HDR scene off) and copy form (on), and a 1 s crossfade read a
  quarter in and after, each firing's middle pixel checked; PASS on `gl`, `mac41` and `vulkan`. `--mode=vfx-shapes` is
  the particle frame at a move's scale, a measurement rather than a gate: 30 emitters each its own shape (30 pools, few
  particles each, `.vfx.shapes=<n>` for another count); profile it on `gl` and `vulkan` (validation off) and compare
  `gpu:vfx.pool.step` and `gpu:vfx.pool.range` (aaa-design §2.32: 27-42 µs a pool, Vulkan's frame below GL's). `--mode=gpu-cull` is `CgGpuOps.cull`'s: spheres at four distances, half behind a wall, culled by the world
  renderer on the CPU and by the cull against a depth pyramid on the GPU, by hand and as one world draw of
  `instances()`, the pictures compared byte for byte with multi-draw off and on, the levels one multi-draw where they
  join, and each level's count held between what the wall must and may hide; it prints each path's draw cost, the
  median of `-Dcrystalgraphics.harness.gpuCull.timed=<n>` fires (30) after `.gpuCull.warmup=<n>` untimed ones (0;
  600 for a warm figure, which a comparison with `vulkan` needs), and `.gpuCull.rows=<n>` stacks more rows for the
  cost at a larger set (5000 is half a million spheres). `--mode=gpu-ops` is `CgGpuOps`'s: every op at counts 0 to
  70,000, fixed and read from the GPU, checked bit for bit against Java; it must pass at each forced tier.
  `--mode=gpu-ops-cost` prints each op's GPU and CPU time at a million elements (`.opsCost.count=<n>`) and a
  1920x1080 chain, then exits; `.opsCost.ops=sort,scan` keeps the ops whose names start with those, and
  `.opsCost.warmup=<n>` the frames before measuring (10; 600 for a CPU column compared across devices, since the
  tracked backend's Java is not compiled sooner).
  `--mode=upload-stress` is uploading's cost: every `.upload.every=<n>` frames (120), a burst of `.upload.textures`
  (16) RGBA8 textures of `.upload.size`² (1024) and a volume of `.upload.volume`³ (128), alternately from workers
  through upload leases and from the render thread, drawn from the frame after; each burst prints its bytes, the frames
  and milliseconds from asking to landed, and on `vulkan` its copies on the transfer queue. `.upload.load=<n>` draws n
  full-window quads a frame for the copies to overlap. `.upload.rewrite=true` is the
  rename path's check: one drawn texture rewritten whole each frame, every tenth read back, PASS or FAIL; on `vulkan`
  each goes into a new image on the transfer queue, and the run fails if none did.
  `-Dcrystalgraphics.graph.asyncAll=true` sends every compute pass async in any
  scene, which the scenes above must pass under synchronization validation. `--mode=compute-tiers` is the compute gate: one kernel per shape, every result
  worked out in Java (`CgComputeSelfTest`, the engine's, which a client runs too). All five scenes must pass on `gl` and
  on `vulkan`.

## `-Pharness.downlevel=mac41|gl33` — a context that genuinely lacks a feature

A forced tier on NVIDIA still has every extension and NVIDIA's lenient GLSL compiler. A downlevel run loads Mesa's
llvmpipe (mesa-dist-win, fetched once by `fetchMesa` into the Gradle cache) in place of the driver, shaped as macOS's
GL 4.1 core or a bare GL 3.3: `MESA_GL_VERSION_OVERRIDE`, and every extension a real context of that version lacks
removed. Windows only; `--rhi=gl` only. The one launch still Gradle's; without `--no-configuration-cache` it fails,
since `fetchMesa` cannot be cached.

```bash
./gradlew :gl-debug-harness:runHarness -Pharness.downlevel=mac41 --no-configuration-cache --args="--mode=compute-tiers --seconds=5"
# [harness] downlevel mac41: 4.1 (Core Profile) Mesa 26.2.3 on llvmpipe (LLVM ...), 98 extensions listed
```

- **`downlevel/<name>.txt` lists what a context keeps**; everything else in `downlevel/mesa.txt` is removed, and the
  window refuses to open when Mesa lists one neither names, so a Mesa update cannot silently widen a context.
- **Some Mesa extensions cannot be removed**: about 45 are always on, and a few share an internal flag with one a
  context keeps (removing `GL_ATI_texture_float` kills `RGBA32F`, removing `GL_ARB_multi_draw_indirect` kills
  draw indirect). `downlevel/mesa-shared.txt` keeps those listed by Mesa and the build hands every one to
  `-Dcrystalgraphics.gl.disableExtensions`, so the engine treats them as absent all the same.
- **`MESA_DEBUG=1`** prints each GL error with its function and enum; Mesa's context has no debug output for
  `-Dcrystalgraphics.gl.debugStacks`.
- llvmpipe renders on the CPU: a scene that times anything means nothing here.

Every shipped shader is checked by CrystalGraphics' `DevicePipelinesTest`, on a real GL and Vulkan device, and a kit's
ported programs by its `KitProgramsLinkTest` with `-PkitPorts=<ns>=<dir>` (both in `runtime/lwjgl/vulkan`).

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop --rhi=vulkan --seconds=10
# INFO: [Harness] device: frames=314 ... validationErrors=0 ... passes=4778 breaks=709 ... misses=17
```

A scene fails on Vulkan by throwing too: a call the device cannot express, or a draw it would refuse (a binding
with no buffer, a draw with no program) -- a non-zero exit, with the `device:` line missing.

## One picture per frame number — `captureAt` and `fixedDelta`

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop --rhi=vulkan --seconds=150 \
    -Dcrystalgraphics.harness.fixedDelta=0.0166667 -Dcrystalgraphics.harness.captureAt=180
# <scene>-frame180.png: the same picture on any device and machine, however fast each ran
```

`fixedDelta` advances the frame clock by exactly that much per frame; `captureAt` photographs that frame and
stops, **ignoring live input meanwhile** — a pointer crossing the window would otherwise be grabbed and turn
the camera. This is how GL and Vulkan are compared (`plan/device-seam/device-milestones.md` D3.10).

**A scene animates from `FrameInfo`, never from `System.nanoTime()` or `currentTimeMillis()`**, or its frame N
is a different picture every run. What may read the wall clock is what shows measured time — the HUD's FPS,
a frame-time readout — and a comparison masks those.

**`-Dcrystalgraphics.harness.gl=<major.minor>`** asks for that core context alone instead of the newest the driver
gives: `3.2` is Minecraft 1.17 to 1.21.4's. It is no stand-in for macOS's 4.1, since a desktop driver lists every
extension in a 4.1 context too; `-Dcrystalgraphics.compute.tier` is how a lower tier is tested.
`--mode=capability-report` writes `CgGpuReport`'s table for the context or device it ran on.

Three more unattended switches, for what a single picture cannot show:

| Flag | Does |
|---|---|
| `-Dcrystalgraphics.harness.unattended=true` | live input is ignored, as under `captureAt`: for a gate that checks what is in view, which a hand on the mouse would turn away |
| `-Dcrystalgraphics.harness.frameTimes=<n>` | after 60 frames, times `n` frame to frame, logs `[frame-times]` median, mean and p95, and stops. Pair with `.fps=0`, or the pacing is what gets timed; live input is ignored |
| `-Dcrystalgraphics.harness.reloadAt=<frame>` | Ctrl+R's reload at that frame; with `.reloadStage=<dir>`, that directory's files are first copied over the first override root (`CgIO.overrideRoots()`, the harness's own `src/main/resources` by default) — an edit saved mid-run |
| `-Dcrystalgraphics.harness.resizeAt=<frame>:<w>x<h>` | resizes the window at that frame |
| `-Dcrystalgraphics.harness.mainTarget=false` | interactive scenes draw into the window's own framebuffer, 0. On by default: the world and scene draw into a framebuffer of the window's size, blitted into the window before the overlays, as Minecraft draws into its main target, so what only a host framebuffer takes (the normal target the world lights read, the world's merged emission) runs as in the game. Off, the lights rebuild our surfaces' normals from depth as Minecraft's blocks, faceting a character under a point light |
| `-Dcrystalgraphics.harness.camera=<x>,<y>,<z>,<yaw>,<pitch>` | the camera after the scene placed it, as the HUD's Pos and Rot read: a capture from where you were looking |
| `-Dcrystalgraphics.harness.keepShadow=false` | stage entries read GL state back with `glGet` as on Minecraft, instead of trusting the shadow (every harness draw is the engine's); for measuring that cost or ruling the shadow out |
| `-Dcrystalgraphics.harness.hitchDumpMs=<ms>` | keeps the trace running in a hand-driven session and, two frames after any frame slower than that, writes the 240 frames before it as `profile-hitch-<frame>/report.txt` (at most five a run; the log names each): a rare hitch caught as you play. Pair with `-Dcrystalgraphics.trace.channels=crystalgraphics,crystalgraphics.vfx,gpu` |
| `-Dcrystalgraphics.harness.renderDocAt=<frame>[,...]` | under `--renderdoc`, a capture of each of those frames: with `fixedDelta` and `keyAt`, the same moment of a scripted move every run |
| `-Dcrystalgraphics.harness.keyAt=<frame>:<key>[,...]` | presses that key (`CgKeyCodes` name less `KEY_`: `H`, `F7`) at that frame, as the window would; with `profile.splitAt`-style ranges, a binding profiled either side |
| `-Dcrystalgraphics.harness.motion=<n>` | after `.motion.from` frames (180), logs `[motion]` how much the scene (before the HUD) changes frame to frame for `n` frames, then a summary of held frames, and stops (`MotionProbe`): "it moves at a low rate" as numbers. Pair with `fixedDelta`, a camera framing one thing, and `keyAt=1:H` so the volumes' march does not jitter each frame |

**A lost device** (a GPU hang or fault) leaves `gpu-crash-<time>.txt` in the harness's working directory: the driver's
fault report, and the last draw, dispatch or copy the GPU finished and started (`VulkanBreadcrumbs`;
`-Dcrystalgraphics.vulkan.crashReport=false` turns the markers off, for a timing run). `--mode=gpu-hang` with
`-Dcrystalgraphics.harness.gpuHang=true` hangs the GPU on purpose to prove it: every screen goes black for a second.

On `--rhi=vulkan`, `[Harness] vulkan after teardown: validationErrors=N` is printed after the device has
closed, so it counts what teardown raised. `-Dcrystalgraphics.vulkan.presentMode=immediate|mailbox|fifo` forces
a present mode.

## A GPU capture — `--renderdoc`

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop --renderdoc                  # RenderDoc's install path
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop --renderdoc=D:/rd/renderdoc.dll
# [RenderDoc] attached, API 1.x.y -- then F12, or RenderDoc.java from code
```

Loads RenderDoc before the window exists (it hooks context creation) and binds its in-app API through
`java.lang.foreign`. Captures go to `harness-output/<scene>/renderdoc/<scene>_frameN.rdc`; open one in the RenderDoc
UI, which also lists them live under File > Attach to Running Instance. The replay gives each draw's GPU duration and
every resource's contents — what the frame's own `gpu:` zones cannot, since a `GL_TIME_ELAPSED` zone includes
whatever queue sat in front of it.

From a scene or probe, `runtime.RenderDoc`: `captureNextFrames(n)`, `startFrameCapture()` then
`endFrameCapture()` or `discardFrameCapture()`, and `captures()` for the files written. Every call is a no-op
without `--renderdoc`, so none needs a guard. OpenGL only — a Vulkan capture needs RenderDoc's layer, which this does
not load.

**Attached, every frame is 2-4x slower, captured or not** (the desktop with the shader graph: 8.3 ms to 33 ms wall,
GPU 4 ms to 32 ms). So a run with `--renderdoc` measures nothing live, and a hitch it catches is RenderDoc's: capture
for what the replay shows, never for when. `ShaderGraphCostProbe`'s `-Dcrystalgui.harness.desktop.graphCost.renderDoc`
captures one settled frame.

Reading a capture without the UI: `qrenderdoc.exe --python script.py` runs a script in RenderDoc's embedded Python
(`import renderdoc as rd`; `rd.OpenCaptureFile()`, `OpenCapture`, `FetchCounters([rd.GPUCounter.EventGPUDuration])`
per event, `GetPipelineState()` for what an event drew into). End it with `os._exit(0)` or the UI stays open.


---

## Quick Start

```bash
# List all modes
python -I CrystalGraphics/tools/devbuild/harness.py --list

# Run a specific scene
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-gallery

# Run atlas dump
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=atlas-dump

# Run with options
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=atlas-dump --atlas-type=mtsdf --font-size-px=128

# Run a 3D scene
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-3d

# Run a 3D scene
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=image

# Shader #include preprocessor test
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=shader-lib-test

# Material
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=material-dual-path

# The scene renderer, fired through both world callbacks as a host fires them
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=forward-renderer

# Attached buffer stress test
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=attached-buffer-stress

# Mesh loader test
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=mesh-test

# The VFX showcase: sixteen effect spheres (CgVfxShowcase)
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-spheres
# The same with 30 beams holding at once: the baseline for a frame full of effects, slow on purpose
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-spheres-stress
# 120 beams: the stress baseline (vfx-gpu baseline 2)
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-spheres-stress -Dcrystalgraphics.harness.vfx.beams=120
# Particles alone, the explosion kit bursting every 2.5 s: P switches 60 Hz (new) and 120 Hz (old) steps
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-particles
# The energy wave's blast, one wave at a time (CgVfxBlastFlash): F flash double/single/off, I impact frame, B billows
# (off shows the dome alone), Y time faster to 2x and Shift+Y slower to 0x, , . the wait before the next wave
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-blast-flash
# Its impact frame photographed: before, each beat and after, of wave N (.vfx.wave, 1), one beat a picture; then exits.
# keyAt=1:C turns the camera's shake on (off at start), or the return shot's FOV kick is missing from the pictures
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-blast-flash -Dcrystalgraphics.harness.vfx.moments=true \
    -Dcrystalgraphics.harness.vfx.wave=1 -Dcrystalgraphics.harness.fixedDelta=0.0083333 -Dcrystalgraphics.harness.keyAt=1:C
# vfx-spheres-stress's two phases profiled from one run: profile-harness-300f-before/ (beams) and -after/ (blasts)
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-spheres-stress -Dcrystalgraphics.harness.profile=300 \
    -Dcrystalgraphics.harness.profile.warmup=270 -Dcrystalgraphics.harness.profile.splitAt=vfx.blast \
    -Dcrystalgraphics.trace.channels=crystalgraphics,gpu
# Blasts as particles alone (CgVfxBlasts: specks, sparkles, ink, rays): 120, about 360k particles (.vfx.blasts=<n>)
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=vfx-blasts

# Frame graph: three paths, identical PNGs
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=graph-executor-test

# The world's bloom: a glowing ball behind a wall changes no pixel, one in front does; PASS/FAIL, run on gl and vulkan
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=bloom-occlusion --seconds=20

# The post chain: each look through a volume; a mod effect at each point
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=post-looks --seconds=30
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=post-effects --seconds=30

# The HDR scene's cost: an 8-bit host into a linear scene and back, timed at 1080p and 4K; the round trip must be exact,
# the engine's too, and through the opaque firing's scene: every pixel outside an opaque cube of 4x red back byte for
# byte (with the host's overdraw between the stages as well), the cube's excess rolled toward white and blooming
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=hdr-scene

# Text recorded on a worker beside render-thread text; prints PASS/FAIL lines
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-threaded

# Scene labels (scene.label) under load: a grid of outlined, shadowed labels; profile with crystalgraphics.world.
# .labels.changing=true has some change, come and go
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=world-labels -Dcrystalgraphics.harness.labels=10000

# CgTextDemo's text styles under VFX Lab's sky over the white ground (F9 day and night): the demo's `text` scene, to tune a style
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-demo

# Run a 3D scene with custom output name
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-3d --output-name=my-test

# Compile only
python -I CrystalGraphics/tools/devbuild/harness.py --check
---

```

# ⚠️ AGENT EXECUTION RULES — READ BEFORE ANYTHING ELSE

**These rules apply to ALL agents operating in this repository, including subagents.**

- **A scene never names `CgGL` or `org.lwjgl.opengl`: the build refuses it** (`cggl-uses.txt`, the host layer's
  two files alone). Geometry is a `CgMesh` drawn through the world renderer, a raster pass's `draw(mesh, material)` executed with
  `CgRenderer.executeNow`, or `ObjectDraws`; shaders
  are materials (`.shader`) and kernels (`.compute`); a target is a `HarnessTarget` or a graph texture; its pixels
  come back through `CgReadback.now` (a check or a capture), `CgReadback.texture` or a graph readback; a test of the device itself draws
  through `CgRHI` (`rhi-scene`, `compute-seam`).
- **A host's needs are CrystalGraphics API**: `CgExecutor.into(target)` makes a target current for a stage firing,
  `CgRenderer.clear`/`copy` clear and present one outside a graph, and a pass's `camera(CgCamera)` takes the host's depth convention. What the engine lacks is added
  there, never worked around in a scene.

---

## Architecture Overview

The harness is split into two execution strategies that share a common scene lifecycle:

- **Managed runtime**: single-shot scenes that call `init -> render (once) -> dispose`. Used for FBO captures, atlas dumps, and diagnostic tools.
- **Interactive runtime**: continuous render-loop scenes with camera, overlays, and timed capture. Calls `init -> render (loop) -> dispose`.

Both runtimes use the same `HarnessSceneLifecycle` interface. Interactive scenes extend it via `InteractiveSceneLifecycle` to add loop-control hooks (`isRunning()`, `uses3DCamera()`, `shouldShutdownOnComplete()`).

Scenes should implement `HarnessSceneLifecycle` (managed) or `InteractiveSceneLifecycle` (interactive) directly.

### Scene Registry

The harness's own scenes and diagnostic tools are registered explicitly in `SceneRegistry.createDefault()`.
No reflection or annotation scanning.

Each entry has:
- **SceneDescriptor**: mode id, description, lifecycle mode, FBO/depth requirements, default dimensions, clear color
- **HarnessSceneFactory**: deferred scene instantiation

### Scenes from another project — `HarnessExtension`

**The harness takes CrystalGraphics and CrystalGUI as libraries and names no project built on them.** A project's scenes come in as a
`HarnessExtension`, found through `ServiceLoader`: CrystalGUI's live in its own `harness-scenes` module
(`com.crystalgui.harness.CrystalGuiHarness`). One interface, four hooks — `registerScenes`, `beforeReload`
(Ctrl+R, ahead of CrystalGraphics' `CgAssetReloader.reload()`), `shaderNamespaces` (read by
nothing at present), and `start` (GL-free
work begun at pre-init on the project's own threads; a scene's `init` waits behind the loading screen until it ends). Its javadoc has the example. CrystalGUI itself is the harness's own: its start and theme reload run here, and `ctx.getUi()` hosts CrystalGUI's desktop over a 3D scene (below); an application is CrystalGUI's own `ApplicationKind`, never a harness type.

The harness cannot depend on the module holding them, so that module wires itself into the run:

```kotlin
evaluationDependsOn(":gl-debug-harness")
val harness = project(":gl-debug-harness")
harness.tasks.named<JavaExec>("runHarness") { classpath += sourceSets.main.get().runtimeClasspath }
```

On the classpath, that module's `src/main/resources` is read and hot reloaded with no more setup
(`CgDevResourceRoots`); a folder that is not on it is added with `-Pharness.assetRoots=<dirs>`. List the extension in
`META-INF/services/com.crystalgraphics.harness.HarnessExtension`; a scene id already taken throws at startup.

Lifecycle modes:
- `MANAGED`: Standard scenes that use shared helpers (FBO, projection, etc.)
- `FULL_OVERRIDE`: Scenes that own their entire GL lifecycle
- `DIAGNOSTIC`: Non-rendering tools that produce reports/dumps
- `INTERACTIVE`: 3D scenes with camera controls, render loop, and task scheduler

### Scene Lifecycle Contract

The unified lifecycle (`HarnessSceneLifecycle`) defines four hooks:

```java
public interface HarnessSceneLifecycle {
    void init(HarnessContext ctx);                // One-time GL resource setup
    void render(HarnessContext ctx, FrameInfo frame); // Render one frame (once for managed, per-frame for interactive)
    default void onResize(int width, int height) {} // Optional display resize notification
    void dispose();                                // Release GL resources
}
```

Interactive scenes extend this with loop-control hooks:

```java
public interface InteractiveSceneLifecycle extends HarnessSceneLifecycle {
    boolean isRunning();              // Return false to exit the render loop
    boolean uses3DCamera();           // True enables camera, floor, HUD
    boolean shouldShutdownOnComplete(); // True exits the program when done
    default String hudLine() { return null; } // The scene's switches, shown under the HUD's own lines
    default boolean worldView(HarnessContext ctx, Matrix4f view, Matrix4f projection) { return false; }
                                      // A cutscene's camera: the floor is drawn from it, so its depth is the world's
}
```

A scene that also implements `CgSystemInput.Keyboard` gets every key event after the runner's own bindings (so pick
keys they do not use); return true so the pause handler still sees it. `CgVfxBlastFlashScene` has both.

`FrameInfo` is an immutable snapshot of per-frame timing: delta time, elapsed time, and frame number. For managed scenes, the runtime passes `FrameInfo.SINGLE_FRAME` (zero timing, frame 1).

### Config Resolution

Typed scene configuration is resolved once before scene execution. Scenes read their config from `ctx.getSceneConfig()` rather than parsing raw CLI args.

Resolution order (later wins):
1. Hardcoded defaults in config class constructors
2. System properties (`-Dharness.font.path=...`)
3. CLI args (`--font-path=...`)

Config classes:
- `HarnessConfig` — base (outputDir, width, height, fontPath, outputName)
- `AtlasDumpConfig` — adds atlasType, atlasSize, fontSizePx, text, parityPrewarm, prewarmBitmap, dumpAllPages, atlasPageSize
- `TextSceneConfig` — adds text, atlasSize, fontSizePx, dumpBitmapAtlas

### Typed Context Model

`HarnessContext` is the composition root. It provides typed sub-objects instead of loose mutable fields:

| Accessor | Type | Available For | Purpose |
|---|---|---|---|
| `ctx.getViewport()` | `ViewportState` | All scenes | Live viewport dimensions, updated on resize |
| `ctx.getOutputSettings()` | `OutputSettings` | All scenes | Immutable output directory + name prefix |
| `ctx.getSceneConfig()` | `HarnessConfig` (or subclass) | All scenes | Typed scene config resolved from CLI/sysprops |
| `ctx.getWorldSettings()` | `WorldSettings` | Interactive scenes | Immutable sky/floor colors resolved once per run |
| `ctx.getRuntimeServices()` | `RuntimeServices` | Interactive scenes | Typed access to runner, pause, post-render callbacks |
| `ctx.getArtifactService()` | `ArtifactService` | Interactive scenes | Framework-owned capture with semantic suffix API |
| `ctx.getCamera3D()` | `Camera3D` | Interactive scenes | Shared 3D camera |
| `ctx.getTaskScheduler()` | `TaskScheduler` | Interactive scenes | Time-based callback system |
| `ctx.getUi()` | `HarnessUi` | 3D scenes | The harness as a CrystalGUI host (`CgUiScreen`), as Minecraft's screen is: a desktop over the world (cursor free, camera held, Escape closes), its applications `ApplicationKind`s. `bind(key, kind)` gives one a key for the scene's run, `open(kind)` opens it; VFX Lab and Crystal are in the launcher on every scene, with no key. Its workspace is `HarnessServer`'s: an in-memory connection serving the scratch project (`crystalgui/projects/scratch/`) as a single-player world's server does. A scene that is the desktop opens it with `openAtStart` and takes the keys its windows leave with `sceneKeys` (`cgui-desktop`). Its javadoc has the example |
| `ctx.getLoadPlan()` | `CgLoadPlan` | Interactive scenes | The loading screen's tasks: one named in `init` holds the screen until it ends, so a scene's first frames load nothing (`CrystalGraphics/docs/LOADING.md` §3) |

Legacy convenience accessors like `ctx.getScreenWidth()` and `ctx.getOutputDir()` still work, but new code should use the typed accessors directly.

### World Settings

`WorldSettings` is an immutable per-run snapshot of world rendering parameters (sky color, floor color, floor half-size). It replaces direct calls to the mutable `WorldConfig` singleton during rendering.

World settings are resolved once at startup via `WorldSettings.resolveFromDefaults()` and frozen in the context. No rendering code should call `WorldConfig.get()` after this point.

```java
// How it works internally (handled by FontDebugHarnessMain):
ctx.setWorldSettings(WorldSettings.resolveFromDefaults());

// Scenes and renderers read from the frozen snapshot:
WorldSettings ws = ctx.getWorldSettings();
float skyR = ws.getSkyR();
```

### Artifact Capture Service

The `ArtifactService` centralizes all interactive screenshot capture. Scenes request captures by semantic suffix, and the service handles filename composition, viewport dimension lookup, and post-render callback scheduling.

```java
// In scene code:
ArtifactService artifacts = ctx.getArtifactService();

// Request a post-render capture (fires after full frame: scene + floor + HUD):
artifacts.requestCapture("front-view");
// Writes: {outputDir}/{outputName}-front-view.png

// One frame of a clip: read back without a stall, written by a pool of writers, so every frame can be captured.
// The file exists once the run ends: a scene that reads its own captures mid-run uses requestCapture.
artifacts.requestClipFrame("open-007");

// Immediate capture of a target of the scene's (not post-render):
artifacts.captureTarget(target.external(), "fbo-dump");

// Immediate backbuffer capture (use only when you know the content is ready):
artifacts.captureNow("snapshot");
```

The service reads viewport dimensions live from `ViewportState` at capture time, so it never uses stale cached values.

---

## Shared Helpers

| Helper | Location | Purpose |
|---|---|---|
| `HarnessFontUtil` | `util/` | Font path resolution (config -> test font -> system font) |
| `HarnessBitmapUtil` | `util/` | FreeType bitmap normalization (pitch/row-order) |
| `HarnessProjectionUtil` | `util/` | Orthographic + perspective projection. Owns shared constants: `FOV_DEGREES`, `NEAR_PLANE`, `FAR_PLANE` |
| `HarnessTarget` | `util/` | A scene's offscreen host target: RGBA8 and depth, made on the device; bind, clear, capture, delete |
| `HarnessCanvas` | `util/` | The camera an immediate `CgCanvas` draws through: `canvas.camera(HarnessCanvas.screen(w, h))` or `world(projection, w, h)`, set before the draws, then `flush()` |
| `ObjectDraws` | `util/` | Object records drawn now into the current target, seen through a `CgCamera`: a mesh under a material, one instance a record |
| `ValidationCube` | `util/` | The reference cube on the floor, a colour a face, as `flat_colour` draws |
| `HarnessCapture` | `capture/` | PNGs from a target, a framebuffer id or a texture layer: readbacks |
| `DeviceErrors` | `tool/` | Whether the device reported an error since the last ask: GL's error queue (Vulkan's count is `PlatformServiceHarness.validationErrors()`) |
| `HarnessOutputDir` | `util/` | Output directory creation |
| `ValidationChoreographer` | `validation/` | Scripted camera/pause/capture sequence coordinator |

### State between passes

There is none to manage: every drawer is an engine material and declares its own state, so a scene leaves nothing
for the next pass to reset, and starts from nothing it can rely on either.

---

## Maintained Scenes

| Mode ID                | Output Directory                                                                 | Lifecycle | Description |
|------------------------|----------------------------------------------------------------------------------|---|---|
| `text-2d`              | `text-2d/text-scene.png` + `atlas/atlas-dump-<size>px.png`                       | MANAGED | Full text drawn on a canvas into a target |
| `text-3d`              | `text-3d/{name}-normal.png`, `{name}-paused.png`, `{name}-topdown.png`           | INTERACTIVE | Interactive 3D world-space text with camera controls. Implemented by `TextScene3D`. |
| `camera-3d` | `camera-3d/{name}-front-view.png`, etc. (4 angles)                     | INTERACTIVE | 3D camera validation with cube + floor |
| `atlas-dump`           | `atlas-dump/atlas/atlas-dump-24px.png` + `atlas/atlas-dump-32px.png`             | MANAGED | Glyph atlas dump via the production text path |


All outputs go into scene-specific subdirectories under `harness-output/`. The `{name}` placeholder defaults to the scene mode ID, overridable with `--output-name=PREFIX`.

## Diagnostic Tools

| Mode ID | Output | Description |
|---|---|---|
| `capability-report` | `capability-report.txt` | CgCapabilities + environment summary |

---

## 3D Interactive Runtime System

The interactive runtime decomposes into focused services instead of one monolithic runner:

| Component | Location | Purpose |
|---|---|---|
| `InteractiveSceneRunner` | `InteractiveSceneRunner.java` | Slim loop coordinator: sequences services, drives render loop |
| `HarnessWindow` | `runtime/HarnessWindow.java` | The GLFW window and its core context (newest granted, 4.6 down to 3.3): swap, poll, pacing, resize, cursor grab, and the key/char/pointer events the runner hands to scenes. Key STATE is `CgInput`', not this class's |
| `FrameClock` | `runtime/FrameClock.java` | High-resolution frame timing (delta, elapsed, frame number) |
| `InputPauseHandler` | `runtime/InputPauseHandler.java` | Pause state (a 2D scene's ESC/T, `setPaused`) + mouse grab management; a 3D scene's ESC/T open the desktop |
| `ResizeHandler` | `runtime/ResizeHandler.java` | Framebuffer resize detection (`HarnessWindow.takeResized`) into the context's dimensions |
| `MainTarget` | `runtime/MainTarget.java` | The frame's target, the window's size, copied into the window at the frame's end, as Minecraft's main target |
| `OverlayPipeline` | `runtime/OverlayPipeline.java` | The GUI stages: the HUD's text on `HUD` (3D scenes), then `SCREEN` while a screen is up -- every 2D scene, and the desktop over a 3D one |
| `WorldPassCoordinator` | `runtime/WorldPassCoordinator.java` | Coordinates world-base contributors like `FloorRenderer` |
| `OverlayCaptureOrchestrator` | `runtime/OverlayCaptureOrchestrator.java` | Post-scene overlay rendering order + post-render capture callback |
| `ArtifactService` | `capture/ArtifactService.java` | Semantic capture API (suffix-based filenames, live viewport) |
| `CaptureCallback` | `capture/CaptureCallback.java` | Interface for scheduling post-render captures (implemented by runner) |
| `Camera3D` | `camera/Camera3D.java` | First-person camera with WASD/SPACE/SHIFT movement and mouse look |
| `FloorRenderer` | `camera/FloorRenderer.java` | The ground: a flat square at Y=0, `flat_colour` drawn through `ObjectDraws` |
| `HUDRenderer` | `camera/HUDRenderer.java` | On-screen position/rotation display (top-left corner) |
| `TaskScheduler` | `scheduler/TaskScheduler.java` | Time-based callback system for automated events |
| `HarnessDebugTools` | `debug/HarnessDebugTools.java` | Programmatic camera control + screenshot capture via `ArtifactService` |

### Rendering Pipeline (per frame)

The interactive runner sequences these steps every frame:

1. **Frame clock tick**: `FrameClock.tick()` computes delta/elapsed time, increments frame number
2. **Resize check**: `ResizeHandler.checkAndPropagate()` detects display resize, updates viewport + renderers
3. **Input polling**: `InputPauseHandler.pollPauseToggle()` checks ESC/T for pause toggle
4. **Camera update**: Process WASD/SPACE/SHIFT movement + mouse look (skipped when paused)
5. **Task scheduler tick**: Fire any callbacks whose time has elapsed
6. **Host section**: `CgDeviceSection.begin()`, and the frame's target bound (`MainTarget.begin`)
7. **World pass**: `WorldPassCoordinator` clears it to the sky and draws the floor
8. **Scene pass**: `scene.render(ctx, frameInfo)`
9. **Post-scene sequence**: `OverlayCaptureOrchestrator.executePostSceneSequence()`:
   - The desktop's client work and server (`HarnessUi.tick`) just before
   - The GUI stages (`OverlayPipeline`): `HUD` if 3D camera active, then `SCREEN` while a screen is up, where a
     `UiDocumentScene`'s document and the desktop paint; then `HarnessUi.afterFrame`'s probe
   - Post-render capture callback (one-shot, after all overlays, before the copy into the window)
10. **Present**: `MainTarget.end()` copies into the window, `CgDeviceSection.end()`, the device's frame ends,
    `HarnessWindow.swapBuffers()` + `HarnessWindow.sync(fps)`

### Camera Controls

| Key | Action |
|---|---|
| W/S | Move forward/backward |
| A/D | Strafe left/right |
| SPACE | Move up |
| SHIFT | Move down |
| Mouse | Look around (yaw/pitch) |
| ESCAPE or T | Opens the harness's desktop (`HarnessUi`), as a game's Escape opens its pause screen: the cursor free, the camera held, time running. Escape again closes it. A 2D scene pauses instead, with no overlay |
| F1 | Hide or show the harness's HUD text, as a game's F1 hides its interface: a clean frame to compare against a game capture. The HUD stage still fires, so the engine's subtitles stay |
| C | Camera shake on and off (the HUD says which); a scene whose HUD hides the shake (`hudShowsShakeAndGlow`, kit-cues) takes C for its own |
| L | Bloom in the target's encoding, then in linear light, then off (the HUD says which) |
| [ ] | The HDR scene's glow gain down or up by a quarter (the main view's `CgSceneRenderer.SCENE_EMISSION`, 0.5 by default): how much an Emissive pass adds sharp into the scene. Held, it repeats; the HUD shows it |
| - = | Bloom's intensity down or up by a quarter while it is on (`CgBloom.intensity`); the HUD shows it |
| H | Half-resolution draws on or off (the main view's `CgSceneRenderer.HALF_RESOLUTION`): the beams' glow and light volumes at half size, added back depth-aware, or at full size to compare |
| J | The distortion target at half size or full size (the main view's `CgSceneRenderer.DISTORTION_SCALE`): the hazes' bend at a quarter of the pixels, or a pixel per texel to compare |
| F6 | Kit looks on or off in every scene (the main view's `CgSceneRenderer.GRADE_DRAWS`, the Minecraft demo's X): a kit's effects and characters graded by the kit's own `look.yaml`, or by the frame's; the HUD's bloom line says which |
| F7 | Temporal AA and its jitter on the main view, in every scene (`CgTemporalAA.enable`; the HUD's bloom line says which): a scene with and without, to compare |
| F8 | Temporal AA's sharpening (RCAS, `CgTemporalAA.sharpening`) on or off, in every scene; the HUD's bloom line says which |
| F9 | Day or night, under VFX Lab's sky over the harness world's white ground (`HarnessEnvironment`): a scene opts in with `editorEnvironment()`, any scene with `-Dcrystalgraphics.harness.environment=editor`. Off by default, since gates check pixels against the plain clear colour and floor |

### HUD Display

Top left, in the engine's default font (the installed sans-serif): FPS with its 1% low and worst frame, the camera's
position and rotation, the particles drawn, then the shake, HDR and bloom switches and the scene's own lines.
`HUDRenderer`'s javadoc has the layout.

---

## Agent Debug Toolkit

1. **HarnessCapture** — PNGs from a target, a framebuffer id or a texture's layer
2. **DeviceErrors** — whether the device reported an error since the last ask
3. **CapabilityReport** — CgCapabilities + harness environment report
4. **AtlasDumper** — Dump CgGlyphAtlasPage texture(s) + manifest file

### Usage from Scene Code

```java
// A scene's own target, captured (managed scenes)
HarnessTarget target = HarnessTarget.create(w, h, true);
target.bind();
target.clear(0.08f, 0.08f, 0.1f, 1f);
// ... draw ...
target.captureToFile(outputDir, "picture.png");
target.unbind();

// Interactive scene capture (preferred for interactive scenes)
ArtifactService artifacts = ctx.getArtifactService();
artifacts.requestCapture("my-view"); // -> {outputName}-my-view.png

// A texture's layer, read back
HarnessCapture.texture(texture, layer, outputDir, "layer.png");

// The verdict's device checks
boolean errors = DeviceErrors.checkAndLog("my-scene");
int validation = PlatformServiceHarness.validationErrors();

// Atlas dumper: each page is a layer of its atlas's array texture
AtlasDumper.dumpAllPagedPages(pages, "bitmap-atlas-dump", "128px", outputDir);
// Produces: bitmap-atlas-dump-128px-page-N.png + bitmap-atlas-dump-128px-manifest.txt
```

---

## Scene Authoring Guide

### Adding a New Managed Scene

Managed scenes render a single frame and exit. They're used for FBO captures, atlas dumps, and diagnostic output.

**Step 1**: Create a class implementing `HarnessSceneLifecycle`:

```java
public class MyManagedScene implements HarnessSceneLifecycle {

    private HarnessTarget target;

    @Override
    public void init(HarnessContext ctx) {
        // Materials, meshes, the target
        target = HarnessTarget.create(ctx.getScreenWidth(), ctx.getScreenHeight(), true);
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        // Render once. The runtime calls this exactly once.
        OutputSettings out = ctx.getOutputSettings();
        target.bind();
        target.clear(0.08f, 0.08f, 0.1f, 1f);
        // ... draw through the engine ...
        target.captureToFile(out.getOutputDir(), out.getOutputName() + ".png");
        target.unbind();
    }

    @Override
    public void dispose() {
        target.delete();
    }
}
```

**Step 2**: Register in `SceneRegistry.createDefault()`:

```java
reg.register(
    SceneDescriptor.builder("my-scene")
        .description("My custom scene description")
        .lifecycleMode(SceneDescriptor.LifecycleMode.MANAGED)
        .category(SceneDescriptor.Category.SCENE)
        .needsFbo(true)
        .needsDepthBuffer(true)
        .clearColor(0.1f, 0.1f, 0.1f, 1.0f)
        .build(),
    new HarnessSceneFactory() {
        public HarnessSceneLifecycle create() { return new MyManagedScene(); }
    }
);
```

Note: The factory returns `HarnessScene`. Since `MyManagedScene` implements `HarnessSceneLifecycle`, the main entry point detects this and calls the new lifecycle directly (no adapter needed).

**Step 3**: If the scene needs typed config, extend `HarnessConfig` and add the factory case in `FontDebugHarnessMain.createConfig()`.

### Adding a New Interactive Scene

Interactive scenes run a continuous render loop with camera controls, scheduled events, and automatic screenshot capture.

**Step 1**: Create a class implementing `InteractiveSceneLifecycle`:

```java
public class MyInteractiveScene implements InteractiveSceneLifecycle {

    private boolean running = true;
    private Camera3D camera;
    private TaskScheduler scheduler;
    private ArtifactService artifacts;

    @Override
    public void init(HarnessContext ctx) {
        // Grab shared subsystems from context
        this.camera = ctx.getCamera3D();
        this.scheduler = ctx.getTaskScheduler();
        this.artifacts = ctx.getArtifactService();

        // Initialize scene GL resources
        // ...

        // Position camera
        camera.moveCamera(0f, 3f, 8f);
        camera.setPitch(-15f);

        // Schedule timed events
        scheduler.schedule(0.5, "capture-normal", new Runnable() {
            @Override
            public void run() {
                // Request a post-render capture by semantic suffix.
                // The ArtifactService composes the filename and schedules
                // the capture after the full frame renders.
                artifacts.requestCapture("normal");
            }
        });

        scheduler.schedule(1.0, "shutdown", new Runnable() {
            @Override
            public void run() {
                running = false;
            }
        });
    }

    @Override
    public void render(HarnessContext ctx, FrameInfo frame) {
        // Render scene content each frame.
        // Floor and HUD are handled by the runtime.
        // GL state reset after this call is also handled by the runtime.
    }

    @Override
    public void dispose() {
        // Delete GL resources
    }

    @Override
    public boolean isRunning() { return running; }

    @Override
    public boolean uses3DCamera() { return true; }

    @Override
    public boolean shouldShutdownOnComplete() { return true; }
}
```

**Step 2**: Register in `SceneRegistry.createDefault()`:

```java
reg.register(
    SceneDescriptor.builder("my-interactive")
        .description("My interactive 3D scene")
        .lifecycleMode(SceneDescriptor.LifecycleMode.INTERACTIVE)
        .category(SceneDescriptor.Category.SCENE)
        .needsFbo(false)
        .needsDepthBuffer(true)
        .build(),
    new HarnessSceneFactory() {
        public HarnessSceneLifecycle create() { return new MyInteractiveScene(); }
    }
);
```

**Step 3**: Access shared systems through the context:

- **Camera**: `ctx.getCamera3D()` — `camera.moveCamera()`, `camera.setYaw()`, `camera.setPitch()`
- **Scheduler**: `ctx.getTaskScheduler()` — `scheduler.schedule(time, id, callback)`
- **Captures**: `ctx.getArtifactService()` — `artifacts.requestCapture("suffix")`
- **World settings**: `ctx.getWorldSettings()` — sky color, floor color, floor half-size (read-only)
- **Viewport**: `ctx.getViewport()` — live width/height, aspect ratio
- **Debug tools**: `new HarnessDebugTools(ctx.getCamera3D(), ctx.getArtifactService())`
- **Pause control**: `ctx.getRuntimeServices().setPaused(true)`
- **Validation**: `new ValidationChoreographer(...)` + `ValidationCaptureStep.builder(...)` for scripted capture sequences

### A CrystalGUI scene — `UiDocumentScene`

A 2D scene that is one CrystalGUI document extends `ui.UiDocumentScene` and writes only its tree: the base owns the
document and its `CgUiViewport`, the root filling the window, the scale (`CgUiScreen.UI_SCALE`, Ctrl+= and
Ctrl+- to zoom, Ctrl+0 to reset), the stylesheets (`HarnessThemes`' stack, then the scene's), document-first input and
teardown. Its javadoc lists the hooks: `theme`, `bare`, `attached`, `key`, `beforePaint`, `paintOver`, `tick`,
`afterFrame`, `mode`, `painter`.

```java
public final class MyScene extends UiDocumentScene {
    @Override protected UIElement build(HarnessContext ctx) { return new UIText("Hello"); }
    @Override protected void style(StyleEngine styles) { styles.addStylesheet(StyleSheet.parse(".x { padding: 8px; }")); }
}
```

A scene about the desktop is a 3D scene on `ctx.getUi()` instead: the desktop is the harness's, as in any 3D scene.

### Output Conventions

- Each scene outputs to its own subdirectory: `harness-output/{sceneName}/`
- The base output directory is `config.getOutputDir()` (default: `gl-debug-harness/harness-output/`)
- Interactive scenes use `ArtifactService.requestCapture("suffix")` which produces `{outputName}-{suffix}.png`
- The output name defaults to the scene's mode ID, overridable via `--output-name=PREFIX`
- PNG filenames must be deterministic and stable
- Non-PNG artifacts (manifests, reports) use `.txt` extension

### State Rules for Scenes

- A scene sets no device state: its materials declare theirs, and a target is made current through `HarnessTarget`
  or `CgExecutor.into(target)`, which puts the previous one back.
- Scenes should NOT directly manage overlay or capture timing. Use `ArtifactService` for captures.

### Testing

- Non-GL code: JUnit 4 tests in `gl-debug-harness/src/test/java/`
- GL-touching code: Verify with a `harness.py` run + artifact existence check
- Never mock GL calls in unit tests

---

## Console Arguments for Harness

### Frame rate, and the ceiling that is not the engine's

Every interactive scene runs behind `HarnessWindow.sync(120)`, which sleeps to hold the rate — so a readout
tops out at the cap, and that number is the limiter's, not the engine's.

```bash
# Uncapped, for a headroom measurement: how fast CAN this scene run?
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=forward-renderer -Dcrystalgraphics.harness.fps=0

# Or pin it somewhere else
-Dcrystalgraphics.harness.fps=240
```

Capped stays the default: a UI scene otherwise spins a core redrawing a picture nobody asked for. Pair
an uncapped run with a frame readout — from CrystalGUI, **F7** in its `cgui-desktop` and
`-Dcrystalgui.frameprofile=true` for the per-phase breakdown.

### Timing a scene — `FrameBench`

`-Dcrystalgraphics.harness.bench=<frames>` times that many frames of any interactive scene, after
`bench.warmup` (default 300) discarded ones, then prints wall-time percentiles, allocation per frame and
mean CPU time, and stops. It also prints the class-file version the engine was loaded from.

```bash
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop \
    -Dcrystalgraphics.harness.bench=1500 -Dcrystalgraphics.harness.fps=0 -Dcrystalgraphics.harness.fixedDelta=0.0166667

# the same, against the Java 8 bytecode the shipped jars carry
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=cgui-desktop -Pharness.bytecode=8 \
    -Dcrystalgraphics.harness.bench=1500 -Dcrystalgraphics.harness.fps=0 -Dcrystalgraphics.harness.fixedDelta=0.0166667
```

- Run uncapped (`fps=0`), or the cap's sleep is what gets measured.
- CPU time is a mean only: a thread's CPU clock ticks in 15.6 ms steps on Windows.
- One run is one sample. Alternate the builds being compared, several times each: run to run on one
  machine, wall time spreads by more than most differences worth finding.
- A scene that ends itself (`text-stress`, `cgui-text-stress` stop at 543 frames) needs a warm-up and
  window that fit, or it prints nothing.

### Output Organization

All scene outputs are organized into scene-specific subdirectories:

```
harness-output/
├── triangle/
│   └── triangle.png
├── atlas-dump/
│   └── atlas/
│       ├── bitmap-atlas-dump-24px.png
│       └── msdf-atlas-dump-32px.png
├── text-3d/
│   ├── text-3d-normal.png
│   ├── text-3d-paused.png
│   └── text-3d-topdown.png
├── camera-3d/
│   ├── camera-3d-front-view.png
│   ├── camera-3d-side-view.png
│   ├── camera-3d-top-down-view.png
│   └── camera-3d-diagonal-view.png
└── render-validation/
    ├── render-validation-normal.png
    ├── render-validation-paused.png
    └── render-validation-top-down.png
```

### Custom Output Name Prefix

Use `--output-name=PREFIX` to customize output filenames:

```bash
# Default: scene name used as prefix
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-3d
# -> harness-output/text-3d/text-3d-normal.png
# -> harness-output/text-3d/text-3d-paused.png
# -> harness-output/text-3d/text-3d-topdown.png

# Custom prefix:
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=text-3d --output-name=test1
# -> harness-output/text-3d/test1-normal.png
# -> harness-output/text-3d/test1-paused.png
# -> harness-output/text-3d/test1-topdown.png

# Camera validation with custom prefix:
python -I CrystalGraphics/tools/devbuild/harness.py --build --mode=camera-3d --output-name=gpu-test
# -> harness-output/camera-3d/gpu-test-front-view.png
# -> harness-output/camera-3d/gpu-test-side-view.png
# -> harness-output/camera-3d/gpu-test-top-down-view.png
# -> harness-output/camera-3d/gpu-test-diagonal-view.png
```

### All Available Scenes

| Mode ID             | Type | Description |
|---------------------|---|---|
| `atlas-dump`        | MANAGED | Glyph atlas texture dump |
| `text-2d`           | MANAGED | Full text drawn on a canvas |
| `text-3d`           | INTERACTIVE | Interactive 3D world-space text with camera |
| `camera-3d`         | INTERACTIVE | Camera validation: cube from 4 angles |
| `capability-report` | DIAGNOSTIC | CgCapabilities + environment report |

### Common CLI Arguments

| Argument | Default | Description |
|---|---|---|
| `--mode=<id>` | (required) | Scene to run |
| `--output-dir=<dir>` | `gl-debug-harness/harness-output` | Base output directory |
| `--output-name=<prefix>` | scene mode ID | Custom filename prefix for outputs |
| `--font-path=<path>` | system font | Font file path |
| `--width=<n>` | 800 | Window/FBO width |
| `--height=<n>` | 600 | Window/FBO height |
| `--list` | — | List all available modes |
| `--help` | — | Show help with all options |

## System Properties

| Property | Default | Description |
|---|---|---|
| `harness.output.dir` | `gl-debug-harness/harness-output` | Output directory |
| `harness.font.path` | (system font) | Font file path |
| `harness.width` | `800` | Window/FBO width |
| `harness.height` | `600` | Window/FBO height |
| `harness.atlas.type` | `both` | Atlas type for atlas-dump |
| `harness.atlas.size` | `512` | Atlas texture size for atlas-dump |
| `harness.bitmap.px.size` | `24` | Bitmap atlas font size in px |
| `harness.msdf.px.size` | `32` | MSDF atlas font size in px (min: 32) |
| `harness.font.size.px` | varies | Shared font size (overrides both bitmap/msdf) |
| `harness.parity.prewarm` | `false` | Deterministic MSDF prewarm for parity testing |
| `harness.prewarm.bitmap` | `false` | Deterministic bitmap prewarm |
| `harness.dump.all.pages` | `false` | Dump all atlas pages (not just first) |
| `harness.atlas.page.size` | auto | Override per-page atlas texture dimension |

---

## Build Configuration

The harness depends on CrystalGUI's `core` and on CrystalGraphics — `platform`, `core`, the JNI bindings and the `lwjgl3` tier-1 runtime — by coordinates (`com.crystalgui:core`, `com.crystalgraphics:*`) the build it runs in supplies; it holds no submodule. It runs as one of CrystalGUI's projects, or as a build of its own that includes CrystalGUI from `local.properties`' `crystalGuiDir` (and CrystalGraphics from `crystalGraphicsDir`): [`README.md`](README.md). It resolves LWJGL 3 through its BOM, with the natives for the running OS and architecture chosen at configuration time (no extraction step), plus the JNI bindings for freetype-harfbuzz and msdfgen.

Compile with `harness.py --check` and launch with `harness.py`, never Gradle's `compileJava` or `runHarness`
([above](#launch-with-crystalgraphicstoolsdevbuildharnesspy-not-gradle)).

---

## Package Structure

```
com.crystalgraphics.harness/
├── FontDebugHarnessMain.java        # Entry point: CLI parsing, config resolution, runtime dispatch
├── HarnessSceneFactory.java         # Factory for deferred scene creation
├── HarnessSceneLifecycle.java       # Unified scene lifecycle v2 (init/render/onResize/dispose)
├── InteractiveSceneLifecycle.java   # Interactive extension (isRunning/uses3DCamera/shouldShutdown)
├── InteractiveSceneRunner.java      # Slim loop coordinator for interactive scenes
├── FrameInfo.java                   # Immutable per-frame timing snapshot
├── SceneRegistry.java               # Explicit scene/mode registration
├── HarnessExtension.java            # What another project adds: scenes, a reload step, shader namespaces
├── HarnessExtensions.java           # The extensions on the classpath (ServiceLoader, loaded once)
├── camera/
│   ├── Camera3D.java                # First-person 3D camera
│   ├── FloorRenderer.java          # Ground plane at Y=0
│   ├── HUDRenderer.java            # On-screen camera state text
├── capture/
│   ├── ArtifactService.java         # Framework-owned capture API (suffix-based naming)
│   ├── HarnessCapture.java          # PNGs from a target, a framebuffer or a texture layer: readbacks
│   └── CaptureCallback.java         # Post-render capture scheduling interface
├── config/
│   ├── HarnessConfig.java           # Base config (outputDir, width, height, fontPath, outputName)
│   ├── AtlasDumpConfig.java         # Atlas-specific config
│   ├── TextSceneConfig.java         # Text-scene-specific config
│   ├── HarnessContext.java          # Composition root with typed sub-objects
│   ├── ViewportState.java           # Mutable viewport tracking (updated on resize)
│   ├── OutputSettings.java          # Immutable output dir + name prefix
│   ├── RuntimeServices.java         # Typed interactive runtime access
│   ├── SceneDescriptor.java         # Scene metadata (id, lifecycle mode, FBO/depth needs)
│   ├── WorldConfig.java             # Mutable singleton (legacy, read at startup only)
│   └── WorldSettings.java           # Immutable per-run world rendering config
├── debug/
│   └── HarnessDebugTools.java       # Programmatic camera + capture via ArtifactService
├── runtime/
│   ├── HarnessWindow.java           # GLFW window, context, input queues, pacing
│   ├── FrameClock.java              # Frame timing service
│   ├── InputPauseHandler.java       # Pause toggle + mouse grab management
│   ├── ResizeHandler.java           # Framebuffer resize detection + propagation
│   ├── MainTarget.java              # The frame's target, copied into the window at the frame's end
│   ├── MotionProbe.java             # How much the scene changes frame to frame (.motion)
│   ├── OverlayPipeline.java         # Coordinates HUD and pause overlays
│   ├── WorldPassCoordinator.java    # Coordinates world contributors (floor, etc.)
│   └── OverlayCaptureOrchestrator.java  # Post-scene overlay order + capture callback
├── scene/
│   ├── AtlasDumpScene.java          # Atlas dump (managed)
│   ├── TextScene2D.java               # Full text rendering (managed)
│   ├── TextScene3D.java # Interactive world-text with camera (interactive)
│   └── CameraScene3D.java           # Camera validation: 4-angle cube captures
├── scheduler/
│   └── TaskScheduler.java           # Time-based callback scheduling
├── ui/
│   ├── HarnessUi.java               # The desktop over every 3D scene (CgUiScreen), its global keys
│   ├── HarnessServer.java           # The in-memory server: the scratch project over the protocol
│   ├── UiDocumentScene.java         # The base of a 2D scene that is one CrystalGUI document
│   └── HarnessThemes.java           # The theme stack a scene installs
├── tool/
│   ├── CapabilityReport.java        # Capabilities diagnostic
│   ├── DeviceErrors.java            # Whether the device reported an error since the last ask
│   └── AtlasDumper.java             # Atlas texture + manifest dumper
├── validation/
│   ├── ValidationChoreographer.java # Scripted capture sequence coordinator
│   └── ValidationCaptureStep.java    # Value object for a single capture step
└── util/
    ├── HarnessTarget.java           # A scene's offscreen host target, made on the device
    ├── HarnessCanvas.java           # The camera an immediate canvas draws under
    ├── ObjectDraws.java             # Object records drawn now, seen through a CgCamera
    ├── ValidationCube.java          # The reference cube, a colour a face
    ├── HarnessProjectionUtil.java   # Projection matrices + shared FOV/near/far constants
    ├── HarnessFontUtil.java         # Font path resolution
    ├── HarnessBitmapUtil.java       # FreeType bitmap normalization
    ├── HarnessOutputDir.java        # Output directory creation
    └── HarnessDiagnostics.java      # Startup diagnostic logging
```
