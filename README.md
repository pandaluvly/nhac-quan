# Nhạc quán

A small Android app that plays background music in a shop. It starts when the device boots and keeps several devices on the same song at the same second, without a network.

[Tiếng Việt](README.vi.md)

## What it does

- Starts playing when the device boots, and keeps going until it is switched off.
- Follows a fixed schedule, like a radio station. Every day at 06:00 device time it starts again from track 1, plays the files in name order and loops. A device switched on at 14:07 joins at the point the schedule has reached.
- Two devices with the same files and a correct clock play the same thing together. They never talk to each other. Every minute the app compares its position with the schedule and jumps back if it is more than 1.5 seconds off.
- Has no screen. The notification has one button, Stop or Play (`Dừng` / `Phát`). Play returns to the scheduled point, not to where you stopped.

It does not stream, download music, change the system volume or offer a playlist editor. The start time is a constant in [`Schedule.kt`](app/src/main/java/io/pandify/nhacquan/Schedule.kt). The app text and code comments are in Vietnamese.

We run it on Android counter terminals in our own shops. No music is included; use files you have the right to play in public.

## Requirements

- A device with Android 10 or later
- JDK 17 and the Android SDK (platform 35), with `adb` on your path
- For the scripts: macOS (they use the BSD `stat`), and `ffmpeg` with `libmp3lame` for `ghep-album.sh`

## Build and install

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell pm grant io.pandify.nhacquan android.permission.POST_NOTIFICATIONS   # Android 13 or later
adb shell am start -n io.pandify.nhacquan/.StartActivity
```

Open the app once before you copy any music. The app has to create its own music folder; if `adb` creates it, the app cannot read the files.

```bash
adb push "01 Morning.mp3" /sdcard/Android/data/io.pandify.nhacquan/files/nhac/
adb shell am start -n io.pandify.nhacquan/.StartActivity
```

You should hear the music, and the notification should show the file name without its leading number. The app reads `m4a`, `mp3`, `aac`, `ogg`, `opus`, `flac` and `wav`, and checks the folder again every minute.

The release build is signed with the debug key of the machine that built it. An APK built on another machine will not install over it. Set up your own signing key if you distribute the app.

## Scripts

| Script | What it does |
|---|---|
| `scripts/ghep-album.sh <album folder> <out.mp3> [LUFS]` | Joins an album into one gapless 320 kbps MP3, with every track at the same loudness (-18 LUFS by default). Set `BO` to a regular expression to leave tracks out. |
| `scripts/doi-nhac.sh <ip:5555> <folder>` | Replaces the music on a device. The old music plays until every new file has arrived with the right size. MP3 only. |
| `scripts/day-nhac.sh <serial> <folder>` | Simpler replacement: deletes the old music first, so the device is silent while it copies. |
| `scripts/cai-may.sh <ip:5555> <folder>` | Sets up a new device: installs both apps (build `:canh` too), then copies the music and retries when the connection drops. |

To check that devices agree, compare the offsets in their logs:

```bash
adb logcat -s NhacQuan:I | grep 'kiểm lịch'
```

## Optional: the watchdog

`:canh` is a second app that restarts the player after someone force-stops it. It checks every 15 minutes, and 90 seconds after boot. If you pressed Stop in the notification, it leaves the player alone.

It works by connecting to the device's own adb daemon on `127.0.0.1:5555`, so it only works where that port is already open and accepts connections without a key. That setting is dangerous on a network you do not control. Read [SECURITY.md](SECURITY.md) before you install it. Most devices do not have this, and the player works without it.

```bash
./gradlew :canh:assembleRelease
adb install -r canh/build/outputs/apk/release/canh-release.apk
adb shell am start -n io.pandify.nhaccanh/.ArmActivity   # once, to schedule the checks
```

## Common problems

- **The notification says `Chưa có file nhạc` (no music files).** The folder is empty, or `adb` created it. In the second case, delete `/sdcard/Android/data/io.pandify.nhacquan`, open the app, then copy the files again.
- **Two devices play different things.** Check that both have exactly the same files and that automatic date and time is on.
- **Seeking is inaccurate.** Use constant bitrate MP3 files. `ghep-album.sh` produces them.

## Contributing

Open an issue for bugs. For vulnerabilities, follow [SECURITY.md](SECURITY.md).

## License

Apache-2.0. © 2026 Panda (Pandify). Keep the [NOTICE](NOTICE) file when you redistribute. The watchdog uses [dadb](https://github.com/mobile-dev-inc/dadb) (Apache-2.0).
