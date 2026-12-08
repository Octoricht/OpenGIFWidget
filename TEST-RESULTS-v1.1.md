# OpenGIFWidget v1.1 test run (2026-12-08)

Tested on the OnePlus 15R (Android 17, OxygenOS, phone language Japanese) and 6 emulators:
Pixel API 26, Medium Phone API 30, Pixel 8 API 34, Medium Phone API 37, Pixel Tablet API 37, Pixel 9 Pro Fold API 37.
Build: commit `6c88947` (debug), plus the release (R8) APK signed with the debug key on the phone.

**No app crashes or ANRs anywhere** (logcat checked after every step).

---

## Bugs to fix (most important first)

### 1. Plurals are wrong on Japanese / Chinese / Korean phones
- Seen on the phone: delete-shape dialog says **"It's used by 1 widgets. They'll go back to no shape."**
- Cause: plural forms follow the *phone's* language rules. Japanese (and Chinese, Korean, Thai,
  Vietnamese, Indonesian...) only have the "other" form, so Android always picks the English "other"
  text, even for 1. The code (`SettingsActivity.kt:343`) is correct; every `<plurals>` in the app is affected
  ("1 frames", "1 widgets", ...).
- Fix idea: since the app is English-only, pick plurals with English rules (e.g. a small helper that
  reads the string from a `Configuration` with `Locale.ENGLISH`), or avoid `<plurals>` for these.

### 2. Version number still says 1.0
- `app/build.gradle.kts`: `versionCode = 1`, `versionName = "1.0"`. The main screen footer shows
  "OpenGIFWidget 1.0 · Get updates". Needs 1.1 / versionCode 2 before release.

### 3. Pictures from Gallery (photo picker) get number names
- Widgets picked through Gallery are named "56", "1000000039", "53867", "57144" (the photo picker
  gives files names like `56.mp4`). Seen on API 34, API 37 and on the user's own phone cards.
- Fix idea: if the name is only digits, use a friendly default (e.g. "GIF", "Video", "Picture") or leave
  the name empty so the card shows something nicer.

### 4. Editor opens scrolled down on Android 8-11 (small screens)
- Pixel API 26 (1080x1920): both "New widget" and "New slideshow" open scrolled down to the
  "Rounded corners" switch, so "Pick something to show" / Gallery / Files are hidden. Happens every time.
- On API 30 (taller screen) it opened at the top. Probably something on the Rounded corners row
  grabbing focus / bringing itself into view.

### 5. Empty preview text: invisible in light mode, badly wrapped in narrow previews
- Light theme, new slideshow (transparent default background): "Your widget will show here" is white
  text on an almost white background, so it can't be read (API 26).
- Narrow previews (API 26 portrait 2x2, tablet landscape): the text wraps as "Your widget will / show
  here", left-aligned instead of centered.

### 6. "Add widget" button covers the "Get updates" link
- API 37 phone with only 1 widget: the floating Add widget button sits on top of the footer
  ("OpenGIFWidget 1.0 · Get [covered]"). The list needs extra bottom padding for the button.

### 7. Largest font size (200%) layout problems
- "Make it any size" tip: the **Got it** button wraps one letter group per line ("G / ot / it").
- Shape row labels break mid-word: "Circl / e", "Hear / t", "Star" cut off.
- When tapped: "Nothing" is cut to "Nothi…".
- Health header: "1.1 MB" splits over two lines.
- Editor: the pinned preview takes most of the screen, leaving a thin strip to scroll in.

### 8. Trim dialog in landscape hides its buttons
- Pixel Tablet (landscape): "Cancel" / "Use this clip" are below the bottom of the screen. They are
  reachable by scrolling the dialog, but nothing shows that. Pin the buttons (scroll only the content).

### 9. Small things
- Editor info line shows the *source* frame count ("t_gif_long.gif · 300 frames") while the card shows
  the kept frames ("150 frames"). Pick one so they match.
- Slideshow multi-pick with one broken file: "This file couldn't be opened..." doesn't say which file
  (5 picked, 4 added).
- After an error, the editor scrolls to the bottom to show it, far away from the Gallery / Files buttons
  (the user has to scroll back up to try again).
- "This picture is completely white or transparent" dialog has a big empty gap above Close.
- Empty main screen shows both the inline "Normal widget / Slideshow" buttons and the Add widget
  button at the same time.
- Pixel launcher widget search: searching "GIF" only finds the normal widget, because the Slideshow's
  description has no "GIF" in it and the widget label is invisible. Maybe mention GIF/OpenGIFWidget in
  `slideshow_widget_description` (also missing a final period, like the normal one).
- Launcher dialogs show an empty widget name (OnePlus remove dialog: 「」ウィジェットを削除しますか？,
  Pixel add sheet) because `widget_name` is a zero-width space. Known trade-off, just noting it.
- Arabic (right-to-left): layout mirrors correctly, but English sentences show punctuation at the
  wrong end ("?How do I resize my widget") and the file info line gets scrambled. Low priority while
  the app is English-only.

---

## What passed

**Phone (OnePlus 15R, Android 17)**
- Damaged files: empty PNG, random-bytes JPG, broken MP4 -> friendly messages. Truncated GIF loads the
  100 frames that survive. 61 MB BMP -> "This file is 61 MB. The limit is 50 MB." (also in Add shape).
- 300-frame GIF -> 150 master frames, plays on the home screen.
- Stress: 37 widgets added. "All good for now" amber, then red "Too much for this device" at 0.93 GB;
  the 38th save was refused ("would use about 0.96 GB ... limit 0.94 GB"). Health panel "Lower the FPS
  cap to 15" Apply updated all 37 widgets (0.93 GB -> 594 MB) with no errors.
  Real launcher memory at that point: ~1.5 GB PSS, launcher never killed.
- Reboot with 37 widgets: all came back and animate.
- Removing widgets from the home screen: cards disappear, storage drops (51 MB -> 8 MB).
- Video trim (new timeline): 90 s video shows the overview bar; end handle stops at 10 s (150 frames);
  sliding the clip, overview tap and overview drag all move it; frames taken fast.
- Rotated video (display matrix 90 deg) and portrait video show upright in trim, preview and frames.
- CD: picking it opens Reposition; zoom-out slider below Fit shows the background; spin preview and
  spinning widget on the home screen (150-frame video + spin saved in ~4 s).
- Custom shapes from Settings: b/w star (trimmed), transparent ring, huge empty border (trimmed),
  gray gradient (partly see-through), all-white (friendly error). Custom star + Halftone Chonky +
  Reverse on the home screen. Deleting the used star -> widget goes back to no shape.
- Shapes guide + cat tutorial (release build too).
- Slideshow: GIFs greyed out in Files, multi-pick, EXIF photo upright, slow mode 5 min (alarm set,
  no wake-ups), "Next" tap shows the next picture right away.
- Release (R8) build: starts, GIF/video import, rotated video, Save, Settings, guide, tutorial.

**Emulators**
- API 26: launcher add flow, EXIF photo upright via the old decoder (900x1600), slow video path with
  progress + Cancel (goes back to the old picture, no half-made frames), rounded corners cut into
  frames, Heart shape, resize (heart stays centered), reboot (widgets come back).
- API 34: photo picker, transparent PNG keeps its hole, editor from an empty placed widget.
- API 37 phone: Android 17 photo picker, dark mode, light mode, 200% font, right-to-left.
- Tablet: landscape layout, card grid, 1 s video (clip shorter than the 3 s default).
- Fold: add + pick while folded, unfold in the middle of Reposition (state kept, no crash), fold again.

---

## Not tested (and why)
- **Nova Launcher** (API 34): needs a Google sign-in on the emulator, which only you can do.
- **API 30**: the emulator's system file picker froze (ignored every tap and key), so no picture could be
  picked there. Android 11 corners and the photo picker backport still need a manual check.
- **Landscape on a phone**: the API 37 phone emulator wouldn't rotate its screen; landscape was checked
  on the tablet instead.
- **Pinch to zoom**: adb can't do two fingers; only the zoom slider was tested.
- **Cancel while taking frames on the OnePlus**: it finished before Cancel could be pressed (tested on API 26).
- **A day with battery saver on**: needs a real day on your phone.

## Left on your phone after testing
- The **release** build is installed (same data). Reinstall the debug build next time it's plugged in.
- 2 test widgets (test-pattern video, coloured-dots slideshow), test files in `Download/OGWTest`,
  and 4 test shapes in Settings > Your shapes (rectangle, ring, gradient, cat). Delete whenever you like.
- FPS cap was set back to 30.
