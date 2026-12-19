# TermKite Portable · 学期风筝

一份能离线打开的大学课程资料库。把课堂截图、PDF、分组表和几次修改稿放进同一个作业包，勾选交付清单，再根据文件指纹认出真正要交的那份稿件。专业、课程名、项目和提交方式都可自行设置。

[快速上手](#打开程序) · [本地数据](#保存与交换) · [复测](TESTING.md) · [许可](LICENSE)

![六门虚构课程的桌面书架](docs/desktop.png)

## 打开程序

普通用户选发行附件，无需运行构建命令。

| 文件 | 如何选 |
| --- | --- |
| `TermKite-Portable.zip` | 解压后仅有 `TermKite.html`，内置 PDF 阅读、Office 文字提取、中文图片与扫描页识别 |
| `TermKite-Portable-Lite.zip` | 解压后仅有 `TermKite-Lite.html`，保留相册图片、文档正文、课程、作业与备份，省去 OCR 引擎和模型 |

**电脑**　解压到固定的本地目录，建议用新版 Chrome，也可试 Safari 的普通窗口。直接打开 HTML，桌面支持拖放，按 Ctrl K 或 ⌘ K 检索。第一次运行也不用开本地服务。macOS 尚待真机验证。

**iPhone**　可试用支持 JavaScript 的第三方本地 HTML 工具，例如 [Sitecase](https://apps.apple.com/cn/app/html%E6%9F%A5%E7%9C%8B%E5%99%A8-sitecase/id6762896369)。其商店页要求 iOS 17.6 以上，含 App 内购买。把**程序** ZIP 存到系统「文件」，[轻点解压](https://support.apple.com/zh-cn/102532)，再用查看器导入 HTML。以后重新打开同一条记录。首次建议先试轻量版。实际工具能否读写、导出、保留数据和运行中文识别仍需 iPhone 真机验证。此版不提供 IPA、iOS 系统分享接收扩展或后台服务。

**先做一次小测试**　点击「逛逛六门课的书架」，在「双声部合排」勾一项，关闭应用，再断网重开。核对进度，导出备份并确认已生成可用文件。若显示「仅本次暂存」，或无法验证重开和恢复，请只试用虚构数据。

<p>
  <img src="docs/search.png" width="29%" alt="搜索截图中文字">
  <img src="docs/review.png" width="29%" alt="按指纹核对提交稿">
  <img src="docs/return.png" width="29%" alt="从 Windows 读回标签和备注">
</p>

以上均为 Windows 下浏览器运行实图。移动宽度截图只说明界面布局。

## 保存与交换

- HTML 只含程序和虚构示例。个人文件用 IndexedDB 保存在浏览器或查看器里，无法从复制程序文件得到个人书架。存储不可用时显示「仅本次暂存」，退出会清空。局部 UI 偏好会尝试存入 localStorage。
- 同一个查看器可能把多个 HTML 放在共享的本地来源下，也可能逐文件隔离。使用可信的独立浏览器资料或查看器，只打开可信 HTML。更换程序、改名、搬动、清理、卸载和系统空间回收前请导出并验证备份。单文件模式不会自行上传数据。外链、所选系统分享目标、云盘和第三方查看器有各自的权限及数据处理规则。
- 在「设置与备份」生成完整备份，或在某个作业包的集合菜单里只导出所需资料。到另一端选择「从备份恢复」，直接选 `.shelf.zip`，**资料备份不用解压**。支持保留并行修改、去重与当前采用的版本。完整备份含修改历史且未加密，请存放在私密位置。不要把它当作提交包发给别人。
- 查看器不支持下载时，1 MB 内的单份小备份可以生成带校验值的备份文字。在另一份单文件版选「传资料 → 从备份文字恢复」。文字等价于未加密备份，保管规则相同。安装版需用 ZIP。
- Windows 与 Android 安装版支持直接配对与双向同步。单文件版只手动交换，不扫描磁盘，不开放监听端口，也不会访问另一端正在使用的数据库。
- 单份文件上限 100 MB，每个备份包的副本总量上限 256 MB。较大的书架自动分包，须全部保存并逐一导入。实际可用容量还取决于设备内存与查看器存储配额。
- 支持 PDF 预览与文本层、现代 Word / Excel / PowerPoint 正文、常见文本和图片。PDF 索引最多处理前 80 页，完整版尝试识别其中最先遇到的两张无文字层页面。图片识别可能出错。Office 版式、旧二进制格式、CAD 和其他专业格式请导出后交给合适工具打开。

## 构建

开发者准备 Node.js 24 与 npm。首次安装依赖通常需要联网。源码已随附两份模型、插画、字体、示例和锁文件。

```sh
npm ci --ignore-scripts --no-fund --no-audit
npm test
npm run build
```

生成 `dist/TermKite.html`、`dist/TermKite-Lite.html` 和 `dist/NOTICES.txt`。不需要运行 Vite 服务、托管静态资源或调整浏览器的本地访问策略。构建时校验两份模型的 SHA-256。若替换 PDF.js 或 ONNX Runtime，请同步检查本地资源加载和许可，然后执行 [浏览器回归](TESTING.md)。

| 目录 | 内容 |
| --- | --- |
| `src/web/store.ts` | 本地读写、恢复打开记录与版本检查 |
| `src/web/history.ts`、`transfer.ts`、`archive.ts` | 与安装版互通的历史合并、备份、摘要和归档校验 |
| `src/web/embedded.ts`、`documents.ts`、`ocr.worker.ts` | 内嵌资源、PDF 及 Office 文本提取、WebAssembly 识别 |
| `src/web/carry.ts` | 小备份文字的往返与校验 |
| `build.mjs` | 组合单文件，去掉重复插画，生成内容安全策略和许可 |

## 许可与来源

项目自有代码按 [MIT](LICENSE) 许可提供。详见[第三方说明](public/notices/overview.txt)、[模型来源与许可](public/notices/RapidOCR-MODEL_LICENSES.md)、[插画与字体](插画与字体.md)。再分发时保留构建产生的第三方许可和原文件内的同一份声明。完整条文可从「设置与备份 → 隐私、许可与说明」离线查看。

该单文件发行单元不包含 Apple SDK、Windows 安装器、JDK 或 Android 应用。它们如需一起分发，应另附各自匹配的源码与声明。
