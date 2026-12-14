![One UI 9.0 for TB371FC · Android 17](assets/banner.svg)

# Lenovo Xiaoxin Pad Pro 12.7 (2023) · TB371FC

레노버 샤오신패드 프로 12.7 **2023년형**에 갤럭시 탭 S9+ (SM-X810) 기반 One UI 9.0을 이식한 비공식 커스텀 ROM입니다. 설치 방법과 변경 내용을 이곳에 정리했습니다. 업데이트 파일은 [별도 OTA 저장소](https://github.com/arkinu19/TB371FC-OneUI9-OTA)에서 배포합니다.

**[최신 OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest)** · [전체 패치노트](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases) · [English](#english)

## 어디서 시작하나요?

> [!WARNING]
> **TB371FC 전용입니다.** 화면 크기가 같아도 모델 번호가 다르면 설치하지 마세요. R5 전체 설치는 기기 데이터를 지우고 부트로더를 다시 잠그는 절차를 포함합니다. 설치 전에 중요한 파일을 다른 기기에 백업하세요. **OTA ZIP은 초기 설치용이 아닙니다.**

| 현재 상태 | 다음 단계 |
| :--- | :--- |
| 순정 ZUI에서 처음 설치 | Windows PC에서 **R5 전체 설치** → **R7 델타 적용** → 태블릿에서 OTA 업데이트 |
| R5 EDL Relock 설치 완료 | 이 버전 전용 **R5 → R7 델타**를 적용합니다. |
| R6 등 다른 구버전 | R5 전용 델타를 쓰지 마세요. 현재 설치본에 맞는 R7 설치 방법을 먼저 확인하세요. |
| 이 ROM의 R7 이상 | **설정 → 소프트웨어 업데이트**에서 공식 저장소를 선택하고 최신 누적 패치를 설치하세요. 중간 버전을 하나씩 설치할 필요가 없습니다. |
| KernelSU Next 커널 (OTG 수정) | One UI R7 / R8 EDL 설치 기기에서 **TB371FC Flash v0.3.11** 또는 [KernelSU Next OTG Fix #13 릴리스](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13)를 통해 데이터 유지 상태로 적용할 수 있습니다. |
| TB371FC Flash | [GitHub 동적 목록 버전](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/flash-v0.3.20-live-catalog) · [새 패키지 등록 방법](flasher/README.md) |
| One UI 순정 커널 복원 | KernelSU Next에서 원래 커널로 돌아갈 때 [순정 커널 복원 안내](docs/stock-kernel-restore/README.md)를 참고하세요. 전체 ROM 재설치가 아닙니다. |

<details>
<summary>R5 전체 설치본과 R7 델타를 가지고 있다면</summary>

1. 태블릿에서 USB 디버깅을 켜고 Windows PC에 연결합니다. 태블릿에 연결 승인 창이 뜨면 해당 PC를 확인하세요.
2. R5 폴더에서 `TB371FC_R5_Flasher.bat`을 실행합니다. Qualcomm 9008 드라이버가 없다면 도구 안의 설치 버튼을 사용하세요.
3. 기기가 ADB로 인식되고 백업이 끝났다면 R5 클린 설치를 진행합니다. 부트로더 잠금 상태에 따라 표시되는 안내를 끝까지 따르세요.
4. R5 EDL Relock 설치를 마친 뒤 델타 폴더의 `TB371FC_R5_to_R7_Delta_Update.bat`을 실행해 R7을 적용합니다.
5. R7 부팅 후 설정에서 최신 OTA를 확인합니다.

초기 설치 패키지는 이 저장소에서 배포하지 않습니다. 자세한 설치 조건은 각 패키지에 동봉된 안내서를 확인하세요.

</details>

## 태블릿에 맞춰 바꾼 부분

- **키보드와 DeX** · 레노버 정품 키보드의 트랙패드 제스처와 오른쪽 Alt 한영 전환을 지원하고, DeX에서 HDMI 오디오 장치를 인식하도록 수정했습니다.
- **스타일러스 펜** · 설정에서 펜 메뉴를 열 수 있습니다. One UI 메뉴와 ZUI 플로팅 메뉴를 선택하는 기능은 테스트 중입니다.
- **Smart View** · 화면을 다시 연결할 때 다른 기기 기록을 지우지 않고 문제가 생긴 기기만 다시 페어링할 수 있습니다.
- **OTA와 버그 리포트** · 설정에서 업데이트를 확인하고, 문의를 보낸 뒤 같은 화면에서 답변을 볼 수 있습니다. 앱과 패치노트는 한국어, 영어, 일본어, 중국어 간체·번체, 베트남어, 러시아어를 지원합니다.

## 업데이트 기록

| 버전 | 주요 변경 사항 |
| :--- | :--- |
| [R8.2 · v22](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22) | 앱에서 패치 상태 비교, 최대 3분간 문제 재현 기록, 진단 메뉴 개선 |
| [R8.1 · v21](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21) | 가로 화면의 서클 투 서치 터치 위치 수정, 실제 설치된 OTA 버전 표시 |
| [R8 · v20](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20) | 7개 언어 지원, Smart View 재페어링, 블루투스 오디오·원더랜드 배경화면·DeX HDMI 오디오 수정 |

<details>
<summary>R5부터 R7.6까지의 주요 작업</summary>

- **R5** · ZUI 16.0.474를 기반으로 Windows용 전체 설치 도구에 9008 드라이버와 부트로더 재잠금 절차를 통합했습니다.
- **R6 핫픽스** · 설정 앱에서 OTA를 사용할 수 있도록 통합하고 얼굴 인식과 재부팅 후 블루투스 페어링 유지를 개선했습니다.
- **R7** · R5에서 업데이트할 수 있는 델타 패치를 제공하고 exFAT SD 카드 인식과 DeX 가상 터치패드 동작을 수정했습니다.
- **R7.1–R7.3** · 정품 키보드 트랙패드와 한영 전환, 업데이트 저장소 선택, 재부팅 후 배경화면 복원을 개선했습니다.
- **R7.4–R7.6** · 버그 리포트에 1:1 답변과 펜 진단을 추가하고, 펜 완충 시 반복 연결 문제와 카메라 동영상 녹음을 개선했습니다.

</details>

## 문제가 생겼다면

**설정 → 소프트웨어 업데이트 → 버그 리포트**에서 설치 버전, 문제가 생긴 순서와 연결한 기기 모델을 알려 주세요.

- R8.2부터 앱에서 설치된 패치를 [버전별 비교 기준](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs)과 대조할 수 있습니다. 재현이 필요하면 **기기 진단**에서 최대 3분간 기록한 뒤 첨부할 수 있습니다. 진단 결과는 **전송**을 누르기 전에는 업로드되지 않습니다.
- 기존 문의에 답장할 때 **403** 오류가 나면 새 문의에 이전 문의 번호를 적어 보내 주세요. 개인 정보나 진단 파일은 공개 게시판에 올리지 마세요.

**확인 중인 문제** · 일부 TV에서 Smart View 연결이 끊기거나, 펜 모델에 따라 버튼과 충전 상태 표시가 동작하지 않을 수 있습니다. R8.2에는 이 문제를 해결하는 추가 패치가 포함되지 않았습니다. KernelSU 커널 사용 시 USB-C OTG 허브/HDMI가 동작하지 않던 문제는 [KernelSU Next OTG Fix (EDL #13)](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13) 커널 패치와 **TB371FC Flash v0.3.11**에서 수정되었습니다.

## English

Unofficial Android 17 / One UI 9.0 port for the **Lenovo Xiaoxin Pad Pro 12.7 (2023), TB371FC only**. This project is independent of Lenovo and Samsung.

- **First install:** Back up your data. The R5 clean install wipes the device and includes a bootloader relock step. Only the R5 EDL Relock build can use the R5 → R7 delta. An OTA ZIP alone cannot install this ROM on stock ZUI.
- **R7 or newer:** Open **Settings → Software update** and use the official channel for the [latest cumulative OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest).
- **KernelSU Next OTG Fix (EDL #13):** Fixes USB-C OTG host (`otg_state`) and VBUS regulator (`gpio_boost_en` fallback) on the KernelSU built-in kernel, available in [Release ksu-edl-otg-fix-13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/ksu-edl-otg-fix-13) and **TB371FC Flash v0.3.11**.
- **Support:** Use **Settings → Software update → Bug Report**. If a reply fails with HTTP 403, open a new report and include the previous ticket number. Keep diagnostic files out of public posts.
