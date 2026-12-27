<p align="center">
  <img src="docs/cover.jpg" alt="拾片 Shipian · 粘贴链接，自动下载 · Android 和 Windows" width="100%">
</p>

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md">English</a> · <a href="https://github.com/LRQ1314/shipian/releases/latest">版本记录</a> · <a href="https://github.com/LRQ1314/shipian/issues">反馈问题</a>
</p>

**拾片**是一款开源的视频和文件下载器。复制抖音、快手、B 站或 X 的整段分享文案，直接粘贴就能下载。图片、PDF 和压缩包等文件直链也能用。手机和电脑各自联网即可，电脑关机后手机照常下载。

## 下载正式版

| 系统 | 下载 1.2.0 | 如何安装 |
| --- | --- | --- |
| Android 10 及以上 | [下载 APK](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Android.apk) | 在手机上打开 APK 安装 |
| Windows 10 / 11 x64 | [下载安装包 MSI](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Windows-x64.msi) | 双击安装，从桌面或开始菜单启动 |
| Windows 免安装版 | [下载便携 ZIP](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/Shipian-1.2.0-Windows-x64-Portable.zip) | 完整解压后运行「拾片.exe」 |

Windows 两个版本任选一个，都内置 Java。Windows 程序未做代码签名，系统可能提示未知发布者。可用 [SHA-256 校验清单](https://github.com/LRQ1314/shipian/releases/download/v1.2.0/SHA256SUMS.txt) 核对下载的文件。

## 粘贴后会发生什么？

下面用拾片下载它自己的便携版。粘贴链接后，任务自动入队。下载完成后点「查看」即可打开所在文件夹。

<p align="center">
  <img src="docs/demo.gif" width="760" alt="Windows 操作演示，粘贴项目 ZIP 链接，下载进度更新，任务显示已保存">
</p>

## 可以保存什么

| 输入 | 处理方式 |
| --- | --- |
| 抖音公开视频 | 优先选择高分辨率、高码率的无平台水印播放源。保留作者原有的字幕和署名 |
| 快手公开视频 | 支持分享短链和作品页，按分辨率和码率排列可用视频源 |
| B 站普通投稿 | 支持视频页、b23.tv、BV 号和 av 号。可用 `?p=2` 指定分 P，保存平台公开提供的合并 MP4 |
| X / Twitter 帖子 | 支持单条或多条视频，带 `/video/2` 时只保存第二条 |
| 公开 HTTPS 文件直链 | 保存图片、音频、视频、PDF、压缩包等。普通网页会尝试识别直接提供的媒体或下载附件 |

应用不转码，实际清晰度受平台提供的文件限制。抖音和 X 单条视频上限为 1 GB。需要登录、付费、加密或只提供分段播放的内容可能无法下载。请仅保存自己有权下载的内容。

## 怎么用

- **Android 10 及以上**　从系统分享菜单选择「拾片」，或者复制链接后点「粘贴并下载」。下载时保持应用在前台。视频和图片保存在相册，其他文件在 `Download/拾片`。
- **Windows 10 / 11 x64**　打开拾片后按 Ctrl + V。文件默认保存在 `Downloads\拾片`，可点「打开文件夹」查看。

每次粘贴处理一个链接。可以连续粘贴多个任务，清除记录不会删除文件。仅打开来自可信来源的文件。更多细节见[使用说明](使用说明.txt)。

## 从源码构建

[源码 ZIP](https://github.com/LRQ1314/shipian/archive/refs/heads/main.zip) 需要先解压并编译。以下命令适用于 Windows x64、PowerShell 7.3 或更高版本和完整的 JDK 17。请将 `JAVA_HOME` 指向 JDK 根目录，或把 JDK 的 bin 目录加入 PATH。

```powershell
git clone https://github.com/LRQ1314/shipian.git
cd shipian
./test.ps1
./windows.ps1
```

首次运行时，脚本从 Maven Central 获取固定版本的 jsoup 和 JSON-java 并校验 SHA-256，后续会复用本机缓存。测试默认不访问视频平台。Windows 构建完成后，运行 `dist/拾片/拾片.exe` 或完整解压 `dist/拾片-Windows.zip`。

**构建安卓 APK** 还需安装 Android SDK Platform 35 和 Build Tools 35.0.0。将 `ANDROID_HOME` 指向本机 SDK，例如使用 Android Studio 默认目录时可运行以下命令。

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
./apk.ps1
```

输出为 `dist/拾片.apk`。首次构建会在本机生成签名文件 `.build/release.p12` 和口令文件 `.build/local.key`。请私下备份这两个文件，避免公开或随包分发。升级已安装的 APK 需要使用相同的签名。自己构建的安装包无法覆盖使用其他签名的版本。

## 隐私与开发

拾片不会在后台监视剪贴板，也不读取浏览器登录状态。设备直接访问目标站点和媒体服务器。解析 X 视频时会将公开帖子编号发给 FxTwitter。下载队列和任务记录仅保留在应用进程中。

- `core/` 负责链接识别、各站解析、画质选择、下载队列和文件传输。
- `android/` 和 `desktop/` 分别包含安卓与 Windows 界面及文件保存逻辑。
- `tests/` 包含离线测试和手动运行的联网测试。修改解析器时，建议补充不含真实用户信息的最小测试样例。

欢迎提交 Issue 或 Pull Request。反馈问题时请注明系统版本、链接类型和错误提示，隐去账号、Cookie、签名参数及私人链接。

项目使用 [MIT 许可](LICENSE)。第三方组件详见 [THIRD_PARTY.md](THIRD_PARTY.md)。
