# TB371FC Flash · GitHub 실시간 목록

v0.3.20부터 펌웨어 목록은 실행 파일에 내장하지 않습니다. 시작할 때와 **90초마다** 이 저장소의 공개 릴리스를 조회합니다. **새로고침** 버튼으로 즉시 다시 조회할 수 있습니다. GitHub API가 잠시 제한되면 마지막으로 확인한 목록을 유지합니다.

## R10 EDL 전체 설치

순정 ZUI에서 처음 설치하거나 새로 설치하려면 [R10 EDL 전체 설치](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10)를 선택하세요. 순정 최적화 커널 **OneUI9-Optimized**가 포함됩니다. 전체 설치는 내부 데이터를 지우므로 먼저 백업하세요. R7 이상을 사용 중이면 태블릿에서 [공식 R10 누적 OTA v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27)로 업데이트할 수 있습니다.

## 커널 EDL 4종

[Flash v1.1.0](https://github.com/arkinu19/TB371FC-Flash/releases/tag/v1.1.0)부터 [커널 EDL 릴리즈](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/kernel-edl-2)의 [4개 항목](kernel-edl-2/tb371fc-flash-v1.json)을 지원합니다. R9.3용은 **OneUI9-Original #1**과 **OneUI9-KSU-Original #13**입니다. R10용은 **OneUI9-Optimized #18**과 **OneUI9-KSU-Optimized #17**입니다.

커널은 [전용 변환 도구](https://github.com/arkinu19/TB371FC-Flash/tree/v1.1.0/kernel-edl)로 패키징하며 설치할 때는 승인된 Android USB 디버깅 연결과 일치하는 부팅 정보가 필요합니다. 수동 9008 진입은 지원하지 않습니다. 기존 v1.0.0은 새 프로필을 건너뜁니다.

표시 이름은 릴리즈 첨부파일 tb371fc-flash-v1.json의 title과 titles에서 관리합니다. kernel_index에는 원본 서명 목록의 줄바꿈을 보존합니다. 이 저장소의 flasher/kernel-edl-2 폴더에는 배포 시점 사본이 있습니다. 목록을 갱신할 때 릴리즈의 첨부파일도 갱신하세요.

## 새 패키지 올리기

1. 이 저장소의 `flasher/make-release-manifest.py`로 검증된 TB371FC EDL ZIP을 분할하세요. 이 스크립트는 업로드하거나 기기를 조작하지 않습니다.
2. 생성된 `tb371fc-flash-v1.json`과 `.zip.001`, `.zip.002` 등 모든 조각을 **같은 GitHub 릴리스**에 첨부하세요.
3. 파일이 모두 올라간 뒤 일반 릴리스로 게시하세요. 초안과 프리릴리스, 누락되거나 해시가 다른 파일은 플래싱 목록에 추가되지 않습니다.

예시 (이미 검증한 One UI 전체 설치 ZIP):

```text
python flasher/make-release-manifest.py example.zip --root example-build --kind oneui_full --title "One UI · 신규 버전" --out release-assets
```

**릴리스에 파일을 더 추가하는 경우:** 한 릴리스에는 `tb371fc-flash-v1.json`을 하나만 두고 `packages` 배열에 항목을 추가하세요. 기존 ZIP을 교체할 때는 헷갈리지 않도록 새 파일명을 사용하세요. `catalog-v1.json`은 이전 플래셔에서 쓰던 패키지의 로컬 검증/호환을 위한 목록입니다. 새 일반 릴리스마다 이 파일을 수정하거나 앱을 빌드할 필요는 없습니다.

**검증:** 이 저장소의 릴리스만 조회합니다. 목록 파일과 모든 조각의 GitHub SHA-256 및 크기가 일치해야 표시되며, 다운로드 후에도 SHA-256을 다시 확인합니다. ZIP 안에 들어 있던 Windows 프로그램과 USB 로더는 사용하지 않습니다. 앱과 함께 설치된 고정 해시의 도구만 실행합니다. 패키지 추가는 자동이지만 설치는 자동으로 하지 않습니다.

## English

The app refreshes this repository's public releases at startup and every 90 seconds. To add firmware without rebuilding the app, attach a **tb371fc-flash-v1.json** manifest and all split ZIP parts to the same published, non-prerelease GitHub release. Use the generator above and select the layout that matches the already validated TB371FC package. Changes appear after GitHub serves the published metadata; Refresh can be used immediately.

The [R10 EDL full installation](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10) includes the optimized stock **OneUI9-Optimized** kernel and erases internal storage. For an existing installation of R7 or later, use the [official R10 cumulative OTA v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27).
