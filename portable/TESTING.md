# 单文件版复测

2026-12-18 · Windows 11 x64 · Chrome 159.0.8154.112 与 Playwright WebKit 26.0。浏览器由 Playwright Core 1.56.1 驱动，使用独立资料目录和虚构样例。未使用 Apple SDK、iPhone 模拟器或 Apple 硬件。

## 两个版本可能读到同一个库

实测在 Windows 的 Chrome 159 和 Playwright WebKit 26.0 中，用同一浏览器资料先在轻量版加入六门课，再打开完整版，读到了同一批 16 份资料。换一个 HTML 文件不能保证得到空库。其他设备也可能逐文件隔离，不应依赖切换程序来迁移书架。在已有资料时，先导出可用备份。测试恢复请选择独立的空白浏览器资料。

## 本地复现

完成 README 中的构建。浏览器测试额外需要匹配版本的 WebKit 测试内核与桌面 Chrome。安装内核通常需要联网。Windows 默认查找常见的 Chrome / Edge 安装位置，其他路径用 TERMKITE_BROWSER 指向可运行的 Chromium 系浏览器文件。也可只测试其中一个内核。

```sh
npx playwright-core install webkit
npm run test:browser -- webkit
npm run test:browser -- chromium
```

测试通过 file URL 直接启动，测试输出留在被忽略的 test-output 目录。Chrome 设置为脱机，WebKit 直接打开文件，未启动站点或拦截文件加载。两者均监测页面 HTTP 和 HTTPS 请求。不能据此推断第三方查看器自身的联网策略。若更换内嵌资源、升级 PDF.js 或修改打包配置，请复查 test/offline.cjs 中的资源数与安全策略。

| 验证内容 | 结果 |
| --- | --- |
| 两种构建与资源哈希 | 完整版 191 项，轻量版 187 项，脚本内容符合页面的 CSP。此处数量含内嵌文件，不含普通 CSS 内联项 |
| 相同样例重复导入 | 六门课 16 份和作业样例 15 份无重复新增 |
| 上传控件与全文搜索 | 从磁盘实际选取测试 PDF、PNG、DOCX、XLSX，搜索“改做”只命中截图，PDF 可显示 |
| 提交 | Word 导出前后 SHA-256 一致，导出日历具备提醒，已交记录与选中稿一致 |
| 持久化 | 关闭整个测试浏览器后重新启动，16 份副本校验全部通过，“双声部合排”的勾选进度为 2 / 3 |
| 降级 | 拦截 IndexedDB 和 localStorage 模拟受限工具。显示暂存提示，小备份文字恢复 16 份，截短内容被拒绝。未测试第三方查看器中的系统剪贴板权限 |
| 备份 | 将一条文字通知加入六门课的书架，导出 ZIP 后在独立上下文恢复，再次导入无重复 |
| 资料安全 | 选择性交接、双向不同修改保留、分包乱序恢复、损坏的归档拒绝、路径和摘要校验通过 |
| 界面 | 320×568 至 1512×982 共 9 种视口，首页、书架、搜索、夜读搜索无横向溢出。模拟 Meta K 快捷键通过 |

## Windows 离线互传测试

额外需要匹配的已安装 Windows 1.1.0-beta.2.fix.1、Python 3.11+。使用上述浏览器流程产生的文件。仅在自己的可信安装包上运行。Windows 适配器启动安装版的 Java 核心，使用隔离资料库和仅回环的测试配置。通过标准输入输出驱动，未打开用户已有的数据库。

```sh
python test/windows_exchange.py "<安装目录>" test-output/webkit-selected.shelf.zip selected
python test/windows_exchange.py "<安装目录>" test-output/webkit-from-browser.shelf.zip portable
node test/return.cjs webkit "<上一步打印的 from-windows.shelf.zip 绝对路径>"
```

把命令中的 webkit 统一换成 chromium 可以验证另一内核。两个内核的选择性交接包都只含 4 份目标文件，Windows 重复恢复后仍为 4 份，提交稿和已交标记一致。完整包包含新通知共 17 份，Windows 增加备注和标签再导出，单文件版在空库中恢复两次仍为 17 份，搜索“录音笔”可以找到新备注。

## 仍需真实设备

- Mac 在 Finder 中解压并尝试普通窗口 Safari 和 Chrome。逐项验证拖放、重开、离线阅读、中文查图、下载、⌘ K 和从备份恢复。
- iPhone 在真实的 QQ 或网盘客户端保存 ZIP。用「文件」解压，记录实际查看器名称、版本和是否拦截脚本或要求购买。先用轻量版验证导入、真退出、飞行模式重开、备份落地与恢复，再用完整版验证大文件和识别。不要用敏感资料做首次试验。
- 测得某个查看器能渲染页面，只能证明它能启动。必须单独确认持久存储、文件选取、Blob 下载、分享与本地处理的内存限制。
