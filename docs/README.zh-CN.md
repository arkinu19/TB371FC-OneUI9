[한국어](../README.md) · [English](README.en.md) · [日本語](README.ja.md) · **[简体中文](README.zh-CN.md)** · [繁體中文](README.zh-TW.md) · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![适用于 TB371FC 的 One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

这是 **TB371FC 专用**的非官方 Android 17 ROM，从三星 Galaxy Tab S9+ (SM-X810) 的 One UI 9.0 移植而来。联想和三星均未发布此固件。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [R9.3 完整安装文件](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/r9.3-edl-full) · [最新 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [完整更新日志](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **安装前请核对型号，并将数据备份到其他设备。** 即使屏幕尺寸相同，只要型号不是 TB371FC，就请勿安装。完整安装和恢复 ZUI 均会清除设备内部数据。更改引导加载程序的锁定状态时，也可能清除数据。

## 需要哪些文件？

| 当前状态 | 推荐方法 |
| --- | --- |
| 从原厂 ZUI 首次安装，或全新安装 | 在 Windows 上选择 **R9.3 完整安装**。可以直接安装，无需先装 R5 和 R7。 |
| 正在使用此 ROM 的 R7 或更高版本 | 在平板上打开**设置 → 软件更新**，从官方仓库安装最新的累积 OTA，无需依次安装中间版本。 |
| 正在使用 R5 或 R6 | 先应用与当前安装版本匹配的 R7 补丁，再使用 OTA。**R5 → R7 增量补丁仅适用于 R5 EDL Relock**。 如果 GitHub 上没有该补丁，请准备匹配的本地 ZIP 文件。 |
| 恢复联想原厂系统 | 选择 [ZUI 16.0.474 完整恢复](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)。设备内部数据将被清除。 |

## 在 Windows 上首次安装 R9.3

1. 阅读 [TB371FC Flash v1.0.0 使用指南](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.zh-CN.md)，将 **TB371FC-Flash-Windows-x64.zip** 完整解压到一个新文件夹。将 `tools` 和 `driver` 文件夹与可执行文件放在同一目录下。
2. 断开其他 Android 设备，运行 `TB371FC-Flash.exe`。如未安装 9008 驱动，请使用应用顶部的安装按钮。
3. 选择 **Flash → One UI 9.0 · R9.3 完整安装**，先下载并执行 SHA-256 验证。应用会下载并合并 6 个分卷。GitHub 上的 **Source code** 或 OTA ZIP 无法用于首次安装。
4. 确认目标设备并阅读数据清除提示后，按应用中的连接指引操作。手动进入 9008 模式时，应用无法自动核对型号。写入完成前请勿断开 USB 连接。
5. 启动后，进入**设置 → 软件更新**检查是否有新版本。

<details>
<summary>已有 R5 完整安装包和 R7 增量补丁</summary>

R5 完整安装会清除数据，并包含重新锁定引导加载程序的步骤。开启 USB 调试并授权电脑后，运行 R5 文件夹中的 `TB371FC_R5_Flasher.bat`，按随附说明操作。只有已完成 R5 EDL Relock 安装的设备才可运行 `TB371FC_R5_to_R7_Delta_Update.bat`。成功启动 R7 后，请在设置中检查 OTA 更新。

</details>

## 更换或恢复内核

- [KernelSU Next OTG Fix #13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13) 修复 USB-C 集线器和 HDMI 输出问题。发布说明中列出的支持版本为 **One UI R7 / R8 EDL**。应用到其他版本前请先确认兼容性。
- [恢复 One UI 原厂内核](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/stock-kernel-restore-v1) 可从 KernelSU Next 恢复到原来的 **#1 内核**。One UI 和用户数据均会保留。必须在 Android 中授权 USB 调试，且仅支持应用可以核对启动配置的 A 槽位。此功能不支持手动 9008 模式。

## R9.3 及更早的更新

| 版本 | 主要改动 |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | 改善 Smart View 连接兼容性。可在支持的显示设备上使用 1080p 60fps，也可在更新应用的菜单中选择 30fps。由于不支持 HDCP，受 DRM 保护的视频无法通过无线投屏播放。 |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | 在问题报告聊天中，可以查看对方请求的诊断项目，并允许或拒绝发送。 |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | 重启后保留 zRAM 设置，修复关闭 USB 调试时无法传输文件或照片的问题。 |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | 恢复电池用量显示，支持同时使用 Dolby Atmos 和三星均衡器，改善面部识别，支持在三星笔记中用触控笔按键切换橡皮擦（已用 BTP-131 验证）。 |

<details>
<summary>R5 至 R8.2 的主要改动</summary>

- **R5–R6** · 基于 ZUI 16.0.474 的安装工具，在设置应用中集成 OTA，改善面部识别和蓝牙配对状态的保留
- **R7–R7.6** · 支持 exFAT SD 卡、DeX 虚拟触摸板、原装键盘触控板和右 Alt 键切换韩语与英语，加入触控笔诊断，改善相机录制视频时的收音
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · 支持 7 种语言，修复 Smart View 重新配对、DeX HDMI 音频和横屏下即圈即搜触控位置的问题
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · 支持[比较补丁状态](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs)和记录最多 3 分钟的设备诊断日志

</details>

## 报告问题

请在**设置 → 软件更新 → 问题报告**中填写已安装的版本、复现步骤及所连接设备的型号。如果回复已有工单时遇到 403 错误，请新建工单，并注明原工单编号。请勿在公开论坛发布诊断文件或个人信息。

[刷机工具源代码](https://github.com/arkinu19/TB371FC-Flash) · [如何将固件加入列表](../flasher/README.md)
