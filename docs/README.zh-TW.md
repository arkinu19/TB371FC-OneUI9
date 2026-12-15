[한국어](../README.md) · [English](README.en.md) · [日本語](README.ja.md) · [简体中文](README.zh-CN.md) · **[繁體中文](README.zh-TW.md)** · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![適用於 TB371FC 的 One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

這是 **TB371FC 專用**的非官方 Android 17 ROM，移植自三星 Galaxy Tab S9+ (SM-X810) 的 One UI 9.0。Lenovo 與 Samsung 均未發布此韌體。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [R9.3 完整安裝檔](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/r9.3-edl-full) · [最新 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [完整更新記錄](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **安裝前請確認型號，並將資料備份到其他裝置。** 即使螢幕尺寸相同，只要型號不是 TB371FC，就請勿安裝。完整安裝與還原 ZUI 都會清除裝置內部資料。變更開機載入程式的鎖定狀態時，也可能清除資料。

## 需要哪些檔案？

| 目前狀態 | 建議做法 |
| --- | --- |
| 從原廠 ZUI 首次安裝，或全新安裝 | 在 Windows 上選擇 **R9.3 完整安裝**。可以直接安裝，無須先安裝 R5 和 R7。 |
| 正在使用此 ROM 的 R7 或更新版本 | 在平板上開啟**設定 → 軟體更新**，從官方儲存庫安裝最新的累積 OTA，無須依序安裝中間版本。 |
| 正在使用 R5 或 R6 | 先套用符合目前安裝版本的 R7 修補程式，再使用 OTA。**R5 → R7 差異修補程式僅適用於 R5 EDL Relock**。 如果 GitHub 上沒有該修補程式，請準備相符的本機 ZIP 檔。 |
| 還原 Lenovo 原廠系統 | 選擇 [ZUI 16.0.474 完整還原](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)。裝置內部資料將被清除。 |

## 在 Windows 上首次安裝 R9.3

1. 參閱 [TB371FC Flash v1.0.0 使用指南](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.zh-TW.md)，將 **TB371FC-Flash-Windows-x64.zip** 完整解壓縮到新的資料夾。請將 `tools` 和 `driver` 資料夾與執行檔放在同一層。
2. 中斷其他 Android 裝置的連線，執行 `TB371FC-Flash.exe`。若尚未安裝 9008 驅動程式，請使用應用程式上方的安裝按鈕。
3. 選擇 **Flash → One UI 9.0 · R9.3 完整安裝**，先下載並執行 SHA-256 驗證。應用程式會下載並合併 6 個分割檔。GitHub 上的 **Source code** 或 OTA ZIP 無法用於首次安裝。
4. 確認目標裝置並閱讀資料清除提示後，依照應用程式的連線指引操作。手動進入 9008 模式時，應用程式無法自動確認型號。寫入完成前請勿拔除 USB 線。
5. 開機後，前往**設定 → 軟體更新**檢查是否有更新。

<details>
<summary>已備有 R5 完整安裝套件與 R7 差異修補程式</summary>

R5 完整安裝會清除資料，並包含重新鎖定開機載入程式的步驟。啟用 USB 偵錯並授權電腦後，執行 R5 資料夾中的 `TB371FC_R5_Flasher.bat`，並依照隨附說明操作。只有已完成 R5 EDL Relock 安裝的裝置才能執行 `TB371FC_R5_to_R7_Delta_Update.bat`。R7 開機後，請在設定中檢查 OTA 更新。

</details>

## 更換或還原核心

- [KernelSU Next OTG Fix #13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13) 修正 USB-C 集線器與 HDMI 輸出問題。版本說明列出的適用版本為 **One UI R7 / R8 EDL**。套用到其他版本前請先確認相容性。
- [還原 One UI 原廠核心](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/stock-kernel-restore-v1) 可從 KernelSU Next 還原成原本的 **#1 核心**。One UI 與使用者資料均會保留。須在 Android 中授權 USB 偵錯，且僅支援應用程式可確認開機組態的 A 槽位。此功能不支援手動 9008 模式。

## R9.3 與先前的更新

| 版本 | 主要變更 |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | 改善 Smart View 連線相容性。可在支援的顯示裝置上使用 1080p 60fps，也可在更新應用程式的選單中選擇 30fps。由於不支援 HDCP，受 DRM 保護的影片無法透過無線鏡像播放。 |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | 在錯誤回報聊天室中，可查看對方要求的診斷項目，並允許或拒絕傳送。 |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | 重新開機後保留 zRAM 設定，修正停用 USB 偵錯時檔案與相片傳輸出錯的問題。 |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | 恢復電池用量顯示，支援同時使用 Dolby Atmos 與三星等化器，改善臉部辨識，支援在 Samsung Notes 中使用觸控筆按鈕切換橡皮擦（已用 BTP-131 驗證）。 |

<details>
<summary>R5 至 R8.2 的主要變更</summary>

- **R5–R6** · 以 ZUI 16.0.474 為基礎的安裝工具，在設定應用程式中整合 OTA，改善臉部辨識與藍牙配對狀態的保留
- **R7–R7.6** · 支援 exFAT SD 卡、DeX 虛擬觸控板、原廠鍵盤觸控板與右 Alt 鍵切換韓文及英文輸入，加入觸控筆診斷，改善相機錄影時的收音
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · 支援 7 種語言，修正 Smart View 重新配對、DeX HDMI 音訊，以及橫向畫面中「畫圈搜尋」的觸控位置
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · 支援[比較修補程式狀態](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs)，並可記錄最多 3 分鐘的裝置診斷資料

</details>

## 回報問題

請在**設定 → 軟體更新 → 錯誤回報**中填寫已安裝的版本、重現步驟，以及已連接的裝置型號。若回覆既有回報時出現 403 錯誤，請建立新的回報，並附上原回報編號。請勿在公開討論區張貼診斷檔案或個人資料。

[刷機工具原始碼](https://github.com/arkinu19/TB371FC-Flash) · [如何將韌體加入清單](../flasher/README.md)
