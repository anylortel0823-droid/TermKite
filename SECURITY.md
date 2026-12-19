# 安全说明与私下报告

当前测试对象为 `1.1.0-beta.2`、Windows 兼容修复 `fix.1` 及单文件版 `1.1.0-portable.1`。历史 Shelf 试用包只作迁移参考。本项目目前没有独立安全审计、长期支持承诺或漏洞奖励计划。

## 发现问题时

如果仓库已开启 GitHub 私密漏洞报告，请从仓库 **Security → Report a vulnerability** 发送最小复现步骤。请写明版本、设备类型、触发条件、影响范围及是否可用虚构资料复现。不要提交签名私钥、口令、真实文档、完整数据库、配对码或带身份信息的日志。

若没有私密入口，请仅在公开渠道请求建立私下联系，不要公开技术细节。尚未公开的本地试用版可直接向提供安装包的人反馈。一般界面和使用体验问题可以使用普通 Issue。

If private reporting is enabled, choose **Security → Report a vulnerability**. Otherwise request a private channel without posting sensitive details. Never include personal documents or secrets.

## 使用边界

- 在可信设备之间配对，确认屏幕上的 8 位码。电脑仅在等待配对或已有配对时接收连接。网络发现使用 UDP 48637，传输使用 TCP 48637。发生异常先取消配对。
- Windows 可能显示 OpenJDK 防火墙提示。核对程序路径属于 TermKite 安装目录，只按需允许可信专用网络。无需开放公用网络、设置路由器端口转发或关闭防火墙。参考[微软防火墙说明](https://support.microsoft.com/zh-cn/windows/risks-of-allowing-apps-through-windows-firewall-654559af-3f54-3dcf-349f-71ccd90bcc5c)。
- 传输使用 TLS，配对包含 J-PAKE、证书摘要绑定与会话验证。项目自有协议的实现细节与限制见[技术设计](docs/技术设计与上游.md)。只信任经过核对的对端，传输加密不能保护已被控制的设备。
- 仅导入可信文件和备份。内容指纹用于检出差异和损坏，不验证作者身份或文件是否安全。不要用外部编辑器执行来历不明的宏或脚本。
- 安装器未签 Windows Authenticode。下载后请在可信发布渠道核对摘要。Android 更新须保持签名连续。备份、导出和配对材料需像原件一样保护。更多内容见[隐私说明](PRIVACY.md)。

单文件版包含可执行脚本。请从可信渠道取文件，核对发行摘要。查看器可能共享网站数据或清除本地存储，不能假定不同文件之间一定隔离。若报告查看器问题，请注明软件名、系统版本及可否使用匿名样例复现。

## 维护者

修复涉及数据格式、同步、外发或恢复时，新增回归测试，并在副本库上验证迁移和回滚边界。不要公开能够定位真实用户的数据。发布前核对依赖、模型校验值、授权范围、签名隔离和第三方许可。
