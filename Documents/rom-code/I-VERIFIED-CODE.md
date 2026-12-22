# 입력·펜·키보드에서 실제로 바뀐 코드

[ROM 목차](../02-ONEUI-ROM-FUNCTION-INVENTORY.md) · [입력 변경 전후와 실기 범위](../rom/patches/I-SOURCE-AUDIT.md)

아래는 프로젝트 작성 코드 또는 라이선스가 확인된 기본 자료의 변경 행이다. 실제 문구·공백을 보존했고, 전체 코드가 없는 경우 앞뒤를 지어 보태지 않았다. 신규 후 코드, 전후 발췌, 저장 diff는 같은 증거가 아니다. 현재 검토는 Windows 프로젝트에 보존된 소스와 증거의 읽기만 했으며 실기·재빌드·공개는 하지 않았다. 취소·원복·후보를 087 정식 배포로 올리지 않았다.

**집계:** 이 부록에는 먼저 확인한 입력 기능 24개의 코드가 있다. 후속 확인분은 각 기능 본문에 추가했으며, 아래는 발췌하지 못한 사유다. 원본 파일 지문은 SHA-256 접두로 보여 주며, 논리적으로 동일한 사본을 별도 패치로 세지 않는다. 머리말에 별도 라이선스 발견을 확인하지 못한 프로젝트 작성 helpers에는 새 라이선스를 부여하지 않는다.

**AOSP 표기:** `Generic.kl`과 이를 보존해 사용한 호환 후보의 상위 AOSP 부분은 원본의 `Copyright (C) 2010 The Android Open Source Project`, [Apache License 2.0](../licenses/Apache-2.0.txt) 표기가 적용된다. 실제 포팅 맵 수정 행은 수정 전후를 표시했다.

## 코드 바로가기

[I09](#i09) · [I11](#i11) · [I16](#i16) · [I03](#i03) · [I04](#i04) · [I05](#i05) · [I12](#i12) · [I14](#i14) · [I17](#i17) · [I19](#i19) · [I20](#i20) · [I21](#i21) · [I22](#i22) · [I23](#i23) · [I26](#i26) · [I27](#i27) · [I28](#i28) · [I29](#i29) · [I30](#i30) · [I35](#i35) · [IX02](#ix02) · [IX03](#ix03) · [IX06](#ix06) · [IX08](#ix08)

<a id="i03"></a>
### I03 · `xgsi-display-color.cpp`

후 원본 413–414행; R7 동봉, R6/R7.4 정확한 쌍 없음. 일반 탈착 시 충전 재시작 대신 펜 입력 설정 반영을 두 번 예약한다. 기기 제어 주소 및 구현은 제외. 실기 완전 회복 미확인.

**원본 파일 SHA-256 앞 12자리:** `987c2742905d`.

```cpp
        schedulePenApply(200, "ctn730_detach");
        schedulePenApply(600, "ctn730_detach_retry1");
```

[I03 기능 설명](../rom/I03.md)

<a id="i04"></a>
### I04 · `xgsi-sec-touchpad.c`

후 원본 233–245행. 프레임 종료 뒤 활성 슬롯과 손가락 수를 합친다. 실제 입력 장치 설치 경로 및 초기·최신 실기는 별도.

**원본 파일 SHA-256 앞 12자리:** `e59008ccc056`.

```c
                    int active_cnt = 0;
                    int first_slot = -1;
                    for (int s = 0; s < 10; s++) {
                        if (slot_active[s]) {
                            if (first_slot < 0) first_slot = s;
                            active_cnt++;
                        }
                    }
                    int touch  = (active_cnt > 0) ? 1 : 0;
                    int finger = (active_cnt == 1) ? 1 : 0;
                    int dbl    = (active_cnt == 2) ? 1 : 0;
                    int trpl   = (active_cnt == 3) ? 1 : 0;
                    int quad   = (active_cnt >= 4) ? 1 : 0;
```

[I04 기능 설명](../rom/I04.md)

<a id="i05"></a>
### I05 · `Generic.kl`

실제 전후 diff의 hunk는 121행부터, 바뀐 키는 양쪽 122행. 이전 작업본→R7 stage, 동봉 IDC와 다른 키는 동일. Android Open Source Project © 2010, Apache License 2.0. 실제 오른 Alt 반응 재실행은 하지 않았다.

**원본 파일 SHA-256 앞 12자리:** `4d28d904e72e/84ceb7ba2071`.

```diff
@@ -121,3 +121,3 @@
 key 99    SYSRQ
-key 100   ALT_RIGHT
+key 100   LANGUAGE_SWITCH
 # key 101 "KEY_LINEFEED"
```

[I05 기능 설명](../rom/I05.md)

<a id="i12"></a>
### I12 · `RemotePenKeyDispatcher.java`

후 원본 22–38행; ZUI 모드 PC 후보. 처리와 일치한 DOWN/UP만 관리한다. 여기 token은 장치/클릭을 묶은 단순 정수 맵 키다. 087 실기 및 배포 미확인.

**원본 파일 SHA-256 앞 12자리:** `088c430e4e63`.

```java
        long token = ((long) event.getDeviceId() << 2) | click;
        Long handledTime = handledDown.get(token);
        boolean handled = handledTime != null && handledTime.longValue() == event.getDownTime();
        switch (event.getAction()) {
            case KeyEvent.ACTION_UP:
                if (handled) handledDown.remove(token);
                return handled;
            case KeyEvent.ACTION_DOWN:
                if (handled) return true; // Same press or its auto-repeat; never dispatch it twice.
                if (event.getRepeatCount() != 0 || event.isCanceled()) return false;
                if (handledTime != null) handledDown.remove(token); // Recover from a lost key-up.
                if (binding == null || !binding.run(click)) return false;
                if (handledDown.size() >= MAX_PENDING) {
                    handledDown.remove(handledDown.keySet().iterator().next());
                }
                handledDown.put(token, event.getDownTime());
                return true;
```

[I12 기능 설명](../rom/I12.md)

<a id="i14"></a>
### I14 · `DgtrPenButtonCompat.java`

후 원본 20–24 및 33–35행; v20 대상 PC 후보. 대상 앱·기종·단일 포인터·내장 펜 확인은 발췌 밖의 별도 가드다. 기존 다른 버튼을 전역 변경하지 않는다. 기기 필기 효과 미확인.

**원본 파일 SHA-256 앞 12자리:** `d0e15f160920`.

```java
        boolean secondaryOnly = state == MotionEvent.BUTTON_STYLUS_SECONDARY;
        boolean secondaryTransition = buttonAction
                && (secondaryOnly || state == 0)
                && m.getActionButton() == MotionEvent.BUTTON_STYLUS_SECONDARY;
        if (!secondaryOnly && !secondaryTransition) return;
```

```java
        // The app tests equality with PRIMARY (32) on ACTION_DOWN, not a bit mask.
        if (secondaryOnly) m.setButtonState(MotionEvent.BUTTON_STYLUS_PRIMARY);
        if (secondaryTransition) m.setActionButton(MotionEvent.BUTTON_STYLUS_PRIMARY);
```

[I14 기능 설명](../rom/I14.md)

<a id="i17"></a>
### I17 · `TbPenStroke.java`

후 원본 12·15·173–175·215–220행 발췌; QA11 PC 후보. 정상 직전 획과 450ms 이내 이어지면 170ms 대기하지 않고 같은 뷰에 전달. PC 17 중 12, 1.20 로컬 설치/부팅과 실제 획 검증은 별도.

**원본 파일 SHA-256 앞 12자리:** `ec56fff2e620`.

```java
    private static final int WINDOW_MS = 170;
```

```java
    private static final int CONTINUE_MS = 450;
```

```java
        if (a==MotionEvent.ACTION_CANCEL || a==MotionEvent.ACTION_POINTER_DOWN) INK_UP.remove();
        if (a==MotionEvent.ACTION_UP && active(v) && stylus(e) && (s==null || (!s.erasing && s.root.get()==v)))
            INK_UP.set(e.getEventTime());
```

```java
            Long lifted=INK_UP.get();
            INK_UP.remove();
            if (lifted!=null && e.getEventTime()>=lifted && e.getEventTime()-lifted<=CONTINUE_MS) {
                trace("AP501U stroke skipped: fast ink continuation");
                return v.dispatchPointerEvent(e);
            }
```

[I17 기능 설명](../rom/I17.md)

<a id="i19"></a>
### I19 · `TbNotesQuickTools.java`

후 원본 88–102행, 통합 로컬 후보. 표시된 편집기 좌표/창 일치 확인. 오래된 탐색은 컨테이너 부재 때만. PC 256/257 및 AP501U 일부 실기, 정식·087 종단 아님.

**원본 파일 SHA-256 앞 12자리:** `980be35cedf9`.

```java
    private static View editorAt(View v,MotionEvent e) {
        // Use the same clipped editor and coordinate space as TbNotesPenBubble.
        // Never fall back after ambiguity, clipping, or budget exhaustion.
        View content=v.findViewById(android.R.id.content);
        if(content==null) {
            // Legacy window without an Android content container.
            return editorAt(v,e.getRawX(),e.getRawY(),new int[2],new int[]{256},0);
        }
        if(!(content instanceof FrameLayout)||!v.getWindowToken().equals(content.getWindowToken()))return null;
        int[] origin=new int[2];
        v.getRootView().getLocationOnScreen(origin);
        TbNotesVisibleEditor.Result result=TbNotesVisibleEditor.atPoint((FrameLayout)content,
                v.getWindowToken(),e.getRawX()-origin[0],e.getRawY()-origin[1]);
        return result.code==TbNotesVisibleEditor.OK?result.editor:null;
    }
```

[I19 기능 설명](../rom/I19.md)

<a id="i20"></a>
### I20 · `PenOverlayService.java`

1.40→1.41의 기존 syncBubble에 더한 두 실제 줄과 이후의 9초 예약 원문. 유효한 패널과 중복 표시를 정리하고 9초 경과 예약을 따로 관리한다. AP501U 일부 실제, 087 재검 미확인.

**원본 파일 SHA-256 앞 12자리:** `92e6d1ce5af8/0ebb1b323e06`.

```diff
     private void syncBubble(PenState s) {
+        if(keepNotesPanel()){removeBubble();return;}
+        if(notesPanelRevision>=0)removePanel();
```

```java
                handler.removeCallbacks(closeNotesPanel);
                handler.postDelayed(closeNotesPanel,9000);
```

[I20 기능 설명](../rom/I20.md)

<a id="i21"></a>
### I21 · `PenMenuScope.java`

실제 전후 diff 30–32행, 1.41→1.42; 오른쪽 우선, 기존 안전 영역 제한 유지. PC 1342 및 홈 화면 로컬 실기, 다른 화면/087 미시험.

**원본 파일 SHA-256 앞 12자리:** `4399528eb3a9/e429245a9a6f`.

```diff
     static int panelX(int tip,int left,int right,int width,int gap){
-        int preferred=right-tip>=tip-left ? tip+gap : tip-gap-width;
+        int preferred=tip+gap; // Keep the menu on the right, including the right half of the display.
         return place(preferred,left,right-width);
```

[I21 기능 설명](../rom/I21.md)

<a id="i22"></a>
### I22 · `TbPenTip.java`

1.42→1.43 입출력 후보의 실제 수정. 같은 뷰와 같은 펜의 최근 호버에서만 버튼 전이 때 그 값을 유지한다. BTP-131 일부 및 PC 근거, 087 보편적 실기 미확인.

**원본 파일 SHA-256 앞 12자리:** `99845be501d6/1e49e4ba0569`.

```diff
-        if(action!=MotionEvent.ACTION_HOVER_ENTER&&action!=MotionEvent.ACTION_HOVER_MOVE){
+        // The 131 digitizer also reports its side switch before the BLE click.
+        // Only retain an existing hover for a button transition on the same pen.
+        boolean side=(action==MotionEvent.ACTION_BUTTON_PRESS||action==MotionEvent.ACTION_BUTTON_RELEASE)
+                && e.getActionButton()==MotionEvent.BUTTON_STYLUS_SECONDARY
+                && s!=null && s.owner.get()==v && s.pen==e.getDeviceId();
+        if(!side && action!=MotionEvent.ACTION_HOVER_ENTER&&action!=MotionEvent.ACTION_HOVER_MOVE){
```

[I22 기능 설명](../rom/I22.md)

<a id="i23"></a>
### I23 · `BannerPolicy.java`

1.43→1.44 실제 추가 6–17행. 전면 상태를 알 때만 현재 이벤트를 최대 3.2초 내 한 번 소비할 수 있다. BTP-131 일부 및 에뮬 시험은 087 재검증과 구분한다.

**원본 파일 SHA-256 앞 12자리:** `e2c30b8929ce/c8570f7944b5`.

```diff
 final class BannerPolicy {
+    // Only the current event can survive a short initial service/foreground race.
+    static final class Pending {
+        private long until=-1;
+        void clear(){until=-1;}
+        void remember(long now){until=now+VISIBLE_MS;}
+        boolean take(long now,boolean known,boolean allowed){
+            if(now>until || !known){if(now>until)clear();return false;}
+            boolean show=allowed && until>=0;
+            clear();
+            return show;
+        }
+    }
     static final long VISIBLE_MS = 3200;
```

[I23 기능 설명](../rom/I23.md)

<a id="i26"></a>
### I26 · `PenRatePolicy.java`

1.44→1.45 후 원본 8·12–23행. 지원 범위 및 실제 상태, 10초 지나도 접근 중이면 모드 계속 유지. 다른 기기의 120/144Hz 구현과 실제 필기는 따로 검증한다.

**원본 파일 SHA-256 앞 12자리:** `8b48d45a1808`.

```java
    static final long IDLE = 10000;
```

```java
    static float number(String value) {
        try { return value==null ? 0f : Float.parseFloat(value); }
        catch (NumberFormatException bad) { return -1f; }
    }
    static boolean eligible(String low,String high,float actual) {
        float floor=number(low), cap=number(high);
        if (!(floor==0 || floor==120 || floor==144) || !(cap==0 || cap==120 || cap==144)) return false;
        return actual>0 && !(floor==120 && cap==120) && !(floor>cap && cap>0);
    }
    static boolean expired(long now,long last,boolean inRange) {
        return !inRange && now-last>=IDLE;
    }
```

[I26 기능 설명](../rom/I26.md)

<a id="i27"></a>
### I27 · `KernelPanel.java / KernelMenu.java`

R11.1→R11.3 실제 표시 옵션 diff와 R11.3 후 원본 359–366행. 대화상자에 키보드를 요청하는 UI만 싣는다. 릴리스 v31 안내·087 소스 흐름 확인, APK 교체/087 입력 실기 아님.

**원본 파일 SHA-256 앞 12자리:** `9688c8b5f58c/4feb7dd3373e/f7533901cd56 (087 참고 e9e6743ec1b0)`.

```diff
-        p.dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
+        p.dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
```

```java
        Runnable showIme = () -> {
            confirmation.requestFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(confirmation, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        };
        confirmation.setOnClickListener(v -> showIme.run());
        confirmation.postDelayed(showIme, 120);
```

[I27 기능 설명](../rom/I27.md)

<a id="i28"></a>
### I28 · `LiftToWakeTile.java`

후 원본 24–30행. R11.4 작업 소스와 087 보존본이 동일. 일반 wake 센서를 확인해 자기 앱의 타일만 상태가 다를 때 수정; 센서 실물 테스트가 아니다.

**원본 파일 SHA-256 앞 12자리:** `59e21ab7a730`.

```java
            SensorManager sensors = context.getSystemService(SensorManager.class);
            Sensor wake = sensors == null ? null : sensors.getDefaultSensor(WAKE_GESTURE);
            boolean show = OtaPatchCatalogDevice.target() && wake != null && wake.isWakeUpSensor();
            int state = show ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                             : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
            if (pm.getComponentEnabledSetting(tile) != state)
                pm.setComponentEnabledSetting(tile, state, PackageManager.DONT_KILL_APP);
```

[I28 기능 설명](../rom/I28.md)

<a id="i29"></a>
### I29 · `SpinelIme.java`

실제 이전 071 97–100행 / 이후 080~087 동일 신본 109–113행. 열린 입력을 되감아 상태만 재확인하도록 변경했다. 기기 노드 위치·설정 권한 등 미포함. PC 100/073 일부 실기; 087 재실행 없음.

**원본 파일 SHA-256 앞 12자리:** `dfccc62f9eab/b849d852cf97`.

```java
                boolean off=needsOverride();
                if(applied==null||applied!=off){
                    Thread.sleep(250);
                    if(needsOverride()!=off)continue;
```

```java
                        boolean off=readDetached(node,buf);
                        if(applied==null||applied!=off){
                            Thread.sleep(250);
                            if(readDetached(node,buf)!=off)continue;
                            if(off&&!needsOverride())throw new IOException("Spinel HID not ready");
```

[I29 기능 설명](../rom/I29.md)

<a id="i30"></a>
### I30 · `PenState.java`

1.45→1.46의 197행 실제 문구 diff. 이 조각은 상태 표시의 결과만 담는다. 064 설치·078 안내·087 1.47은 같은 버전이 아니다.

**원본 파일 SHA-256 앞 12자리:** `d569b7ce5ada/ce000d82d683`.

```diff
-        if (!connected) return tr("연결 대기 중");
+        if (!connected) return tr("블루투스 연결 안됨");
```

[I30 기능 설명](../rom/I30.md)

<a id="i35"></a>
### I35 · `Tb371fcKnockOn.java`

086 후 원본 74–83행; 087과 동일한 Java 입력이다. 화면 꺼진 상태에서는 대기하고, 깬 뒤 여유 시간을 둔다. 기존 예약 취소 뒤 깨어남 콜백도 취소하는 별도 변경은 설명에만 적었다. 086 실제 상태값과 087 더블탭 재실기는 별개다.

**원본 파일 SHA-256 앞 12자리:** `d919e4b26d21/3c397ef66d24`.

```java
            private final Runnable whenAwake = new Runnable() {
                @Override public void run() {
                    if (powerManager.isInteractive()) handler.postDelayed(sync(), 300);
                    else handler.postDelayed(this, 1000);
                }
            };

            private Runnable sync() {
                return this;
            }
```

[I35 기능 설명](../rom/I35.md)

<a id="ix02"></a>
### IX02 · `Vendor_17ef_Product_612b.kl`

후보 -7 저장 입력의 실제 추가 tail. 정확한 일반 기본 파일 11,474B 전체를 먼저 유지(335 선언)해 3 버튼만 붙인 뒤 338 선언. 시험판 -5/-6는 기존 매핑을 가렸고 실기 회복·087은 미확인. 기반 AOSP © 2010, Apache License 2.0.

**원본 파일 SHA-256 앞 12자리:** `84ceb7ba2071/331a67ce7661/bf221b47ea36`.

```diff
+# SB22: exact verified candidate usages; preserve every official R8 baseline entry above.
+key usage 0x0c0600 F13
+key usage 0x0c0601 F14
+key usage 0x0c0602 F15
```

[IX02 기능 설명](../rom/IX02.md)

<a id="ix03"></a>
### IX03 · `PenBatteryAliasPolicy.java`

1.29 PC 후 원본 후 처리 일부. 모델 별칭과 논리 입력 장치 조건만 보여 준다. AP500U 실기/배포 아님.

**원본 파일 SHA-256 앞 12자리:** `e0a842891006`.

```java
    static boolean alias(String n) {
        if (n==null) return false;
        n=n.trim().toLowerCase(Locale.ROOT);
        return n.equals("picasso")||n.equals("picasso-cd1");
    }
    static boolean soleLogicalKeyboard(int count, boolean keyboard) { return count==1 && keyboard; }
```

[IX03 기능 설명](../rom/IX03.md)

<a id="ix06"></a>
### IX06 · `TbHeldErase.java`

후 원본 10·68–72·78행; 5초 PC 후보다. 보류 동작을 1회만 소비하거나 초점을 잃을 때 지운다. PC 140+375 이력; 배포·실기 없음.

**원본 파일 SHA-256 앞 12자리:** `e948f63ad811`.

```java
    private static final int LIMIT = 5000;
```

```java
    static int take(View v, MotionEvent e) {
        TbHeldErase h = pending.get();
        if (h == null) return -1;
        h.run();
        long t = e.getEventTime(), now = SystemClock.uptimeMillis();
```

```java
    @Override public void onWindowFocusChanged(boolean focused) { if (!focused) run(); }
```

[IX06 기능 설명](../rom/IX06.md)

<a id="ix08"></a>
### IX08 · `x810_cover_hall.c`

R4.3 후 원본 103–104, 112–113, 117행 별도 발췌. 초기 센서값을 관찰한 뒤 상태 전이에만 키 의미를 전달한다. 장치 경로 및 제어 권한 미포함; big-palm과 별개.

**원본 파일 SHA-256 앞 12자리:** `c28bd2f3cbe1`.

```c
                float v = ev.data[0];
                int closed = (v < 0.5f) ? 1 : 0;
```

```c
                    if (last_state != -1 && closed != last_state) {
                        send_key(ufd, closed ? KEY_SLEEP : KEY_WAKEUP);
```

```c
                    last_state = closed;
```

[IX08 기능 설명](../rom/IX08.md)

<a id="i09"></a>
### I09 · `build_v16.py`

37–39행; R7.6-1 로컬 v16의 후 원본. 기존 공지 호출을 뒤에서부터 새 알림 모드와 맞추고 안내 조각을 덧붙인다. 아직 공개 이력과 달리 로컬 후보.

**원본 파일 SHA-256 앞 12자리:** `7bc89c4757e2`.

```python
    for call, mode in reversed(list(zip(calls, modes))):
        script = script[:call.start()] + call[1] + "notify_ota " + mode + script[call.end():]
    script = script.replace(posting[0], posting[0] + "\n\n" + notices, 1)
```

[I09 기능 설명](../rom/I09.md)

<a id="i11"></a>
### I11 · `ZuiPenPortPolicy.java`

5–13행 후 원본. 명시 선택이 없으면 기본값을 보존하고, 리모컨의 1~3 및 지원 동작만 사용한다. 화면 캡처·완성 파일 저장은 이 코드로 입증되지 않는다.

**원본 파일 SHA-256 앞 12자리:** `348a0bc589a7`.

```java
    static final int ONE_UI=0, ZUI=1;
    static final int NONE=0, MENU=1, NEW_NOTE=2, ALL_NOTES=3;
    private ZuiPenPortPolicy(){}
    static int menu(int m){return m==ZUI?ZUI:ONE_UI;}
    static int action(int a){return a>=NONE&&a<=ALL_NOTES?a:NONE;}
    static boolean click(int c){return c>=1&&c<=3;}
    static int resolve(boolean custom,int click,int selected){
        return custom&&click(click)?action(selected):NONE;
    }
```

[I11 기능 설명](../rom/I11.md)

<a id="i16"></a>
### I16 · `TbPenStroke.java`

87–93행 후속 PC 원문. 지원 펜은 단일 포인터 취급, 실제 클릭 상태구분과 대상 장치 조건을 검사한다. QA04 기기 시험과 동일한 전후 파일이나 087 귀속으로 승격하지 않는다.

**원본 파일 SHA-256 앞 12자리:** `1c8df41048c4`.

```java
    private static boolean stylus(MotionEvent e) {
        if (e.getPointerCount()!=1 || e.getToolType(0)!=MotionEvent.TOOL_TYPE_STYLUS ||
                e.getButtonState()!=0 || (e.getFlags() & 3)!=0 ||
                (!e.isFromSource(InputDevice.SOURCE_STYLUS) && e.getSource()!=InputDevice.SOURCE_TOUCHSCREEN)) return false;
        InputDevice d=e.getDevice();
        return d!=null && !d.isVirtual() && !d.isExternal() && "NVTCapacitivePen".equals(d.getName());
    }
```

[I16 기능 설명](../rom/I16.md)

<a id="i-not-listed"></a>
## 발췌하지 않은 입력 기능

| 기능 | 공개 검토용 코드가 없는 이유 |
|---|---|
| [I01](../rom/I01.md) | 초기 원본 전후 쌍이 없어 홈/터치 실기 기록만 있다. |
| [I06](../rom/I06.md) | 공개하지 않는 OEM 기능 조회 구현을 인용하지 않았다. |
| [I33](../rom/I33.md) | 설정 쓰기 자격 판정과 결합된 구현은 재현하지 않았다. 기능 문서에 기록된 상태만 유지. |
| [I34](../rom/I34.md) | OEM 프레임워크 코드나 복구/초기화 제어를 인용하지 않았다. |
| [IX01](../rom/IX01.md) | 제보와 작업 가설만. 원본 쌍이 확인되지 않았다. |
| [IX09](../rom/IX09.md) | 085 실험 철회. 현재 제품에 반영된 코드나 087 접근성 보완으로 인용하지 않는다. |
