[한국어](../README.md) · [English](README.en.md) · **[日本語](README.ja.md)** · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![TB371FC 向け One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

**TB371FC 専用**の非公式 Android 17 ROM です。Galaxy Tab S9+ (SM-X810) の One UI 9.0 を移植しています。Lenovo や Samsung が配布する公式ファームウェアではありません。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [R9.3 フルインストール用ファイル](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/r9.3-edl-full) · [最新の OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [変更履歴](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **インストール前にモデル番号を確認し、別の機器にデータをバックアップしてください。** 画面サイズが同じでも、TB371FC 以外にはインストールしないでください。フルインストールと ZUI の復元では内部データが消去されます。ブートローダーのロック状態を変更する際にも、データが消去されることがあります。

## どのファイルが必要ですか？

| 現在の状態 | 推奨手順 |
| --- | --- |
| 純正 ZUI から初めてインストールする、またはクリーンインストールする | Windows で **R9.3 フルインストール**を選択してください。R5 と R7 を経由する必要はありません。 |
| この ROM の R7 以降を使用中 | タブレットの**設定 → ソフトウェア更新**を開き、公式リポジトリから最新の累積 OTA をインストールしてください。途中のバージョンを順にインストールする必要はありません。 |
| R5 または R6 を使用中 | 現在のインストールに対応する R7 パッチを適用してから OTA を使用してください。**R5 → R7 デルタは R5 EDL Relock 専用**です。 GitHub に該当のパッチがない場合は、対応する ZIP を手元に用意してください。 |
| Lenovo 純正 OS に戻す | [ZUI 16.0.474 の完全復元](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)を選択してください。内部データが消去されます。 |

## Windows で R9.3 を初めてインストールする

1. [TB371FC Flash v1.0.0 の使い方](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.ja.md)を確認し、**TB371FC-Flash-Windows-x64.zip** の中身をすべて新しいフォルダーに展開します。`tools` と `driver` の各フォルダーは実行ファイルと同じ場所に置いてください。
2. ほかの Android 機器を取り外し、`TB371FC-Flash.exe` を起動します。9008 ドライバーがなければ、アプリ上部のインストールボタンを使ってください。
3. **Flash → One UI 9.0 · R9.3 フルインストール**を選択し、先にダウンロードと SHA-256 検証を実行します。アプリが分割ファイル 6 個をダウンロードして結合します。GitHub の **Source code** や OTA ZIP は初回インストールには使用できません。
4. 対象機器とデータ消去の案内を確認してから、アプリの接続手順に従ってください。手動 9008 モードではモデルを自動確認できません。書き込みが完了するまで USB を抜かないでください。
5. 起動後、**設定 → ソフトウェア更新**で新しい更新がないか確認します。

<details>
<summary>以前の R5 フルインストール用ファイルと R7 デルタが手元にある場合</summary>

R5 のフルインストールには、データの消去とブートローダーの再ロックが含まれます。USB デバッグを有効にして PC を許可し、R5 フォルダーにある `TB371FC_R5_Flasher.bat` と同梱の案内に従ってください。`TB371FC_R5_to_R7_Delta_Update.bat` は R5 EDL Relock のインストールが完了した機器でのみ実行してください。R7 の起動後、設定で OTA を確認してください。

</details>

## カーネルを変更または復元する

- [KernelSU Next OTG Fix #13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13) は USB-C ハブと HDMI 出力の問題を修正します。リリースに記載されている対象は **One UI R7 / R8 EDL** です。ほかのバージョンに適用する前に互換性を確認してください。
- [One UI 純正カーネルの復元](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/stock-kernel-restore-v1)では、KernelSU Next から元の **#1 カーネル**に戻せます。One UI とユーザーデータは保持されます。Android で USB デバッグを許可する必要があります。アプリがブート構成を確認できるスロット A のみ対応します。手動 9008 モードには対応しません。

## R9.3 と以前のアップデート

| バージョン | 主な変更点 |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | Smart View の接続互換性を改善しました。対応ディスプレイで 1080p 60fps を使用でき、更新アプリのメニューで 30fps を選択できます。HDCP に対応していないため、DRM で保護された動画はワイヤレスミラーリングで再生できません。 |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | バグレポートのチャットで要求された診断項目を確認し、送信の許可または拒否を選べます。 |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | 再起動後も zRAM の設定を保持。USB デバッグをオフにしたときのファイルと写真の転送エラーを修正。 |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | バッテリー使用量の表示を復元。Dolby Atmos と Samsung のイコライザーの併用に対応。顔認証を改善。Samsung Notes でペンボタンによる消しゴム操作に対応（BTP-131 で確認）。 |

<details>
<summary>R5 から R8.2 までの主な変更点</summary>

- **R5–R6** · ZUI 16.0.474 ベースのインストールツールを導入し、OTA を設定アプリに統合。顔認証と Bluetooth ペアリングの保持を改善
- **R7–R7.6** · exFAT 形式の SD カード、DeX の仮想タッチパッド、純正キーボードのトラックパッドと右 Alt キーによる韓国語・英語の切り替えに対応。ペン診断を追加し、動画撮影時の録音を改善
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · 7 言語に対応、Smart View の再ペアリングに対応、DeX の HDMI 音声と横画面での「かこって検索」のタッチ位置を修正
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · [パッチ適用状況の比較](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs)と最大 3 分間の機器診断ログの記録に対応

</details>

## 問題を報告する

**設定 → ソフトウェア更新 → バグレポート**に、インストール済みのバージョン、再現手順、接続した機器のモデルを記載してください。既存の問い合わせに返信する際に 403 エラーが出る場合は、以前の問い合わせ番号を添えて新しい問い合わせを作成してください。診断ファイルや個人情報は公開掲示板に投稿しないでください。

[フラッシャーのソースコード](https://github.com/arkinu19/TB371FC-Flash) · [ファームウェア一覧への登録方法](../flasher/README.md)
