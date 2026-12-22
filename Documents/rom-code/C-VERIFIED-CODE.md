# 카메라·미디어·통신: 실제 수정 코드

[ROM 기능 목차로 돌아가기](../02-ONEUI-ROM-FUNCTION-INVENTORY.md) · [코드·산출물 대조](../rom/patches/C-SOURCE-AUDIT.md)

Windows 프로젝트의 수정 파일에서 옮긴 **실제 코드 16개 발췌, 200줄**이다. 13개 소스 파일을 지문과 줄 번호로 대조했다. 독립 발췌가 있는 기능 ID는 **15개**이고, 나머지 **29개**는 원문이 없는 이유 또는 다른 분과에 귀속한 이유를 아래에 표시했다. C23에는 별도 구현 발췌가 없고 C22의 관련 브리지 코드만 참고한다. 발췌는 문맥 설명이며 단독 실행 가능한 전체 파일이 아니다.

**코드 출처와 공개 범위:** 파일별 상대 경로·심볼·실제 줄 범위·SHA-256 접두를 적었다. 포팅 전용 프로젝트 Java/C++ 헬퍼, 정책 편집 스크립트 또는 자체 변경 diff에 한정했다. 이 발췌에는 별도 SPDX/라이선스가 선언됐다고 확인한 파일이 없다. 이 문서는 검토용이며 별도 라이선스를 부여하지 않는다. 저장소에 공개할 때는 권리자가 원본과 적용 라이선스를 대조한다. 제조사 독점 바이너리·디컴파일 본문, 보호 처리, 서명 자료는 포함하지 않았다.

**반영 기준:** R12.1 기준판은 `087`이다. 소스 존재, 후보 ZIP 포함, PC 확인, 실제 동작, 정식 출시를 구분한다. 후속 `089`의 동일 바이트는 087 설치 또는 출시 근거가 아니다. 최초 수정 전 원문을 확보하지 못한 경우, 이전 동작은 확인 근거로만 설명하고 전후 코드로 꾸며내지 않았다.

## 실제 발췌 목차

[C07](#c07) · [C09](#c09) · [C10](#c10) · [C12](#c12) · [C18](#c18) · [C19](#c19) · [C20](#c20) · [C22](#c22) · [C26](#c26) · [C27](#c27) · [C29](#c29) · [C30](#c30) · [C35](#c35) · [C37](#c37) · [C38](#c38)

## c07

[C07 기능 문서](../rom/C07.md)

- **버전·상태:** R8 v20의 legacy 오디오 HAL 재시작 대응. 아래는 프로젝트 작성 세션 호출 분기다.
- **이전 → 수정 및 근거:** 기존 연결 실패 시 모든 재생 오류를 재시도하는 방식이 아니다. 실제 대상이 사망한 반환일 때만 오래된 Provider를 비우고 재획득해 시작을 한 번 반복한다. 두 번째도 사망이면 캐시를 비운다. 이전 배포의 정확한 본문 짝은 미수록.
- **검증·이식 경계:** 당시 세션 큐와 켜짐이 돌아온 기록. 같은 조건에서 잡음은 남아 음질 복원으로 보지 않는다. 이식할 때 서비스 사망·일반 오류·재획득 실패는 별도 비교한다.

보존 원본 `work/xgsi-bt-audio-session-recovery.h` 27–43줄, `startWithProviderRecovery`, SHA-256 `469960aacca1b6e5…`.

```cpp
template <typename Provider, typename Status, typename Reopen, typename Start>
Status startWithProviderRecovery(Provider& provider, Status deadObject,
                                 Status unavailable, Reopen reopen, Start start) {
    if (!provider) provider = reopen();
    if (!provider) return unavailable;

    auto result = start(provider);
    if (result != deadObject) return result;

    provider = Provider{};
    provider = reopen();
    if (!provider) return deadObject;

    result = start(provider);
    if (result == deadObject) provider = Provider{};
    return result;
}
```

## c09

[C09 기능 문서](../rom/C09.md)

- **버전·상태:** R8 v20의 선택한 수신기 대상 재페어링. 아래는 실제 그룹을 고르는 부분만이다.
- **이전 → 수정 및 근거:** 기존 배포의 전 원문은 미확인. 정확히 한 그룹만 찾고, 로컬이 소유한 그룹·중복·불명·잘못된 ID이면 대상을 반환하지 않는다. 실제 연결 또는 사용자 동의는 이 함수가 수행하지 않는다.
- **검증·이식 경계:** 일부 TV의 연결 문제 배포 및 비교 기록. 선택 그룹 전 단계와 실제 화면은 별개이며 모든 수신기·087 재검증 없음.

보존 원본 `work/smartview-h264-r76/re-pair-button/source/RePairGate.java` 22–35줄, `onlyTargetGroup`, SHA-256 `414198b861d5248e…`.

```java
    public static int onlyTargetGroup(List<Group> groups, String chosen) {
        String wanted=normalize(chosen);
        if (groups == null || wanted == null) return -1;
        int found=-1;
        for (Group group : groups) {
            if (group == null || !wanted.equals(normalize(group.owner))) continue;
            if (group.localGo || group.id < 0 || found != -1) return -1;
            found=group.id;
        }
        if (found < 0) return -1;
        int duplicates=0;
        for (Group group : groups) if (group != null && group.id == found) duplicates++;
        return duplicates==1 ? found : -1;
    }
```

## c10

[C10 기능 문서](../rom/C10.md)

- **버전·상태:** R11 일반 화면 전송 후보. 경로명은 작업 이름이지 R10 배포 증거가 아니다.
- **이전 → 수정 및 근거:** 이전 원문 짝 미확인. 기존 자동 6/9초를 보존하고, 정규 십진 `6`–`30`만 수동으로 받아 기존 타이머에 전달했다. `0`, 선행 0, 비숫자, 범위 밖은 모두 자동이다.
- **검증·이식 경계:** 설정·지연 반환의 PC/당시 태블릿 기록. TV 첫 프레임, FPS, 소리, 087/후속 배포는 미확인. 새 기기는 정상 PLAY 발신·도착·첫 화면을 구분한다.

보존 원본 `work/r10-1-smartview-play/native/PlayWaitPolicy.h` 10–28줄, `ParsePlayWaitSeconds / SessionPlayDelay::delay_us`, SHA-256 `d9e6bd788b26b2f6…`.

```cpp
// 0 means Auto. Reject non-canonical decimal values instead of silently clamping.
constexpr std::int32_t ParsePlayWaitSeconds(std::string_view v) noexcept {
    if (v.empty() || v.size() > 2 || v.front() == '0') return 0;
    std::int32_t n = 0;
    for (const char c : v) {
        if (c < '0' || c > '9') return 0;
        n = n * 10 + (c - '0');
    }
    return n >= 6 && n <= 30 ? n : 0;
}

class SessionPlayDelay final {
public:
    explicit constexpr SessionPlayDelay(std::int32_t requestedSeconds) noexcept
        : seconds_(requestedSeconds >= 6 && requestedSeconds <= 30 ?
                   requestedSeconds : 0) {}

    [[nodiscard]] constexpr std::int64_t delay_us(bool originalAltNineSeconds) const noexcept {
        return kUsPerSecond * (seconds_ != 0 ? seconds_ : originalAltNineSeconds ? 9 : 6);
```

## c12

[C12 기능 문서](../rom/C12.md)

- **버전·상태:** R7.6 v17–19 후보 → R8 v20의 일반 외부 오디오 정책·상태 경로.
- **이전 → 수정 및 근거:** 이전 본문 없음. 코드가 상태 변경의 로깅과 별개로 수집 상태를 기존 라우터에 전달한다. 상태 읽기나 호출이 실패할 때 기존 경로를 바꾸지 않는다. 영상 연결만으로 오디오 연결을 선언하지 않는다.
- **검증·이식 경계:** R8 ZIP 및 078·085·087 구성물 식별. 외부 재생·분리 후 복귀 실기 미확인. 보드별 오디오 이벤트 이름/포트 선언은 각 순정에서 확인한다.

보존 원본 `work/dmee-hdmi-audio-qa/dp-bridge/src/com/android/server/Tb371fcDpAudioObserver.java` 137–145줄, `sampleFromKernel`, SHA-256 `526727966d7e45c9…`.

```java
            Signal state = signal(states);
            if (state != lastSignal) {
                lastSignal = state;
                Slog.i(TAG, "Qualcomm display-audio state=" + state);
            }
            route.update(state);
        } catch (RuntimeException | LinkageError ex) {
            Slog.w(TAG, "DP audio notification not applied; existing routing preserved", ex);
        }
```

## c18

[C18 기능 문서](../rom/C18.md)

- **버전·상태:** 초기 DSU의 Lenovo primary 오디오 정책 비교 조합.
- **이전 → 수정 및 근거:** 이전 도너 파일 원문 미수록. 해당 두 mixPort가 모두 있는지 검증하고, 그 포트를 연결하는 source만 지운다. source가 남으면 라우트를 보존한다.
- **검증·이식 경계:** 로컬 PCM과 당시 재생 관찰. 모든 경로 또는 배터리 개선이 아니며 타 기기에서 두 출력 모드를 일괄 제거하지 않는다.

보존 원본 `work/x810-live-check/limit_audio_policy_routes.py` 17–36줄, `module-scope primary/routing edit`, SHA-256 `ca001b3752b79615…`.

```python
ports = primary.find("mixPorts")
excluded = {"deep_buffer", "compressed_offload"}
removed = set()
for port in ports.findall("mixPort"):
    name = port.get("name")
    if name in excluded:
        ports.remove(port)
        removed.add(name)
if removed != excluded:
    raise ValueError("The known Lenovo media output ports are missing")

routes = primary.find("routes")
for route in routes.findall("route"):
    original = route.get("sources", "").split(",")
    sources = [source for source in original if source.strip() not in excluded]
    if sources != original:
        if sources:
            route.set("sources", ",".join(sources))
        else:
            routes.remove(route)
```

## c19

[C19 기능 문서](../rom/C19.md)

- **버전·상태:** 초기 R2/R3 기능 근거와, 코드가 실제 남은 R4.3 브리지 v3.1은 별개.
- **이전 → 수정 및 근거:** 초기 R2/R3과 동일한 파일 본문은 확인되지 않았다. 이 후속의 원문은 PCM 준비→방향 변경 확인→성공 확인 뒤에만 상태 저장 순서다. 하드웨어 레지스터나 슬롯 맵은 싣지 않는다.
- **검증·이식 경계:** 초기 가로 정·역 스테레오 실기. 예제 120/200ms가 다른 보드의 기본값이라는 근거는 없다. 대체 보드에서 채널/스피커 위치를 따로 검사한다.

보존 원본 `work/x810-live-check/X810AudioRotationBridge.java` 61–79줄, `main: playing branch`, SHA-256 `f4abbda705b517c8…`.

```java
        int lastRotation = -1;
        boolean wasRunning = false;
        int idleTicks = 0;
        while (!Thread.currentThread().isInterrupted()) {
            boolean running = isSpeakerPlaybackRunning();
            if (running) {
                idleTicks = 0;
                int rotation = (Integer) getRotation.invoke(window);
                if (rotation >= 0 && rotation <= 3 && (!wasRunning || rotation != lastRotation)) {
                    if (!wasRunning) {
                        Thread.sleep(120);
                    }
                    if (applyFourSpeakerStereo(rotation)) {
                        lastRotation = rotation;
                        wasRunning = true;
                        System.out.println("Applied TB371FC 4-speaker stereo v3.1 for rotation=" + (rotation * 90));
                    }
                }
                Thread.sleep(200);
```

## c20

[C20 기능 문서](../rom/C20.md)

- **버전·상태:** R4.3 네 스피커 브리지 v3.1.
- **이전 → 수정 및 근거:** 이전 v3.0 원문 짝 미확인. 재생 중간과 달리 유휴 상태를 나눠 인터랙티브/유휴 시간에 맞춰 읽기를 늦춘다. 아래 코드의 시간은 TB371FC 구현값이다.
- **검증·이식 경계:** 소스·동봉 기록은 있으나 비교 소비전력이나 새 기기의 응답 지연 실기 미확인. 누락 없이 다시 재생할 때 복귀를 먼저 확인한다.

보존 원본 `work/x810-live-check/X810AudioRotationBridge.java` 80–99줄, `main: idle branch`, SHA-256 `f4abbda705b517c8…`.

```java
            } else {
                wasRunning = false;
                lastRotation = -1;
                if (idleTicks < 20) {
                    idleTicks++;
                }
                boolean interactive = true;
                if (power != null && isInteractive != null) {
                    try {
                        interactive = (Boolean) isInteractive.invoke(power);
                    } catch (Throwable ignored) {
                    }
                }
                if (!interactive) {
                    Thread.sleep(2000);
                } else if (idleTicks >= 15) {
                    Thread.sleep(500);
                } else {
                    Thread.sleep(200);
                }
```

## c22

[C22 기능 문서](../rom/C22.md)

- **버전·상태:** R9/R9.1 Dolby와 SoundAlive 사용자 설정 연결. 아래는 프로젝트가 작성한 브리지의 값 분기만이며 Dolby 엔진 코드가 아니다.
- **이전 → 수정 및 근거:** 이전 엔진/설정 서비스 원문 없음. 누락 또는 잘못된 출력군은 기본으로 반환하고 0–3 프리셋만 활성으로 읽는다. 같은 정상 효과를 재적용하지 않는 가드가 이어진다.
- **검증·이식 경계:** 과거 청감 일부와 078/085/087 브리지 표식. 전 출력 실기·외부 효과 지원을 증명하지 않는다. 후속 089의 관련 JAR 바이트 동일은 별개다.

보존 원본 `work/dolby-local-qa/XgsiDolbyBridge.java` 158–166줄, `parseDolbyState`, SHA-256 `5541cc8b3fa52c3b…`.

```java
        Integer rawIdx = ints.get("SA_CURRENT_PATH_INDEX");
        int pathIdx = (rawIdx != null && rawIdx >= 0 && rawIdx < PATH_PREFIXES.length) ? rawIdx : 0;
        String key = PATH_PREFIXES[pathIdx] + "SA_GLOBAL_EFFECT_DOLBY";
        Integer rawVal = ints.get(key);
        if (rawVal != null && rawVal >= 0 && rawVal <= 3) {
            return new int[]{1, rawVal, pathIdx};
        }
        return new int[]{0, 5, pathIdx};
    }
```

보존 원본 `work/dolby-local-qa/XgsiDolbyBridge.java` 168–176줄, `applyState: guard`, SHA-256 `5541cc8b3fa52c3b…`.

```java
    private static boolean applyState(boolean enabled, int profile, int pathIdx, boolean retryIfUnready) {
        synchronized (LOCK) {
            if (!enabled && sEffect == null && !sAppliedEnabled) {
                sAppliedProfile = 5;
                return true;
            }
            if (enabled == sAppliedEnabled && (!enabled || profile == sAppliedProfile) && (!enabled || isEffectHealthyLocked())) {
                return true;
            }
```

## c26

[C26 기능 문서](../rom/C26.md)

- **버전·상태:** 초기 카메라 포팅·R4.3 기준. 보존한 `prepare` 후반 원문.
- **이전 → 수정 및 근거:** 이전 Samsung 앱/프레임워크 원문 미수록. 앞부분에서 대상 보드·앱, 일반 모드, 네 출력으로 제한한다. 이 부분은 화면 및 촬영 크기 YUV 두 개가 맞을 때 화면 크기 쪽의 보조 YUV만 실제 목록에서 뺀다. 기본 화면과 JPEG, 촬영 YUV를 남긴다.
- **검증·이식 경계:** 초기 일반 미리보기와 후면 저장 실기, 078/085/087 후속 식별. 새 HAL이 같은 세 출력 조합을 수용하는지 별도 확인한다.

보존 원본 `work/camera-stream-probe/Tb371fcCameraRelay.java` 92–115줄, `prepare`, SHA-256 `6e03ee59fa149a71…`.

```java
            if (screen == null || jpeg == null || yuv.size() != 2) return outputs;
            Size previewSize = screen.getConfiguredSize();
            Size photoSize = jpeg.getConfiguredSize();
            if (previewSize.equals(photoSize)) return outputs;
            OutputConfiguration preview = null;
            boolean stillYuv = false;
            for (OutputConfiguration output : yuv) {
                Size size = output.getConfiguredSize();
                if (previewSize.equals(size)) preview = output;
                else if (photoSize.equals(size)) stillYuv = true;
                else return outputs;
            }
            if (preview == null || !stillYuv) return outputs;

            Relay relay = active.get(device);
            if (relay == null || relay.screen != screen.getSurface()
                    || relay.callback != preview.getSurface()) {
                relay = new Relay(screen, preview.getSurface(), previewSize);
            }
            pending.put(device, relay);
            List<OutputConfiguration> physical = new ArrayList<>(outputs);
            physical.remove(preview);
            Log.i(TAG, "Using native preview " + previewSize + " photo=" + photoSize);
            return physical;
```

## c27

[C27 기능 문서](../rom/C27.md)

- **버전·상태:** 초기/R2–R3 전면 사진 경로. 크롭 보조 변경과 실제 저장 경로 전체는 별개.
- **이전 → 수정 및 근거:** 원본 앱 소스 없음. 대상과 키가 같고 정확히 관찰한 사각형일 때만 센서 실영역으로 정상화한다. 아래 수치는 TB371FC 전면 센서 특성에만 귀속한다.
- **검증·이식 경계:** 전면 JPEG 저장/디코딩은 당시 실기. 다른 센서의 배열·오프셋이나 사진 처리기 전체를 이 코드로 대신하지 않는다.

보존 원본 `work/camera-stream-probe/Tb371fcCameraRelay.java` 57–63줄, `normalizeCrop`, SHA-256 `6e03ee59fa149a71…`.

```java
    public static Object normalizeCrop(CaptureRequest.Key<?> key, Object value) {
        if (key != CaptureRequest.SCALER_CROP_REGION || !(value instanceof Rect) || !isTarget()) return value;
        Rect crop = (Rect) value;
        if (crop.left != 16 || crop.top != 16 || crop.right != 4224 || crop.bottom != 3136) return value;
        Log.i(TAG, "Normalized Lenovo front active-area offset");
        return new Rect(0, 0, 4208, 3120);
    }
```

## c29

[C29 기능 문서](../rom/C29.md)

- **버전·상태:** R7.5 v12 일반 녹음. 교체표 중 확인된 한 세그먼트.
- **이전 → 수정 및 근거:** 같은 프로젝트 스크립트의 `old`·`new` 목록 원문이다. 이 항목은 `voice-rec-dmic-ef` 참조를 실제 `handset-mic`으로 바꾼다. 다른 두 디지털 경로도 같은 정책이지만 여기에 보드 믹서 레지스터는 싣지 않는다.
- **검증·이식 경계:** v12 조합 및 HAL 기동 전 적용 확인. 녹음 두 채널 분리, 음량, 저전력 모델, 087/후속 vendor 일치는 별개다.

보존 원본 `work/cam-fix/patch_mixer.py` 32–39줄, `replacements`, SHA-256 `05565b60de4505cf…`.

```python
    (
        '    <path name="unprocessed-stereo-mic">\n'
        '        <path name="voice-rec-dmic-ef" />\n'
        '    </path>',
        '    <path name="unprocessed-stereo-mic">\n'
        '        <path name="handset-mic" />\n'
        '    </path>',
    ),
```

## c30

[C30 기능 문서](../rom/C30.md)

- **버전·상태:** R7.6/R8 v20의 로컬 ABI 비교 후보. 공식 R8/R8.2의 독립 전환에는 넣지 않은 별도 시험이다.
- **이전 → 수정 및 근거:** 보존 diff에는 미디어 init 선언이 과거 선택하던 32비트 실행 대상을 기존 64비트 실행 대상으로 바꾸는 두 줄이 모두 남아 있다. 별도 원복 diff가 있다. 미디어 보호나 서명은 다루지 않는다.
- **검증·이식 경계:** PC ABI 조합과 제한 실기만 확인. 외부 효과, 드라이버, 장기 안정성·087 적용은 미확인. 이식 시 실행 파일·의존 라이브러리 앱 조합과 원복부터 확인한다.

보존 원본 `work/r8-v20/base-media64/base-media64.patch` 4–5줄, `mediaserver service declaration`, SHA-256 `7474c5d1d23ef900…`.

```diff
-service media /system/bin/mediaserver32
+service media /system/bin/mediaserver64
```

## c35

[C35 기능 문서](../rom/C35.md)

- **버전·상태:** R9.3 #16 인터넷 공유 시험과 R10 v27 일반 호환 노트. 이 부분은 커널 DNS 수정이 아닌 사용자 공간 ROM diff.
- **이전 → 수정 및 근거:** 이전 함수 전체 원문 미수록. 아래 추가 줄은 제어기와 RNDIS 물리 준비를 확인하고, 현재 요청을 같은 논리 상태로 비교한 경우에만 완료를 보고한다.
- **검증·이식 경계:** USB 세 번, 2.4GHz 두 번, Bluetooth는 TB371FC에서 다른 기기로 공유. 반대 방향·#16 공식 OTA 동봉 미확인. 새 기기는 열거, IP, DNS, 외부 전송을 따로 본다.

보존 원본 `work/perf-r5-r93/r10/tether/usb16.patch` 80–83줄, `applyUsbConfig: RNDIS readiness`, SHA-256 `42e970b98e7aa8a9…`.

```diff
+        if (bindUdcWithRetry() && rndisBound(cfg) &&
+            tetherState(getPropStr("sys.usb.config")) == tetherState(cfg)) {
+            setPropStr("sys.usb.state", tetherState(cfg).c_str());
+            LOGI("USB state -> '%s' (verified RNDIS)", tetherState(cfg).c_str());
```

## c37

[C37 기능 문서](../rom/C37.md)

- **버전·상태:** R12 057 사용자 공간 후보→R12 v32 일반 파일 전송 변경 기록.
- **이전 → 수정 및 근거:** 이전 전체 본문 미수록. 같은 요청이고 이미 실제 미디어 기능이 준비되었을 때만 완료 상태를 반영한다. 실행 중 바뀐 요청은 별도 경로에서 원래 정책을 유지한다.
- **검증·이식 경계:** 057 PC·호스트 확인 및 v32 배포 기록. 모든 PC에서 실제 전송/해제/재연결 실기 아님.

보존 원본 `work/r12/usb/xjt4.patch` 37–39줄, `applyUsbConfig: media readiness`, SHA-256 `d312ae35af8f7a10…`.

```diff
+    if (mediaConfig(cfg) && mediaBound(cfg) && usbCurrent(cfg)) {
+        setPropStr("sys.usb.state", cfg.c_str());
         return;
```

## c38

[C38 기능 문서](../rom/C38.md)

- **버전·상태:** R12 058 후보→R12 v32 USB 이어폰 알림. 아래 파일은 `work/r12`의 보존본.
- **이전 → 수정 및 근거:** 기존 제조사 정보가 없는 분기가 호출한다. 이 코드는 호스트·단일 기기·확인된 ID 조합으로 알림 후보다운 경우만 반환하고 서비스 시작/분리 예외에서는 원래 경로로 복귀한다.
- **검증·이식 경계:** PC와 078/085/087의 클래스 표식. `04E8:B007`는 당시 대상 장치 값이며, 새 기기에 제조사 ID를 그대로 복제하거나 보편 호환이라고 보지 않는다.

보존 원본 `work/r12/apex/TbUsbCompat.java` 12–27줄, `smartEarphone`, SHA-256 `329757fd383d046b…`.

```java
    public static String smartEarphone(Context context, boolean host) {
        if (!host || context == null) return null;
        try {
            UsbManager manager = context.getSystemService(UsbManager.class);
            if (manager == null) return null;
            Map<String, UsbDevice> devices = manager.getDeviceList();
            if (devices == null || devices.size() != 1) return null;
            UsbDevice device = devices.values().iterator().next();
            if (device != null && device.getVendorId() == 0x04e8 &&
                    device.getProductId() == 0xb007) return "04E8:B007";
        } catch (RuntimeException unavailable) {
            // USB enumeration can race detach or service startup.
            android.util.Log.i("UsbDeviceManager", "USB host inventory unavailable");
        }
        return null;
    }
```

## 독립 발췌를 넣지 않은 기능

| 기능 | 발췌를 넣지 않은 근거 |
|---|---|
| [C01](../rom/C01.md) | 세 호환 시작 구성의 이력만 유지. 보존 준비 스크립트가 다른 보호/빌드 절차와 섞여 있어 원문 미수록. |
| [C02](../rom/C02.md) | Bluetooth 등록과 ON의 이력은 있으나 최초 버전의 독립 변경 전·후 소스가 없다. |
| [C03](../rom/C03.md) | 일반 P2P fallback 원리와 제한 실기는 확인했으나 제조사 독점 DEX를 직접 편집하는 원문·바이트는 복제하지 않는다. |
| [C04](../rom/C04.md) | 무선 정책의 허용 지역과 DFS의 시험·동봉 노트만 확인. 지역 강제 세부는 넣지 않는다. |
| [C05](../rom/C05.md) | 재부팅 뒤 페어링 유지 기록. 보호 관련 조합에서 일반 변경만 안전하게 떼어낼 직접 코드가 없다. |
| [C06](../rom/C06.md) | R7.6 제한 실기와 제외한 시도의 기록. 독립 배포 소스 전·후 미확인. |
| [C08](../rom/C08.md) | PC 조사이며 적용한 코드 변경 아님. |
| [C11](../rom/C11.md) | 수신기 앱 자산과 당시 실패·부분 실기; 변경 원본 미확인. |
| [C13](../rom/C13.md) | 동봉, 패널 타이밍, 표시 설정을 나눈 기록. 커널 원장과 겹치며 전·후 ROM 원문 미확인. |
| [C14](../rom/C14.md) | 화면 회전과 입력 좌표 계층을 별도로 확인. 이 편에서 공개 원문을 독립 배포 버전에 귀속하지 않았다. |
| [C15](../rom/C15.md) | 기능 동봉 노트 및 센서 경계만 확인. 최초 동봉 당시의 별도 원문 미확인. |
| [C16](../rom/C16.md) | 송수신 표시 기능 이력. 최초 적용 본체의 공개 가능한 원문 미확인. |
| [C17](../rom/C17.md) | 오디오 서비스 초기화와 설정명 대응은 소스 이력에 있다. 다른 보호 준비가 섞인 전체 스크립트 원문은 싣지 않는다. |
| [C21](../rom/C21.md) | 호출 실패가 전체 오디오 중단으로 번지는 증상을 고친 이력. 당시 반영 본체의 독립 diff 미확인. |
| [C23](../rom/C23.md) | 지연 조회는 당시 R10 검증 조건이지 구현 코드의 대기 시간 변경이 아니다. 관련 코드만 C22의 브리지 가드로 표시한다. |
| [C24](../rom/C24.md) | R11 표시 PC 모형이며 출시된 Android 변경의 실제 본문 미확인. |
| [C25](../rom/C25.md) | 커널 반환 의미 수정의 근거는 별도 커널 대조에 귀속. ROM Java 수정으로 중복 집계하지 않는다. |
| [C28](../rom/C28.md) | 영상 크기를 표준 Camera2 목록으로부터 구성하는 변경의 소스·DEX 표식은 있으나 독점 프레임워크 스말리 원문은 싣지 않는다. |
| [C31](../rom/C31.md) | R10 QA02 당시 성공과 기록. QA 진단 코드를 실제 제품 수정으로 바꾸어 싣지 않는다. |
| [C32](../rom/C32.md) | 호출어 선택 후보와 앱 기동 보완은 서로 다른 근거. 실제 제품의 적용 코드 전·후 미확인. |
| [C33](../rom/C33.md) | 입력 처리 자체와 외부 서비스의 별도 정책을 분리. 독점 앱 코드 또는 보호 관련 설정은 포함하지 않는다. |
| [C34](../rom/C34.md) | 일반 캡처와 저전력 DSP 실패 비교. 해결된 기능 또는 적용 코드가 아니다. |
| [C36](../rom/C36.md) | 사용자 선택 보존은 기존 문서의 일반 결과로만 남긴다. 유선 디버깅/권한·인증 경로와 혼동할 수 있는 원문 미수록. |
| [C39](../rom/C39.md) | 후보 커널·벤더·ROM 교차 실기. ROM 자체 변경으로 표시할 독립 코드 미확인. |
| [C40](../rom/C40.md) | 두 차이는 각각 원장과 파일에서 확인했지만 대상은 제조사 폐쇄형 서비스의 스말리다. 원문 대신 Android 누적 카운터 fallback, 기준선 갱신, 삼성 표본 우선의 구현 설명을 유지한다. 083–087 다섯 ZIP과 후속 089 로컬 ZIP의 해당 JAR 바이트 동일은 소스 공개 권리·실기·출시 근거가 아니다. |
| [C41](../rom/C41.md) | 085 합성 JPEG 한 장 저장 검증은 있으나 리마스터 엔진 수정의 원문 없음. |
| [C42](../rom/C42.md) | U06/I28과 같은 센서·설정 기능으로 대응 문서에서 근거를 판정. C의 새 코드로 세지 않는다. |
| [C43](../rom/C43.md) | 호스트 합성 보고 검증은 실제 Bluetooth 동작이나 운영 전송 구현의 원문이 아니다. |
| [C44](../rom/C44.md) | R11.1 당시 재연결 안내 후보 기록만. 작업 재개·보호 코드·해결된 기능 원문 없음. |
