# Original–V3.2 초기 커널에서 실제로 바뀐 코드

[커널 목차](../01-ONEUI-KERNEL-INVENTORY.md) · [초기 커널 패치 원장](../kernel-patches/KP00.md)

아래는 TB371FC One UI 9 프로젝트에 보존된 unified diff에서 **원래 줄을 그대로 가져온 실제 코드**다. `-`는 수정 전에서 삭제된 행, `+`는 수정 후에 추가된 행, 맨 앞 공백은 원본 문맥이다. 하나의 발췌로 이어지지 않는 범위는 블록을 나눴다. 설명이나 예시를 원본 코드로 바꿔 쓰지 않았다.

**집계:** [KP00](../kernel-patches/KP00.md)의 보존 diff 11개·39 파일행·고유 17개 소스 경로·161 hunk 중, 여기서는 **8개 diff에서 12개 소스 경로, 근거 ID 17개·실제 소구간 30개·patch 줄 149개**를 발췌했다. 149는 문맥과 변경 줄 합계다. 같은 변경 및 복원본을 설치 기능으로 다시 세지 않았다. 작성 중 새 기기 시험이나 배포는 하지 않았다.

**출처와 권리:** 발췌 출처는 각 블록에 표시된 TB371FC One UI 9 프로젝트의 로컬 변경 diff다. Linux 및 장치 공급업체 기초 드라이버의 전체 파일은 싣지 않았다. 기존 권리 표시와 해당 원본 파일 조건은 그대로 적용되며 새 라이선스가 부여됐다는 뜻이 아니다. 새 보드 파일의 명시된 SPDX는 해당 근거에 따로 표시했다.

## 먼저 찾을 코드

| 변경 ID | 원본 diff | 기준 빌드 | 실제 코드 | 겹침·한계 |
|---|---|---|---|---|
| [KP06](../kernel-patches/KP06.md) | `spinel-keyboard-probe.patch` | #19/#20 | [KEC01](#kec01), [KEC02](#kec02) | 대상 판정/디스크립터/정리 선택 발췌; GPIO·타이밍 상세는 미발췌. |
| [KP07](../kernel-patches/KP07.md) | `mm8013-charge-counter.patch` | #21/#22 | [KEC03](#kec03) | 읽기/오류/환산/속성 연결. |
| [KP08](../kernel-patches/KP08.md) | `kernel-v3/keyboard.patch` | V3 초안 | [KEC04](#kec04) | 입력/연결 상태만 발췌. 자체 입력 보고 세부 바이트를 옮기지 않음. |
| [KP09](../kernel-patches/KP09.md) | `kernel-v3/pen.patch` | V3 초안 | [KEC05](#kec05) | 예약 취소/준비 알림. 초안과 최종을 독립 기능으로 중복 계수하지 않음. |
| [KP10](../kernel-patches/KP10.md) | `kernel-v3/main.patch` | #23/#24 | [KEC06](#kec06), [KEC07](#kec07), [KEC08](#kec08), [KEC09](#kec09), [KEC10](#kec10), [KEC11](#kec11), [KEC12](#kec12) | 15 경로/56 hunk 중 일반 가지 11 경로의 선택 발췌. USB PD 및 SMB5 열 정책 네 경로는 아래 표 참고. 보드 파일의 비공개 진단은 제외. |
| [KP11](../kernel-patches/KP11.md) | `kernel-v3/trial25/fixed.patch` | #25 | 없음 | PD 한 파일 6 hunk이고 #24 main의 이미 관측한 PD 변경과 동일. 협상 전압·전류·제한 정책을 재현하는 코드라 본문에 싣지 않음. |
| [KP12](../kernel-patches/KP12.md) | `kernel-v3/trial26/restore.patch` | 초기 #26/중간 v3.2 페어 | [KEC13](#kec13), [KEC14](#kec14), [KEC15](#kec15) | #24에서 8개 파일 변경을 그대로 재사용. 세 수정 파일의 새 발췌만 추가. 같은 8개 본문을 중복 인용하지 않음. |
| [KP13](../kernel-patches/KP13.md) | `kernel-v3/v3.2-chgfix/charging-fix.patch` | 최종 #26/#27 | [KEC16](#kec16) | 2파일 중 ADC 측정 환산만 발췌. JEITA 펌프 제어는 비공개. |
| [KP14](../kernel-patches/KP14.md) | `kernel-v3/v3.2-chgfix/i2c-hid-nullfix.patch` | 최종 #26/#27 | [KEC17](#kec17) | 정확한 추가 1줄과 위치 문맥. |
| [KP15](../kernel-patches/KP15.md) | `kernel-v3/v3.2-chgfix/pps-20mv-fix.patch` | 최종 #26/#27 | 없음 | PD PPS 요청 처리 경계 소스는 있지만 협상/제한 변경을 직접 재현하지 않도록 코드 비공개. |
| [KP16](../kernel-patches/KP16.md) | `kernel-v3/v3.2-chgfix/batt-profile-vote-fix.patch` | 최종 #26/#27 | 없음 | DT 충전 전류·전압 프로필의 제어 경로 실제 hunk는 보존. 설정·전력 한계 코드로 분류해 본문 비공개. |

## 실제 코드 발췌

<a id="kec01"></a>
### KEC01 · 포고 전용을 실물 확인 뒤 분기

- **연결:** [KP06 변경과 근거](../kernel-patches/KP06.md)
- **원본:** `work/r10-kernel-spinel-keyboard-pc/spinel-keyboard-probe.patch` · SHA-256 접두 `476385e9acb1`.
- **반영·검증:** #19/#20 PC; #20 한 기기 등록, 장기 입력 미검증.
- **왜 바뀌었나:** 첫 블록은 Spinel 판정 뒤에만 전용 준비를 실행하고 실패 반환을 보존한다. 다음 두 블록은 Spinel 전용 디스크립터와 일반 장치의 기존 읽기를 구분한다. 발췌 사이 줄을 넣거나 추정하지 않았다.

`drivers/hid/i2c-hid/i2c-hid-core.c` · i2c_hid_probe · patch 120~125행, 수정 전 — / 수정 후 1370~1375행 (`@@ -1268,6 +1367,13 @@`).

```diff
+	ihid->spinel_keyboard = spinel_keyboard_dt(client);
+	if (ihid->spinel_keyboard) {
+		ret = spinel_keyboard_enable(client);
+		if (ret)
+			return ret;
+	}
```

`drivers/hid/i2c-hid/i2c-hid-core.c` · i2c_hid_probe · patch 140~142행, 수정 전 — / 수정 후 1418~1420행 (`@@ -1309,15 +1415,18 @@`).

```diff
+	if (ihid->spinel_keyboard) {
+		ret = spinel_keyboard_descriptor(ihid);
+	} else {
```

`drivers/hid/i2c-hid/i2c-hid-core.c` · i2c_hid_probe · patch 150~153행, 수정 전 1318~1320 / 수정 후 1428~1429행 (`@@ -1309,15 +1415,18 @@`).

```diff
+		ret = i2c_hid_fetch_hid_descriptor(ihid);
 	}
-
-	ret = i2c_hid_fetch_hid_descriptor(ihid);
```

<a id="kec02"></a>
### KEC02 · I²C HID 제거 시 초기화 순서와 장치 범위

- **연결:** [KP06 변경과 근거](../kernel-patches/KP06.md)
- **원본:** `work/r10-kernel-spinel-keyboard-pc/spinel-keyboard-probe.patch` · SHA-256 접두 `476385e9acb1`.
- **반영·검증:** #19/#20 PC; #20 연결 장치 등록. 제거 오류의 기기 재현은 별도.
- **왜 바뀌었나:** 삭제한 두 호출은 로컬 HID 포인터 초기화 이전이었다. 포인터를 받은 뒤 해당 속성을 만들던 기존 키보드 모델에서만 제거하고, 일반 HID 종료는 공통 경로로 유지한다.

`drivers/hid/i2c-hid/i2c-hid-core.c` · i2c_hid_remove · patch 177~185행, 수정 전 1421~1425 / 수정 후 1533~1538행 (`@@ -1418,10 +1530,11 @@`).

```diff
-	device_remove_file(&hid->dev, &dev_attr_version);
-	device_remove_file(&hid->dev, &dev_attr_kb_status);
-
 	hid = ihid->hid;
+	if (hid->vendor == VID_KB_LENOVO && hid->product == PID_KB_LENOVO) {
+		device_remove_file(&hid->dev, &dev_attr_version);
+		device_remove_file(&hid->dev, &dev_attr_kb_status);
+	}
 	hid_destroy_device(hid);
```

<a id="kec03"></a>
### KEC03 · 잔여 전하량을 Android 단위로 전달

- **연결:** [KP07 변경과 근거](../kernel-patches/KP07.md)
- **원본:** `work/r10-kernel-mm8013-counter-pc/mm8013-charge-counter.patch` · SHA-256 접두 `3cf3460d968b`.
- **반영·검증:** #21/#22, PC 12/12 및 #22 값 중계 확인; 절대 계측 정확도 미검증.
- **왜 바뀌었나:** 팩 설정 비트로 잔여 전하량 읽기의 해상도를 선택해 µAh로 환산한다. 설정과 잔량 읽기 실패는 오류로 반환한다. 새 `CHARGE_COUNTER` 속성은 같은 helper를 부르고 전력 제한을 쓰지 않는다.

`drivers/power/supply/qcom/mm8013c06_battery.c` · mm8013_get_charge_counter · patch 40~56행, 수정 전 — / 수정 후 670~686행 (`@@ -641,6 +644,48 @@`).

```diff
+    config = mm8013_read_reg(fuel->client, REG_PACK_CONFIG);
+    if (config < 0) {
+        ret = config;
+        goto out;
+    }
+    remaining = mm8013_read_reg(fuel->client, REG_CHARGE_COUNTER);
+    if (remaining < 0) {
+        ret = remaining;
+        goto out;
+    }
+
+    *uah = remaining * ((config & MM8013_PACK_CONFIG_CRESO) ? 100 : 1000);
+    ret = 0;
+
+out:
+    mutex_unlock(&fuel->suspend_lock);
+    return ret;
```

`drivers/power/supply/qcom/mm8013c06_battery.c` · mm8013_battery_props · patch 66행, 수정 전 — / 수정 후 697행 (`@@ -649,6 +694,7 @@`).

```diff
+    POWER_SUPPLY_PROP_CHARGE_COUNTER,
```

`drivers/power/supply/qcom/mm8013c06_battery.c` · mm8013_get_property 속성 분기 · patch 74~77행, 수정 전 — / 수정 후 733~736행 (`@@ -684,6 +730,10 @@`).

```diff
+    case POWER_SUPPLY_PROP_CHARGE_COUNTER:
+        ret = mm8013_get_charge_counter(power_supply_get_drvdata(psy),
+                                        &val->intval);
+        break;
```

<a id="kec04"></a>
### KEC04 · 포고 입력 초안: 연결 여부와 일반 HID 분리

- **연결:** [KP08 변경과 근거](../kernel-patches/KP08.md)
- **원본:** `work/kernel-v3/keyboard.patch` · SHA-256 접두 `de4c2705d891`.
- **반영·검증:** #23/#24 이전 초안; 당시 적용 검사 범위, 독립 배포 없음.
- **왜 바뀌었나:** 전용 입력 보고가 처리됐을 때만 일반 보고 경로로 넘기지 않는다. 연결/분리 플래그가 바뀔 때만 등록 여부를 조정한다. 최종 종합본의 같은 입구는 KEC10, 후속 깨우기 중복 방지는 KEC15.

`drivers/hid/i2c-hid/i2c-hid-core.c` · I²C HID 입력 보고 분기 · patch 53~55행, 수정 전 — / 수정 후 670~672행 (`@@ -656,6 +667,10 @@`).

```diff
+	if (ihid->spinel_keyboard &&
+	    spinel_keyboard_handle_input(ihid, ret_size))
+		return;
```

`drivers/hid/i2c-hid/i2c-hid-core.c` · spinel_keyboard_handle_input · patch 375~385행, 수정 전 — / 수정 후 1599~1609행 (`@@ -1273,9 +1288,372 @@`).

```diff
+		if (!spinel_kb.input_registered &&
+		    spinel_kb.connect_status == 1) {
+			if (!hidinput_connect(ihid->hid, 0))
+				spinel_kb.input_registered = true;
+		} else if (spinel_kb.input_registered &&
+			   spinel_kb.connect_status == 0) {
+			hidinput_disconnect(ihid->hid);
+			spinel_kb.input_registered = false;
+		} else {
+			return true;
+		}
```

<a id="kec05"></a>
### KEC05 · 펜 초안: 재감지 때 이탈 작업 취소

- **연결:** [KP09 변경과 근거](../kernel-patches/KP09.md)
- **원본:** `work/kernel-v3/pen.patch` · SHA-256 접두 `eef1ad327276`.
- **반영·검증:** #23/#24 이전 초안, 적용 정합성 기록; 배포·실사용 미확정.
- **왜 바뀌었나:** 이탈 관측 시점을 기준으로 정해진 짧은 창에 재감지됐을 때만 예약된 이탈 작업을 취소한다. NVT 초기화에서 이미 있던 펜 상태 연결을 활성화한 실제 변경은 이 초안과 종합의 일부에 공통이다.

`drivers/misc/ctn730/ctn730.c` · CTN730 상태 응답 분기 · patch 144~149행, 수정 전 — / 수정 후 999~1004행 (`@@ -935,18 +983,25 @@`).

```diff
+						if (ctn730_dev->pen_lost_start_time &&
+						    ktime_to_ms(ktime_sub(ktime_get(), ctn730_dev->pen_lost_start_time)) < PEN_LOST_CANCEL_WINDOW_MS) {
+							cancel_delayed_work_sync(&ctn730_dev->check_pen_lost_work);
+							ctn730_err(" cancel check pen lost\n");
+						}
+						ctn730_dev->pen_lost_start_time = 0;
```

`drivers/input/touchscreen/nt36532/nt36xxx.c` · nvt_ts_probe · patch 251~254행, 수정 전 2862~2863 / 수정 후 2862~2863행 (`@@ -2859,8 +2859,8 @@`).

```diff
-//	ts->nfc_state = 0;
-//	check_tp_state(1);
+	ts->nfc_state = 0;
+	check_tp_state(1);
```

<a id="kec06"></a>
### KEC06 · USB LAN 두 장치 ID를 기존 드라이버 정보에 연결

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합 → #26 복원 재사용; 링크/속도 전수 실기 미확인.
- **왜 바뀌었나:** 두 ID를 기존 `ax88179_info` 매치에 더했으며 다른 모델의 리비전 분기와 링크 설정을 바꾸지 않았다. #26 복원 변경줄이 이 소스 파일에서 정확히 같다.

`drivers/net/usb/ax_main.c` · USB 장치 매치 테이블 · patch 8~9행, 수정 전 — / 수정 후 2126~2127행 (`@@ -2122,6 +2122,9 @@`).

```diff
+	{ USB_DEVICE(0x04b4, 0x3610), .driver_info = (unsigned long)&ax88179_info },
+	{ USB_DEVICE(0x050d, 0x0128), .driver_info = (unsigned long)&ax88179_info },
```

<a id="kec07"></a>
### KEC07 · DualSense 표시 값 범위·락·기존 출력 워커

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합 → #26 복원 재사용; 모든 USB/Bluetooth LED 실기 미확인.
- **왜 바뀌었나:** 플레이어 표시 비트와 RGB 범위를 다르게 검증하고, 공유 상태를 유지하는 락에서 두 변경 종류를 각각 표시한 뒤 기존 워커를 호출한다. HID 패킷 본문과 타 장치용 출력 로직은 복사하지 않는다.

`drivers/hid/hid-playstation.c` · dualsense_leds_store · patch 411~425행, 수정 전 — / 수정 후 640~654행 (`@@ -611,9 +611,56 @@`).

```diff
+	if (kstrtou32(buf, 0, &val) || val > (player ? 31U : 0xffffffU))
+		return -EINVAL;
+	spin_lock_irqsave(&ps->lock, flags);
+	if (player) {
+		ds->player_leds_state = val;
+		ds->update_player_leds = true;
+	} else {
+		ds->lightbar_red = val >> 16;
+		ds->lightbar_green = val >> 8;
+		ds->lightbar_blue = val;
+		ds->update_lightbar = true;
+	}
+	spin_unlock_irqrestore(&ps->lock, flags);
+	schedule_work(&ds->output_worker);
+	return size;
```

<a id="kec08"></a>
### KEC08 · 트레이 상태만 읽어서 표시

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합 → #26 복원 재사용; 카드/트레이 조합의 실동작은 별도.
- **왜 바뀌었나:** 대상 프로젝트가 추가한 트레이 함수는 드라이버 상태에서 GPIO descriptor를 읽고, 오류 또는 읽은 값만 반환한다. 해당 진단 오브젝트의 빌드 등록도 실제 한 줄을 보였다. 같은 파일의 비공개 데이터 취급 경로는 싣지 않는다.
- **라이선스 출처:** 새 `tb371fc-board.c` 원본 diff 491행의 `SPDX-License-Identifier: GPL-2.0-only`.

`drivers/misc/Makefile` · drivers/misc 빌드 목록 · patch 487행, 수정 전 — / 수정 후 86행 (`@@ -82,3 +82,5 @@`).

```diff
+obj-y += tb371fc-board.o
```

`drivers/misc/tb371fc-board.c` · simtray_status_show / DEVICE_ATTR_RO · patch 501~509행, 수정 전 — / 수정 후 11~19행 (`@@ -0,0 +1,120 @@`).

```diff
+static ssize_t simtray_status_show(struct device *dev,
+		struct device_attribute *attr, char *buf)
+{
+	struct gpio_desc *cd = dev_get_drvdata(dev);
+	int v = gpiod_get_value_cansleep(cd);
+
+	return v < 0 ? v : scnprintf(buf, PAGE_SIZE, "%d\n", v);
+}
+static DEVICE_ATTR_RO(simtray_status);
```

<a id="kec09"></a>
### KEC09 · DSI 패널 설정 값 읽기용 진단

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합 → #26 복원 재사용; 주사율/해상도 변경 아님.
- **왜 바뀌었나:** 패널 노드가 있고 속성 읽기가 성공할 때만 수를 기록한다. 해당 로그는 등록 진단일 뿐 패널 선택, 전압 또는 실제 모드 변경을 하지 않는다.

`techpack/display/msm/dsi/dsi_display.c` · DSI 패널 초기화의 DT 속성 진단 분기 · patch 617~623행, 수정 전 — / 수정 후 3822~3828행 (`@@ -3819,6 +3819,13 @@`).

```diff
+	if (display->panel->panel_of_node) {
+		u32 count;
+
+		if (!of_property_read_u32(display->panel->panel_of_node,
+				"qcom,mdss-dsi-panel-count", &count))
+			dev_info(&display->pdev->dev, "TB371FC panel count = %u\n", count);
+	}
```

<a id="kec10"></a>
### KEC10 · 포고 전용 입력과 일반 HID 분리

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합의 실제 적용 hunk, #24는 부팅 실패·원복.
- **왜 바뀌었나:** 초안과 같은 이 입구는 Spinel 처리기가 해당 보고를 소비했을 때만 빠져나온다. 나머지 생명주기와 깨우기 변경을 이 세 줄의 결과로 일반화하지 않는다.

`drivers/hid/i2c-hid/i2c-hid-core.c` · I²C HID 입력 보고 분기 · patch 679~681행, 수정 전 — / 수정 후 670~672행 (`@@ -656,6 +667,10 @@`).

```diff
+	if (ihid->spinel_keyboard &&
+	    spinel_keyboard_handle_input(ihid, ret_size))
+		return;
```

<a id="kec11"></a>
### KEC11 · CTN730 헤더와 NVT의 준비·이탈 연결

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합; CTN730/NVT 본체 후속 회복은 #26 KP12.
- **왜 바뀌었나:** 펜 재검출 때 이탈 작업을 취소하는 한 줄, 구성 없는 경우의 호환 선언, NVT 준비 상태와 올바른 헤더 연결이다. 보드·펌웨어 식별 상태나 모델 내용은 포함하지 않았다.

`drivers/misc/ctn730/ctn730.c` · CTN730 상태 응답 분기 · patch 1252행, 수정 전 — / 수정 후 943행 (`@@ -905,6 +940,7 @@`).

```diff
+						cancel_delayed_work_sync(&ctn730_dev->check_pen_lost_work);
```

`drivers/misc/ctn730/ctn730.h` · check_tp_state 조건부 선언 · patch 1378~1386행, 수정 전 8 / 수정 후 9~17행 (`@@ -2,7 +2,16 @@`).

```diff
+#ifdef CONFIG_NFC_NXP_CTN730
+int check_tp_state(int state);
+#else
+static inline int check_tp_state(int state)
+{
+	return 0;
+}
 #endif
+#endif
```

`drivers/input/touchscreen/nt36532/nt36xxx.c` · nvt_ts_probe · patch 1393~1396행, 수정 전 2862~2863 / 수정 후 2862~2863행 (`@@ -2859,8 +2859,8 @@`).

```diff
-//	ts->nfc_state = 0;
-//	check_tp_state(1);
+	ts->nfc_state = 0;
+	check_tp_state(1);
```

`drivers/input/touchscreen/nt36532/nt36xxx.h` · NVT 헤더 상대 include · patch 1422~1423행, 수정 전 37 / 수정 후 37행 (`@@ -34,7 +34,7 @@`).

```diff
-//#include "../../../nfc/ctn730/ctn730.h"
+#include "../../../misc/ctn730/ctn730.h"
```

<a id="kec12"></a>
### KEC12 · MM8013 관측 전압 값만 시간 제한 평균에 반영

- **연결:** [KP10 변경과 근거](../kernel-patches/KP10.md)
- **원본:** `work/kernel-v3/main.patch` · SHA-256 접두 `34d10a504722`.
- **반영·검증:** #23/#24 종합의 모형·정적 근거; #26 후속에서는 오류 반환도 보완.
- **왜 바뀌었나:** 유효 전압만 관측 평균을 갱신한다. 초기/오래된 평균을 갱신하는 경우와 정상 연속 평균을 구분하고, 별도 폴링이나 충전 제어를 만들지 않는다. #26은 가짜 측정 값을 반환 경로에서도 구분했다(KEC14).

`drivers/power/supply/qcom/mm8013c06_battery.c` · MM8013 전압 읽기의 관측 평균 분기 · patch 219~227행, 수정 전 — / 수정 후 180~188행 (`@@ -175,6 +177,15 @@`).

```diff
+           /* Time-gated EWMA of real observations, never add a polling job. */
+           if (volt > 0 && volt != 0xffff &&
+               (!chip->avg_uv || time_after_eq(jiffies, chip->avg_stamp + HZ))) {
+               if (!chip->avg_uv || time_after(jiffies, chip->avg_stamp + 60 * HZ))
+                   chip->avg_uv = *val;
+               else
+                   chip->avg_uv += (*val - chip->avg_uv) / 8;
+               chip->avg_stamp = jiffies;
+           }
```

<a id="kec13"></a>
### KEC13 · CTN730 초기화된 상태만 콜백에 보이게 함

- **연결:** [KP12 변경과 근거](../kernel-patches/KP12.md)
- **원본:** `work/kernel-v3/trial26/restore.patch` · SHA-256 접두 `4203230b2148`.
- **반영·검증:** 초기 #26/중간 페어의 호스트·정적 근거. 최종 #26 부팅이 단독 인과는 아님.
- **왜 바뀌었나:** 두 mutex/이탈 작업 초기화를 IRQ 등록 전으로 올리고 같은 mutex의 늦은 초기화를 삭제했다. 이전 순서의 경쟁 가능성을 줄이는 변경이며 #24 실패의 유일 원인으로 증명되지 않았다. 아래 원본 조각 사이의 상이한 초기화 문맥은 의도적으로 제공하지 않는다.

`drivers/misc/ctn730/ctn730.c` · ctn730_probe 초기화 · patch 1181~1182행, 수정 전 — / 수정 후 2196~2197행 (`@@ -2124,6 +2193,13 @@`).

```diff
+	mutex_init(&ctn730_dev->bist_mutex);
+	mutex_init(&ctn730_dev->report_info_mutex);
```

`drivers/misc/ctn730/ctn730.c` · ctn730_probe 초기화 · patch 1186행, 수정 전 — / 수정 후 2201행 (`@@ -2124,6 +2193,13 @@`).

```diff
+	INIT_DELAYED_WORK(&ctn730_dev->check_pen_lost_work, check_pen_lost);
```

`drivers/misc/ctn730/ctn730.c` · ctn730_probe IRQ 등록 · patch 1199행, 수정 전 — / 수정 후 2221행 (`@@ -2138,6 +2214,18 @@`).

```diff
+	ret = devm_request_threaded_irq(ctn730_dev->dev, ctn730_dev->irq,
```

`drivers/misc/ctn730/ctn730.c` · ctn730_probe 후반 중복 제거 · patch 1230~1231행, 수정 전 2164~2165 / 수정 후 —행 (`@@ -2145,24 +2233,6 @@`).

```diff
-	mutex_init(&ctn730_dev->bist_mutex);
-	mutex_init(&ctn730_dev->report_info_mutex);
```

<a id="kec14"></a>
### KEC14 · MM8013 무효 전압을 정상 관측에서 제외

- **연결:** [KP12 변경과 근거](../kernel-patches/KP12.md)
- **원본:** `work/kernel-v3/trial26/restore.patch` · SHA-256 접두 `4203230b2148`.
- **반영·검증:** 초기 #26 복원에 포함, 최종 조합 계측과는 별개.
- **왜 바뀌었나:** 부호 오류와 같은 분기에서 장치의 무효 표식 `0xffff`를 다룬다. 해당 값이 정상 전압으로 환산되지 않으며, 측정 상태에서 충전 제어를 변경하지 않는다.

`drivers/power/supply/qcom/mm8013c06_battery.c` · MM8013 전압 반환 분기 · patch 28~29행, 수정 전 172 / 수정 후 174행 (`@@ -169,12 +171,22 @@`).

```diff
-       if (volt < 0)
+       if (volt < 0 || volt == 0xffff)
```

<a id="kec15"></a>
### KEC15 · 이미 화면이 켜진 상태의 중복 포고 복귀 호출 방지

- **연결:** [KP12 변경과 근거](../kernel-patches/KP12.md)
- **원본:** `work/kernel-v3/trial26/restore.patch` · SHA-256 접두 `4203230b2148`.
- **반영·검증:** 초기 #26 호스트에서 해당 호출 1→0; 현장 부팅 실패를 재현한 시험은 아님.
- **왜 바뀌었나:** 이미 깨어 있고 화면 켜짐 상태인 경우 기존 정리 경로로 돌아가, 첫 화면 알림의 재생이 I²C 요청으로 이어지지 않게 한다. 실제 전환에서 락/복귀 호출은 유지한다.

`drivers/hid/i2c-hid/i2c-hid-core.c` · kb_hid_resume · patch 780~784행, 수정 전 — / 수정 후 1560~1564행 (`@@ -1273,9 +1288,352 @@`).

```diff
+	if (!spinel_kb.already_sleep && READ_ONCE(spinel_kb.screen_on))
+		goto out;
+
+	mutex_lock(&spinel_ihid->reset_lock);
+	ret = spinel_kb_i2c_resume_locked(spinel_ihid);
```

<a id="kec16"></a>
### KEC16 · 해당 ADC 채널의 측정 스케일 교정

- **연결:** [KP13 변경과 근거](../kernel-patches/KP13.md)
- **원본:** `work/kernel-v3/v3.2-chgfix/charging-fix.patch` · SHA-256 접두 `c1902daf5eff`.
- **반영·검증:** 최종 #26/#27 포함, 순정 채널 대조. #26 단일 조합의 배터리 관측; ADC만의 인과 미확정.
- **왜 바뀌었나:** 해당 PMIC 센서의 일반 환산 enum에서 대상 센서군의 기존 enum으로 선택을 변경했다. 센서 쪽 두 줄만 발췌한다. 같은 물리 patch의 JEITA 제어부나 충전 전력·온도 값의 변경 절차는 포함하지 않는다.

`drivers/iio/adc/qcom-spmi-adc5.c` · qcom-spmi-adc5 센서 채널 표 · patch 7~8행, 수정 전 923 / 수정 후 923행 (`@@ -920,7 +920,7 @@`).

```diff
-					SCALE_HW_CALIB_PM5_SMB_TEMP)
+					SCALE_HW_CALIB_PM5_SMB1398_TEMP)
```

<a id="kec17"></a>
### KEC17 · 초기화 단계에서 client 포인터를 먼저 저장

- **연결:** [KP14 변경과 근거](../kernel-patches/KP14.md)
- **원본:** `work/kernel-v3/v3.2-chgfix/i2c-hid-nullfix.patch` · SHA-256 접두 `c9aeb6b9d946`.
- **반영·검증:** 최종 #26/#27에서 부팅 확인. #24의 패닉 원인을 단독 확정하지 않음.
- **왜 바뀌었나:** 포고 분기와 helper 전에 기존 `client`를 객체에 대입한다. 실패를 숨기거나 장치 확인을 생략하지 않는다. 실제 수정은 +줄 하나이며 주변은 위치 확인용, 재현 절차는 아니다.

`drivers/hid/i2c-hid/i2c-hid-core.c` · i2c_hid_probe · patch 7~10행, 수정 전 1734~1736 / 수정 후 1734~1737행 (`@@ -1731,6 +1731,7 @@`).

```diff
+	ihid->client = client;
 	ihid->spinel_wake_gpio = -EINVAL;
 	ihid->spinel_reset_gpio = -EINVAL;
 	ihid->spinel_keyboard = spinel_keyboard_dt(client);
```

## 원본 코드가 남아 있지 않은 경계

다음 구간은 동작 설명이 있어도 실제 수정 코드를 검증하지 못했다. 다른 코드로 추정해서 채우지 않았다.

| 변경 ID | 대상 | 코드가 없는 이유 |
|---|---|---|
| [KP01](../kernel-patches/KP01.md) | 순정 #1 원본 구현 | 비교 이미지 식별만 보존. 원래 소스 및 수정 전후 diff 없음. |
| [KP02](../kernel-patches/KP02.md) | #11·#12·#13 OTG | 배포 설명으로 함수와 동작을 확인. 해당 빌드의 원본 before/after diff 없음. |
| [KP03](../kernel-patches/KP03.md) | #14·#15 Tianma/NVT | 실기·실패 기록은 있으나 해당 빌드 경계의 원본 diff 없음. |
| [KP04](../kernel-patches/KP04.md) | #16 테더링·동번호 재빌드 | 실기와 소스 기준 지문은 있으나 그 변경의 원본 diff 본문 없음. 설정 변형 diff로 대체하지 않음. |
| [KP05](../kernel-patches/KP05.md) | #17·#18 초기 최적화 | 이미지·내장 설정 및 회귀 비교만 확보. 순정→V1 원본 차이 없음. |

## 확인했지만 싣지 않은 코드

아래 5개 소스 경로는 원본 분모에 남긴다. 전압·전류·온도 보호 및 협상 제어를 복사할 수 있는 코드, 작동시키는 절차, 비공개 설정·값은 싣지 않았다. 이 경로들의 원본 존재 및 적용/미적용 범위는 해당 KP 상세에 기록했다.

| 소스 경로 | 변경 ID | 제외 사유 |
|---|---|---|
| `drivers/usb/pd/policy_engine.c` | [KP10](../kernel-patches/KP10.md), [KP11](../kernel-patches/KP11.md), [KP15](../kernel-patches/KP15.md) | 보드별 PD 설정, 협상·요청 한계 처리. 안전한 발췌 범위 밖. |
| `drivers/power/supply/qcom/smb5-lib.h` | [KP10](../kernel-patches/KP10.md) | 아래 선택적 보드 충전/열 정책이 사용하는 구조체 변경. 정책과 한 묶음으로 코드 비공개. |
| `drivers/power/supply/qcom/qpnp-smb5.c` | [KP10](../kernel-patches/KP10.md), [KP16](../kernel-patches/KP16.md) | 보드 충전 설정표 및 충전 프로필 전압·전류 제어 전달. 소스 보존, 활성 제어 발췌 제외. |
| `drivers/power/supply/qcom/smb5-lib.c` | [KP10](../kernel-patches/KP10.md) | 온도와 충전 제한의 적용 정책. 보존 사실만 기록. |
| `drivers/power/supply/qcom/lenovo-jeita.c` | [KP13](../kernel-patches/KP13.md) | 온도·상태에 따른 펌프 요청. 측정 코드와 분리해 비공개. |

기존 프로젝트가 남긴 소스 조각이 공개판 전체 변경이라는 뜻은 아니다. 다른 기기에 옮길 때 기존 보드의 정상 드라이버·측정 단위·장치 트리·안전 정책을 먼저 확인한다. 포고 등록, 실제 키 입력, 케이블 측정, 배터리 순유입, 실제 온도 보호 동작은 서로 별도 검증이다.

라이선스 원문(해당 SPDX 원본에만 적용): [GNU GPL v2](../licenses/GPL-2.0.txt).
