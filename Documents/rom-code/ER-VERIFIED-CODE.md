# 초기 ROM 패치의 실제 코드 발췌

**범위:** 초기 X810 포팅부터 R9.3까지. [ER 원장](../rom/patches/ER00.md) · [ROM 상위 목차](../02-ONEUI-ROM-FUNCTION-INVENTORY.md)

이 장에는 동작 설명을 재구성한 예시가 아니라, 프로젝트가 작성한 스크립트·패처·Java/C의 해당 줄과 로컬 QA 산출물의 텍스트를 싣는다. 출처 줄 번호는 발췌한 파일 그대로이며, SHA-256 접두는 발췌만이 아니라 원본 파일 또는 ZIP 안의 해당 텍스트 파일 기준이다. 아래 상대 경로는 근거의 위치를 식별하는 이름이지 이 ZIP에 모든 소스가 동봉됐다는 뜻이 아니다.

- ER 26개 중 17개에 실제 코드 22개 조각을 실었다. 서로 다른 원본 입력 16개에서 파일 해시와 줄 내용을 다시 맞췄다.
- zRAM은 보존된 두 빌드의 전후 **코드**를 나란히 낸다. R8.1 회전은 이전 블록 **부재**를 실제로 확인하고 추가된 코드만 낸다. 다른 경우는 실제 변경 코드 또는 그 변경을 가한 프로젝트 패처의 발췌이며, 없는 이전 파일을 가상으로 만들지 않았다.
- 코드가 없는 9개는 아래 각 절에 이유를 남겼다. 여기의 행 수를 적용 패치나 기기 검증 수로 세지 않는다.
- 이식자는 기본 기기·대상 커널·보존 설정·정상 경로를 먼저 확인한 뒤, 같은 증상과 출력이 일치하는지 검증해야 한다. 일부 조각은 빌드 전용이며, 전체 실행 스크립트나 바이너리 패치는 아니다.

**출처와 이용 범위:** 프로젝트 자체의 수정 범위만 인용한다. Samsung/Lenovo OEM 구현·바이너리, AOSP 본체 원문, 보호 절차, 비밀·개인 기록은 싣지 않는다. Android API 이름은 호출 대상을 식별하기 위한 것이며 AOSP 소스 재배포가 아니다. 개별 프로젝트 조각의 별도 라이선스 고지는 확인되지 않았다. 이 발췌는 제3자 코드의 라이선스를 변경하거나 다른 파일의 재배포를 허용하지 않는다.

## 기능별 코드

<a id="er01"></a>

### ER01. 도너 이미지 형식 전환

**자료 상태:** 코드 미수록. [ER01 상세](../rom/patches/ER01.md) · [B02](../rom/B02.md)

EXT4 후보 조립 기록은 있으나 지원하지 않는 도너 시스템의 원본과 완결된 제작 스크립트 쌍은 확보하지 못했다. 제한된 출력 스크립트 줄로 전체 형식 전환을 재구성하지 않았다.

<a id="er02"></a>

### ER02. 논리 파티션 배치의 중간 시험

**자료 상태:** 코드 미수록. [ER02 상세](../rom/patches/ER02.md) · [B03](../rom/B03.md)

당시 레이아웃 입력이 바뀐 것은 확인됐다. 이 부록에서는 부팅 정책과 섞인 전체 초기화 패처 및 이전 하위 구성에서 승인되지 않은 조각은 싣지 않는다. 단독 후보가 부팅 실패한 상태도 그대로다.

<a id="er03"></a>

### ER03. VNDK 30/33 동시 보존 검사

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER03 상세](../rom/patches/ER03.md) · [B04](../rom/B04.md)

초기 X810 본설치 후보의 프레임워크 manifest 검사·설치 입력이다. 수정 전 전체 OEM manifest는 인용하지 않는다. 바꾸고자 하는 목록의 두 값을 확인한 후에만 스테이징 이미지에 써서 대체한다.

**수정·패처의 실제 발췌:** `work/prepare_x810_audio_vintf.sh` 96–101줄 · SHA-256 `5a0ea338a3aa…`.

```python
manifest = system / "system_ext/etc/vintf/manifest.xml"
manifest_data = (evidence / "framework-system-ext.xml").read_bytes()
versions = {entry.text for entry in ElementTree.fromstring(manifest_data).findall("./vendor-ndk/version")}
if versions != {"30", "33"}:
    raise ValueError("The framework manifest does not retain both verified VNDK versions")
write_like(manifest, manifest_data, manifest)
```

<a id="er04"></a>

### ER04. 구형 커널에 맞는 네트워크 모듈 배치

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER04 상세](../rom/patches/ER04.md) · [B05](../rom/B05.md)

초기 X810 네트워크 시작 후보의 스테이징 코드다. 기존 네트워크 모듈 대신 호환 입력 바이트를 새 위치로 쓰고, 시작 프로그램과 초기화 설정을 같은 단위에서 처리한다. APEX나 시작 프로그램 OEM 본체, 기타 초기화 절차는 싣지 않는다. USB 관측은 전체 부팅 검증이 아니다.

**수정·패처의 실제 발췌:** `work/prepare_x810_bpf.sh` 53–55줄 · SHA-256 `c55ea6b5f1b0…`.

```python
old_apex.unlink()
apex_data = (assets / "com.android.tethering.apex").read_bytes()
new_apex.write_bytes(apex_data)
```

**수정·패처의 실제 발췌:** `work/prepare_x810_bpf.sh` 63–67줄 · SHA-256 `c55ea6b5f1b0…`.

```python
for rel, nm in (
    ("system/bin/bpfloader", "bpfloader"),
    ("system/etc/init/netbpfload.rc", "netbpfload.rc"),
):
    dst = mount_dir / rel
```

<a id="er05"></a>

### ER05. 제품 내부의 호환 이미지를 바꾸는 빌더

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER05 상세](../rom/patches/ER05.md) · [B09](../rom/B09.md)

초기 X810 후보. 구형 커널에서 읽히는 이전 대조 입력의 제품 모듈을 후보 위치에 넣는 프로젝트 스테이징 코드다. 이 조각이 모듈 자체를 변환하는 소스는 아니며, 이후 앱 등록에는 ER06이 별도로 필요했다. OEM 모듈 내용은 인용하지 않는다.

**수정·패처의 실제 발췌:** `work/prepare_x810_fullfix.sh` 50–52줄 · SHA-256 `dafa84d414ce…`.

```python
gms_data = (assets / "com.google.android.gmssystem.prodvic.apex").read_bytes()
gms.write_bytes(gms_data)
gms.chmod(st_gms.st_mode & 0o777)
```

<a id="er06"></a>

### ER06. 64비트 전용 실행과 선언의 일치

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER06 상세](../rom/patches/ER06.md) · [B09](../rom/B09.md)

초기 X810 통합 시험에서 혼합 런타임과 ABI 불일치를 분리했다. 아래는 새 후보에 실제 쓰는 속성 값 묶음이다. 32비트 앱·벤더 모듈이 필요한 다른 기기는 이 목록을 복사하면 안 된다. 이전 전체 OEM 설정은 인용하지 않는다.

**수정·패처의 실제 발췌:** `work/patch_x810_fullfix_inplace.sh` 52–60줄 · SHA-256 `15a5ad192c0b…`.

```python
overrides = {
    "ro.zygote": "zygote64",
    "ro.system.product.cpu.abilist": "arm64-v8a",
    "ro.system.product.cpu.abilist32": "",
    "ro.system.product.cpu.abilist64": "arm64-v8a",
    "ro.product.cpu.abilist": "arm64-v8a",
    "ro.product.cpu.abilist32": "",
    "ro.product.cpu.abilist64": "arm64-v8a",
}
```

<a id="er07"></a>

### ER07. 선택 진동 API의 대상 선택

**자료 상태:** 공개 가능한 실제 코드의 일부만. [ER07 상세](../rom/patches/ER07.md) · [B07](../rom/B07.md)

초기 X810 진동 호환 시험. 프로젝트 자체 패처에서 AidlHalWrapper의 지정 요청만 골라 기반 동작과 연결하는 부분이다. 원래 벤더 본체·바이너리 명령과 상세 연결 절차는 싣지 않는다. C++ 소스 전체 또는 설치 명령이라고 해석하면 안 된다.

**공개한 일부 발췌:** `work/prepare_x810_vibpatch.sh` 84–90줄 · SHA-256 `bbe6391c3628…`.

```python
for addr, size, name in funcs:
    if "14AidlHalWrapper" not in name:
        continue
    short = name.split("14AidlHalWrapper", 1)[1]
    if short not in targets:
        continue
    base_addr = base_map[short]
```

<a id="er08"></a>

### ER08. 선택 화질 서비스 대기를 즉시 조회로 바꾸는 지점

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER08 상세](../rom/patches/ER08.md) · [B08](../rom/B08.md)

초기 X810 화질 초기화 후보. 기대하던 기존 호출 인덱스인 waitForService만 확인하고 그 호출을 checkService로 대체한 프로젝트 패처다. 인덱스·오프셋은 이 특정 도너 빌드 전용이며 필수 서비스·다른 빌드에는 사용하지 않는다. 추후 전체 부팅 관측과 개별 화질 기능 결과는 별개다.

**수정·패처의 실제 발췌:** `work/prepare_x810_dqfix.sh` 59–63줄 · SHA-256 `38f5d9a95318…`.

```python
# Patch subdex (base=0x994f54) SemDisplayQualityAidlClient.<init> invoke-static waitForService (8667) -> checkService (8661)
patch_off = dex_start + 0x11eedba
old_midx = struct.unpack_from("<H", buf, patch_off)[0]
assert old_midx == 8667, f"Expected midx 8667 at 0x{patch_off:x}, got {old_midx}"
struct.pack_into("<H", buf, patch_off, 8661)
```

<a id="er09"></a>

### ER09. 초기 설정의 테더링 제공 패키지 복원

**자료 상태:** 코드 미수록. [ER09 상세](../rom/patches/ER09.md) · [B10](../rom/B10.md)

초기 기기에서 서비스 조회 성공과 설정 화면 진입을 확인했다. 독립적으로 보존된 원본/변경 패처가 없어 동작 설명만 유지한다.

<a id="er10"></a>

### ER10. 정적 오버레이 검색 위치 변경

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER10 상세](../rom/patches/ER10.md) · [B12](../rom/B12.md)

경량 V2에 실제 적용한 프로젝트 조립 코드와 리소스 매핑이다. 첫 조립 후보가 사용한 system/overlay 파일을 단계 이미지의 검색되는 시스템 확장 영역으로 옮기는 변경이다. 새 사용자 실제 기본값 및 별도 두 번째 부팅 결과와 연결된다. 전체 초기 구성은 재현 절차로 싣지 않는다.

**수정·패처의 실제 발췌:** `work/prepare_x810_compact_dsu.sh` 79–84줄 · SHA-256 `3f66bd18e9df…`.

```python
previous = system / "overlay" / overlay.name
if previous.is_file():
    previous.unlink()
overlay_dir = system / "system_ext/overlay"
if (overlay_dir / "config/config.xml").exists():
    raise ValueError("The system image already configures static overlays explicitly")
```

**수정·패처의 실제 발췌:** `work/x810-wifi-overlay/res/xml/overlays.xml` 1–4줄 · SHA-256 `d8971f7d65ce…`.

```xml
<overlay>
    <item target="bool/config_voice_capable" value="false" />
    <item target="array/config_defaultFirstUserRestrictions" value="@array/first_user_restrictions" />
</overlay>
```

<a id="er11"></a>

### ER11. 초기 노크온 드라이버 동기화와 화면 OFF 유예

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER11 상세](../rom/patches/ER11.md) · [U03](../rom/U03.md)

R4.3 작업 소스의 설정 적용 본체 발췌다. 대상 값을 쓰기 전 현재값과 비교하고 화면 꺼짐 중 켜기(1)만 유예한다. 초기 손 두드리기와 이후 086의 보류 수정은 서로 다른 시험이다. v1의 변경 전 Java는 확보되지 않아 후속 코드로 대신 만들지 않았다.

**수정·패처의 실제 발췌:** `work/knock-on/Tb371fcKnockOn.java` 51–63줄 · SHA-256 `d919e4b26d21…`.

```java
                    String desired = readSetting(user);
                    if (!desired.equals(readDriver())) {
                        if ("1".equals(desired) && powerManager != null && !powerManager.isInteractive()) {
                            Log.i(TAG, "Screen is off; deferring gesture_control=1 until SCREEN_ON");
                            return;
                        }
                        try (FileOutputStream output = new FileOutputStream(GESTURE_CONTROL)) {
                            output.write(desired.charAt(0));
                        }
                        if (!desired.equals(readDriver())) {
                            throw new IOException("Driver did not accept value " + desired);
                        }
                    }
```

<a id="er12"></a>

### ER12. 커버 상태 극성과 이벤트 전이 조건

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER12 상세](../rom/patches/ER12.md) · [U04](../rom/U04.md)

R4.3 커버 서비스에 해당하는 프로젝트 C 발췌다. 실제 장비에서 값이 0.5 미만이면 닫힌 쪽으로 본다. 초기 표본은 마지막 상태만 채우고 상태가 바뀐 경우에만 휴면·기상을 전달한다. 교정 전 동작은 당시 기록 근거이며 이전 C 파일 원문은 미확인이다.

**수정·패처의 실제 발췌:** `work/x810_cover_hall.c` 103–104줄 · SHA-256 `c28bd2f3cbe1…`.

```c
                float v = ev.data[0];
                int closed = (v < 0.5f) ? 1 : 0;
```

**수정·패처의 실제 발췌:** `work/x810_cover_hall.c` 112–117줄 · SHA-256 `c28bd2f3cbe1…`.

```c
                    if (last_state != -1 && closed != last_state) {
                        send_key(ufd, closed ? KEY_SLEEP : KEY_WAKEUP);
                        __android_log_print(ANDROID_LOG_INFO, TAG, "Sent %s",
                            closed ? "KEY_SLEEP" : "KEY_WAKEUP");
                    }
                    last_state = closed;
```

<a id="er13"></a>

### ER13. 초기 최고 갱신율 정책 변경

**자료 상태:** 코드 미수록. [ER13 상세](../rom/patches/ER13.md) · [U05](../rom/U05.md)

RefreshRateConfig와 기능 선언의 변경 및 R4.3 기록은 남지만 초기 독립 패처 또는 공개 가능한 전후 소스가 없다. 임의의 샘플 메서드를 당시 코드라고 넣지 않았다.

<a id="er14"></a>

### ER14. 정상 동작하지 않는 선택 작업의 기동 시점 조정

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER14 상세](../rom/patches/ER14.md) · [U14](../rom/U14.md)

초기 R4.3 이전 작업의 프로젝트 init 발췌다. 해당 보드에서 반복 실패한 것으로 나뉜 선택 서비스 세 항목만 보여 준다. 다른 기기의 실제 서비스 여부 또는 배터리 효과는 별도 검증이며, 공개용으로 로깅·다른 초기화 경로는 옮기지 않는다.

**수정·패처의 실제 발췌:** `work/xgsi-optimize.rc` 47–50줄 · SHA-256 `e19436322684…`.

```text
on property:sys.boot_completed=1
    stop ss_conn_daemon2_service
    stop hqkitservice
    stop loc_sys_service
```

<a id="er15"></a>

### ER15. 초기 Layered 복원 변경

**자료 상태:** 코드 미수록. [ER15 상세](../rom/patches/ER15.md) · [U08](../rom/U08.md)

현존 후보 산출물이 R7.5와 일치했지만 R7.3·R7.4와는 달랐다. 확인된 R7.3 코드 원문 없음. R7.6 패처를 초기 버전의 코드라고 재사용하지 않았다.

<a id="er16"></a>

### ER16. 그래픽 메타데이터에 맞춰 배경 엔진 고르기

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER16 상세](../rom/patches/ER16.md) · [U09](../rom/U09.md)

R7.6에서 프로젝트 패처가 새로 추가한 helper 부분이다. 원래 바인딩 함수 전체나 원래 OEM 메서드 본체를 복제하지 않는다. 처음에 기존 후보가 Layered인지, 이후 contentType이 graphical인지 확인하고 그때만 GraphicalWallpaperService를 선택한다. v15 정식 및 v16 로컬 패키지에서 대상 파일이 빌더 산출과 같았고 농구 테마 재부팅 시험을 확인했다.

**수정·패처의 실제 발췌:** `work/build_graphical_wallpaper_fix.py` 26–36줄 · SHA-256 `2c5b37a62f9f…`.

```smali
.method private static restoreGraphicalWallpaper(Lcom/android/server/wallpaper/WallpaperData;Landroid/content/ComponentName;)Landroid/content/ComponentName;
    .locals 2

    if-eqz p1, :keep
    invoke-virtual {p1}, Landroid/content/ComponentName;->getClassName()Ljava/lang/String;
    move-result-object v0
    const-string v1, "com.samsung.android.wallpaper.live.layered.LayeredWallpaperService"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :keep

```

**수정·패처의 실제 발췌:** `work/build_graphical_wallpaper_fix.py` 37–51줄 · SHA-256 `2c5b37a62f9f…`.

```smali
    iget-object v0, p0, Lcom/android/server/wallpaper/WallpaperData;->mSemWallpaperData:Lcom/samsung/android/server/wallpaper/SemWallpaperData;
    iget-object v0, v0, Lcom/samsung/android/server/wallpaper/SemWallpaperData;->mExternalParams:Landroid/os/Bundle;
    if-eqz v0, :keep
    const-string v1, "contentType"
    invoke-virtual {v0, v1}, Landroid/os/Bundle;->getString(Ljava/lang/String;)Ljava/lang/String;
    move-result-object v0
    const-string v1, "graphical"
    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :keep

    new-instance p1, Landroid/content/ComponentName;
    const-string v0, "com.samsung.android.wallpaper.live"
    const-string v1, "com.samsung.android.wallpaper.live.graphical.GraphicalWallpaperService"
    invoke-direct {p1, v0, v1}, Landroid/content/ComponentName;-><init>(Ljava/lang/String;Ljava/lang/String;)V
```

<a id="er17"></a>

### ER17. 원더랜드 별도 시험

**자료 상태:** 코드 미수록. [ER17 상세](../rom/patches/ER17.md) · [U10](../rom/U10.md)

당시 실기와 조건 기록만 남았다. 현재 R7.6 그래픽 패처는 원더랜드 실험의 원본 코드 또는 배포 근거가 아니다.

<a id="er18"></a>

### ER18. 실제 회전을 터치 방향 값에 연결

**자료 상태:** 변경 전 블록 부재 확인 + 변경 후 실제 발췌. [ER18 상세](../rom/patches/ER18.md) · [U11](../rom/U11.md)

R8 v20 복원용 로컬 QA 입력에는 추가 블록 표식이 없고 R8.1 v21 로컬 QA에는 표식 한 쌍과 실제 원본 프래그먼트가 있다. 아래는 추가된 사용자가 작성한 분기이며 없는 이전 분기를 만들어 싣지 않았다. v21~v26에서 해당 프래그먼트의 바이트 동일을 확인했다. 가로 실기와 세로 미검증은 기존 ER18과 같다.

- **변경 전 v20 복원 기준:** `work/r8-1-ota-qa/TB371FC_R8.1_to_R8_v20_2file_RESTORE_QA.zip!system/bin/xgsi-sec-touchpad`, SHA-256 `8ca9d822abf9…`; 블록 시작/종료 표식 각각 0/0개.
- **변경 후 v21:** `work/r8-1-ota-qa/TB371FC_OneUI9_R8.1_v21_LOCAL_QA.zip!system/bin/xgsi-sec-touchpad`, SHA-256 `d16e768d61ac…`; 블록 시작/종료 표식 각각 1/1개.

**변경 후 · R8.1 v21에 추가된 원 코드:** `work/r8-1-ota-qa/panel-rotation-fragment.sh` 113–119줄 · SHA-256 `c8213660fdaa…`.

```sh
                p_seen="$p_sample";p_count=1
            fi
            if [ "$p_count" -ge 2 ]; then
                p_rot="${p_sample%% *}"
                case "$p_rot" in 0|2) p_desired=0 ;; 1) p_desired=3 ;; 3) p_desired=1 ;; *) break ;; esac
                if ! p_set "$p_desired" "$p_rot"; then p_log 'Driver readback or ownership changed; stopping correction.'; break; fi
            fi
```

<a id="er19"></a>

### ER19. 부팅 시 zRAM 용량 후보 읽기

**자료 상태:** 실제 두 빌드 전후 코드. [ER19 상세](../rom/patches/ER19.md) · [U13](../rom/U13.md)

R9 v23과 R9.1 v24에 패키징된 실제 프로젝트 스크립트의 전후다. 새 로직은 세 곳을 우선순위대로 검사하고 4/6/8/12 외 값은 후보에서 제외한다. 표기 경로는 운영 인프라나 사용자 파일이 아니라 코드에 들어 있는 Android 앱의 일반 설정 경로다. v24는 빌더 입력과 같고 v25/v26에 승계됐다. 8 GiB 실기 확인은 모든 조합의 검증이 아니다.

**변경 전 · R9 v23:** `work/r9-v23-local-qa/TB371FC_OneUI9.0_R9_v23_LOCAL_QA.zip!system/bin/xgsi-zram12g.sh` 1–7줄 · SHA-256 `4af2a4a756ed…`.

```sh
#!/system/bin/sh
CFG="/data/media/0/OTA/zram_gb"
GB=""
if [ -r "$CFG" ]; then
    GB=$(tr -cd '0-9' < "$CFG")
fi
case "$GB" in
```

**변경 후 · R9.1 v24:** `work/ota-zram-fbe-fix/xgsi-zram12g.sh` 1–17줄 · SHA-256 `48ec7730e1f0…`.

```sh
#!/system/bin/sh
GB=""
for CFG in \
    "/data/user_de/0/com.wssyncmldm/files/zram_gb" \
    "<private-overlay-dir>/zram_gb" \
    "/data/media/0/OTA/zram_gb"; do
    if [ -r "$CFG" ]; then
        VAL=$(tr -cd '0-9' < "$CFG" 2>/dev/null)
        case "$VAL" in
            4|6|8|12)
                GB="$VAL"
                break
                ;;
        esac
    fi
done
case "$GB" in
```

> 공개본에서는 내부 오버레이 폴더 경로를 `<private-overlay-dir>`로 바꿨다. 이 한 곳은 원본 스크립트와 다르다.

위 변경 후 발췌는 빌더가 읽은 스크립트의 내용이며, v24 QA 패키지의 `system/bin/xgsi-zram12g.sh`와 **바이트 동일**하다. 그 패키지 파일 SHA-256 접두도 `48ec7730e1f0…`다.

<a id="er20"></a>

### ER20. 동일값 AND clean인 그래픽 필터만 조기 반환

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER20 상세](../rom/patches/ER20.md) · [U16](../rom/U16.md)

R9.3 q15 C의 프로젝트 Java 패처 발췌다. 기존 비교·dirty 검사와 특이 반환을 확인한 뒤 해당 분기만 새로운 반환 지점으로 바꾼다. 원래 벤더 코드 전체를 싣지 않는다. PC 49조건과 기기 호출·로그 관측은 따로다. R10 정식 또는 087과 동일 바이트를 입증하지 않는다.

**수정·패처의 실제 발췌:** `work/perf-r5-r93/q15/Transform.java` 77–90줄 · SHA-256 `6a708c064dd4…`.

```java
   }else if(filters.contains(t)&&sig.equals("setParam(ILjava/lang/Object;)Z")){
      // Only short-circuit the existing equal AND clean branch. Keep dirty,
      // NaN, invalid parameter, and new-shader paths unchanged.
      int count=0, res=t.endsWith("/CurveFilter;")?1:0;
      int out=c.size();x.addInstruction(new BuilderInstruction11x(RETURN,res));
      for(int i=3;i<out-3;i++)if(c.get(i).getOpcode()==IGET_BOOLEAN && c.get(i+1).getOpcode()==IF_EQZ &&
          ((ReferenceInstruction)c.get(i)).getReference().toString().equals(t+"->dirty:Z")){
         check(c.get(i-2).getOpcode()==CMPL_FLOAT && c.get(i-1).getOpcode()==IF_NEZ && c.get(i+1).getOpcode()==IF_EQZ);
         check(c.get(i+3).getOpcode()==IPUT_BOOLEAN && ((TwoRegisterInstruction)c.get(i+3)).getRegisterA()==res);
         check(((BuilderInstruction21t)c.get(i+1)).getTarget().getLocation().getIndex()==i+3);
         x.replaceInstruction(i+1,new BuilderInstruction21t(IF_EQZ,((OneRegisterInstruction)c.get(i+1)).getRegisterA(),x.newLabelForIndex(out)));
         count++;
      }
      check(count==(res==1?5:1));
```

<a id="er21"></a>

### ER21. 셰이더의 일시 래퍼 객체 없이 기존 본체 호출

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER21 상세](../rom/patches/ER21.md) · [U34](../rom/U34.md)

R9.3 q15 C의 ShaderAssembler.setParam 프로젝트 패처다. Optional·Consumer 단계만 건너뛰고 유효한 값일 때 기존 lambda 본체를 직접 사용한다. 087·R10 정식 적용 근거가 아니며 실기 효과를 별개로 분리하지 않았다.

**수정·패처의 실제 발췌:** `work/perf-r5-r93/q15/Transform.java` 70–76줄 · SHA-256 `6a708c064dd4…`.

```java
   }else if(t.equals(SH)&&sig.equals("setParam(ILjava/lang/Object;)V")){
      // Reuse the original lambda body without allocating Optional or a Consumer per parameter.
      int i=find(x,"Ljava/util/Optional;->ofNullable(Ljava/lang/Object;)Ljava/util/Optional;");
      check(nr==5 && c.get(i-1).getOpcode()==CHECK_CAST && c.get(c.size()-1).getOpcode()==RETURN_VOID);
      for(int j=c.size()-2;j>=i;j--) x.removeInstruction(j);
      x.addInstruction(i,call(INVOKE_DIRECT,SH,"lambda$setParam$0","V",List.of("I","Ljava/lang/Object;","Ljava/lang/Integer;"),2,3,4,0));
      x.addInstruction(i,new BuilderInstruction21t(IF_EQZ,0,x.newLabelForIndex(i+1)));
```

<a id="er22"></a>

### ER22. 그래픽 효과 빌드에서만 자동 진단 호출 제거

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER22 상세](../rom/patches/ER22.md) · [U34](../rom/U34.md)

R9.3 q15 C의 프로젝트 Java 패처. 반환 직전에 찾은 printParams 호출 자리만 건드리고 실제 RenderEffect 생성·반환과 명시적 진단 진입점은 유지한다. 수정 두 형태를 R10 배포 바이트로 등치하지 않는다.

**수정·패처의 실제 발췌:** `work/perf-r5-r93/q15/Transform.java` 65–69줄 · SHA-256 `6a708c064dd4…`.

```java
   }else if(t.equals(RF)&&(sig.equals("build()Landroid/graphics/RenderEffect;")||sig.equals("build(II)Landroid/graphics/RenderEffect;"))){
      // Preserve the actual shader and the explicit diagnostic API.
      int i=find(x,RF+"->printParams()V");
      check(c.get(i-1).getOpcode()==MOVE_RESULT_OBJECT && c.get(i+1).getOpcode()==RETURN_OBJECT);
      x.replaceInstruction(i,new BuilderInstruction10x(NOP));
```

<a id="er23"></a>

### ER23. 대조 시험과 기존 화면 기능

**자료 상태:** 코드 미수록. [ER23 상세](../rom/patches/ER23.md) · [B01](../rom/B01.md) · [B06](../rom/B06.md) · [U01](../rom/U01.md) · [U02](../rom/U02.md)

비슷한 크기 대조, USB 관측, 5×6 선택, 기존 빠른 설정 통합은 새 코드 변경이 아니므로 소스를 꾸며 넣지 않았다.

<a id="er24"></a>

### ER24. 초기 일반 변경의 원본 공백

**자료 상태:** 코드 미수록. [ER24 상세](../rom/patches/ER24.md) · [B11](../rom/B11.md) · [B13](../rom/B13.md) · [B14](../rom/B14.md) · [U15](../rom/U15.md)

개별 소스/전후가 남지 않은 초기 이력을 기록한다. 배포 또는 제보를 별도 코드를 대체하는 증거로 쓰지 않았다.

<a id="er25"></a>

### ER25. R7 그래픽 드라이버 후보

**자료 상태:** 코드 미수록. [ER25 상세](../rom/patches/ER25.md) · [U16](../rom/U16.md) · [U33](../rom/U33.md)

산출물 이름만 확인했으며 OEM 그래픽 모듈 원본/수정 코드·유효 라이선스·실기 확인은 확보하지 못했다.

<a id="er26"></a>

### ER26. 반복 중단을 내던 선택 앱의 조립 경로 분리

**자료 상태:** 실제 수정 코드 또는 프로젝트 패처 발췌. [ER26 상세](../rom/patches/ER26.md)

초기 X810 단계 이미지에서 단일 QCC 항목만 존재할 때 제외한 프로젝트 빌더 발췌다. 정상 데이터나 다른 앱을 대상으로 하지 않는다. 원래 코드 덩어리는 OEM 영역이라 인용하지 않는다. 수정 단위는 초기 기동 ANR 한정이며 최신 087에 그대로 적용됐다는 의미가 아니다.

**수정·패처의 실제 발췌:** `work/patch_x810_fullfix_inplace.sh` 28–32줄 · SHA-256 `15a5ad192c0b…`.

```python
# 1. Remove crashing/ANR QCC (/system/system_ext/app/QCC)
qcc = mount_dir / "system/system_ext/app/QCC"
if qcc.exists():
    shutil.rmtree(qcc)
    print("Removed system/system_ext/app/QCC", flush=True)
```

