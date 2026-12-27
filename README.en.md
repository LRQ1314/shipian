<p align="center">
  <img src="docs/cover.jpg" alt="Shipian · Paste a link to download on Android or Windows" width="100%">
</p>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong> · <a href="https://github.com/LRQ1314/shipian/releases/latest">Latest release</a> · <a href="https://github.com/LRQ1314/shipian/issues">Report an issue</a>
</p>

**Shipian** is an open-source video and file downloader for Android and Windows. Paste a link or an entire share message from Douyin, Kuaishou, Bilibili or X. Shipian extracts the first link and starts downloading. Each device works independently, so you can use your phone while your PC is off.

## Download 1.2.0

| Platform | Download | Install |
| --- | --- | --- |
| Android 10 or later | [Android APK](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Android.apk) | Open the APK on your phone |
| Windows 10 / 11 x64 | [Windows installer (MSI)](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Windows-x64.msi) | Run the installer and launch 拾片 from the Start menu |
| Windows x64 portable | [Portable ZIP](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Windows-x64-Portable.zip) | Extract the entire archive and run `拾片.exe` |

Both Windows builds include Java. Windows may display an unknown publisher warning because these builds are unsigned. You can verify downloads against the [SHA-256 checksums](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/SHA256SUMS.txt).

## How it works

The interface is currently in Simplified Chinese. Here, Shipian downloads its own portable ZIP from GitHub.

<p align="center">
  <img src="docs/demo.gif" width="760" alt="Shipian for Windows automatically downloads a pasted ZIP link and displays the saved file">
</p>

- **Android** — Share text to 拾片 from another app, or copy a link and tap **粘贴并下载** (Paste and download). Keep the app in the foreground until the download finishes. Pictures and videos appear in your gallery. Other files go to `Download/拾片`.
- **Windows** — Press **Ctrl + V** in Shipian. Click **打开文件夹** (Open folder) to see your files in `Downloads\拾片`.
- **Queue** — Paste one link at a time. The app processes queued downloads in order. Clearing the list leaves saved files intact.

## Supported links

| Source | What to expect |
| --- | --- |
| Douyin | Selects a public stream without a platform watermark, prioritizing resolution and bitrate. Captions and creator credits embedded in the video stay intact |
| Kuaishou | Accepts share links and video pages. Prefers higher resolutions and bitrates |
| Bilibili | Accepts video pages, b23.tv links, BV and av IDs. Use `?p=2` to select the second part. Requires a public MP4 with audio and video combined |
| X / Twitter | Saves multiple videos from a public post. Use `/video/2` to select only the second video |
| Direct HTTPS links | Saves images, videos, audio, PDFs, archives and other files. On ordinary web pages, Shipian looks for exposed media URLs or a download attachment |

Shipian saves the stream as served, without re-encoding. Individual Douyin and X videos are limited to 1 GB. Login-only, paid, encrypted or segmented content may be unavailable. Only download content you have permission to save and only open files from trusted sources.

## Privacy

Shipian does not monitor your clipboard in the background or read browser sessions. Your device contacts the source website and its media servers. For X, Shipian sends the public post ID to FxTwitter. The queue and download history stay in memory until the process exits.

## Build from source

Use Windows x64 with PowerShell 7.3 or later and a full JDK 17. Set `JAVA_HOME` to the JDK directory or add its bin directory to PATH.

```powershell
git clone https://github.com/LRQ1314/shipian.git
cd shipian
./test.ps1
./windows.ps1
```

The first run fetches pinned jsoup and JSON-java dependencies from Maven Central and checks their SHA-256 hashes. Subsequent runs reuse the cache. The default tests do not contact video platforms. The Windows build creates `dist/拾片/拾片.exe` and `dist/拾片-Windows.zip`.

For Android, install Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to your SDK directory. With the default Android Studio location, run the following commands.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
./apk.ps1
```

The output is `dist/拾片.apk`. The first build creates `.build/release.p12` and `.build/local.key`. Back up both files privately. Never commit them. Android requires the same signing identity for upgrades, so a locally signed APK cannot replace an official installation in place.

## Contributing

Shared download logic lives in `core/`. Platform interfaces and storage code live in `android/` and `desktop/`. Add small, anonymized examples under `tests/` when changing a parser. For bug reports, include your OS version, the link type and the error message. Remove private links, cookies, account details and signed query parameters.

[MIT license](LICENSE) · [Third-party notices](THIRD_PARTY.md)
