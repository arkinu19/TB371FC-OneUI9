**[한국어](README.md)** · [English](docs/README.en.md) · [日本語](docs/README.ja.md) · [简体中文](docs/README.zh-CN.md) · [繁體中文](docs/README.zh-TW.md) · [Tiếng Việt](docs/README.vi.md) · [Русский](docs/README.ru.md)

![TB371FC용 One UI 9.0 · Android 17](assets/banner.svg)

# One UI 9.0 for Lenovo TB371FC

**Lenovo Xiaoxin Pad Pro 12.7 (2023) · Android 17**  
갤럭시 탭 S9+ (SM-X810)의 One UI 9.0을 TB371FC로 이식한 비공식 ROM입니다. Lenovo·Samsung의 공식 펌웨어가 아닙니다.

<p align="center">
  <a href="#설치와-복원"><strong>설치와 복원</strong></a> ·
  <a href="#r12-주요-변경"><strong>R12 주요 변경</strong></a> ·
  <a href="#문제-신고"><strong>문제 신고</strong></a> ·
  <a href="#프로젝트-후원"><strong>프로젝트 후원</strong></a>
</p>

| 최신 OTA | Windows 플래셔 |
| --- | --- |
| **[R12 · v32 · 빌드 078](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v32)** · [최신 OTA 보기](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) | **[TB371FC Flash v1.5.1](https://github.com/arkinu19/TB371FC-Flash/releases/tag/v1.5.1)** · [최신 Windows용 다운로드](https://github.com/arkinu19/TB371FC-Flash/releases/latest) |

[Flash 사용 안내](https://github.com/arkinu19/TB371FC-Flash/blob/main/README.md) · [OTA 사용 안내](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/README.md) · [전체 변경 기록](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **설치 전에 모델 번호를 확인하고 다른 기기에 백업하세요.** 화면 크기가 같아도 TB371FC가 아니면 설치하지 마세요. 전체 설치와 ZUI 복원은 내부 데이터를 지웁니다. 부트로더 잠금 상태를 바꿀 때도 데이터가 삭제될 수 있습니다.

## 설치와 복원

| 현재 상태 | 선택할 설치 파일 |
| --- | --- |
| **순정 ZUI에서 처음 설치하거나 새로 설치** | Windows용 TB371FC Flash에서 [R10 EDL 전체 설치](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10)를 선택하세요. 순정 최적화 커널 **OneUI9-Optimized**가 포함됩니다. 내부 데이터가 삭제되며, OTA ZIP은 첫 설치용이 아닙니다. |
| **R5 또는 R6 사용 중** | 현재 설치본에 맞는 R7 패치부터 적용하세요. **R5 → R7 델타는 R5 EDL Relock 전용**입니다. GitHub에 해당 패치가 없으면 현재 설치본과 일치하는 로컬 ZIP이 필요합니다. |
| **R7 이상이며 R10보다 낮은 버전 사용 중** | **설정 → 소프트웨어 업데이트**에서 공식 저장소의 [R10 누적 OTA · v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27)를 선택하세요. R10까지의 중간 버전을 각각 설치할 필요는 없습니다. 그 이후에는 기기에 표시되는 호환 업데이트를 확인하세요. |
| **R11.3 → R12 일반 업데이트** | **설정 → 소프트웨어 업데이트**에서 [R12 OTA · v32](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v32)를 설치하세요. 현재 커널을 유지합니다. |
| **R11.3 업데이트 후 커널 문제로 OTA 불가** | 기기의 **마지막 EDL 설치 기반**이 지원되는지 확인한 뒤 Windows Flash의 **업데이트 EDL 플래싱**에서 [R12 EDL Delta · 빌드 078](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r12)를 선택하세요. 전체 재설치가 아니며, 이 패키지 자체는 현재 커널을 유지합니다. |
| **Lenovo 순정 OS로 복원** | [ZUI 16.0.474 전체 복원](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474)을 선택하세요. 내부 데이터가 삭제됩니다. |

> [!IMPORTANT]
> R12 EDL Delta의 지원 기준은 마지막 EDL 설치 기반입니다: **R10 정식, R10 Flash, R11.1, R11.3 일반, R11.3 WQDB**. 이미 R12 EDL을 적용한 기기에 다시 덮어쓰지 마세요. R12 EDL 릴리스 안내에 사용된 Flash는 [v1.4.2](https://github.com/arkinu19/TB371FC-Flash/releases/tag/v1.4.2)이며, 위 다운로드에 표시된 최신 플래셔 버전과는 구분됩니다. GitHub의 **Source code** 압축 파일은 설치용이 아닙니다.

## R12 주요 변경

- **화면과 빠른 설정**: 들어서 화면 켜기, 지원 RGB 센서에서 자동 색상 조정, 최대 144Hz 가변 옵션.
- **입력과 기기 설정**: 포고 키보드 분리 뒤 화면 키보드가 나오지 않던 문제 수정, 펜 도우미 1.46 접근성 안내, 메모리 압축 옵션 추가.
- **업데이트와 진단**: 커널·부팅 기반 표기 개선, 업데이트 파일 재검증, 버그 리포트의 파일 전달과 부팅 오류 요약 지원.

[📋 R12 전체 패치노트](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v32)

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

## 프로젝트 후원

One UI 9 이식 및 유지보수를 응원하고 싶다면 후원할 수 있습니다. 설치 안내와 배포 파일은 위 다운로드 링크에서 확인할 수 있습니다.

<p align="center">
  <a href="https://www.buymeacoffee.com/arkinu19">
    <img src="https://img.buymeacoffee.com/button-api/?text=Buy%20me%20a%20coffee&amp;emoji=%E2%98%95&amp;slug=arkinu19&amp;button_colour=5F7FFF&amp;font_colour=ffffff&amp;font_family=Lato&amp;outline_colour=000000&amp;coffee_colour=FFDD00" alt="Buy me a coffee — arkinu19 후원" width="205" />
  </a>
</p>

[이미지가 표시되지 않으면 후원 페이지 열기](https://www.buymeacoffee.com/arkinu19)
