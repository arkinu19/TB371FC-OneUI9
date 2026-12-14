# TB371FC · One UI 순정 커널 복원

KernelSU Next를 적용했던 **TB371FC One UI 9** 기기에서 원래 **#1 커널**을 복원합니다. 전체 ROM을 설치하거나 ZUI로 돌아가는 기능이 아닙니다.

1. [GitHub 릴리스](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/stock-kernel-restore-v1)에서 **TB371FC Flash v0.3.19**를 내려받아 풀어 주세요.
2. Android로 부팅한 태블릿을 USB로 연결하고 USB 디버깅을 승인하세요.
3. GitHub 목록에서 **One UI 9.0 · 순정 커널 복원**을 선택해 다운로드·검증한 뒤 시작하세요.

OTA 버전 번호를 검사하지 않습니다. 원래 커널은 같은 파일을 사용하되, 부팅 검증 정보에 맞는 vbmeta를 자동 선택합니다. 인식하지 못한 기기·부팅 구성, B 슬롯 또는 수동 9008 모드에서는 쓰지 않습니다.

boot_a와 vbmeta_a만 교체합니다. 데이터 초기화, 부트로더 재잠금, 슬롯 전환은 하지 않습니다. KernelSU Manager 및 모듈 파일은 삭제하지 않습니다. 중요한 데이터는 백업하세요.

PC: 순정 이미지 일치, ZIP, Rust 테스트 39개 및 800×424 UI 확인. 실기기 플래싱은 미검증입니다. SHA-256은 [manifest.json](manifest.json)에 있습니다.

## English

Restores the original #1 kernel on TB371FC One UI after KernelSU Next. Boot Android, authorize USB debugging, and choose **One UI 9.0 · Restore stock kernel** in TB371FC Flash v0.3.19. The tool selects the matching boot verification image without relying on the displayed OTA version. Only slot A with a recognized boot chain is supported. No wipe or relock; not a return to ZUI. PC checks passed; flashing on hardware has not been tested.
