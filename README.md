# TermKite 学期风筝

**[下载 Android APK][tk-android]**　·　**[下载 Windows x64 安装包][tk-windows]**　·　[预发布版 v1.1.0-beta.2 · 全部文件][tk-release]

[English](README.en.md)　·　[安装说明](docs/安装与交换.md)　·　[演示](docs/展示素材.md)　·　[构建](docs/构建.md)　·　[实测范围](docs/测试报告.md)　·　[更新记录](CHANGELOG.md)

![纸风筝越过湖边教学楼。TermKite，离线课程资料库与作业管理](docs/images/hero.jpg)

**老师说“第 5 题改做第 6 题”。你还记得这句话，截图叫什么却已经忘了。**

手机上先收下截图和 PDF。回电脑搜“改做”，把原通知、题目、分组表和解答放进同一个作业包。两个文件都叫“第五次解答.docx”也没关系，认准选中的提交稿，明天断网也能在手机上复核。

TermKite 为大学生设计。Android 和 Windows 各自保留本地副本，在同一可互访的局域网按选定范围双向同步。无需账号、自建服务器或付费 API。

## 下载与安装

按设备选择下载。安装前可用 [SHA-256 校验清单][tk-checksums] 核对文件。GitHub 的 **Code → Download ZIP** 提供[项目源码](docs/构建.md)。

| 设备 | 直接下载 | 使用说明 |
| --- | --- | --- |
| Android 9+ | [APK · 41.6 MiB][tk-android] | 安装后从相册或文件管理器分享，可与 Windows 直接同步 |
| Windows 10/11 x64 | [EXE · 78.6 MiB][tk-windows] | fix.1 修复版，内置 Java，需 .NET Framework 4.8 和 WebView2。安装器未签名 |
| Mac 等电脑试用 | [离线版 ZIP · 22.6 MiB][tk-portable] | 解压后用浏览器打开 HTML，含中文图片识别，手动交换备份 |
| iPhone 兼容试验 | [轻量版 ZIP · 5.8 MiB][tk-lite] | 解压后用支持 JavaScript 的本地 HTML 查看器导入，不含图片识别 |

> **预发布测试阶段**　已在一台真实安卓手机和 Windows 11 上走通系统分享、手机热点手动配对、电脑搜图组包和手机收回提交稿。真机彻底断网、自动发现、微信与 QQ 单独分享、Mac 和 iPhone 仍待实测。没有单独的 Mac 或 iOS 安装包。升级前把完整备份保存在书架之外。

[运行环境、升级与常见问题](docs/安装与交换.md) · [版本与源码对应表](docs/releases/首次公开预览.md) · [附件校验](docs/releases/附件校验.md) · [单文件版详情](portable/README.md)

## 从群聊到交稿，先试一份作业

[![手机收题、电脑搜出改题截图、打包、断网核对的演示片段](docs/images/demo.gif)](docs/demo/TermKite.mp4)

[53 秒操作实录](docs/demo/TermKite.mp4) · [中文字幕](docs/demo/TermKite.zh-CN.srt) · [English subtitles](docs/demo/TermKite.en.srt)

片段使用 beta.1 的 Windows 客户端和 Android 模拟器。示例资料均为虚构。

1. **路上先收下。** 电脑关机时，从手机把[题目与截图](test/fixtures/手机)分享给 TermKite。应用未提供分享入口时，先下载到本地再选取。
2. **回电脑查原话。** 两端连到可信、可互访的 Wi-Fi 或热点，核对范围并输入 8 位配对码。索引完成后，在电脑按 `Ctrl K` 搜“改做”，点开[原图和命中依据](docs/images/native-ocr.png)。
3. **选定要交的那份。** 拖入[分组表和解答](test/fixtures/电脑)，多选四份资料，放入“数分第五次作业”。再导入[另一个同名稿件](test/fixtures/同名新稿)，比较内容，指定提交稿。
4. **出门前核对。** 同步整个资料包，等手机显示已有副本。退出电脑端，把手机切到飞行模式，打开选定的解答。原示例稿指纹开头为 `0c9d3b5b`。换成自己的稿件时，应以自己的文件指纹为准。

文件按内容去重，保留来源。交前可只给这一次导出的副本改名。手动标记已交时，记录绑定到当时选中的具体文件。换稿后仍能区分上一次交了什么。TermKite 不会代交作业。

## 每门课可以有自己的交法

[![翻开课程书架，切换排练清单与夜读](docs/images/campus.gif)](docs/demo/TermKite-campus.mp4)

**建筑设计**可以把图纸和说明一起打包。**实验课**可以用清单追踪原始数据、图表和报告。**音乐排练**可以只记排练进度，不必附文件。课程名、课号、简称和班次都由你填写，一份资料也可以属于多个集合。

[16 秒新版界面](docs/demo/TermKite-campus.mp4) · [课程书架](docs/images/desktop-campus.png) · [排练任务](docs/images/desktop-rehearsal.png) · [夜读](docs/images/phone-night.png)

新版演示使用离线浏览器中的实际界面和本地测试库。想直接看看六门课，可以在**独立空库**从备份恢复 `TermKite-1.1.0-beta.2-campus.shelf.zip`，或在单文件版点「逛逛六门课的书架」。恢复操作会合并示例。

## 资料留在哪里

| 操作 | 会发生什么 |
| --- | --- |
| 收藏副本 | 保存到本机书架。修改或删除原下载文件不会改写已保存的副本 |
| 保留本地引用或链接 | 仍依赖来源。电脑目录中的引用需要先转为副本，才能把原件带到手机。网页链接不等于已下载的网页 |
| 安装版同步 | 交换选中范围里的文件、来源、分类、备注、清单和稿件选择。两端各自维护数据库。离线修改冲突会保留，等你核对 |
| 仅在本机移除 | 不影响另一端。移到回收站时，已开启同步的项目会同步回收站状态 |
| 单文件版交换 | 完整版和轻量版可能共用同一书架。试示例前确认是空库。生成 `.shelf.zip`，在另一端直接选择「从备份恢复」。更换查看器、清理缓存或升级之前先留独立备份 |

文字提取、中文检索与 OCR 在本机进行。复杂表格、扫描件、手写内容及公式请核对原件。设计源文件、音视频和旧二进制格式的预览能力有限，可导出到对应专业软件打开。局域网同步目前支持一台 Windows 电脑和一部 Android 手机配对。备份未额外加密，请妥善保管。

[使用说明](docs/使用说明.md) · [数据与隐私](PRIVACY.md) · [安全反馈](SECURITY.md)

## 想参与开发

| 路径 | 负责的内容 |
| --- | --- |
| `core/` · `android/` · `windows/` | 资料与作业、搜索、变更历史、点对点同步和设备入口 |
| `ui/` | 两个安装版共用的 Vue 界面，依赖原生宿主提供的本地能力 |
| [portable/](portable/README.md) | 独立单文件程序、浏览器存储、文档处理与兼容备份 |
| [test/](test) · [docs/](docs) | 虚构材料、自动化验证、技术设计和实测边界 |

Windows x64 上准备 JDK 17、Android SDK 35、Build Tools 35.0.0、Node.js 24 和 Python 3.11+，按[构建指南](docs/构建.md)设置路径后执行以下命令。

~~~powershell
python build/build.py
python test/check_package.py
python test/run.py
~~~

只改浏览器版时，在 `portable/` 中安装锁定的 npm 依赖并运行 `npm test`、`npm run build` 即可。首次获取依赖通常需要联网。请勿提交签名材料、本地资料库或真实课程文件。

[贡献指南](CONTRIBUTING.md) · [技术设计与上游取舍](docs/技术设计与上游.md) · [真机测试](docs/真机测试.md) · [单文件测试](portable/TESTING.md)

## 许可

项目自有代码按 [MIT](LICENSE) 许可提供。模型权重、字体、PDF 组件、WebView2 和 OpenJDK 各有独立条款。再分发 Windows 客户端时请同时保留匹配的运行时源码与声明。

[安装版声明](notices/00-第三方声明.md) · [单文件版声明](portable/public/notices/overview.txt) · [图形与字体](docs/插画与字体.md) · [演示素材](docs/展示素材.md)

[tk-release]: https://github.com/anylortel0823-droid/TermKite/releases/tag/v1.1.0-beta.2
[tk-android]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-1.1.0-beta.2-Android.apk
[tk-windows]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-1.1.0-beta.2.fix.1-Windows-x64-Setup.exe
[tk-portable]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-Portable.zip
[tk-lite]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/TermKite-Portable-Lite.zip
[tk-checksums]: https://github.com/anylortel0823-droid/TermKite/releases/download/v1.1.0-beta.2/SHA256SUMS.txt
