# 늦은 ROM·OTA의 실제 변경 코드 발췌

이 페이지는 프로젝트 소유 작업본으로 출처가 확인된 작은 부분만 보여준다. 원본 줄의 공백 및 내용은 바꾸지 않았다. 독립 라이선스나 별도 공개 계약이 확인되지 않은 프로젝트 작성분은 **프로젝트 코드(공개 전 별도 확인)**로만 표시하며 새 라이선스를 부여하지 않는다. 그대로 빌드할 완성 앱·프레임워크·서버 파일이 아니다. 미확인 구현에 코드를 지어 넣지 않았다.

| 판정 | 항목 |
|---|---|
| 두 작업본의 정확한 전후 코드 4개 | [LP03](#lp03), [LP04](#lp04), [LP05](#lp05), [LP08](#lp08) |
| 저장 diff의 변경 줄 3개 | [LP18](#lp18), [LP19](#lp19), [LP20](#lp20) |
| 신규 파일의 후 코드 8개 | [LP01](#lp01), [LP06](#lp06), [LP09](#lp09), [LP10](#lp10), [LP11](#lp11), [LP12](#lp12), [LP13](#lp13), [LP14](#lp14) |
| 코드를 넣지 않은 나머지 5개 | 아래 표 |

[ROM 목차](../02-ONEUI-ROM-FUNCTION-INVENTORY.md) · [변경 이력 목록](../rom/patches/LP00.md)

## 원본을 싣지 않은 항목

코드가 없다는 말은 기능이나 당시 기록 자체도 없다는 뜻이 아니다.

| 항목 | 이유 |
|---|---|
| [LP02](../rom/patches/LP02.md) | 시스템 보조 작업 유휴 판정의 전후 의미는 확인했다. 시스템 프로세스 분류 구현은 공개 가능한 독립 소구간으로 정리하지 못했다. |
| [LP07](../rom/patches/LP07.md) | 오류 기록 재진입 중단을 확인했으나 프레임워크 소스 패처의 OEM 주변 코드 및 내부 기록 구성은 배제했다. |
| [LP15](../rom/patches/LP15.md) | 표시용 목록의 선택 순서를 검증했다. 배포 카탈로그 동작 및 운영 식별이 섞인 구현은 싣지 않았다. |
| [LP16](../rom/patches/LP16.md) | R9.3 시험용 그래픽 구현과 R10 실제 배포 입력의 동일성이 미확인이다. OEM 프레임워크 원문과 변환 상위 코드를 복제하지 않았다. |
| [LP17](../rom/patches/LP17.md) | 사용자 데이터 초기화·기기 복구 권한이 결합된 실행 상세와 기기별 구성은 제외했다. 빌드 입력 확인 범위만 유지한다. |

## 확인된 실제 코드

<a id="lp01"></a>
### LP01 · `OtaPicker.java` · choices

R11 RC5 UI 후보에서 행을 선택하면 화면을 먼저 닫고 살아 있는 액티비티에만 콜백을 전달한다. 공용 팝업 구현이 앞선 RC5에 없었다. 이후 설치의 승인과는 다르다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `OtaPicker.java` 46–50행, 파일 SHA-256 `27bb18753a6eca2e…`.

```java
            item.setOnClickListener(v->{
                if(current[0]==null||!current[0].isShowing())return;
                current[0].dismiss();
                if(!a.isFinishing()&&!a.isDestroyed())action.select(index);
            });
```

**검증/범위:** PC 선택 분기 13건, 별도 1대 RC5 후보의 로컬 동작. 087 앱 설치 실기 아님.

[LP01 변경 이력과 이식 조건](../rom/patches/LP01.md)

<a id="lp03"></a>
### LP03 · `final-src/java/PanelRate.java` · 선택 버튼 리스너

075→076. 모드 변경 후 스위치를 다시 읽어 갱신하는 콜백을 기존 선택 흐름에 넘긴다. 유지 표시는 실제 모드와 별개다.

**분류:** 두 원본에서 대조한 실제 전후(아래는 적용용 전체 패치가 아님). **원본 위치:** 이전 95–95행 SHA-256 `962dec1ec4f50987…`, 이후 95–95행 SHA-256 `b692f59656d152e5…`.

**이전**

```java
            b.setOnClickListener(v->{page.closeMenu();apply(choice);});list.addView(b,-1,-2);
```

**이후**

```java
            b.setOnClickListener(v->{page.closeMenu();apply(choice,false,page::refreshRateSwitch);});list.addView(b,-1,-2);
```

**검증/범위:** PC 모의 120건·화면 모드 조합 6개 조건 이력. 120Hz를 모든 상황에서 강제하는 코드가 아니다.

[LP03 변경 이력과 이식 조건](../rom/patches/LP03.md)

<a id="lp04"></a>
### LP04 · `final-src/java/FrameOptions.java` · 플래그 갱신 분기

076→077. 똑같은 설정을 반복 저장하지 않는다. 078까지 사용자 설정 반영 기록.

**분류:** 두 원본에서 대조한 실제 전후(아래는 적용용 전체 패치가 아님). **원본 위치:** 이전 18–19행 SHA-256 `ad7812d8e819f88a…`, 이후 35–38행 SHA-256 `3195adbe7c4984e5…`.

**이전**

```java
        int before=flags(c);
        prefs(c).edit().putInt("mask",enabled?(before|mask):(before&~mask)).apply();
```

**이후**

```java
        int before=flags(c);
        int after=enabled?(before|mask):(before&~mask);
        if(after==before)return;
        prefs(c).edit().putInt("mask",after).apply();
```

**검증/범위:** 기존 768/384 모형 이력은 동기화 및 no-op 경계. 같은 모형을 이번 다시 실행하지 않았다.

[LP04 변경 이력과 이식 조건](../rom/patches/LP04.md)

<a id="lp05"></a>
### LP05 · `final-src/java/FrameLabels.java` · 표시 배열

077→078. 여기 실제로 바꾼 것은 7개 언어의 두 레이블 문자열이며 옵션 동작은 바뀌지 않았다.

**분류:** 두 원본에서 대조한 실제 전후(아래는 적용용 전체 패치가 아님). **원본 위치:** 이전 24–25행 SHA-256 `9a40ccf9a40bd1ae…`, 이후 24–25행 SHA-256 `e5b2df3b90fd0c5b…`.

**이전**

```java
        {"최근 앱 블러 줄이기 (실험)","Reduce Recents blur (experimental)","履歴画面のぼかしを軽減（試験的）","减弱最近任务模糊效果（实验性）","減少最近使用的應用程式模糊效果（實驗性）","Giảm mờ ứng dụng gần đây (thử nghiệm)","Уменьшить размытие в недавних приложениях (эксперимент)"},
        {"알림창 블러 줄이기 (실험)","Reduce notification shade blur (experimental)","通知パネルのぼかしを軽減（試験的）","减弱通知面板模糊效果（实验性）","減少通知面板模糊效果（實驗性）","Giảm mờ bảng thông báo (thử nghiệm)","Уменьшить размытие панели уведомлений (эксперимент)"},
```

**이후**

```java
        {"최근 앱 블러 줄이기","Reduce Recents blur","履歴画面のぼかしを軽減","减弱最近任务模糊效果","減少最近使用的應用程式模糊效果","Giảm mờ ứng dụng gần đây","Уменьшить размытие в недавних приложениях"},
        {"알림창 블러 줄이기","Reduce notification shade blur","通知パネルのぼかしを軽減","减弱通知面板模糊效果","減少通知面板模糊效果","Giảm mờ bảng thông báo","Уменьшить размытие панели уведомлений"},
```

**검증/범위:** 078 변경 안내·작업 입력 확인. 표시 동작 이외의 성능 개선 근거가 아니다.

[LP05 변경 이력과 이식 조건](../rom/patches/LP05.md)

<a id="lp06"></a>
### LP06 · `ui-frame/IconDims.java` · read

078 격리형 신규 치수 캐시 경로. 자산 소유 객체가 갈리거나 dirty이면 캐시 유효 상태를 지우고, 치수형인 경우만 보존한다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/IconDims.java` 44–48행, 파일 SHA-256 `3d909db50034e0db…`.

```java
            if(c.key==null || c.key.get()!=a){c.key=new WeakReference<>(a);c.valid=0;}
            if(c.dirty){c.valid=0;c.dirty=false;}
            if((c.valid&(1<<n))==0){
                impl.getValue(id,out,resolve);
                if(out.type==TypedValue.TYPE_DIMENSION){c.data[n]=out.data;c.valid|=1<<n;}
```

**검증/범위:** 기존 격리 실기 1,440 대조와 CPU 중앙값 기록. 087 전체 프레임워크 동일성 미확인.

[LP06 변경 이력과 이식 조건](../rom/patches/LP06.md)

<a id="lp08"></a>
### LP08 · `final-src/java/AutoLogEngine.java` · 부분 상태 분류 분기

085→086 로컬. 처음엔 선택된 조합이 있을 때만 부분 분기로 보냈으나, 읽지 못한 필드가 있을 때에도 부분 결과로 넘긴다. 원시 로그나 전송 로직은 싣지 않았다.

**분류:** 두 원본에서 대조한 실제 전후(아래는 적용용 전체 패치가 아님). **원본 위치:** 이전 77–78행 SHA-256 `9638b1a2600d3092…`, 이후 79–80행 SHA-256 `5ae6155eafa92cd6…`.

**이전**

```java
        return (mask&56)!=0&&values.containsKey("log_partial")&&
            ((mask&8)==0||values.containsKey("k_panic"))&&
```

**이후**

```java
        return values.containsKey("log_partial")&&(values.containsKey("log_blind")||(mask&56)!=0)&&
            ((mask&8)==0||values.containsKey("k_panic"))&&
```

**검증/범위:** 기존 앱/호스트 시험과 로컬 제한 실기. 운영 수집 성공 또는 087 전체 제보 종단은 미확인.

[LP08 변경 이력과 이식 조건](../rom/patches/LP08.md)

<a id="lp09"></a>
### LP09 · `ui-frame/plugin/Plugin.java` · Corners.render

074의 새 플러그인은 표시 색이 바뀔 때만 관련 표시값을 재준비하고, 별도 엔진으로 반경을 넘긴다. 전체 캐시·경계 검증은 연결된 기능 설명 참조. 아래는 실제 일부이지 완성 함수가 아니다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/plugin/Plugin.java` 239–243행, 파일 SHA-256 `7566ff9bfd90ccc4…`.

```java
            if(!ready || col!=color){
                paint.setColorFilter(new PorterDuffColorFilter(col,PorterDuff.Mode.SRC_IN));
                color=col;ready=true;
            }
            engine.prepare(c,rad);
```

**검증/범위:** 074 제한된 8옵션 조합 실기 이력. 087 재실행·다른 앱 미확인.

[LP09 변경 이력과 이식 조건](../rom/patches/LP09.md)

<a id="lp10"></a>
### LP10 · `ui-frame/plugin/Plugin.java` · Session.growPool / restorePool

074의 추가 코드. 기본 5일 때만 10으로 늘리고 계속 자기 설정값일 때만 복원한다. 해당 목록 전용이다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/plugin/Plugin.java` 133–139행, 파일 SHA-256 `7566ff9bfd90ccc4…`.

```java
            if(max.getInt(data)!=5)return;
            max.setInt(data,10);
            poolMax=max;scrap=data;
        }
        void restorePool()throws Exception{
            // Do not manually discard views. RecyclerView handles their normal release callbacks.
            if(scrap!=null && poolMax.getInt(scrap)==10)poolMax.setInt(scrap,5);
```

**검증/범위:** 074/075 후보 실제 목록 적용 기록과 전체 기종 성능은 다르다.

[LP10 변경 이력과 이식 조건](../rom/patches/LP10.md)

<a id="lp11"></a>
### LP11 · `ui-frame/plugin/Plugin.java` · 목록의 후속 Runnable

074에 더한 캐시 적용 시점. 뷰가 맞지 않으면 닫고, 스크롤이나 레이아웃이 진행 중인 동안 다음 프레임에 확인한다. 적격 캐시 크기 2만 24로 변경.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/plugin/Plugin.java` 157–166행, 파일 SHA-256 `7566ff9bfd90ccc4…`.

```java
        public void run(){
            if(closed || !moving || (flags&LAYOUT)==0)return;
            if(!matches() || !rv.isAttachedToWindow()){close();return;}
            if(rv.getScrollState()!=0 || rv.isComputingLayout()){rv.postOnAnimation(this);return;}
            moving=false;
            try{
                if(cacheMax.getInt(recycler)==2){
                    rv.setItemViewCacheSize(24);
                    resized=true;
                    Log.i(TAG,"idle cache=24");
```

**검증/범위:** 075 목록 정착 후 실제 적용 이력. 087 소스 보존과 실기 재실행은 다르다.

[LP11 변경 이력과 이식 조건](../rom/patches/LP11.md)

<a id="lp12"></a>
### LP12 · `ui-frame/Arrows.java` · hideGroups

075에 추가. 이미 순정에서 숨겨진 활동 슬롯은 소유하지 않으며, 예상하지 못한 원본과 만나면 적용을 중단한다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/Arrows.java` 92–95행, 파일 SHA-256 `62beb1afb1c3ba79…`.

```java
            if(current==null)continue; // already hidden by stock policy, never take ownership
            if(current!=shared)throw new IllegalStateException("foreign activity mapping");
            targets[i]=target;
            backup[i]=current;
```

**검증/범위:** 기존 여섯 그룹에서 숨김과 복귀 실기. Wi-Fi 연결/속도 변경 검증 아님.

[LP12 변경 이력과 이식 조건](../rom/patches/LP12.md)

<a id="lp13"></a>
### LP13 · `ui-frame/SemCopy.java` · half

075에 추가한 별도 객체의 반경 산술. 다음 코드의 dst는 원본 객체가 아니다. 양수는 절반, 최소 1이며 0과 음수는 그대로.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/SemCopy.java` 15–16행, 파일 SHA-256 `f6fb338222657641…`.

```java
            int radius = src.getBlurRadius();
            dst.setBlurRadius(radius > 0 ? Math.max(1, radius / 2) : radius);
```

**검증/범위:** 최근 앱 반경 250→125 관측과 복귀 이력. 전체 프레임 개선 미확인.

[LP13 변경 이력과 이식 조건](../rom/patches/LP13.md)

<a id="lp14"></a>
### LP14 · `ui-frame/Wifi.java` · extended

075에 추가. 선택 장면에만 LP13의 변환을 쓰고 미활성·인식 못한 장면·예외 때 원본 전달. 같은 구현 계층이며 LP13을 파일 변경 두 번으로 세지 않는다.

**분류:** 새 추가 파일의 후 원본 일부(전 본문 없음). **원본 위치:** `ui-frame/Wifi.java` 138–142행, 파일 SHA-256 `01cfae87d0306615…`.

```java
    public static SemBlurRegionData[] extended(SurfaceControl sc,SemBlurRegionData[] rows){
        if(active==0||rows==null||rows.length==0)return rows;
        try{return scene(sc)?SemCopy.half(rows):rows;}
        catch(Exception|LinkageError ignored){return rows;}
    }
```

**검증/범위:** 패널 300→150, 별도 작업표시줄 300 유지. 087 실제 재실행은 미확인.

[LP14 변경 이력과 이식 조건](../rom/patches/LP14.md)

<a id="lp18"></a>
### LP18 · `UserInitEntryActivity.java` · showBoostyFor

R8 PC 후보 저장 diff 발췌. 실효 앱 언어가 러시아어일 때만 버튼 표시. 실제 목적지·주소는 포함하지 않았다.

**분류:** 보존된 unified diff의 실제 줄 발췌(해당 hunk 전체 아님). **원본 위치:** `boosty.diff` 50–52행, 파일 SHA-256 `77ac474ffb8de30d…`.

```diff
+    static boolean showBoostyFor(Locale displayLocale) {
+        return "ru".equals(UiText.language(displayLocale));
+    }
```

**검증/범위:** 원래 표시 판정 PC 15/15. 087 동작·당시 결합 APK 기기 설치 미확인.

[LP18 변경 이력과 이식 조건](../rom/patches/LP18.md)

<a id="lp19"></a>
### LP19 · `BugReportActivity.java` · addPhotoBubble

R8 사진 전체화면 후보 저장 diff 발췌. 사용자가 누를 때 축소 그림을 가져오고 공통 뷰어에 넘긴다. 본문과 첨부 운영 데이터는 포함하지 않았다.

**분류:** 보존된 unified diff의 실제 줄 발췌(해당 hunk 전체 아님). **원본 위치:** `fullscreen.diff` 169–174행, 파일 SHA-256 `6ed89a6c1183460b…`.

```diff
+        thumb.setOnClickListener(v -> {
+            Bitmap cached=photoThumbs.get(key);
+            if (cached==null && thumb.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)
+                cached=((android.graphics.drawable.BitmapDrawable) thumb.getDrawable()).getBitmap();
+            ChatPhotoViewer.open(this,local,remote,cached);
+        });
```

**검증/범위:** 호스트 조건 25개 및 로컬 APK. 실기 핸드오프와 사용자 제출 성공은 별개.

[LP19 변경 이력과 이식 조건](../rom/patches/LP19.md)

<a id="lp20"></a>
### LP20 · `DiagnosticSignals.java` · SYSTEM_WATCHDOG 항목

v4→v5 호스트 후보 저장 diff 발췌. 다른 공식 로그 표기를 같은 실패 범주로 받아들이되 길이와 제어문자를 제한한다. Watchdog 자체를 변경하지 않는다.

**분류:** 보존된 unified diff의 실제 줄 발췌(해당 hunk 전체 아님). **원본 위치:** `v4-to-v5-two-official-log-formats.diff` 13–14행, 파일 SHA-256 `b8fd372487c2618b…`.

```diff
-        new Rule("Watchdog",Feature.BOOT_SYSTEM,"SYSTEM_WATCHDOG",Value.FAILURE,"(?:Watchdog killing system process|\\*\\*\\* WATCHDOG KILLING SYSTEM PROCESS:)[ -~]{0,160}"),
+        new Rule("Watchdog",Feature.BOOT_SYSTEM,"SYSTEM_WATCHDOG",Value.FAILURE,"(?:Watchdog killing system process|\\*\\*\\* WATCHDOG KILLING SYSTEM PROCESS:)[ -~]{0,160}|!@\\*\\*\\* WATCHDOG KILLING SYSTEM PROCESS: [^\\p{Cc}\\p{Cf}]{0,140}"),
```

**검증/범위:** fixture 파일은 있으나 확인된 이 항목 독립 실행 결과, 기기 효과 및 087 포함은 미확인.

[LP20 변경 이력과 이식 조건](../rom/patches/LP20.md)
