# 第三方组件

拾片的 [MIT 许可](LICENSE) 适用于本项目原创代码。第三方组件保留各自的许可。

| 组件 | 用途 | 许可与来源 |
| --- | --- | --- |
| jsoup 1.18.3 | 解析公开网页 | [MIT 声明](licenses/jsoup-LICENSE.txt) · [源码](https://github.com/jhy/jsoup/tree/jsoup-1.18.3) |
| JSON-java 20250517 | Windows 和测试中的 JSON 解析 | [Public Domain](https://github.com/stleary/JSON-java/blob/20250517/LICENSE) · [源码](https://github.com/stleary/JSON-java/tree/20250517) |

安卓端使用系统提供的 org.json。生成 Windows 应用时，jpackage 会打包本机 JDK 的部分运行环境。具体许可文件在生成目录的 runtime/legal 下。仓库不包含 JDK、Android SDK、第三方 JAR 或安装包。
