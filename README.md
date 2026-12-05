# Bangladesh affairs · GitHub Pages

Push **all contents of this folder** to the repository root on `main`, including `.github/`. In GitHub **Settings → Pages**, select **GitHub Actions**. `index.html` must remain beside `assets/`, `sources/`, `manifest.webmanifest` and `sw.js`; do not upload this folder as a nested directory.

The app includes 64 districts, 64 GI records, 20 community profiles, 42 places, 91 facts, 14 syllabus topics and 24 history stops. Map data and study content are embedded in one local script; there are no separate JSON downloads or remote runtime libraries. Chrome installation and offline caching remain supported. Touch controls and layouts adapt to phones and large tablets, including portrait and landscape. Phones use the Explore selector above the map to change layers. Search and division filters each have their own row. Selection highlights follow district boundaries or marker circles without covering neighbouring regions. All 42 places have compact photo thumbnails and a selected-place photograph; images are bundled and cached for offline use. All 64 GI products also have photos, with visibly labelled representative images where exact regional/cultivar photos could not be verified. Image attribution: `assets/photos/CREDITS.md` and `assets/gi-photos/CREDITS.md`.

Use HTTPS hosting or a local HTTP server to preview the web app. The standalone Android installer is a separate APK and runs without this site.

Source notes: `SOURCE_AUDIT.md`. Licence: `LICENSE`, `assets/vendor/d3-LICENSE.txt`, `assets/fonts/OFL.txt`. No Android signing keys, native build tooling, test APKs, or research downloads are present in this public folder.
