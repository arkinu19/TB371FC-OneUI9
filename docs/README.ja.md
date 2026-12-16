[한국어](../README.md) · [English](README.en.md) · **[日本語](README.ja.md)** · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Tiếng Việt](README.vi.md) · [Русский](README.ru.md)

![TB371FC 向け One UI 9.0 · Android 17](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

**TB371FC 専用**の非公式 Android 17 ROM です。Galaxy Tab S9+ (SM-X810) の One UI 9.0 を移植しています。Lenovo や Samsung が配布する公式ファームウェアではありません。

**[Windows 版 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [TB371FC Flash v1.1.0 の使い方](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.ja.md) · [最新の OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [OTA の使い方](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/docs/README.ja.md) · [変更履歴](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **インストール前にモデル番号を確認し、別の機器にデータをバックアップしてください。** 画面サイズが同じでも、TB371FC 以外にはインストールしないでください。フルインストールと ZUI の復元では内部データが消去されます。ブートローダーのロック状態を変更する際にも、データが消去されることがあります。

## どのファイルが必要ですか？

| 現在の状態 | 推奨手順 |
| --- | --- |
| 純正 ZUI から初めてインストールする、またはクリーンインストールする | Windows 版 TB371FC Flash で [R10 EDL フルインストール](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10)を選択してください。純正カーネルを最適化した **OneUI9-Optimized** が含まれています。フルインストールすると内部ストレージのデータが消去されます。OTA は初回インストールには使用できません。 |
| この ROM の R7 以降を使用中 | タブレットの**設定 → ソフトウェア更新**を開き、公式リポジトリから[R10 の累積 OTA · v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27) をインストールしてください。途中のバージョンを順にインストールする必要はありません。 |
| R5 または R6 を使用中 | 現在のインストールに対応する R7 パッチを適用してから OTA を使用してください。**R5 → R7 デルタは R5 EDL Relock 専用**です。 GitHub に該当のパッチがない場合は、対応する ZIP を手元に用意してください。 |
| Lenovo 純正 OS に戻す | [ZUI 16.0.474 の完全復元](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)を選択してください。内部データが消去されます。 |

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
