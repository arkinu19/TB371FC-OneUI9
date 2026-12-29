# R14.2 v39에서 실제로 바뀐 소스

[R14.2 릴리스](../rom/R14.2.md) · [OTA 공개 소스](../../OTA/README.md) · [V10 실제 코드](../kernel-code/K-V10-VERIFIED-CODE.md) · [실제 코드 안내](README-ACTUAL-CODE.md)

이 문서는 **R14.1 정식 OTA 원본 소스(앱 142, v38)**와 **R14.2 원본 소스(앱 143, v39)**를 파일 단위로 대조한 결과와 실제 변경 코드 일부를 기록한다. 공개 저장소의 `OTA/java`는 보안상 비식별화한 판본이므로, 대조 기준은 프로젝트에 보존된 R14.2 최종 원본 소스다.

**대조 방법:** 두 원본의 `final-src/java/*.java`를 줄바꿈만 정규화해 비교했다. R14.1 원본 138개, R14.2 원본 143개다. 결과는 **`final-src/java` 기준 추가 5개, 변경 35개, 동일 103개, 삭제 0개**다. 이 5개 중 `BugReplyManager`·`OtaCheckJobService`는 R14.1 APK 빌드에서 `untouched`(손대지 않은 기존 APK 클래스)로 남아 있었고 R14.2에서 최종 소스에 포함돼 `target-classes`로 다시 컴파일됐다. `GithubOrigins`·`KernelPolicy`·`KernelSeed`는 R14.1 빌드 산출물에 없던 새 클래스다. `final-src/res/`는 바뀌지 않았고 `final-src/AndroidManifest.xml`은 `versionCode`와 `versionName`만 R14.2로 바뀌었다. 앱 밖의 설치 서비스·데몬·펜 도우미·USB 게이트·시스템 스크립트 변경은 아래 별도 표에 정리했다.

## 1. 추가된 Java 파일 5개

| 파일 | 역할 | 연결 문서 |
| --- | --- | --- |
| `BugReplyManager.java` | 문의 답장 피드 조회·ETag/본문 쌍 캐시·FCM 푸시 캐시 병합·새 답장 알림과 문의 상태 관리 | [D23](../discord/D23.md) · [R14.2 OTA](../rom/R14.2.md#r142-ota) |
| `GithubOrigins.java` | 공식·시험·커널 GitHub 저장소 이름, 신뢰 호스트와 파생 주소를 한 곳에서 정의. 공개 소스에서는 저장소 이름과 주소를 제거 | [OTA README](../../OTA/README.md) |
| `KernelPolicy.java` | 서명된 KMI의 `@build`·`@module`·`@companion`·`@chain` 행을 해석하고 빌드 특성, 호환 경로, 통합 설치 경로, 같은 부팅 기반 여부를 판정 | [V10](../kernel/V10.md) · [K28](../kernel/K28.md) |
| `KernelSeed.java` | 생성된 V10 서명 카탈로그(일반·R10), 관리자 APK 해시·버전, ABI 보호 파일/토큰을 담은 오프라인 시드 | [V10](../kernel/V10.md) · [K28](../kernel/K28.md) |
| `OtaCheckJobService.java` | 자동 업데이트 확인과 문의 답장 확인을 예약 ID별로 분리해 실행·재예약·재시도하는 백그라운드 작업 서비스 | [D23](../discord/D23.md) · [R14.2 OTA](../rom/R14.2.md#r142-ota) |

## 2. 변경된 Java 파일 35개

| 파일 | R14.1→R14.2 변경 내용 |
| --- | --- |
| `DirectProductRecoveryActivity.java` | GitHub 호스트 문자열을 `GithubOrigins` 상수로 통합. 동작 변경 없음 |
| `FactoryChain.java` | `romWake()`가 빌드 번호 하드코딩 대신 서명 정책이 준 `image.wakeSupported`를 사용 |
| `KernelAssets.java` | 자산 경로가 정책의 릴리스 태그(`p.tag`)를 우선 사용하도록 조정 |
| `KernelBundle.java` | 7필드 정책 헤더와 `@` 정책 행, `Index.policy`, 이미지의 kind/series/tag/lz4/chargeWarning/wakeSupported/moduleCode/keeperCode, 프로필 expected/sameBootBase 추가 |
| `KernelChoices.java` | 하드코딩된 V9 마이그레이션 다이제스트 쌍을 제거하고 `KernelPolicy.allows`·`sameBase` 기반 선택으로 변경 |
| `KernelClient.java` | 호스트 상수 통합, 정책이 번들 자산을 지정하고 크기·해시가 맞으면 내장 페이로드를 사용, 설치 전 current 정책 요구 |
| `KernelCompatibility.java` | #18·다이제스트 하드코딩을 제거하고 충전 경고·호출어 keeper/module 최소 버전을 정책 이미지 필드에서 읽음 |
| `KernelHistory.java` | 릴리스 자산 탐색에 릴리스별 route KMI 파일명을 사용하고, 릴리스 태그 버전과 정책 개정을 분리해 확인 |
| `KernelIdentity.java` | wake 지원 판정을 다이제스트 하드코딩 대신 `wakeSupported`·`moduleCode` 정책 값으로 변경 |
| `KernelIndex.java` | 릴리스 코드별 단일 route KMI(`kernel_routes_*_v1_v39.kmi`)와 내장 시드·캐시 사용, current 정책 필수, 기존 다중 피드 제거, 화면용 비커밋 읽기 분리 |
| `KernelManagerInstaller.java` | 관리자 APK 해시·버전 코드를 `KernelSeed.MANAGER_SHA`/`MANAGER_CODE`에서 읽음 |
| `KernelManual.java` | 수동 선택 목록이 `current.image.name`을 쓰고 같은 부팅 기반 판정에 `KernelPolicy.sameBase` 적용 |
| `KernelMenu.java` | 정책의 series/tag/kind로 표시명 구성, dual은 빌드 번호 표시, arm64 경로는 64비트 전용 경고, R14/V9 전용 문구를 일반 커널 업데이트 문구로 변경 |
| `KernelPanel.java` | “R9.3→R10 업데이트” 고정 문구를 시스템 업데이트 일반 문구로 변경 |
| `KernelPins.java` | 앱의 내장 `BASE`/`R10_BASE` 카탈로그와 선택 로직 제거. `SPKI`와 `MIN_REVISION`만 유지하고 카탈로그는 `KernelSeed`·`R14KernelPlan`·`KernelPolicy`가 담당 |
| `KernelReleaseNotes.java` | 빌드 번호→시리즈 하드코딩 표 제거, 정책의 서명된 series와 `image.lz4` 사용 |
| `KernelWords.java` | R14/V9/NTFS/32비트 고정 문구를 일반 커널 업데이트 문구로 정리 |
| `LocalPackage.java` | 다운로드 주소를 `GithubOrigins`로 통합. `stageKept()`가 루트의 새 검증 사본을 우선하고 `checkReserved()`로 이미 예약된 선택을 덮지 못하게 함 |
| `NoticeMarkdownPath.java` | raw/web GitHub 주소 검증을 `GithubOrigins`로 통합 |
| `OtaNoticeMarkdown.java` | raw 호스트 검증을 `GithubOrigins.RAW_HOST`로 통합 |
| `OtaPatchCatalogCore.java` | v5 패치 목록의 extras 행 수를 1~512로 일반화하고 `R14Files.EXTRAS`와 키·해시를 정확히 대조. `extra()`/`extras()` 접근자 추가 |
| `OtaPatchCatalogDevice.java` | extras가 있을 때 R14 기준을 요구하고, 기준 검증 전에는 `NO_BASELINE` 처리. `verify-files-v1` 응답 길이·중복·storage/restart 값 엄격 검사, 읽기 실패 시 항목 실패 처리 |
| `OtaPatchCatalogSource.java` | `GithubOrigins.OTA_RAW_MAIN` 사용, v5 파싱에 `R14Files.EXTRAS` 로컬 핀 전달 |
| `OtaPublicFeed.java` | 공식·시험 피드 기본 주소를 `GithubOrigins.otaRawMain()`으로 통합 |
| `OtaTestInstallPolicy.java` | 시험 릴리스 다운로드 주소·리다이렉트 호스트를 `GithubOrigins`에서 가져옴 |
| `ProductSystemOtaPolicy.java` | 제품 OTA 출처 주소와 `github.com` 호스트를 `GithubOrigins`로 통합 |
| `R11OtaAuthority.java` | 공식 릴리스 출처와 호스트를 `GithubOrigins`로 통합 |
| `R11Pins.java` | R14.2 서명 로더를 검증하는 RSA 공개키로 교체 |
| `R14Files.java` | `r14_charge_limit`·`r14_knock_on` 해시 갱신, v5 extras 검증용 `EXTRAS` 39개 항목 추가 |
| `R14KernelJob.java` | 통합 설치 phase를 `integrated_kota_`+릴리스 코드로 일반화, 이전 빌드 거래 키 1회 정리(`BATCH`/`refreshIdle`), 정책의 통합 경로와 번들 페이로드 크기·해시 검증, 일반 문구 사용 |
| `R14KernelPlan.java` | `DUAL`을 `ReleaseInfo.CODE==KernelSeed.ROM`으로 판정하고 정책의 `integrated` 경로만 선택. 고정 revision/route 표와 다이제스트 하드코딩 제거 |
| `R14SupplementalCatalog.java` | `r14_charge_limit`·`r14_knock_on` 해시를 R14.2 빌드 값으로 갱신 |
| `ReleaseInfo.java` | `CODE=39`, `NAME=R14.2`, 펜 도우미 1.48에 맞춘 `PEN_SHA`로 갱신 |
| `RollbackCatalog.java` | R14.1 v38 승인 전체 패키지 핀 추가 |
| `UserInitEntryActivity.java` | `GithubOrigins` 매니페스트 URL, 같은 버전·파일명 재수신을 구분하는 `reimportZip`/`mayBeReimport`/강제 재수신, R14KernelJob 갱신 예약, 예약 선택 보호, 커널 작업 추가 경로 |

## 3. 앱 밖 런타임 소스 변경

| 파일 | 변경 내용 |
| --- | --- |
| `final-src/AndroidManifest.xml` | `versionCode 900000143`, `versionName TB371FC-OTA-R14.2`만 변경. 컴포넌트·권한 목록은 R14.1과 동일 |
| `final-src/res/**` | 변경 없음 |
| `service/AbiBoot.java` | `KernelSeed.GUARD`/`TOKEN`과 서명 정책의 kernel kind(standard/arm64/dual/closed) 사용. dual만 ARM32 활성화, standard/arm64는 해제, `renew()`는 dual에서만 32비트 런타임을 확인 |
| `service/InstalledReport.java` | 패치 폴더가 없으면 정상 빈 목록, 디렉터리가 아니거나 읽을 수 없으면 `read_failed`로 구분하는 `patchNames()` 추가 |
| `service/Journal.java` | ROM별 `revision-policy-<rom>`과 `policy-v<rom>.kmi` 기록, 이전 개정·해시 상한 검증, 정책 current 확인, 기존 legacy revision 초기화 보존, 임시 파일 권한 제한 |
| `service/LiveChain.java` | 예상 체인 다이제스트 일치 확인, `sameBootBase`와 같은 target 이름의 별칭 검증 |
| `service/R14Files.java` | 앱과 동일한 해시 갱신·`EXTRAS` 추가 |
| `service/StockGuide.java` | 내장 BASE 대신 `KernelPins.bestFor(digest)`의 서명 목록 사용 |
| `service/StockService.java` | 복원 시 ABI 해제, 패치 목록 읽기 실패 전파, 적용 전 current 정책 요구, dual/arm64 부팅 확인, ABI 해제 시 상태별 renew, 원본 다이제스트 확인을 `bestFor` 기반으로 변경 |
| `daemons/Tb371fcChargeLimit.java` | 게임 설정 파일 변경 디바운스를 `gameSettingChanged`로 분리해 다른 설정 저장이 주기적 충전·만료 검사를 미루지 않게 함 |
| `daemons/Tb371fcKnockOn.java` | 설정 조회 프로세스에 2.5초 제한, 출력 16바이트 제한, 실패·시간 초과 시 프로세스 강제 정리 |
| `pen-companion-147/app/src/com/tb371fc/pencompanion/Ctn730Receiver.java` | 서비스 시작 실패를 메모리 플래그(`refreshNeeded`)로만 두고 원래 intent를 보관하지 않음 |
| `pen-companion-147/app/src/com/tb371fc/pencompanion/PenMonitorService.java` | 시작 결과를 반환하는 `tryStart()`, 전경 승격은 필요할 때 한 번만 시도, 거절 시 `stopSelfResult`/`savingOnly`로 상태 저장만 하고 종료, 미수신 dock 이벤트를 다음 시작에서 재동기화 |
| `pen-companion-147/PenCompanion-1.48-...sha256` | 1.48 jot2 패키지 지문 파일 추가 |
| `usb/pen_resume.h`, `usb/test_pen_resume.cpp` | 디스플레이 워커 전용 펜 재개 게이트. 화면 OFF·복귀 안정화 시간에는 펜 제어 쓰기를 보류하고, 버스트당 재시도를 2회로 제한하며 화면 ON 확인 시 재개 |
| `usb_build.py` | USB 프로세스에 `pen_resume.h`를 넣어 화면 깨우기 예약을 680/1020ms로 조정하고 DPMS 상태·NVT 0x7B 에코·suspend를 고려한 펜 적용/재시도 연결 |
| `boot-events.sh` | `r142_ram_size()` 추가. 부팅 작업 완료 뒤 실제 zram disksize(MiB)와 `persist.sys.zram.ram_expand_size`를 동기화하되 값이 없거나 이전에 이 스크립트가 기록한 값일 때만 갱신 |
| `overlay84/scan.sh` | `xgsi-charge-limit.jar`와 `xgsi-knock-on.jar`를 쌍으로 마이그레이션. 알려진 완전한 쌍만 업그레이드하고 마운트·대기·네이티브 개수를 구분해 반쪽 마이그레이션을 거부 |
| `gallery142.sh`, `gae142.py` | 갤러리 GAE용 누락 모델 8개를 APK 자산으로 넣고 기존 군집 모델 9개를 보존. 읽기 전용 tmpfs·bind 마운트로 `/system/saiv/face`에 노출하고 크기·SHA-256·마운트 조건을 검증 |
| `common/KernelPolicy.java`, `KernelSeed.java`, `KernelBundle.java`, `KernelPins.java`, `FactoryChain.java`, `ReleaseInfo.java` | 설치 서비스용 공통 사본을 R14.2 앱 로직에 맞춰 갱신. `common/KernelPins`의 `bestFor`·정책 high-water 검사는 서비스와 앱의 카탈로그 사용을 연결 |

### 빌드·정책·검증 도구 변경

`policy/plan.json`, `policy/generate.py`, `policy/kernel-updates/kernel_routes_v1_v39.kmi`·`kernel_routes_r10_v1_v39.kmi`, `github-ota-history.json`, `github_history.py`, `r14_kernel.py`, `build_r12.py`, `Build-Fota.ps1`, `app_stage.py`, `catalog141.py`, `r13_base.py`, `release.json`, `release_build.py`, `overlay84/home_test.py`, `qa/*` 등은 빌드·정책 서명·검증 도구 변경이다. 앱 설치 후 동작하는 Java·서비스·데몬·스크립트와 구분해 기록한다. `FotaAgent-Stock16.apk`, `stock16.jar`, daemon jar, `service-build-*` 클래스는 빌드 산출물이다.

## 4. 실제 변경 코드 발췌

### 4.1 같은 버전·파일명 재수신 구분 (`UserInitEntryActivity.java`)

```java
    private boolean mayBeReimport(String name){
        if(!name.equals("TB371FC_OneUI9.0_"+installedName+"_v"+installedCode+"_OTA.zip")
                ||!new File(new File(OTA_DIR,"applied"),name).isFile())return false;
        try{
            JSONObject saved=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,""));
            return ReleaseInfo.matches(saved.getInt("version_code"),saved.getString("version_name"))
                    &&!saved.has("patch_id")&&!saved.has("install_kind")&&!saved.has(RomRestore.SELECT)
                    &&!saved.has(RomRestore.FORCE)&&!saved.optBoolean(OtaTestInstallPolicy.DIRECT);
        }catch(Exception invalid){return false;}
    }
    static boolean savePending(Context c,JSONObject row,boolean local){
```

새 ZIP을 기존 설치 기록과 같은 해시로 표시하지 않기 위해, 설치된 버전·이름과 같은 파일이 `applied`에 있고 이전 예약이 일반 전체 OTA일 때만 재수신 후보(`reimportZip`)로 분리한다. 공개 소스에서는 이 흐름이 `LocalPackage`·`R14KernelReceipt`와 함께 남아 있다.

### 4.2 예약된 선택 보호 (`LocalPackage.java`)

```java
    /** A copied package must not displace an already staged selection. */
    static void checkReserved(File dir,JSONObject row)throws Exception{
        File reserved=RomQueue.ready(dir,row.getString("file_name"));
        if(!Files.notExists(reserved.toPath(),LinkOption.NOFOLLOW_LINKS))
            RomQueue.checkRestore(dir,reserved,row.getString("sha256"),row.getLong("size_bytes"));
    }
```

### 4.3 정책의 호환·통합 경로 판정 (`KernelPolicy.java`)

```java
        }
    }
    Chain destination(KernelBundle.Image a,KernelBundle.Image b){
        Chain origin=chains.get(a.digest);
        return origin==null?null:packages.get(origin.system+":"+b.digest);
    }
    // Native R10's eight signed sources use the R9.3 boot family.
    // Only an explicitly measured source with its own signed destination
    // can enter the shared family. No family inference for an unknown boot.
    boolean sameBase(KernelBundle.Image a,KernelBundle.Image b){
        if(a.name.equals(b.name))return true;
        return a.explicitR10&&bootBase(a.name).equals(b.name)&&a.family.equals(b.family)
            &&destination(a,b)!=null;
    }
    private boolean compatible(KernelBundle.Image a,KernelBundle.Image b){
        return a.status.matches("normal|recommended")&&a.minRom<=rom
            &&a.family.equals(b.family)&&sameBase(a,b)
            &&!(a.boot.equals(b.boot)&&a.vbmeta.equals(b.vbmeta))
            &&destination(a,b)!=null;
    }
    boolean allows(KernelBundle.Index i,KernelBundle.Image a,KernelBundle.Image b){
        if(b==null||a==null||!b.installable()||"revoked".equals(a.status))return false;
        if("standard".equals(b.kind))return true;
        return i.observation.isEmpty() && !i.proofs.containsKey(b.digest) && compatible(a,b);
    }
```

### 4.4 v5 패치 목록 extras 검증 (`OtaPatchCatalogCore.java`)

```java
                if(partIds!=null)partIds.add(parts[i].id);
            }
            Map<String,String> parsedExtras=Collections.emptyMap();
            if(v5){
                LinkedHashMap<String,String> map=new LinkedHashMap<>(extra*2);
                for(int i=0;i<extra;i++){
                    String line=lines[6+expectedCount+i];
                    int eq=line.indexOf('=');
                    if(eq<=0)return null;
                    String key=line.substring(0,eq),val=line.substring(eq+1);
                    if(!EXTRA_KEY.matcher(key).matches()||!isSha(val)||partIds.contains(key)||map.put(key,val)!=null)return null;
                }
                if(expectedExtras==null&&ReleaseInfo.matches(code,name)){
                    expectedExtras=new LinkedHashMap<>();
                    for(String[] pin:R14Files.EXTRAS)expectedExtras.put(pin[0],pin[1]);
                }
                if(expectedExtras!=null){
                    if(expectedExtras.isEmpty()||map.size()!=expectedExtras.size())return null;
                    for(Map.Entry<String,String> pin:expectedExtras.entrySet()){
                        String want=pin.getValue(),got=map.get(pin.getKey());
                        if(!isSha(want)||got==null||!MessageDigest.isEqual(got.getBytes(StandardCharsets.US_ASCII),want.getBytes(StandardCharsets.US_ASCII)))return null;
                    }
                }
```

### 4.5 노크온 설정 조회 제한 (`daemons/Tb371fcKnockOn.java`)

```java
        // A standalone app_process can observe the URI but has no registered app thread
        // for acquiring the SettingsProvider directly.
        Process command = new ProcessBuilder("/system/bin/cmd", "settings", "--user",
                Integer.toString(user), "get", "system", SETTING)
                .redirectErrorStream(true).start();
        try (InputStream output = command.getInputStream()) {
            // Never block the observer looper on readLine() or on a pipe still
            // open in another process. Valid replies are a single small line.
            if (!command.waitFor(2500, TimeUnit.MILLISECONDS) || command.exitValue() != 0) {
                throw new IOException("Samsung setting command failed or timed out");
            }
            int count = output.available();
            if (count <= 0 || count > 16) throw new IOException("Invalid setting response size");
            byte[] reply = new byte[count];
            if (output.read(reply) != count) throw new IOException("Incomplete setting response");
            if (reply[count - 1] == '\n') count--;
            if (count > 0 && reply[count - 1] == '\r') count--;
            String value = new String(reply, 0, count, java.nio.charset.StandardCharsets.US_ASCII);
            switch (value) {
                case "1": return "1";
                case "0":
                case "null": return "0";
                default: throw new IOException("Unexpected Samsung setting");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while reading Samsung setting", e);
        } finally {
            if (command.isAlive()) command.destroyForcibly();
        }
    }
```

### 4.6 펜 도우미 시작 처리 (`PenMonitorService.java`)

```java
    static boolean tryStart(Context ctx, Intent intent) {
        if (ctx == null || intent == null) return false;
        boolean hasBt = ctx.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
        if (!PenState.isPersistentNotifEnabled(ctx) || !hasBt) {
            try {
                intent.putExtra(EXTRA_STARTED_AS_FGS, false);
                return ctx.startService(intent) != null;
            } catch (RuntimeException denied) {
                if (!hasBt) return false;
            }
        }
        try {
            intent.putExtra(EXTRA_STARTED_AS_FGS, true);
            return ctx.startForegroundService(intent) != null;
        } catch (RuntimeException denied) {
            return false;
        }
    }

```

### 4.7 설치 서비스 ABI 준비 (`service/AbiBoot.java`)

```java
    static void prepare(KernelBundle.Profile p)throws Exception{
        need(enabled(),"VERSION");
        if("standard".equals(p.kind)){
            if(!"standard".equals(p.sourceKind))disarm();
            return;
        }
        need(("dual".equals(p.kind)||"arm64".equals(p.kind)) &&
            !p.expected.isEmpty()&&p.expected.equals(p.target)&&!p.unknown&&!p.trial&&
            p.history.isEmpty()&&p.observation.isEmpty()&&p.sameBootBase(),"BASE");
        payload();
        if("dual".equals(p.kind))arm();
        else disarm();
    }
    private static void running()throws Exception{
```

### 4.8 정책 저널 (`service/Journal.java`)

```java
    void revision(String manifest,boolean persist)throws Exception{
        KernelBundle.Index index=KernelBundle.parse(manifest);
        int next=index.revision;
        String hash=digest(manifest.getBytes(StandardCharsets.US_ASCII));
        if(index.policy!=null){
            need(index.policy.rom>0,"REVISION");
            String name=policyRevisionName(index.policy.rom);
            File file=new File(root,name);
            if(file.exists()){
                String old=load(name,80);
                need(old.matches("[0-9]{1,10} [0-9a-f]{64}"),"JOURNAL");
                int split=old.indexOf(' ');
                long previous=Long.parseLong(old.substring(0,split));
                need(next>previous || (next==previous && old.substring(split+1).equals(hash)),"REVISION");
            }else if(!new File(root,"revision").exists()){
                need(!new File(root,"transaction").exists(),"JOURNAL");
            }
            if(persist){
                need(index.policy.current(),"REVISION");
                // A first install on this ROM must leave a valid legacy journal.
                // No v2 revision has been consumed. Never reset an existing v2 floor.
                if(!new File(root,"revision").exists())store("revision","0 "+"0".repeat(64));
                save(policyManifestName(index.policy.rom),manifest);
                store(name,next+" "+hash);
            }
            return;
```

### 4.9 화면 기준 펜 재개 게이트 (`usb/pen_resume.h`)

```cpp
#pragma once
#include <cstdint>
#include <cstring>
#include <mutex>

// This gate belongs to the display worker, never the USB-only process.
// Firmware is still being downloaded after Android reports that the display is awake.
class TbPenResume {
    std::mutex mu;
    int64_t notBefore = 0;
    int64_t nextRetry = 0;
    int64_t nextPoll = 0;
    int64_t expiry = 0;
    bool deferred = false;
    bool screenOff = false;
    unsigned bursts = 0;
    void defer(int64_t now) {
        if (!deferred) {
            deferred=true;
            expiry=now+4000;
        }
        nextPoll=now+250;
        if (nextPoll<notBefore) nextPoll=notBefore;
    }
public:
    void sleep() {
        std::lock_guard<std::mutex> guard(mu);
        screenOff=true;
        deferred=false;
        notBefore=0;
    }
    void waking(int64_t now) {
        std::lock_guard<std::mutex> guard(mu);
        screenOff=false;
        notBefore=now+650;
        deferred=false;
        bursts=0;
        nextRetry=0;
    }
    // A confirmed ON also recovers if logcat missed the wake message.
    bool ready(int64_t now, int panel) {
        std::lock_guard<std::mutex> guard(mu);
        if (panel==1 && screenOff) {
            screenOff=false;
            notBefore=now+300;
        }
        if (now<notBefore || panel==0 || (screenOff && panel<0)) {
            defer(now);
            return false;
        }
        deferred=false;
        return true;
    }
    bool check(int64_t now) {
        std::lock_guard<std::mutex> guard(mu);
        if (!deferred || now<nextPoll) return false;
        if (now>expiry) {
            deferred=false;
            return false;
        }
```

## 5. 검수와 한계

- Java 대조는 R14.1 공식 OTA 원본과 R14.2 최종 원본 사이에서 줄바꿈을 정규화한 직접 비교다. R14.1 파일 138개와 R14.2 파일 143개 중 동일 103개·변경 35개·추가 5개·삭제 0개다.
- 릴리스마다 바뀌는 서명 공개키(R11Pins), 관리자·펜 해시(ReleaseInfo, R14Files, KernelSeed), 측정 파일 해시(R14Files, R14SupplementalCatalog), 되돌리기 핀(RollbackCatalog)은 기능 로직과 분리해 기록했다.
- 공개 `OTA/java`는 운영 값·키·주소·서비스 교환을 제거한 판본이므로 위 표의 파일 수·역할은 같지만 일부 상수와 메서드 본문이 비어 있을 수 있다. 값의 형식은 [OTA README](../../OTA/README.md)에 있다.
- 설치 서비스·데몬·펜 도우미·USB 게이트의 동작 검증은 R14.2 릴리스의 PC·모의·실기 기록 범위에 한정하며, 모든 조합을 재시험한 것은 아니다. 검증 결과와 한계는 [R14.2 릴리스](../rom/R14.2.md)와 [V10 커널](../kernel/V10.md)에 있다.
