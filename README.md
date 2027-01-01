# Pixel-Based Graphics Editor

[![CI](https://github.com/daniel-omari/jvm-pixel-editor/actions/workflows/ci.yml/badge.svg)](https://github.com/daniel-omari/jvm-pixel-editor/actions/workflows/ci.yml)

A desktop raster / pixel-art editor built in **Java 17 (Swing) with a Kotlin
layer engine**. Full layer support, a rich drawing toolset with per-tool
settings, command-pattern undo/redo, zoom-to-cursor navigation, and a native
layered project format, all in one self-contained desktop app with light and
dark FlatLaf themes.

![Editing a layered pixel-art scene: layer toggles, eyedropper, brush and eraser](assets/demo.gif)

## Features

**Layers** (Kotlin engine)
- Add, delete, duplicate, merge down, reorder (buttons or drag-and-drop)
- Per-layer opacity and visibility, inline rename, right-click context menu
- Tools always draw on the active layer; adding, deleting, duplicating, merging, reordering
  and renaming layers can all be undone
- Text lives on its own re-editable layer

**Drawing tools**, each with its own settings panel
- Mirror drawing for Brush, Pencil and Eraser: left/right, top/bottom or
  four-way symmetry across the centre of the canvas, with guide lines
- Brush: four styles (natural, spray, dotted, oil), continuous size up to 300 px,
  stroke opacity, and a live cursor size-ring. Strokes are composited once at the
  chosen opacity so overlapping segments don't darken at the joints
- Pencil: hard-edged, size up to 200 px, with opacity
- Eraser: erases to transparency, size up to 400 px
- Shape: rectangle, circle, line, triangle, pentagon, hexagon, with stroke width.
  Shift for regular shapes and 45-degree lines, Alt to draw from the centre,
  a guide box and a live size readout while dragging. Outline, filled, or
  outline + fill (with its own fill colour). New shapes stay live until
  placed: move, resize and rotate them with handles (Shift snaps rotation to
  15 degrees), step back each adjustment with Ctrl+Z, or restyle them
- Text: any installed font, adjustable size and style
- Eyedropper with a loupe magnifier; fast scanline flood fill

**Colour**
- Photoshop-style HSV picker (saturation/value square + hue bar) docked in the UI
- Current swatch, recent colours, and a full system chooser for custom colours
- Palette panel: import [Lospec](https://lospec.com/palette-list) `.hex`
  palettes, add or remove colours; the palette is remembered between sessions

**Selection** (Kotlin)
- Marquee select, move, resize, copy/cut/paste/delete, select-all, recolour region
- Inserted images and pastes float until placed, and Ctrl+Z removes them before then

**Transform**
- Rotate / flip the whole document (every layer together, adopting swapped
  dimensions on quarter-turns) or just the current selection

**Navigation**
- Mouse-wheel and Ctrl+wheel zoom-to-cursor; spacebar-drag or middle-drag panning
- Zoom tool zooms around the clicked point and leaves your zoom alone when you switch tools
- Pixel grid overlay from 800% zoom (G)
- Status bar with live zoom %, Fit, and 100% buttons

**Files**
- Native **`.pxe` project format**: a ZIP of one PNG per layer plus a manifest,
  round-tripping the full layer stack (order, names, opacity, visibility)
- Import PNG/JPEG/BMP/GIF; export flattened PNG/JPEG/BMP
- Ctrl+S saves the open project. A new drawing is saved as an image, or as a project once
  it has layers that an image would flatten
- Unsaved-changes tracking: the title bar shows `*`, and Exit, the window's close
  button, New and Open Project all offer Save / Don't Save / Cancel
- Custom canvas sizes with presets, and optional auto-save

**Workspace**
- Light and dark themes (FlatLaf), toggled from the Home menu and remembered
- The tool palette highlights the active tool, including ones picked by shortcut
- Resizable, persisted panel layout with Reset Layout; in-app help for every tool

## Built with

Java 17, Kotlin, Swing, FlatLaf, Gradle. The layer engine, selection tool, and
safe-exit flow are Kotlin; the UI, tools, and command system are Java. The two
interoperate directly in one Gradle build.

## Getting started

**Install:** grab the Windows installer from the
[Releases page](https://github.com/daniel-omari/jvm-pixel-editor/releases).
No JDK needed, the runtime is bundled.

**Build from source:** requires JDK 17.

```bash
./gradlew run     # build and launch
./gradlew test    # run the headless unit tests
```

On Windows, use `gradlew.bat` in place of `./gradlew`. The in-app help (Ctrl+H)
documents every tool. User settings (panel layout, first-run flags) are stored
in `~/.pixeleditor`.

### Packaging

```bash
./gradlew jpackage    # native installer in build/dist
```

Uses the JDK's `jpackage`; on Windows the `.msi` type requires the
[WiX Toolset 3.x](https://github.com/wixtoolset/wix3/releases). Change
`--type` to `app-image` in `build.gradle` for a plain runnable folder
with no extra tooling.

## Keyboard shortcuts

| Action | Shortcut |
| ------ | -------- |
| Brush / Pencil / Eraser / Eyedropper | B / P / E / I |
| Shape / Select / Zoom / Text | S / C / Z / T |
| Select all / Deselect | Ctrl+A / Esc |
| Undo / Redo | Ctrl+Z / Ctrl+Y |
| Save / Save Image As | Ctrl+S / Ctrl+Shift+S |
| New / Insert Image | Ctrl+N / Ctrl+O |
| Pixel grid | G |
| Help / Exit | Ctrl+H / Ctrl+Q |

## Architecture notes

- **Layer stack:** `CanvasPanel` owns a `LayerStack` (Kotlin); the active layer
  is the drawing surface, so every tool and command operates on it unchanged.
  Rendering composites visible layers bottom-to-top over a checkerboard.
- **Undo/redo:** command pattern (`commands/`), covering pixel edits and
  layer operations (add, delete, duplicate, merge, reorder, rename, resize,
  rotate).
  Pixel edits keep only the rectangle that actually changed, and history is
  capped at 100 steps, so memory stays small on large canvases. The same
  history drives unsaved-changes tracking (a save point in the undo stack).
- **Coordinates:** one source of truth (`screenToImage` / `imageToScreen`)
  folds zoom, pan, and centering, shared by the renderer and all tools.
- **Tests:** a headless JUnit 5 suite covers the layer engine (stack
  operations, compositing, resize), shape geometry and live-shape
  transforms, mirror drawing, palette parsing, the flood fill, `.pxe` files
  (the round trip, and refusing damaged ones), and undo history / unsaved-changes tracking, without needing a display.
  GitHub Actions builds the project and runs the suite on every push.

## Future update plans

- Make layer opacity and visibility undoable too
- An application icon for the packaged build
- Per-layer blend modes (multiply, screen, overlay)
- Selection transforms beyond rotate (free scale, skew)

## Licence

MIT, see [LICENSE](LICENSE).
