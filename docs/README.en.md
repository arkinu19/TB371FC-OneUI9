[한국어](../README.md) · **[English](README.en.md)** · [日本語](README.ja.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![One UI 9.0 for TB371FC · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

This unofficial Android 17 ROM brings One UI 9.0 from the Galaxy Tab S9+ (SM-X810) to the **TB371FC only**. The project is independent of Lenovo and Samsung.

**[TB371FC Flash for Windows](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [TB371FC Flash v1.1.0 guide](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.en.md) · [Latest OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [OTA guide](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/docs/README.en.md) · [All release notes](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **Check the model number and back up your files to another device.** Even if the screen size matches, install this ROM only on a TB371FC. A full installation or restoring ZUI erases internal storage. Changing the bootloader lock state can also erase data.

## Which package do I need?

| Current setup | Recommended action |
| --- | --- |
| Stock ZUI or a fresh installation | Select [R10 EDL Full Install](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10) in TB371FC Flash for Windows. It includes the optimized stock kernel **OneUI9-Optimized**. A full installation erases internal storage. OTA updates require an existing installation. |
| Already using this ROM | See **How to update to R13, and EDL guide** below. |
| Returning to Lenovo’s original OS | Choose [ZUI 16.0.474 stock restore](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474). This erases internal storage. |

## How to update to R13, and EDL guide

[R13 OTA v36](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v36) · [Full patch notes](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/release-notes/R13/en.md)

- **On R12.2 you do not need a PC.** Install it from Software update → Check for updates.
- **On R12.1 or older, use a PC and follow these steps.** The user data area is not written.
  1. Run the latest [Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest) on a Windows PC.
  2. Choose the item that matches the last EDL you installed.
     - R9.3, R10, R10 Flash, R11.1, R11.3, R12, R12.2: [R13 EDL update](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13) under EDL updates. Your current kernel is kept.
     - R4.3, R5, R7: [R13 force update](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-force-r13-k64). Needs Flash 2.0.1 or later. The kernel is replaced with Nonroot v7 (#64) and root is removed.
  3. After the tablet starts, open Software update, choose to **download the latest version again** and install the R13 OTA once. Gallery Remaster, the charge limit and knock-on need this step.
  4. After the restart, wait for the ready notification, restart once more and check Device settings → Verify patches.
- **For a clean installation,** use the [R13 full installation](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13-full). It erases all data.
- **Back up important data first.** The EDL packages passed the PC checks but have not been installed on a real tablet yet.
- **After installing R13 EDL, the app cannot go back to R12.2 or older.** If you installed R13 from the app, you can still go back.

## R9.3 and earlier updates

| Version | Highlights |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | Improved Smart View compatibility. Use 1080p at 60fps with supported displays or select 30fps in the updater menu. Wireless mirroring cannot play DRM-protected video because HDCP is unavailable. |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | Review diagnostic requests in Bug Report chat and decide whether to share the requested data. |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | Keeps zRAM settings after reboot and fixes file and photo transfers with USB debugging off. |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | Restores battery usage history, supports Dolby Atmos alongside Samsung’s equalizer, improves face recognition and adds a pen button eraser in Samsung Notes (tested on BTP-131). |

<details>
<summary>Highlights from R5 through R8.2</summary>

- **R5–R6** · Installer based on ZUI 16.0.474, OTA in Settings, better face recognition and Bluetooth pairing retention.
- **R7–R7.6** · Improvements to exFAT SD cards, the DeX touchpad, the Lenovo keyboard trackpad, right Alt switching between Korean and English, pen diagnostics and video recording.
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · Seven languages, Smart View re-pairing, fixes for DeX HDMI audio and Circle to Search touch alignment in landscape.
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · [Patch status comparison](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs) and up to three minutes of device diagnostics.

</details>

## Report a problem

Open **Settings → Software update → Bug Report**. Include your installed version, steps to reproduce the problem and the model of any connected device. If a reply fails with error 403, open a new report and include the previous ticket number. Keep diagnostics and personal information out of public posts.

[Flasher source code](https://github.com/arkinu19/TB371FC-Flash) · [Publish a firmware package](../flasher/README.md)
