# Screenshot guidance

Capture on a real device or emulator in portrait (for example a 1080 × 2400 phone) with a clean status bar
(Android Studio: Running Devices › Demo mode, or `adb shell settings put global sysui_demo_allowed 1`).

Suggested set of 8, in order:

1. **Gameplay, mid-level** – a world 3 or 4 board half cleared, a connection line visible (take the capture
   right after a match). Caption: "Connect matching animals!"
2. **Home** – after claiming the daily gift so the coin count looks lively. Caption: "4 relaxing ways to play"
3. **Level map** – scrolled to show several cleared levels with stars. Caption: "300 levels, 10 worlds"
4. **Sliding tiles** – a gravity level (world 4+). Caption: "Tiles slide after every match"
5. **Level complete** – three stars and rewards. Caption: "Earn stars and coins"
6. **Collection** – Animals tab. Caption: "Collect 40 adorable animals"
7. **Themes** – Collection › Themes, or gameplay on the Starry Galaxy theme. Caption: "Beautiful board themes"
8. **Missions / Daily** – Caption: "Daily gifts, missions and challenges"

Tips

- Turn on a premium-free account state for honest screenshots; if you show premium content, label it.
- Do not show prices in screenshots; they vary by country.
- Keep captions short and add them in a design tool on a soft gradient matching the in-game palette.
- For quick internal previews you can render the main screens on the JVM:
  `./gradlew :app:testDebugUnitTest --tests '*ScreenCaptureTest*' -Dzoozy.screenshots=/tmp/zoozy-shots`
  (Robolectric rendering; use real-device captures for the store).
