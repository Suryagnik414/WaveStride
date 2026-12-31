[![WaveStride — a walking figure crossing animated Wi-Fi waves. Open the 36-second walkthrough.](media/wavestride.gif)](media/WaveStride.mp4)

# WaveStride

**Does walking between your phone and router change the Wi-Fi signal enough to measure?** WaveStride gives you 45 seconds to try it, then lets you compare your result with a second run where you stay still.

[**Download the Android APK**](downloads/WaveStride.apk?raw=true) · [**Watch the 36-second walkthrough**](media/WaveStride.mp4) · [**Verify the APK**](downloads/SHA256SUMS)

Android 8+ · Version 1.1 · No account, router login or extra hardware

> The video and screenshot use simulated readings. The experiment measures changes in received Wi-Fi power. It cannot identify a person, confirm occupancy or produce an image through a wall.

## Run your first experiment

<img src="media/example.png" width="258" align="right" alt="Example from simulated data. The baseline is −57 dBm and 9 of 15 readings reach the 3 dB threshold.">

Connect to your own Wi-Fi and set your phone on a firm table a few metres from the router. Leave room to walk between them. Choose a space where everyone agrees to the test.

Turn up media volume, tap **Start 45-second test** and leave the app on screen.

| Time | What to do |
| --- | --- |
| 0–5 s | Step away and let the phone settle. |
| 5–30 s | Stay still while the app measures normal variation. |
| 30–45 s | At the first beep, walk across the path several times. |
| After 45 s | At the double beep, stop walking and check the result. |

Tap **Stop monitoring** and **Save readings as CSV** before starting another run. Times are approximate because the phone controls how often readings update.

### The most important step

Repeat the same test without walking, even when the cue sounds. Keep the phone in the same place. Alternate three walking runs with three still runs.

If the walking counts are consistently higher, you have evidence that movement affected the link in this arrangement. If the counts overlap, try a new position and repeat. A single high count tells you little on its own.

<br clear="both">

## Read the graph

The router transmits Wi-Fi and the phone reports received signal strength (RSSI) in dBm. A reading of −50 dBm is stronger than −60 dBm. Radio waves can reach the phone by several paths. Walking changes some reflections, so the combined signal can rise **or** fall.

In the illustrated run, the quiet baseline is **−57 dBm** and the threshold is **3 dB**. A reading of −60 dBm or −54 dBm counts. A reading of −59 dBm stays inside the quiet range. Nine of the fifteen walk samples crossed or met that threshold. This is a count of samples, not nine footsteps.

<details>
<summary><b>How WaveStride chooses a threshold</b></summary>

1. Poll the connected Wi-Fi link about once per second. Take the median of 25 quiet readings as the baseline.
2. Compute each quiet reading’s absolute distance from that baseline. The 90th percentile of those distances estimates normal variation.
3. Add 2 dB to that estimate, with a minimum threshold of 3 dB.
4. Flag each of 15 walking readings whose absolute deviation reaches the threshold. The app highlights a change for at least three flagged readings when the quiet variation estimate is below 6 dB.
5. During live monitoring, count each uninterrupted run of flagged readings once. Monitoring ends after 1,800 additional polls or when you stop it.

The cutoffs are experimental. Android can cache several identical readings, so flagged samples may represent the same radio measurement. [Read the signal logic](app/src/main/assets/meter.js) or [inspect the tests](tests/meter.test.js).

</details>

## What can go wrong?

| Observation | Try this |
| --- | --- |
| No reading | Make Wi-Fi the active connection. Some VPNs and device policies hide the reading. |
| Flat graph | Android may be reusing a value. Move the phone half a metre, then start a new test. |
| Shifts when nobody walks | Check for moving doors, changing interference, radio power changes or mesh roaming. Repeat the still run. |
| Test stopped | Keep the phone still and the app visible. Reconnect if the Wi-Fi link or channel changed. |

### What about walls?

Try a same-room test first. An interior wall can weaken the signal and alter reflections. Even if readings change on opposite sides of a wall, a single Wi-Fi link cannot tell you which side caused the change. Do not rely on this experiment for security or safety decisions.

## Privacy and data

WaveStride requests only Android’s Wi-Fi state and network state permissions. The app has no internet permission. It uses an available accelerometer to catch phone movement. Samples stay in memory unless you choose to export them. The CSV records elapsed time, phase, signal strength, frequency, baseline, threshold and a flag. It contains no network name or device address.

## Build and test

Open the project in Android Studio with JDK 17 and Android SDK 35. The included Gradle 8.9 wrapper downloads build dependencies on first use.

| Task | Command |
| --- | --- |
| Build on Windows PowerShell | `.\\gradlew.bat :app:assembleDebug` |
| Build on macOS or Linux | `./gradlew :app:assembleDebug` |
| Run the signal tests with Node.js | `node tests/meter.test.js` |
| Verify the bundled APK on Linux | `sha256sum -c downloads/SHA256SUMS` |

The debug APK appears in `app/build/outputs/apk/debug/`. WaveStride preserves the original Ripple package ID, `in.ripple.local`, for upgrades. Your own build uses a different signing key, so export your results before uninstalling the bundled version if you switch builds.

[Android signal API](https://developer.android.com/reference/android/net/wifi/WifiInfo#getRssi()) · [Android activity](app/src/main/java/in/ripple/local/MainActivity.java) · [Interface](app/src/main/assets/index.html)
