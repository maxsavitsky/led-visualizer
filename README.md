# Visualizer

[Руководство на русском языке](docs/README.md) · [Примеры эффектов](docs/examples/README.md)

Visualizer is a real time application that takes the input sound from the pc and processed it through an FFT in order to display a spectrum representation of the sound.

## Requirements
Install JDK 25 and make sure both `java -version` and `javac -version` report 25.
The Gradle wrapper downloads Gradle 9.9.4. The build resolves JavaFX 27.0.1.1 automatically.

## Audio Setup
1. Right click on windows volume icon from the app tray and select sounds
2. Click on the recording tab
3. Set "Stereo Mix" as the default device

## Optional Audio Setup
If you do not have a "Stereo Mix" device you will have to use "Virtual Cable"
1. Download and install "Virtual Cable" from here: https://www.vb-audio.com/Cable/index.htm
2. Set "CABLE Input" as the default device for playback
3. Set "CABLE Output" as the default device for recording
4. Open the properties window for "CABLE Output"
5. Click on the "Listen" tab
6. Enable the "Listen to this device" feature
7. Select the audio device that you want as the playback device. (ex: "Realtek High Definition Audio")
8. Apply and close

## Build
From the repository root on Windows, run `.\gradlew.bat clean build`.
On Linux or macOS, run `sh gradlew clean build`.

## Run
For direct launch with `java -jar`, download the JavaFX 27.0.1.1 SDK for your
platform and set `JAVAFX_HOME` to its root directory. Music mood recognition uses
`python` from PATH. Activate your Python environment before starting Java.
Run the following command from the repository root in PowerShell.

```powershell
java --module-path "$env:JAVAFX_HOME/lib" --add-modules "javafx.controls,javafx.fxml" "--enable-native-access=javafx.graphics,ALL-UNNAMED" "-Djava.library.path=./dll" -jar spectrum/build/libs/spectrum.jar
```

## Harmonic Spectrum

Click the spectrum and open **Spectral color → Visualization mode → Harmonic Spectrum**.
The palette, spatial smoothing radius (0–12 LEDs), silence behavior and LED preview
can be changed during playback. Choose **Strip** or **Room** to view all 284 LEDs.
The defaults are Arctic, four neighbors on each side and a fade to black.
Closing the primary window saves settings to application.properties.
For a local preview without sending anything to the Pico, add the JVM option
`-Dled.previewOnly=true` before the main class or `-jar`. Audio input is still required.

## Publishing the shared libraries

Use JDK 25 and the wrapper. Both libraries target Java 21. Android consumes
`com.maxsavitsky.visualizer:data-sender`, which depends on
`com.lazydash.audio.visualizer:core` at the same version.

Keep the token names and secrets in the user's `~/.gradle/gradle.properties`
(outside the checkout). Only the pair for the selected channel is needed.

```properties
reposiliteSnapshotsUsername=
reposiliteSnapshotsPassword=
reposiliteReleasesUsername=
reposiliteReleasesPassword=
```

For CI use Gradle's `ORG_GRADLE_PROJECT_` prefix on these property names.
Do not pass secrets on the command line. Normal builds and local publication
need no credentials.

```bash
./gradlew --max-workers=2 build
./gradlew --max-workers=2 publishSnapshot -PlibraryVersion=1.3.0-SNAPSHOT
# Example only. Choose a new unused version for every release.
./gradlew --max-workers=2 publishRelease -PlibraryVersion=1.2.1
```

On Windows use `.\gradlew.bat`. The default library version is `1.2.0`, also used by Android.
For the next development series use `-PlibraryVersion=1.3.0-SNAPSHOT`
and opt in on Android with `-PledSnapshot=true` after publication.
Use `publishSnapshot` only for snapshots and `publishRelease` only for stable versions.
Each task checks all modules and uploads core before data-sender to
`https://repo.maxsavteam.com/snapshots/` or `https://repo.maxsavteam.com/releases/`.
The artifacts include the binary, sources, Javadoc, POM and Gradle metadata.
Verify both POMs and run the Android build against the remote repository.

The release task checks both paths for existing files before uploading.
This check is not atomic. Serialize releases and disable overwriting on the
server. If a partial release exists, keep it and publish the pair under a fresh
version. Keep Android on the previous stable version until both uploads succeed.

## Frequency Gradient

Choose **Spectral color → Visualization mode → Frequency Gradient**. The first 284
frequency bins control brightness. The palette follows their position along the strip.
Choose Start to end, Center to edges or Edges to center. Invert palette reverses
the colors while keeping bass and treble at their original positions.
The 17 built-in palettes, smoothing and silence settings are shared with Harmonic Spectrum.

## Palette editor

Choose Harmonic Spectrum or Frequency Gradient in Spectral color. Use New palette
to start with one color, Copy to make a variation, or Edit to rename and change a
saved palette. Click a marker to select it and drag to reposition. Use Custom Color
in the picker for RGB or HSB (HSV), or enter six HEX digits. Add inserts a sampled
color into the largest gap. Reverse mirrors all stops. Space evenly redistributes
them. The live strip previews the draft. Cancel restores the original palette.
OK keeps the changes, and normal application shutdown saves application.properties.
Deleting the selected custom palette returns to Arctic.

## Automatic palette rotation

Open **Auto** next to the palette actions in Harmonic Spectrum or Frequency Gradient.
Enable rotation and select two or more palettes. The default interval is 60 seconds
between transition starts. A 5-second transition blends the two palettes while
continuing to follow the current audio. Set the transition to zero for a hard cut.
Choose list order or random selection without immediate repeats.

The dropdown and sample show the destination as soon as a transition begins.
While the dropdown is open the selection stays put until you finish choosing.
A manual change takes effect immediately and restarts the interval. A palette
outside the set plays for one interval without changing the set. List order then
resumes at the first included palette. Disabling rotation restores manual selection.
Opening a palette draft overrides rotation. Closing the editor restarts the timer.
Selecting all includes new palettes. Deleting a palette that leaves fewer than two
selected disables rotation. Settings are shared by both modes.

## Mood palettes

In **Spectral color**, choose **Harmonic Spectrum** or **Frequency Gradient**.
Set **Mood palette** to Monochromatic, Analogous, Complementary or Triadic.
The existing Python recognizer supplies an RGB color approximately every five
seconds. Monochromatic uses a shade and a tint of that color. Analogous adds
hues 30° to either side. Complementary adds the opposite hue. Triadic adds hues
120° apart. The Python palette sample shows the target. The LED preview shows
the actual two-second fade at the current audio level.

Choose a built-in or custom **Fallback palette** (default Arctic). It takes
effect before the first result, on recognizer exit, or after 15 seconds without
updates. Rotation is suspended while a mood scheme is selected. Choose **Off**
to restore the normal palette and rotation settings. The legacy Music mood mode
keeps its existing color mapping and color map window setting.

Use the existing Windows Python environment and launch from the project root
so the recognizer can find color_your_music_mood/main.py and its model files.

## Single-palette JSON files

In **Spectral color**, choose **Harmonic Spectrum** or **Frequency Gradient**.
**Export JSON…** snapshots the palette selected when you click. During automatic
rotation this is the destination palette. With Mood palette enabled this is
the named fallback. **Import JSON…** opens the editor with a copy. Review its
colors and name before clicking OK. If the name is taken, the editor suggests
a numbered name. Cancel discards the draft. The normal application shutdown
writes saved palettes to application.properties.

Version 1 uses one UTF-8 JSON object, at most 16 KiB. The fields are
`type` (exactly `led-palette`), `version` (integer `1`), `name` (1–64 UTF-16
code units, excluding control characters and the vertical bar), and `stops`.
Each of the 1–16 stops has a numeric `position` in [0, 1] and a six-digit
sRGB `color` in `#RRGGBB` format. Positions must strictly increase. Unknown
or repeated fields are invalid. Rotation, mode and audio settings stay local.

```json
{
  "type": "led-palette",
  "version": 1,
  "name": "Lagoon",
  "stops": [
    {"position": 0.0, "color": "#192680"},
    {"position": 0.4, "color": "#00C5CF"},
    {"position": 1.0, "color": "#A1FFCD"}
  ]
}
```

## Ambient modes

Choose an ambient mode in **Spectral color**. These modes use the current palette,
smoothing radius and silence settings. The three audio bands are below 250 Hz,
250 Hz to 2 kHz, and 2 kHz and up. Try the same passage with these settings.

- **Aurora** with Northern Lights and radius 4. Bass drives the drift of the curtains,
  mids bend their folds and highs bring out fine highlights.
- **Cinematic** with Sunset and radius 4. Bass broadens the main glow, mids warm its color and highs illuminate a second, smaller area.
- **Fluid** with Ocean and radius 4. Bass, mids and treble feed three drifting streams of color that mix where they meet.

### Bar height

Under Spectral color, choose Spectrum for FFT levels or Effect for the final LED
colors and heights (HSV value, the largest RGB channel). Effect shows one bar
per LED and hides frequency labels. Aurora, Cinematic, Fluid, Beat Waves, Fusion and Auto DJ default to Effect.
The other modes default to Spectrum. All Fusion presets share the Fusion chart setting.
This setting only affects the chart. The LED preview and transmitted frames are unchanged.

### Ambient brightness

Aurora, Cinematic and Fluid each remember gain (0–200%), compression threshold
(10–95%) and strength (0–100%). Defaults are 100%, 60% and 100%. After spatial
smoothing, gain scales the live intensity. Above the threshold, an exponential
curve approaches full brightness. Strength blends this curve with the original
hard limit. Set strength to 0% and gain to 100% to reproduce the original output.
The meter counts LEDs above 100% after gain and before compression, palette
lookup and the silence transition. It reads zero once the live layer fades out.
It does not measure remaining clipping or physical LED brightness.

### Beat Waves

Choose Beat Waves under Spectral color. Each detected onset launches a wave.
Try Start to end, End to start, From center, To center, Random origin,
Room center or Point in room. In the last option, click or drag on the diagram.
Room paths use straight-line distance from the origin to each LED. The closest
LED lights first. Decay controls the trailing edge. Smoothing widens the front.

Harmonic Spectrum, Frequency Gradient, Aurora, Cinematic and Fluid each remember
a Beat reaction (Off by default, Brightness, Palette shift or Both). Sensitivity,
Strength and Decay are shared. Higher sensitivity accepts smaller rises. Start
at 50%, 85% and 45%. Lower sensitivity if hi-hats trigger extra pulses.

The detector measures rises in the bass and attack bands before FFT smoothing.
Up to eight intervals between 300 and 1200 ms provide the initial tempo.
The detector also tracks positive changes in individual bass bins. When onsets
are irregular, it looks for repeating patterns in 3–6 seconds of bass history.
Stability reflects interval consistency or pattern strength. The display clears after
two missed periods. A wave uses 500 ms before a measured interval is available.
No pulses are extrapolated. Syncopation and subdivisions can produce half or
double tempo. The percentage is a heuristic, not a probability.

### Beat Waves · Multiple Waves

Classic is the default. Choose Multiple Waves under Wave type to keep previous
fronts moving on each hit. Both types remember their direction, room point,
sensitivity, strength and decay separately. Classic keeps the existing shared
beat controls for reactions in the other visualizations.

- Manual sets travel time from 0.2 to 10 seconds (default 2 seconds).
- BPM Sync sets travel to ½, 1, 2, 4 or 8 beat intervals, sampled at launch.
- Lifetime (0.1–10 seconds) limits how long the wave lives. It fades over the
  last quarter. A short lifetime can stop it before it reaches the far end.
  A wave leaving the strip never wraps around.
- Wave width (1–100%) sets the basic width relative to the path. Decay extends
  its tail. Smoothing softens edges.
- Launch fires on the first detected beat and then every 1, 2, 3, 4 or 8 beats.

Direction, travel and lifetime changes apply to new waves. Width, decay and
strength update live. Overlapping brightness uses Screen and palette color
follows the LED position. After the last wave, the silence setting takes over.

### Beat Waves · Shockwave, Pulse and Ripple

The Wave type picker remembers separate motion and rhythm settings for each
variant. Changing type discards pending waves. Palette and silence settings
are shared.

- Shockwave starts with a local flash, then the front widens and loses energy.
  Flash brightness (0–100%) controls the initial accent. Zero keeps the wave.
  The default is From center, 0.8 seconds and 100% flash.
- Pulse brightens the whole strip together, preserving the palette gradient.
  Lifetime defaults to 0.4 seconds. Decay controls how quickly the pulse fades.
  Direction, width and travel speed are hidden for Pulse.
- Ripple launches 2–8 fronts per selected beat, spaced 50–500 ms apart.
  Defaults are 3 fronts, 180 ms apart, from the center. Each successive front
  has 72% of its predecessor's intensity. All fronts of one series share an
  origin, including Random origin. Lifetime applies to each front separately.
  At fast tempos, try Every 2nd beat to leave space between series.

### Beat Waves · color, overlap and brightness

Each of the five types remembers its own settings. The starting values reproduce
the previous output. Position uses the existing spatial gradient. Fixed selects
one point on the palette. Random per beat, Beat strength and Sequence assign
a palette position to each launch. Sequence cycles over eight evenly spaced
positions including both ends. Ripple echoes inherit the initiating hit's color.
Palette rotation can change the color at a stored position.

For overlapping waves choose Screen (default), Add or Lighten. Screen softens
overlaps, Add retains headroom above 100% until compression, and Lighten keeps
the brighter color by HSV value. Classic has a single wave and hides blending.
For Position and Fixed all waves at a pixel use the same hue, so their levels
are combined before palette lookup. For per-hit colors the renderer combines
RGB and scales the channels together to preserve the resulting hue.

Beat to brightness controls how strongly the detected hit changes intensity.
At 0% even weak beats launch at full configured strength. At 100% the original
hit strength applies. Gain defaults to 100%, threshold to 60%, and compression
strength to 0%. The meter shows the fraction above 100% after gain and before
compression. Compression changes the displayed peaks without lowering the meter.

### Fusion

Select Fusion under Spectral color and open Edit Fusion layers. The first enabled layer with nonzero intensity sets the base. Lower rows blend over the current result in order. Advanced blending exposes Normal, Add, Screen, Multiply and Lighten. Multiply can darken a quiet signal to black. Reduce its intensity to preserve more of the base.

Shared layers follow the main palette, including rotation. A named palette stays fixed. Open Settings on a row to edit its effect independently. Fusion uses one beat detector with the common beat sensitivity. Changes preview live, OK keeps the mix and Cancel restores it. The Effect chart shows the final RGB output.

Add or duplicate layers up to 12, including repeated effects. New layers copy the current standalone parameters. Duplicate copies the selected layer. Reset parameters restores defaults, while Copy from standalone mode imports the latest settings. Neither changes the palette or opacity. Solo lasts only while editing. For waves and ambient effects, the meter shows the share of LEDs above 100% before compression, before layer intensity and blending.

#### Fusion masks

Enable Advanced blending and choose Brightness Mask or Inverse Mask on the **source** layer. The source contributes light transmission instead of color. All layers above affects the accumulated result at that row, so put the mask below its sources. A numbered target limits the mask to that layer’s contribution, even after reordering. Removing the target or turning it into a mask disables its attached masks.

Solo on a mask previews transmission in grayscale on the output, including the strip. White passes all light. Black blocks it. Settings controls the minimum light, contrast around 50% and spatial averaging radius (0–24 LEDs). The layer intensity controls how strongly the mask applies. Multiple masks on one target multiply their transmission. Solo on a regular layer includes its attached masks.

### Fusion presets

The visualization mode list includes 12 compositions and 7 single-layer effects after Auto DJ and your saved presets below them. Select Fusion to return to the mix you had before trying presets. Open **Edit Fusion layers** to adjust the working mix. OK applies those settings to the current session. Before switching modes, use the adjacent menu to save your changes.

- **Save as new preset** creates an independent copy of the current mix. Built-ins can be copied freely.
- **Save changes**, **Rename** and **Delete** affect the selected user preset. Deleting a preset restores Fusion.
- **Export JSON** writes the current mix, including edits. **Import JSON** adds and selects a copy. Duplicate names get a numeric suffix.

The version 1 led-fusion file (UTF-8, up to 64 KiB) includes layer order, options, blending, mask links, silence behavior and sRGB stops for the shared, fallback and fixed palettes. Palette references are local to the file. The receiving device reuses matching gradients and keeps different colors under distinct names. Rotation schedules, mood analysis, audio capture, beat sensitivity and the room preview stay local. Solo is temporary.

### Auto DJ

Choose **Auto DJ** after Fusion under Spectral color. **Configure Auto DJ** sets the trigger and the transition. **Next preset** requests a change after any running fade. The status shows the destination preset, estimated section, energy, BPM and transition progress. Selecting a regular mode exits Auto DJ.

- Timer starts a transition every 2–3600 seconds. A timer fade is limited to the interval.
- Strong beat waits for a new onset above the strength threshold after the minimum interval.
- Measures counts four detected beat intervals per bar, starting from the first detected beat. A gap of 2.5 seconds restarts counting. This assumes 4/4 and does not infer a song’s actual downbeat.
- Pause changes once after sustained silence following sound. The next change requires sound to resume.
- Adaptive maps Calm, Build-up and Peak to individual presets. A smoothed combination of spectrum RMS and peak height, recent energy growth, separate entry/exit thresholds and a 650 ms confirmation period estimate sections. Set the minimum hold and energy sensitivity to suit the input. Layer modulation attenuates waves most, spectral layers less and ambient backgrounds least. Zero keeps authored intensities. Masks keep their original strength.

For the first four triggers select at least two built-in, saved or imported presets. Playback follows list order or picks randomly without consecutive repeats. The default is a 30-second timer and a two-second transition. Beat-based fades use 1, 2, 4 or 8 beats at the detected tempo when the transition starts. Without reliable BPM, the seconds value applies. Zero seconds gives an instant cut.

Each side of the fade continues rendering the same incoming audio with its own layer state, embedded colors and silence settings. Auto DJ leaves the Fusion editor, manual palette rotation and mood settings untouched. Automation is stored locally, separately from exported preset JSON.

### Single-layer effects

Choose Audio Fire, Starfield, Liquid Plasma, Bass Tunnel, Spectral Comets, Music Gradient or Strobe in the preset list or add them in Fusion. Expand layer parameters to tune the effect and save a copy to keep changes. Music Gradient follows energy below 250 Hz, from 250 Hz to 4 kHz and above. Bass Tunnel and Strobe need beat onsets.

Strobe produces flashes. Each layer starts at 30% strength with a minimum interval of 500 ms. Auto DJ excludes presets containing Strobe from its default pool. Manual selection, including Select all, can enable them.
