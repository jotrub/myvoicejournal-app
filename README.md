# Voice Journal

A fully offline Android voice journal. Tap the mic, speak, tap again — the speech is
transcribed **on your phone** with [Whistle](https://cactuscompute.com/blog/whistle)
(Cactus Compute's 16.9 MB on-device speech-to-text model), the text is **copied to the
clipboard automatically**, and every entry is kept in a local journal you can copy,
share, delete, or export as a text file.

* No network permission: audio and text never leave the device.
* Language auto-detection (Whistle supports English, German, French, Spanish, Italian,
  Dutch and Polish).
* Live audio-level waveform while recording.
* Settings (gear icon): turn automatic clipboard copy and journal saving on/off.
* Home-screen widget: tap to start a recording.
* arm64-v8a devices, Android 8.0+.

## Install

1. Download `voice-journal-v1.0.apk` from the latest release (or from the repo).
2. Open it on your phone and allow "install from unknown sources" when asked.
3. Grant the microphone permission on first use.

## Build

The whistle model (`whistle.cact`, 16.9 MB) and the Cactus runtime (`libcactus.a`,
arm64) are committed in the repo, so no model download is needed:

```sh
./gradlew assembleRelease
```

The release signing key (`app/voicejournal.keystore`, store/key password
`voicejournal`) is committed too — fine for a personal app, replace it if you ever
publish this.

## Acknowledgements

* [Whistle](https://huggingface.co/Cactus-Compute/whistle) and the Cactus runtime
  ([`releases/4.0.0/android-arm64`](https://huggingface.co/Cactus-Compute/cactus))
  by Cactus Compute — see `LICENSES/cactus-runtime-LICENSE` for the runtime licence
  terms.
