<!-- DRAFT: written for you to rewrite in your own words. -->

# OpenGIFWidget

**Animated GIFs, videos and pictures right on your Android home screen.**
Free, open source, fully offline. No ads, no tracking, no internet permission.

<table align="center">
  <tr>
    <td align="center"><img src="docs/showcase-v1.1.gif" width="300" alt="A home screen with a slideshow, a star-shaped widget with halftone edges, a spinning CD and a tall widget, all playing public-domain cartoons"></td>
    <td align="center"><img src="docs/showcase-v1.0.gif" width="300" alt="A home screen with three animated OpenGIFWidget widgets playing public-domain cartoons"></td>
  </tr>
  <tr>
    <td align="center"><b>From v1.1</b></td>
    <td align="center"><b>From v1.0</b></td>
  </tr>
</table>

## Known issues

- **GIFs play very slowly on Xiaomi, Redmi and POCO phones with HyperOS 4** (one picture every 3 seconds): this was a bug in Xiaomi's home screen app. **Since OpenGIFWidget 1.1.3 the app works around it by itself**, so just update the app. Xiaomi has also fixed it (version 8.01.02.9261 is known to work); to update the home screen app too:
  - Easiest: tap **Get the update** on the red card in OpenGIFWidget. It opens the right store page on any Xiaomi phone.
  - Global phones: open **GetApps** → **Me** → **Updates** → **System launcher** → **Update**, or open [this GetApps page](https://global.app.mi.com/details?id=com.miui.home) on your phone (it only works on the phone, where GetApps opens it).
  - China ROMs: open **应用商店** → **我的** → **应用更新** → **系统桌面** → **更新**.

  Don't search for it in the store: that only shows other launchers. If it says **Installed** and GIFs are still slow, the update isn't out for your phone yet.
- **"Add widget" popup doesn't appear on Xiaomi, Redmi and POCO:** HyperOS can block it silently. Add the widget from your home screen instead (hold an empty spot → **Widgets** → OpenGIFWidget), or allow it: hold the app icon → **App info** → **Other permissions** → allow **Home screen shortcuts**.

## Features

- **GIFs, videos and pictures:** pick from your gallery or any folder. Videos get a gallery-style timeline to choose a clip of up to 10 seconds.
- **Slideshows** *(new in 1.1)*: a second kind of widget that shows 2 to 20 of your pictures in turn, with a fade or slide, in order or shuffled. From every second up to once a day.
- **Shapes** *(new in 1.1)*: cut your widget into a circle, heart, star, moon, flower and more, like a cookie cutter.
  - **Your own shapes:** turn any black-and-white picture (or any picture with transparency) into a cutter.
  - **A spinning CD:** your GIF on a shiny disc that turns.
  - **Pixel edges, halftone edges and Reverse** (a hole in the shape of your choice).
- **Zoom and move** *(new in 1.1)*: pinch to zoom and drag your picture to frame it exactly how you like.
- **Tap to open an app** *(new in 1.1)*: choose what a tap on the widget does: edit it, open any app, show the next picture (slow slideshows) or nothing.
- **Any widget size:** resize the widget freely, and the animation is redrawn sharp for its new size. The app shows how to resize on your phone's brand.
- **Fit or Fill:** show the whole picture, or cover the whole widget. Tap **Reposition** to choose what stays in view.
- **Speed control:** from 0.25× to 3× per widget.
- **Backgrounds:** pick a color (or any color with the color picker) and an opacity, or you can leave the background completely transparent!
- **Names:** give each widget its own name inside the app. (Widgets on your home screen will have no name)
- **Gentle on your phone:**
  - An FPS cap (10 / 15 / 24 / 30) that adapts to your device.
  - A header that turns amber or red when your widgets get heavy, with one-tap suggestions to fix it.
  - A safety limit so the home screen never gets overloaded.
- **Languages:** English and Simplified Chinese (简体中文). Switch in the app's Settings, or in your phone's app language settings on Android 13+.
- **Private by design:** works completely offline. Your files never leave your phone, and the originals aren't even copied (only small frames are kept).

## Screenshots

### New in 1.1

| Slideshows | Shapes and edges | Your own shapes |
|:---:|:---:|:---:|
| <img src="docs/slideshow.png" width="240"> | <img src="docs/shapes.png" width="240"> | <img src="docs/your-shapes.png" width="240"> |

| A spinning CD | Zoom and move | Tap to open an app |
|:---:|:---:|:---:|
| <img src="docs/cd-spin.png" width="240"> | <img src="docs/reposition.png" width="240"> | <img src="docs/when-tapped.png" width="240"> |

### The basics

| Your widgets | Editor | At a glance | Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/main.png" width="180"> | <img src="docs/editor.png" width="180"> | <img src="docs/health-panel.png" width="180"> | <img src="docs/settings.png" width="180"> |

## Install

1. Download the latest `OpenGIFWidget-x.y.apk` from the [Releases](../../releases) page.
2. Open it on your phone. Android will ask you to allow installing apps from your browser or file manager; allow it for this install.
3. Open OpenGIFWidget and tap **Add widget** (a normal widget or a slideshow), or add it from your launcher's widget list.

**Requirements:** Android 8.0 or newer.

## How to use

1. Add a widget, then tap it to open the editor.
2. Pick a GIF, video or picture (**Gallery** or **Files**), or several pictures for a slideshow.
3. Choose Fit or Fill, a shape, the speed, a background and what a tap does, then tap **Save**.
4. Tap the widget any time to change it.

To remove a widget, long-press it on your home screen and choose **Remove**.

## Tips

- If you use GIFs with transparent background, they can sit in your home screen like assets! (Just like the Steamboat Willie in the v1.0 showcase)
- **A widget stopped animating?** Some phones stop apps in the background to save battery. See **Settings → Reliability** in the app for your phone brand's setting.
- **Resizing on Xiaomi, Redmi or POCO (HyperOS 4):** long-press the widget, tap **Adjust size**, then drag its edges. It only grows into empty space, so move icons out of the way first.
- **Home screen feels slow?** Tap the header on the main screen. It shows how much RAM your widgets use and what you can do about it.
- **Lower FPS = less battery and RAM.** Most GIFs look great at 15–24 fps.
  
## Found a bug? Have an idea?

Please note that I may not always be available to fix bugs right away, as this is just a passion project I work on in my free time <3

If you find anything; please [open an issue](../../issues)! Every report helps, especially from phones I can't test on myself.

For bugs, these details help me fix it much faster:

- **Phone model** and **Android version** (e.g. Pixel 8, Android 15)
- **Launcher** (home screen app), if you use a different one than your phone came with
- **What happened**, and what you expected to happen
- **Steps to reproduce it**, if you can
- **The file**, if it only happens with one GIF or video (and you're okay sharing it)
- **A screenshot or screen recording**, if it's something visual

Before opening a new issue, take a quick look at the [existing ones](../../issues?q=is%3Aissue). Someone may have reported it already.


## How it works (for the curious)

Android widgets can't play GIFs or videos directly. OpenGIFWidget decodes your file once into small WebP frames, then has the home screen flip through them like a flipbook (a `ViewFlipper` in `RemoteViews`, fed by a read-only `ContentProvider`). Everything happens on your device.

## Building from source

1. Clone this repository and open it in Android Studio.
2. Build and run the `app` module.

Kotlin, Jetpack Compose and Material 3, with one extra library: [android-gif-drawable](https://github.com/koral--/android-gif-drawable) (MIT) for GIF decoding.

## Privacy

OpenGIFWidget has **no internet permission**, so it physically can't send anything anywhere. It collects no data and has no analytics, no ads and no trackers.

## Support

If you enjoy the app, you can support it on [Ko-fi](https://ko-fi.com/octorice). Thank you very much!

## License

OpenGIFWidget is free software, released under the [GNU General Public License v3.0](LICENSE). You can use, study, share and change it; if you share a modified version, it must stay open source under the same license.

## Media Attributions

### v1.1 showcase

* **Steamboat Willie poster (the spinning CD)**
  * **Film:** *Steamboat Willie* (1928)
  * **Studio:** Walt Disney Studio
  * **Status:** Public Domain (US)

* **Koko the Clown (dance)**
  * **Film:** *Snow-White* (1933)
  * **Studio:** Fleischer Studios
  * **Status:** Public Domain (US)

* **Bimbo and the axes (the halftone star)**
  * **Film:** *Bimbo's Initiation* (1931)
  * **Studio:** Fleischer Studios
  * **Status:** Public Domain (US) from January 1, 2027

* **Slideshow pictures (Koko and Bimbo)**
  * **Source:** *Out of the Inkwell* sheet music art ("The New Yama Yama Clown", 1922), a Koko model sheet and a Max Fleischer publicity photo
  * **Studio:** Fleischer Studios

### v1.0 showcase

* **Koko the Clown (Ghost Slide)**
  * **Film:** *Snow-White* (1933)
  * **Studio:** Fleischer Studios
  * **Status:** Public Domain (US)

* **Walrus**
  * **Film:** *Minnie the Moocher* (1932)
  * **Studio:** Fleischer Studios
  * **Status:** Public Domain (US)

* **Steamboat Willie (Wheel & Whistle Loops)**
  * **Film:** *Steamboat Willie* (1928)
  * **Studio:** Walt Disney Studio
  * **Status:** Public Domain (US)
