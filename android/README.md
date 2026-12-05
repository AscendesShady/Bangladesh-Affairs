# Standalone Android package

`Bangladesh-Affairs.apk` is the only installation file. Android 8.0 or newer is required. It uses the device's Android WebView, includes the map, facts, history, fonts and both supplied images, and does not need the website or a connection to study. The native update check is the only app feature that contacts the internet. Reference links can open separately in a browser. The website's install dialog, service worker, deployment code, network data loader, unused D3 functions and development tools are excluded from the APK.

All seven map datasets and study content are embedded in one minified script. HTML, two stylesheets, the Bengali font, images, and required licence files are the remaining packaged assets. Source files are transformed for Android during packaging; the website source stays intact.

The Android layout removes promotional hero blocks, enlarges touch controls, brings the map onto the initial phone screen, and puts map/detail panels alongside each other on tablets. Rotation preserves the current view and history stop. Responsive checks cover phone portrait/landscape and tablet portrait/landscape; native tests use phone and large-tablet logical screen sizes.

Version 1.1 uses one-finger swipes to scroll the page, including over the map. Map pan and pinch require two fingers; lifting either finger stops map movement. A single tap still selects a district. `qa/two-finger.cjs` verifies the Android and Pages assets with real Chrome touch input in phone and tablet orientations.

Version 1.2 expands the places dataset to 42 locations: 32 historic/important places and the existing 10 nature anchors. It adds mosque and park/garden filters, Bengali and spelling-alias searches, and district-shaped border selection/focus without a rectangular outline. `qa/heritage.cjs` checks marker/directory parity, source links, district-coordinate associations, responsive layouts and keyboard focus in both packaged builds.

Tapping overlapping historic-place pins opens a Nearby places list, so close Dhaka landmarks remain selectable without shifting their geographic positions.

Version 1.3 checks GitHub Releases in the background when opened with an internet connection. **Sources & about → Check for update** checks manually. An available update offers to open the official APK download in a browser; the app never installs anything itself. Offline launches and automatic check failures remain silent.

For future releases, increase `versionCode` and `versionName` in `AndroidManifest.xml`, rebuild with the same private signing key, and publish a stable GitHub Release in `AscendesShady/Bangladesh-Affairs`. The tag must be `android-v<versionName>` (for example `android-v1.4`), and the release asset must be named `Bangladesh-Affairs.apk`. Upload to a draft first, verify the asset's SHA-256, then publish. The app ignores drafts, prereleases, and releases without the expected asset. Never publish the test APK, signing key, or password.

For a Windows rebuild, run `bootstrap_tools.py`, install build-only `esbuild@0.28.2` and `d3@7.9.0` under `.android-build/js-tools`, then run `build_apk.py` with Python. The scripts use portable verified tools and do not install system software. Build and test tooling is ignored by Git and excluded from `dist/`.

Keep `.android-build/signing/bangladesh-affairs.jks` and its password file private and backed up if you want future APKs to update the installed app. They are not inside the APK or repository. The isolated CI verification generates its own temporary signing key and tests the same app source with native Android instrumentation. The local APK's v2/v3 signatures and alignment are checked independently.

`verify_web.cjs` tests the exact packaged assets without the website. `OfflineTests.java` tests a native WebView launch, content, save/reload, Android Back, and two-finger pinch with networking disabled. The test APK and emulator are never part of the delivered APK.

Version 1.4 removes rectangular browser focus highlights from all map controls, retains district-shaped and circular keyboard indicators, and suppresses Android's native WebView focus background. Phone screens use one Explore selector, full-width search and division rows, clearer spacing and a flat bottom navigation bar. `qa/mobile-selection.cjs` checks all 64 districts, marker focus, touch selection and layouts from 320px to 1280px.

Version 1.5 adds 42 locally bundled, credited Wikimedia Commons photographs. Directory thumbnails are small and lazy-loaded; a selected place displays one larger photo with creator/licence links. The 640px WebP set adds about 2.23 MB. No image host is contacted when studying in the APK. Attribution is preserved in `assets/photos/CREDITS.md`; pinned sources and optimized hashes are in `qa/place-photo-sources.json`. The bundled image files are sufficient to rebuild without downloading photos again.

Version 1.6 adds local photos for all 64 GI product entries using 57 shared, compressed image assets. Representative photos and their regional/cultivar limitations are visibly labelled. Product detail images use contain sizing to keep the whole object visible. Credits: `assets/gi-photos/CREDITS.md`; source URLs and hashes: `qa/gi-photo-sources.json`. Existing place photos, two-finger map gestures and phone/tablet layouts are retained.
