<div align="center">

<img src="design/app-icons/icon-dark.jpeg" width="110" alt="GateLab Dark Icon"/>

# GateLab

**Native Android Digital Logic Simulator & Schematic Editor built with Kotlin & Jetpack Compose.**

[![Kotlin](https://img.shields.io/badge/Kotlin-JVM%2017-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)

<br/>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/anim_full_adder_interactive.gif" width="195" alt="Full Adder Interactive Switching"/><br/><sub><b>Interactive Switching</b></sub></td>
    <td align="center"><img src="docs/screenshots/anim_7segment_counter.gif" width="195" alt="7-Segment Counter Animation"/><br/><sub><b>7-Segment Counter</b></sub></td>
    <td align="center"><img src="docs/screenshots/anim_ripple_counter.gif" width="195" alt="4-Bit Ripple Counter Animation"/><br/><sub><b>4-Bit Ripple Counter</b></sub></td>
    <td align="center"><img src="docs/screenshots/anim_themes_preview.gif" width="195" alt="Theme Switching Animation"/><br/><sub><b>Live Theme Switching</b></sub></td>
  </tr>
</table>

</div>



<h2><img src="https://api.iconify.design/lucide/zap.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Core Capabilities</h2>

- **Touch-First Schematic Canvas** — Pinch-to-zoom, pan, drag-to-wire or tap-to-wire with magnetic port snapping, wire splitting (junction nodes), cut-wires mode, box selection, alignment guides, and full Undo/Redo.
- **3-Valued Event-Driven Simulator** — Supports `0`, `1`, and `Metastable` signals with **Run / Pause**, **Step** tick-by-tick debugging, **Reset**, and live signal-colored Bezier wires.
- **Boolean & Truth Table Engine** — Auto-extracts Boolean expressions and truth tables from any circuit, or generates full schematics from typed expressions like `(A & B) | !C`.
- **Custom Integrated Circuits (ICs)** — Package any circuit with Input/Output Pins into a reusable chip and drop it into larger designs.
- **9 Built-In Themes + Custom Theme Editor** — Switch dark/light palettes (*Original, Slate Lab, Oscilloscope, Blueprint, Soldering Station, Drafting Paper, High-Vis, Bakelite, Porcelain*) or create custom palettes.
- **4 Dynamic Launcher Icons** — Switch between *Light, Dark, Blue,* and *Green* microchip icons directly from Settings.
- **PNG, SVG & JSON Export** — Export crisp schematics (with optional Boolean expressions & truth tables) or share/import `.json` circuit files.



<h2><img src="https://api.iconify.design/lucide/cpu.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Component Palette &amp; Inspector</h2>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/03_component_palette.png" width="210" alt="Logic Gates Palette"/><br/><sub><b>Logic Gates</b></sub></td>
    <td align="center"><img src="docs/screenshots/13b_outputs_palette.png" width="210" alt="Outputs Palette"/><br/><sub><b>Outputs &amp; Displays</b></sub></td>
    <td align="center"><img src="docs/screenshots/13_custom_chips_palette.png" width="210" alt="Custom Chips Palette"/><br/><sub><b>Reusable Custom ICs</b></sub></td>
    <td align="center"><img src="docs/screenshots/02_properties_inspector.png" width="210" alt="Properties Inspector"/><br/><sub><b>Properties &amp; 90° Rotation</b></sub></td>
  </tr>
</table>

| Category | Components |
|---|---|
| **Logic Gates** | `BUF`, `NOT`, `AND`, `NAND`, `OR`, `NOR`, `XOR`, `XNOR` (2–8 inputs) |
| **Inputs** | Toggle Switch, Momentary Button, Clock, Constant `0` / `1`, 4-bit Constant Number, Input Pin |
| **Outputs** | Glowing LED, 7-Segment Display, BCD Display, ASCII Display, Oscilloscope, Output Pin |
| **Memory** | `D` / `SR` Latches · `D`, `SR`, `JK`, `T` Flip-Flops (`PRE`/`CLR`) |
| **MSI & Custom** | Multiplexer, Demultiplexer, Encoder, Decoder, Comparator, Custom Packaged ICs |


<h2><img src="https://api.iconify.design/lucide/binary.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Logic Analyzer, Generator &amp; Custom ICs</h2>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/04_logic_analyzer.png" width="250" alt="Circuit Logic Analyzer"/><br/><sub><b>Live Expressions &amp; Truth Table</b></sub></td>
    <td align="center"><img src="docs/screenshots/06_expr_to_circuit.png" width="250" alt="Expression to Circuit"/><br/><sub><b>Expression to Circuit Generator</b></sub></td>
    <td align="center"><img src="docs/screenshots/16_save_as_ic.png" width="250" alt="Save as IC"/><br/><sub><b>Package Circuit as Custom IC</b></sub></td>
  </tr>
</table>


<h2><img src="https://api.iconify.design/lucide/folder-open.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Library, Examples &amp; Export</h2>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/08b_library_samples.png" width="260" alt="Circuit Library and Examples"/><br/><sub><b>Saved Circuits, Custom Chips &amp; 7 Built-in Examples</b></sub></td>
    <td align="center"><img src="docs/screenshots/07_export_image.png" width="260" alt="Export as PNG or SVG"/><br/><sub><b>PNG / SVG Export with Optional Truth Table</b></sub></td>
  </tr>
</table>

- **Built-in Examples**: *Half Adder, Full Adder, SR Latch, Clock Toggle (DFF), 4-Bit Ripple Counter, 7-Segment Counter, 2:1 Mux Demo*.



<h2><img src="https://api.iconify.design/lucide/palette.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Themes, App Icons &amp; Canvas Settings</h2>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/10_settings_themes.png" width="210" alt="Theme Catalog"/><br/><sub><b>9 Themes &amp; Live Preview</b></sub></td>
    <td align="center"><img src="docs/screenshots/11_half_adder_blueprint.png" width="210" alt="Half Adder in Blueprint Theme"/><br/><sub><b>Half Adder (Blueprint)</b></sub></td>
    <td align="center"><img src="docs/screenshots/12_sr_latch_oscilloscope.png" width="210" alt="SR Latch in Oscilloscope Theme"/><br/><sub><b>SR Latch (Oscilloscope)</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/17_mux_drafting_paper.png" width="210" alt="2:1 Mux in Drafting Paper Light Theme"/><br/><sub><b>2:1 Mux (Drafting Paper)</b></sub></td>
    <td align="center"><img src="docs/screenshots/15_app_icons_canvas_settings.png" width="210" alt="App Icons and Canvas Settings"/><br/><sub><b>4 App Icons, Snap, Grid &amp; Haptics</b></sub></td>
    <td></td>
  </tr>
</table>


<h2><img src="https://api.iconify.design/lucide/key-round.svg?color=%2338BDF8" width="22" valign="middle"/> &nbsp;Building &amp; Release Signing</h2>

**Requirements:** JDK 17 and the Android SDK (compile SDK 36).

```bash
./gradlew :app:assembleDebug     # debug build
./gradlew :app:assembleRelease   # signed release build
```

Release APKs are signed with a private release key that is kept **outside** this repository. The build reads the signing material from `~/.android-keys/gatelab-signing.properties` (override the location with the `GATELAB_SIGNING_PROPERTIES` environment variable):

```properties
storeFile=/absolute/path/to/gatelab-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

The keystore (`*.jks`) and signing properties are gitignored and must never be committed. If the signing file is missing, `assembleRelease` fails with an error instead of falling back to the debug key.

> **Note:** the original `v1.0.0` APK was signed with the public Android debug key and has been withdrawn. If you installed it, uninstall it before installing a newer build — the signing certificate has changed, and Android will not update across different signatures. Keep the release keystore safe: losing it means future updates can never be installed over an existing install.
