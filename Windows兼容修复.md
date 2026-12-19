# Windows 1.1.0-beta.2.fix.1

这个本地兼容性补丁配合 TermKite 网页与 iOS 试用工程。原有书架格式和网络同步协议不变。导入备份时，已存在且大小和 SHA-256 均匹配的资料继续使用原副本。这样，Windows 正在为 PDF 建索引或其他读者仍打开文件时，重复导入不需要替换这份文件。大小相同、内容已损坏的文件仍会用通过备份校验的副本修复。

补丁只交付 Windows 更新包。Windows 界面仍显示 1.1.0-beta.2，安装器标明 fix.1。安装前先独立保存完整备份并退出已打开的 Windows 客户端。Android 发行包维持原版。

源码在原始 1.1.0-beta.2 发布源包上改动。按原 README 准备依赖后，使用 python build/build.py deps ui windows installer 构建，使用 python test/run.py BackupTest 复测。Windows 安装器未做 Authenticode 签名。具体附件见[本次预览说明](docs/releases/首次公开预览.md)。
