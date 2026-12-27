# OpenGIFWidget testing checklist

Run through this before each release. Test files (pictures, GIFs, videos, damaged files) can be
dropped onto an emulator window to copy them into its Download folder.

## Emulators (Android Studio > Device Manager > + > Create Virtual Device)

| # | Hardware | System image | Main focus |
|---|---|---|---|
| 1 | Pixel 2 (small, 5") | API 26, Google APIs | Oldest supported Android: still pictures via BitmapFactory + EXIF, slow video fallback, pre-12 widgets |
| 2 | Medium Phone | API 30, Google APIs | Pre-Android 12 widgets (no rounded clipping, old widget picker), photo picker backport |
| 3 | Pixel 8 | API 34, Google Play | Install Nova Launcher from Play and test widgets there |
| 4 | Medium Phone | API 37 (latest) | Edge-to-edge, predictive back, themed icons |
| 5 | Pixel Tablet | API 37 | Tablet layout, landscape, 3+ card columns |
| 6 | Pixel 9 Pro Fold | API 37 | Fold/unfold with the app and the editor open |

Real devices that can't be emulated: Samsung (One UI), Xiaomi (MIUI/HyperOS), OnePlus (OxygenOS).

## On every emulator

**Widgets**
- [ ] Widget list shows OpenGIFWidget with its preview picture
- [ ] Add a widget: the editor opens; Cancel = no widget and no card in the app
- [ ] Add a GIF, a picture, and a video widget; all three play / show correctly
- [ ] Resize each widget from small (1x1) to very large: no stretching; Fit and Fill both correct
- [ ] Fill: drag the crop in the editor, Save: the widget shows that part
- [ ] Background color + opacity, Transparent with a transparent GIF/PNG
- [ ] Shapes: Circle and Heart on a GIF, a picture and a video, in Fit and Fill; Reposition opens on the first shape pick
- [ ] Shapes in a 4x2 widget: the circle stays round, centered; resizing re-cuts it; background color/opacity follows the shape
- [ ] CD: hole, clear hub and rim show the wallpaper; "Make the CD spin" on a still, a GIF and a video (no jump when the loop restarts), spin speed slider, switching to another shape hides the spin options
- [ ] Spinning CD: turns smoothly with no jump (watch 30 s), the shine stays still, a GIF keeps playing on it; still spinning after swiping pages,
  lock/unlock and a reboot; spin speed slider; the card in the app spins too; pixel/halftone edges stay still while the picture turns;
  a spinning CD made in 1.1 becomes smooth after opening the app
- [ ] Shape tools: Pixel edges and Halftone edges (Small/Medium/Chonky) on Heart, Star, CD (stepped grays / halftone dots); Reverse on Circle (square + 4x2 widget), both together, a custom shape with both; zoom with Reverse; background color with Reverse; resize; tools hidden on None
- [ ] Shape back to None: the widget looks exactly like before (full rounded background again)
- [ ] Zoom: Reposition in Fit and Fill; pinch in/out and the slider snap (tick) on Fit and Fill; zoom out past Fit shows the background
- [ ] Zoom: Cancel/Back restores the old zoom; Fit/Fill buttons snap (none lit for your own zoom); saved zoom survives resizing
- [ ] Custom shapes: transparent PNG (uses its see-through parts), black and white drawing (black = shape), color photo (dark parts = shape), picture with lots of empty border (trimmed), all-white picture / 60 MB / broken file (friendly message)
- [ ] Custom shapes: add from the editor (Custom) and from Settings; use on a GIF, a video and a still; zoom/Reposition; resize
- [ ] Custom shapes: delete one used by 2 widgets (both go back to no shape, editor shows None), delete an unused one; restart the app
- [ ] Custom shapes: with 3+ shapes in Settings > Your shapes, delete the middle one: every tile shows its own shape
- [ ] Speed 0.25x and 3x; FPS cap 10 vs 30 in Settings changes all widgets right away
- [ ] Reboot the emulator: every widget comes back and animates
- [ ] Remove a widget from the home screen: its card disappears and storage drops

**Files**
- [ ] Gallery button and Files button both work; a Gallery pick gets a friendly name ("GIF" / "Video" / "Picture"), not a number
- [ ] Slideshow: pick 5 pictures with 1 broken file: the message names the one that wasn't added; errors show under Gallery / Files
- [ ] Photo rotated with EXIF shows upright; portrait video shows upright
- [ ] Damaged file: friendly message, no crash. 60 MB picture: "limit is 50 MB" message
- [ ] Video trim: filmstrip fills in; playhead follows the clip; start handle / sliding the clip shows the first frame, end handle the last; clip stops at 10 s and 0.5 s; video > 45 s: overview bar drag + tap move the clip; Cancel during "Taking frames"

**Screens**
- [ ] Rotate to landscape on every screen (main, editor, trim dialog, Settings): nothing cut off, scrolls when needed
- [ ] Dark and light theme (system setting): everything readable
- [ ] Largest font size (Settings > Display > Font size): buttons and progress text not cut off; "Got it" on the resize tip,
  shape names, When tapped buttons and the health header numbers stay whole
- [ ] Phone language Japanese (or Korean): "1 widget" / "1 frame", never "1 widgets"
- [ ] Settings > Language: 简体中文 changes every screen right away, also counts ("84 帧", "3 个小部件"); it stays after
  closing the app; "Same as phone" goes back; the phone's text size is kept
- [ ] Android 13+: the phone's own App languages page lists OpenGIFWidget, and always agrees with the app's Language row
- [ ] Android 8-12: an empty widget's "Tap to choose a picture" follows the chosen language
- [ ] Chinese: nothing cut off in the main screen, both editors, Settings, the guides
- [ ] Add widget from the app: the launcher's popup shows and no "No popup?" message; on Xiaomi with "Home screen shortcuts"
  blocked: the message shows after a moment, Show me how opens the steps with the Xiaomi hint
- [ ] Empty main screen, and Add widget's two choices, at the largest display + font size: whole buttons stack, no word split
- [ ] Main screen with 1 widget: the Get updates footer is never hidden behind Add widget; adding a widget far down
  scrolls to it and shrinks the big title; empty screen shows only its own two add buttons
- [ ] Light theme, new slideshow (transparent): "Your widget will show here" is readable
- [ ] Right-to-left: Developer options > "Force RTL layout direction": layout mirrors, back arrow points right
- [ ] Edge-to-edge: nothing hidden under the status bar, navigation bar or camera cutout
- [ ] TalkBack on: your shapes in the editor's Shape row and in Settings > Your shapes are read as "Your shape 1, 2...";
  shape previews, cards and Reposition still show their shapes (made in the background, no uncut flash)
- [ ] What's new: install 1.0, add widgets, update to 1.1: the sheet opens once with your own pictures in the
  drawings; close it, reopen the app: gone. Fresh install of 1.1: never shows. Settings > About reopens it

- [ ] Slideshow editor, hands off for 2 s: the preview plays the pictures with the chosen transition (Shuffle and time
  per picture too, 5 s at most) and Reposition hides. Touch anywhere, also very quickly: fades back to your picture,
  what you touched still works, and it starts again after 2 s. Never plays while repositioning or with a sheet open.
  The ring in the title bar fills until the next picture, turns into gray pause bars on a touch, and hides while repositioning
- [ ] Resize help and the "Make it any size" tip: the drawing plays one of your own GIFs (open it a few times: it's a
  random one), or a moving gradient while no widget has a picture

## Extra per device
- **API 26**: add a JPEG photo taken in portrait (EXIF rotation via the old decoder); add a video (slow path, progress + Cancel);
  New widget / New slideshow open at the top (not scrolled down to "Rounded corners")
- **API 30**: widget corners (rounded by our own background, not clipped by the system)
- **API 34 + Nova Launcher**: add, resize, reconfigure (long-press > widget options), remove
- **Tablet**: main screen shows 3-4 columns; editor content stays centered and not stretched
- **Foldable**: open the editor folded, unfold mid-edit: the preview and crop keep working
- **Low RAM**: create an AVD with 1 GB RAM (Device Manager > edit > Advanced > RAM): big GIFs still add without crashing the launcher

- **Xiaomi with HyperOS 4** (home screen app 8.x: check with `adb shell dumpsys package com.miui.home`):
  - GIF plays at its real speed, and a speed change in the editor shows right away
  - GIFs, a GIF on a spinning CD and fast slideshows play from ONE animated file (`anim_*.webp` in the widget's
    frames folder: `adb shell run-as <package> ls files/frames/<id>/<version>`), at the real loop length
    (record the screen and time one loop), smooth up to 30 fps; a fast slideshow cuts (no fade there)
  - With another home screen app set as default on the Xiaomi: widgets use the flipper again (no anim file)
  - CD + spin, with a picture and with a GIF: it starts turning at once; changing the spin speed and the
    playback speed applies without restarting the phone
  - Resize help and the "Make it any size" tip say "Adjust size"; growing into an icon is blocked (that's HyperOS)
  - Their drawing: the widget bumps into two apps, the apps get moved down, then it grows
  - Home screen shortcuts permission off, then Add widget: the "No popup?" message shows
  - Red card: "The app works fine for me" plays the bloop (card hops into a bubble under the gear, no blink at
    the start, gear pops), also at the largest font size and in landscape; Settings > Reliability still shows it
  - Home screen app older than 8.01.02.9261: the "GIFs playing very slowly?" card shows, its button opens
    "System launcher" in GetApps, and it goes away after updating it

## Battery killers (real phones)
- Samsung / Xiaomi / Huawei / OnePlus: leave widgets for a day with battery saver on, then reboot: they should come back.
  If not, follow Settings > Reliability in the app and retest.
