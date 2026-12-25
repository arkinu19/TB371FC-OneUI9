[한국어](../README.md) · [English](README.en.md) · [日本語](README.ja.md) · **[简体中文](README.zh-CN.md)** · [繁體中文](README.zh-TW.md) · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![适用于 TB371FC 的 One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

这是 **TB371FC 专用**的非官方 Android 17 ROM，从三星 Galaxy Tab S9+ (SM-X810) 的 One UI 9.0 移植而来。联想和三星均未发布此固件。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [TB371FC Flash v1.1.0 使用指南](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.zh-CN.md) · [最新 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [OTA 使用指南](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/docs/README.zh-CN.md) · [完整更新日志](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **安装前请核对型号，并将数据备份到其他设备。** 即使屏幕尺寸相同，只要型号不是 TB371FC，就请勿安装。完整安装和恢复 ZUI 均会清除设备内部数据。更改引导加载程序的锁定状态时，也可能清除数据。

## 需要哪些文件？

| 当前状态 | 推荐方法 |
| --- | --- |
| 从原厂 ZUI 首次安装，或全新安装 | 在 Windows 版 TB371FC Flash 中选择 [R10 EDL 完整安装](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10)。安装包内置原厂优化内核 **OneUI9-Optimized**。完整安装会清除内部存储中的数据。OTA 无法用于首次安装。 |
| 正在使用此 ROM | 请查看下方的“**R13 更新方法与 EDL 说明**”。 |
| 恢复联想原厂系统 | 选择 [ZUI 16.0.474 完整恢复](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)。设备内部数据将被清除。 |

## R13 更新方法与 EDL 说明

[R13 OTA v36](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v36) · [完整更新说明](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/release-notes/R13/zh-CN.md)

- **R12.2 无需使用电脑。** 请在 软件更新 → 检查更新 中直接安装。
- **R12.1 及更早版本，请在电脑上按以下步骤操作。** 不会写入用户数据区域。
  1. 在 Windows 电脑上运行最新版 [Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)。
  2. 根据最后一次安装的 EDL 选择对应项目。
     - R9.3、R10、R10 Flash、R11.1、R11.3、R12、R12.2：EDL 刷机更新中的 [R13 EDL 更新](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13)，当前内核会保留。
     - R4.3、R5、R7：[R13 强制更新](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-force-r13-k64)，需要 Flash 2.0.1 或更高版本。内核将替换为非 Root v7（#64），并解除 Root。
  3. 开机后，在软件更新中选择**重新下载最新版本**，安装一次 R13 OTA。图库重制、充电限制和敲击唤醒需要此步骤。
  4. 重启后，等出现准备完成通知再重启一次，然后查看 设备设置 → 补丁验证。
- **如需全新安装，** 请使用 [R13 完整安装](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13-full)，所有数据都会被清除。
- **请先备份重要数据。** EDL 安装包已通过电脑端检查，但尚未在真机上测试安装。
- **安装 R13 EDL 后，无法通过应用返回 R12.2 或更早版本。** 如果是通过应用安装的 R13，则可以返回。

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
