[한국어](../README.md) · [English](README.en.md) · [日本語](README.ja.md) · [简体中文](README.zh-CN.md) · **[繁體中文](README.zh-TW.md)** · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![適用於 TB371FC 的 One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

這是 **TB371FC 專用**的非官方 Android 17 ROM，移植自三星 Galaxy Tab S9+ (SM-X810) 的 One UI 9.0。Lenovo 與 Samsung 均未發布此韌體。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [TB371FC Flash v1.1.0 使用指南](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.zh-TW.md) · [最新 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [OTA 使用指南](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/docs/README.zh-TW.md) · [完整更新記錄](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **安裝前請確認型號，並將資料備份到其他裝置。** 即使螢幕尺寸相同，只要型號不是 TB371FC，就請勿安裝。完整安裝與還原 ZUI 都會清除裝置內部資料。變更開機載入程式的鎖定狀態時，也可能清除資料。

## 需要哪些檔案？

| 目前狀態 | 建議做法 |
| --- | --- |
| 從原廠 ZUI 首次安裝，或全新安裝 | 在 Windows 版 TB371FC Flash 中選擇 [R10 EDL 完整安裝](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10)。安裝套件內建原廠最佳化核心 **OneUI9-Optimized**。完整安裝會清除內部儲存空間的資料。OTA 無法用於首次安裝。 |
| 正在使用此 ROM | 請查看下方的「**R13 更新方法與 EDL 說明**」。 |
| 還原 Lenovo 原廠系統 | 選擇 [ZUI 16.0.474 完整還原](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)。裝置內部資料將被清除。 |

## R13 更新方法與 EDL 說明

[R13 OTA v36](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v36) · [完整更新說明](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/release-notes/R13/zh-TW.md)

- **R12.2 不需要使用電腦。** 請在 軟體更新 → 檢查更新 中直接安裝。
- **R12.1 及更早版本，請在電腦上依下列步驟操作。** 不會寫入使用者資料區域。
  1. 在 Windows 電腦上執行最新版 [Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)。
  2. 根據最後一次安裝的 EDL 選擇對應項目。
     - R9.3、R10、R10 Flash、R11.1、R11.3、R12、R12.2：EDL 刷機更新中的 [R13 EDL 更新](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13)，目前的核心會保留。
     - R4.3、R5、R7：[R13 強制更新](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-force-r13-k64)，需要 Flash 2.0.1 或更新版本。核心將替換為非 Root v7（#64），並解除 Root。
  3. 開機後，在軟體更新中選擇**重新下載最新版本**，安裝一次 R13 OTA。圖片庫重製、充電限制和敲擊喚醒需要此步驟。
  4. 重新啟動後，等出現準備完成通知再重新啟動一次，然後查看 裝置設定 → 修補驗證。
- **如需全新安裝，** 請使用 [R13 完整安裝](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13-full)，所有資料都會被清除。
- **請先備份重要資料。** EDL 安裝套件已通過電腦端檢查，但尚未在實機上測試安裝。
- **安裝 R13 EDL 後，無法透過應用程式返回 R12.2 或更早版本。** 如果是透過應用程式安裝的 R13，則可以返回。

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
