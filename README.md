**[한국어](README.md)** · [English](docs/README.en.md) · [日本語](docs/README.ja.md) · [简体中文](docs/README.zh-CN.md) · [繁體中文](docs/README.zh-TW.md) · [Tiếng Việt](docs/README.vi.md) · [Русский](docs/README.ru.md)

![TB371FC용 One UI 9.0 · Android 17](assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

**TB371FC 전용** 비공식 Android 17 ROM입니다. 갤럭시 탭 S9+ (SM-X810)의 One UI 9.0을 이식했습니다. Lenovo와 Samsung이 배포하는 공식 펌웨어가 아닙니다.

**[Windows용 TB371FC Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [R9.3 전체 설치 파일](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/r9.3-edl-full) · [최신 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [전체 변경 기록](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **설치 전에 모델 번호를 확인하고 다른 기기에 백업하세요.** 화면 크기가 같아도 TB371FC가 아니면 설치하지 마세요. 전체 설치와 ZUI 복원은 내부 데이터를 지웁니다. 부트로더 잠금 상태를 바꿀 때도 데이터가 삭제될 수 있습니다.

## 어떤 파일이 필요한가요?

| 현재 상태 | 권장 방법 |
| --- | --- |
| 순정 ZUI에서 처음 설치하거나 새로 설치 | Windows에서 **R9.3 전체 설치**를 선택하세요. R5와 R7을 거치지 않아도 됩니다. |
| 이 ROM의 R7 이상 사용 중 | 태블릿에서 **설정 → 소프트웨어 업데이트**를 열고 공식 저장소에서 최신 누적 OTA를 설치하세요. 중간 버전을 순서대로 설치할 필요가 없습니다. |
| R5 또는 R6 사용 중 | 현재 설치본에 맞는 R7 패치를 적용한 뒤 OTA를 사용하세요. **R5 → R7 델타는 R5 EDL Relock 전용**입니다. GitHub에 해당 패치가 없으면 일치하는 로컬 ZIP이 필요합니다. |
| Lenovo 순정 OS로 복원 | [ZUI 16.0.474 전체 복원](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)을 선택하세요. 내부 데이터가 삭제됩니다. |

## Windows에서 R9.3 처음 설치하기

1. [TB371FC Flash v1.0.0 사용 안내](https://github.com/arkinu19/TB371FC-Flash/blob/main/README.md)를 확인하고 **TB371FC-Flash-Windows-x64.zip**을 새 폴더에 전부 풉니다. `tools`와 `driver` 폴더를 실행 파일 옆에 두세요.
2. 다른 Android 기기를 분리하고 `TB371FC-Flash.exe`를 실행합니다. 9008 드라이버가 없다면 앱 상단의 설치 버튼을 사용하세요.
3. **Flash → One UI 9.0 · R9.3 전체 설치**를 선택하고 먼저 다운로드와 SHA-256 검증을 실행합니다. 앱이 분할 파일 6개를 받아 합칩니다. GitHub의 **Source code**나 OTA ZIP으로는 처음 설치할 수 없습니다.
4. 대상 기기와 데이터 삭제 안내를 확인한 후 앱의 연결 안내를 따르세요. 수동 9008 모드에서는 모델을 자동 확인할 수 없습니다. 쓰기가 끝날 때까지 USB를 분리하지 마세요.
5. 부팅 후 **설정 → 소프트웨어 업데이트**에서 새 업데이트를 확인합니다.

<details>
<summary>기존 R5 전체 설치본과 R7 델타를 보유한 경우</summary>

R5 전체 설치는 데이터를 지우고 부트로더를 다시 잠그는 절차를 포함합니다. USB 디버깅을 켜고 PC를 승인한 뒤 R5 폴더의 `TB371FC_R5_Flasher.bat`과 동봉된 안내를 따르세요. R5 EDL Relock 설치가 완료된 기기에서만 `TB371FC_R5_to_R7_Delta_Update.bat`을 실행합니다. R7 부팅 후 설정에서 OTA를 확인하세요.

</details>

## 커널을 변경하거나 복원하려면

- [KernelSU Next OTG Fix #13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13)은 USB-C 허브와 HDMI 출력 문제를 수정합니다. 릴리스에 명시된 대상은 **One UI R7 / R8 EDL**입니다. 다른 버전에 적용하기 전에 호환성을 확인하세요.
- [One UI 순정 커널 복원](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/stock-kernel-restore-v1)은 KernelSU Next에서 원래 **#1 커널**로 돌아가는 기능입니다. One UI와 사용자 데이터는 유지됩니다. Android에서 USB 디버깅을 승인해야 하며, 앱이 부팅 구성을 확인할 수 있는 A 슬롯에서만 지원합니다. 수동 9008 모드는 지원하지 않습니다.

## R9.3 및 이전 업데이트

| 버전 | 주요 변경 사항 |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | Smart View 연결 호환성 개선. 지원 디스플레이에서 1080p 60fps를 사용하거나 업데이트 앱 메뉴에서 30fps를 선택할 수 있습니다. HDCP를 지원하지 않아 DRM 보호 영상은 무선 미러링으로 재생할 수 없습니다. |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | 버그 리포트 채팅에서 요청받은 진단 항목을 확인하고 전송을 허용하거나 거절할 수 있습니다. |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | 재부팅 후 zRAM 설정 유지, USB 디버깅을 껐을 때 파일·사진 전송 오류 수정 |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | 배터리 사용량 표시 복원, Dolby Atmos와 삼성 이퀄라이저 동시 지원, 얼굴 인식 개선, 삼성 노트 펜 버튼 지우개 지원(BTP-131에서 확인) |

<details>
<summary>R5부터 R8.2까지의 주요 변경 사항</summary>

- **R5–R6** · ZUI 16.0.474 기반 설치 도구, 설정 앱의 OTA 통합, 얼굴 인식과 블루투스 페어링 유지 개선
- **R7–R7.6** · exFAT SD 카드, DeX 가상 터치패드, 정품 키보드 트랙패드와 오른쪽 Alt 한영 전환, 펜 진단, 카메라 동영상 녹음 개선
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · 7개 언어 지원, Smart View 재페어링, DeX HDMI 오디오와 가로 화면 서클 투 서치 터치 위치 수정
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · [패치 상태 비교](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs)와 최대 3분간 기기 진단 기록 지원

</details>

## 문제 신고

**설정 → 소프트웨어 업데이트 → 버그 리포트**에 설치 버전, 재현 순서, 연결한 기기 모델을 적어 주세요. 기존 문의에 답장할 때 403 오류가 나면 이전 문의 번호를 포함해 새 문의를 작성하세요. 진단 파일이나 개인 정보는 공개 게시판에 올리지 마세요.

[플래셔 소스 코드](https://github.com/arkinu19/TB371FC-Flash) · [펌웨어 목록 등록 방법](flasher/README.md)
