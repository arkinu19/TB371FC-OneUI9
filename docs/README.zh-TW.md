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
| 正在使用此 ROM 的 R7 或更新版本 | 在平板上開啟**設定 → 軟體更新**，從官方儲存庫安裝[R10 累積 OTA · v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27)，無須依序安裝中間版本。 |
| 正在使用 R5 或 R6 | 先套用符合目前安裝版本的 R7 修補程式，再使用 OTA。**R5 → R7 差異修補程式僅適用於 R5 EDL Relock**。 如果 GitHub 上沒有該修補程式，請準備相符的本機 ZIP 檔。 |
| 還原 Lenovo 原廠系統 | 選擇 [ZUI 16.0.474 完整還原](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)。裝置內部資料將被清除。 |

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
