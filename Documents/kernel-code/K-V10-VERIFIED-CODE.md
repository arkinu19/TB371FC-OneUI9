# V10 커널에서 실제로 바뀐 코드와 소스 델타

[커널 기능 목차](../01-ONEUI-KERNEL-INVENTORY.md) · [V10 커널 상세](../kernel/V10.md) · [초기 커널 실제 코드](K-EARLY-VERIFIED-CODE.md) · [R14.2 소스 변경 대조](../rom-code/OTA-R14.2-VERIFIED-CODE.md)

이 문서는 **V9 최종 원본(`kernel-v9-editor`, #101/#102)**에서 **V10 최종 원본(`kernel-v10-r29`, #109/#110)**으로 넘어가며 보존된 커널 소스·플랫폼·설정 변경을 정리한다. V10 원본 트리는 V9 트리를 기반으로 다음을 적용한 것이다.

| V10 구성 요소 | 내용 | 이 문서의 위치 |
| --- | --- | --- |
| 절전·터치·디스플레이·부스트 | `v10.diff` 6개 파일. NT36532 터치 펌웨어 보관·복구와 suspend/wake 경합, DSI panel bias 보존, SDE OFF 파이프라인 유지, CPU blank 부스트 | [1장](#v10-main-diff) — 전체 hunk |
| ksmbd 4.19 포트 | `port/ksmbd` 폴더 74개 파일을 `fs/ksmbd`로 복사하고, 그중 4.19 호환 수정 11개 파일을 `all-changes.diff`로 기록. `fs/Kconfig`·`fs/Makefile` 연결 | [2장](#v10-ksmbd-diff) — 전체 hunk |
| V9→V10 플랫폼 | `platform/abi.inc`, `install.py`, `r25_config.py`, `verify.sh`, `volume.json`, `tbntfs.img` 갱신과 `fs/tbntfs.c`·`fs/tb141_pins.h`·`fs/tbntfs.img` 반영. `bind.inc`·`vendor-build.prop` 동일 | [3장](#v10-platform-diff) — 텍스트 전체 diff |
| 커널 설정 | V9 `.config` 대비 4개 옵션 활성화. SMB1·SMB Direct·CIFS insecure legacy 비활성 | [4장](#v10-config-diff) |
| 빌드 산출물 | Image, System.map, KOTA, KMI, 서명·해시 | 이 문서에서 소스와 분리해 기록 |

**전체 소스:** V10 전체 커널 소스 트리는 [TB371FC-OneUI9-Kernel-OTA/source/v10](https://github.com/arkinu19/TB371FC-OneUI9-Kernel-OTA/tree/main/source/v10)에 공개돼 있다. [source/v10/README.md](https://github.com/arkinu19/TB371FC-OneUI9-Kernel-OTA/blob/main/source/v10/README.md)에 구성·빌드·확인 범위가 있다.

**출처와 권리:** 출처는 TB371FC One UI 9 프로젝트에 보존된 V10 소스·diff·설정이다. Linux 커널과 파생 ksmbd 코드에는 해당 GPL 조건이 적용되며, `tb419.h`에는 `GPL-2.0-or-later` SPDX가 명시돼 있다. 라이선스 전문: [GNU GPL v2](../licenses/GPL-2.0.txt). 이 문서는 수정 근거를 보여 주며 독립 빌드용 완전한 패치나 새 라이선스 부여가 아니다.

<a id="v10-main-diff"></a>
## 1. 절전·터치·디스플레이·부스트 diff 전체

`v10.diff` 17732바이트, SHA-256 `2d9c2095fbfd4142f88a2fa0a7c1f09e756ca556926391ca82f4aff8a1273847`. 6개 파일: `nt36xxx.h`, `nt36xxx_fw_update.c`, `nt36xxx.c`, `dsi_panel.c`, `cpu-boost.c`, `sde_kms.c`. 기능 설명은 [K25](../kernel/K25.md)·[K26](../kernel/K26.md)에 있다.

```diff
--- a/drivers/input/touchscreen/nt36532/nt36xxx.h
+++ b/drivers/input/touchscreen/nt36532/nt36xxx.h
@@ -353,6 +353,8 @@
 void nvt_fw_crc_enable(void);
 void nvt_tx_auto_copy_mode(void);
 void nvt_read_fw_history(uint32_t fw_history_addr);
+void nvt_resume_downloaded(void);
+bool nvt_boot_fw_cached(void);
 int32_t nvt_update_firmware(char *firmware_name);
 int32_t nvt_check_fw_reset_state(RST_COMPLETE_STATE check_reset_state);
 int32_t nvt_get_fw_info(void);
--- a/drivers/input/touchscreen/nt36532/nt36xxx_fw_update.c
+++ b/drivers/input/touchscreen/nt36532/nt36xxx_fw_update.c
@@ -25,6 +25,21 @@
 
 static ktime_t start, end;
 const struct firmware *fw_entry = NULL;
+/* The driver is a singleton. Hold one *successfully installed* immutable
+ * image until SPI teardown. Every download still parses and checks it. */
+static const struct firmware *tb_boot_fw;
+static const struct firmware *tb_pending_fw;
+
+static void tb_drop_boot_fw(void *fw)
+{
+	tb_boot_fw = NULL;
+	release_firmware(fw);
+}
+
+bool nvt_boot_fw_cached(void)
+{
+	return tb_boot_fw != NULL;
+}
 static size_t fw_need_write_size = 0;
 static uint8_t *fwbuf = NULL;
 
@@ -312,7 +327,7 @@
 *******************************************************/
 static void update_firmware_release(void)
 {
-	if (fw_entry) {
+	if (fw_entry && fw_entry != tb_boot_fw) {
 		release_firmware(fw_entry);
 	}
 
@@ -338,7 +353,16 @@
 	while (1) {
 		NVT_LOG("filename is %s\n", filename);
 
-		ret = request_firmware(&fw_entry, filename, &ts->client->dev);
+		if (tb_boot_fw && !strcmp(filename, "novatek_ts_tm_fw_6.bin")) {
+			fw_entry = tb_boot_fw;
+			ret = 0;
+		} else if (tb_pending_fw && !strcmp(filename, "novatek_ts_tm_fw_6.bin")) {
+			fw_entry = tb_pending_fw;
+			tb_pending_fw = NULL;
+			ret = 0;
+		} else {
+			ret = request_firmware(&fw_entry, filename, &ts->client->dev);
+		}
 		if (ret) {
 			NVT_ERR("firmware load failed, ret=%d\n", ret);
 			goto request_fail;
@@ -861,15 +885,25 @@
 			(long) ktime_us_delta(end, start));
 /*Spinel code for charging by wangxin77 at 2023/03/06 start*/
 	ts->fw_update_stat = 1;
+	nvt_resume_downloaded();
 	/* Get FW Info */
 	ret = nvt_get_fw_info();
 	if (ret) {
 		NVT_ERR("nvt_get_fw_info failed. (%d)\n", ret);
+		/* Download and RESET_STATE_INIT checks succeeded; the driver
+		 * already uses its default geometry on metadata read failure. */
+		ret = 0;
 	}
 	if (ts->nvt_charger_notify_wq != NULL)
 		queue_work(ts->nvt_charger_notify_wq, &ts->charger_notify_work);
 /*Spinel code for charging by wangxin77 at 2023/03/06 end*/
 download_fail:
+	if (!ret && !tb_boot_fw && fw_entry &&
+	    !strcmp(firmware_name, "novatek_ts_tm_fw_6.bin") &&
+	    !devm_add_action(&ts->client->dev, tb_drop_boot_fw, (void *)fw_entry)) {
+		WRITE_ONCE(tb_boot_fw, fw_entry);
+		NVT_LOG("TB371FC V10 cached verified firmware (%zu bytes)\n", fw_entry->size);
+	}
 	if (!IS_ERR_OR_NULL(bin_map)) {
 		kfree(bin_map);
 		bin_map = NULL;
@@ -915,9 +949,27 @@
 void Boot_Update_Firmware(struct work_struct *work)
 {
 	int rc;
-
+	const struct firmware *pending = NULL;
+	int tries;
+
+	/* Don't hold the HAL status mutex while waiting for the first boot
+	 * image. A concurrent successful recovery wins over this prefetch. */
+	for (tries = 0; tries < 3 && !READ_ONCE(tb_boot_fw); ++tries) {
+		if (!request_firmware(&pending, BOOT_UPDATE_FIRMWARE_NAME, &ts->client->dev))
+			break;
+	}
 	mutex_lock(&ts->lock);
+	if (!pending && !tb_boot_fw) {
+		mutex_unlock(&ts->lock);
+		NVT_ERR("TB371FC V10 boot firmware unavailable\n");
+		return;
+	}
+	tb_pending_fw = pending;
 	rc = nvt_update_firmware(BOOT_UPDATE_FIRMWARE_NAME);
+	if (tb_pending_fw) {
+		release_firmware(tb_pending_fw);
+		tb_pending_fw = NULL;
+	}
 	get_tp_info();
 	mutex_unlock(&ts->lock);
 
--- a/drivers/input/touchscreen/nt36532/nt36xxx.c
+++ b/drivers/input/touchscreen/nt36532/nt36xxx.c
@@ -221,6 +221,51 @@
 #endif
 /* Spinel code for OSPINEL-3535 by zhangyd22 at 2023/06/05 start */
 uint8_t bTouchIsAwake = 0;
+static bool tb_touch_failed;
+static bool tb_wake_vote;
+
+/* Called with ts->lock held, including a later boot or WDT recovery. */
+void nvt_resume_downloaded(void)
+{
+	if (tb_touch_failed) {
+		WRITE_ONCE(bTouchIsAwake, 1);
+		tb_touch_failed = false;
+	}
+}
+
+/* One recovery attempt after the controller has settled. Never make a
+ * userspace firmware request here or race a subsequent panel blank. */
+static void tb_touch_retry_fn(struct work_struct *work)
+{
+	int ret;
+
+	mutex_lock(&ts->lock);
+	if (tb_touch_failed && nvt_boot_fw_cached()) {
+		ret = nvt_update_firmware(BOOT_UPDATE_FIRMWARE_NAME);
+		NVT_LOG("TB371FC V10 touch retry rc=%d\n", ret);
+#if NVT_CUST_PROC_CMD
+		if (!ret)
+			queue_work(nvt_fwu_wq, &ts_restore_cmd_work);
+#endif
+	}
+	mutex_unlock(&ts->lock);
+}
+static DECLARE_DELAYED_WORK(tb_touch_retry, tb_touch_retry_fn);
+
+/* Serialize under ts->lock or after the display notifier has drained. */
+static void tb_touch_wake(bool enable)
+{
+	int ret;
+
+	if (tb_wake_vote == enable)
+		return;
+	ret = enable ? enable_irq_wake(ts->client->irq) :
+		       disable_irq_wake(ts->client->irq);
+	if (!ret)
+		tb_wake_vote = enable;
+	else
+		NVT_ERR("TB371FC V10 wake vote %d failed: %d\n", enable, ret);
+}
 /* Spinel code for OSPINEL-3535 by zhangyd22 at 2023/06/05 end */
 /*******************************************************
 Description:
@@ -1624,8 +1669,10 @@
 #endif
 /*Spinel code for OSPINEL-6922 by zhangyd22 at 2023/06/15 end*/
 #if WAKEUP_GESTURE
+	if (!READ_ONCE(bTouchIsAwake))
+		pm_wakeup_event(&ts->input_dev->dev, 5000);
 #ifdef CONFIG_PM
-		if (ts->dev_pm_suspend) {
+		if (smp_load_acquire(&ts->dev_pm_suspend)) {
 			ret = wait_for_completion_timeout(&ts->dev_pm_resume_completion, msecs_to_jiffies(700));
 			if (!ret) {
 				NVT_ERR("system(bus) can't finished resuming procedure, skip it\n");
@@ -1633,9 +1680,6 @@
 			}
 		}
 #endif
-	if (bTouchIsAwake == 0) {
-		pm_wakeup_event(&ts->input_dev->dev, 5000);
-	}
 #endif
 
 	mutex_lock(&ts->lock);
@@ -2916,6 +2960,7 @@
 #endif
 #if BOOT_UPDATE_FIRMWARE
 	if (nvt_fwu_wq) {
+		cancel_delayed_work_sync(&tb_touch_retry);
 		cancel_delayed_work_sync(&ts->nvt_fwu_work);
 		destroy_workqueue(nvt_fwu_wq);
 		nvt_fwu_wq = NULL;
@@ -3002,6 +3047,7 @@
 			NVT_ERR("Error occurred while unregistering drm_panel_notifier.\n");
 	}
 	cancel_work_sync(&nvt_async_resume_work);
+	tb_touch_wake(false);
 #elif defined(_MSM_DRM_NOTIFY_H_)
 	if (msm_drm_unregister_client(&ts->drm_notif))
 		NVT_ERR("Error occurred while unregistering drm_notifier.\n");
@@ -3036,6 +3082,7 @@
 
 #if BOOT_UPDATE_FIRMWARE
 	if (nvt_fwu_wq) {
+		cancel_delayed_work_sync(&tb_touch_retry);
 		cancel_delayed_work_sync(&ts->nvt_fwu_work);
 		destroy_workqueue(nvt_fwu_wq);
 		nvt_fwu_wq = NULL;
@@ -3094,6 +3141,7 @@
 			NVT_ERR("Error occurred while unregistering drm_panel_notifier.\n");
 	}
 	cancel_work_sync(&nvt_async_resume_work);
+	tb_touch_wake(false);
 #elif defined(_MSM_DRM_NOTIFY_H_)
 	if (msm_drm_unregister_client(&ts->drm_notif))
 		NVT_ERR("Error occurred while unregistering drm_notifier.\n");
@@ -3125,6 +3173,7 @@
 
 #if BOOT_UPDATE_FIRMWARE
 	if (nvt_fwu_wq) {
+		cancel_delayed_work_sync(&tb_touch_retry);
 		cancel_delayed_work_sync(&ts->nvt_fwu_work);
 		destroy_workqueue(nvt_fwu_wq);
 		nvt_fwu_wq = NULL;
@@ -3154,10 +3203,15 @@
 	// int ret = -1;
 	hall_work_status = gpio_get_value(1275);
 	/* Spinel code for OSPINEL-6824 by gaobw1 at 2023/6/8 end */
-	if (!bTouchIsAwake) {
+	cancel_delayed_work_sync(&tb_touch_retry);
+	/* WDT and deferred firmware recovery publish this pair under lock. */
+	mutex_lock(&ts->lock);
+	if (!bTouchIsAwake && !tb_touch_failed) {
+		mutex_unlock(&ts->lock);
 		NVT_LOG("Touch is already suspend\n");
 		return 0;
 	}
+	mutex_unlock(&ts->lock);
 
 	// ret = pinctrl_select_state(nt36672_pinctrl, nt36672_spi_mode_lowpower);
 	// if (ret < 0)
@@ -3186,7 +3240,8 @@
 
 	NVT_LOG("start\n");
 
-	bTouchIsAwake = 0;
+	WRITE_ONCE(bTouchIsAwake, 0);
+	tb_touch_failed = false;
 
 #if WAKEUP_GESTURE
 	//---write command to enter "wakeup gesture mode"---
@@ -3197,7 +3252,7 @@
 		buf[0] = EVENT_MAP_HOST_CMD;
 		buf[1] = 0x13;
 		CTP_SPI_WRITE(ts->client, buf, 2);
-		enable_irq_wake(ts->client->irq);
+		tb_touch_wake(true);
 		NVT_LOG("Enabled touch wakeup gesture\n");
 /* Spinel code for OSPINEL-486 by zhangyd22 at 2023/7/10 start */
 		nvt_hall_pm = 0;
@@ -3274,7 +3329,9 @@
 *******************************************************/
 static int32_t nvt_ts_resume(struct device *dev)
 {
-	// int ret = -1;
+	ktime_t began = ktime_get_boottime();
+	bool cached;
+	int ret;
 /* Spinel code for OSPINEL-3680 by zhangyd22 at 2023/5/11 start */
 #if NVT_HALL_CHECK
 	if(nvt_gesture_flag == true){
@@ -3289,6 +3346,7 @@
 	}
 
 	mutex_lock(&ts->lock);
+	tb_touch_wake(false);
 
 	NVT_LOG("start\n");
 
@@ -3300,33 +3358,18 @@
 #if NVT_TOUCH_SUPPORT_HW_RST
 	gpio_set_value(ts->reset_gpio, 1);
 #endif
-	/*
-	 * TB371FC Instant Wake:
-	 * When panel power is preserved across sleep, TDDI SRAM retains its firmware.
-	 * Check whether firmware is already resident and running in SRAM via a single SPI read (<50us).
-	 * If resident (state >= RESET_STATE_INIT), skip the 186ms SPI firmware download.
-	 * If not resident (cold boot or ESD recovery), execute the download.
-	 */
-	{
-		bool need_fw_download = true;
-		if (0 && ts->fw_update_stat) {
-			uint8_t state_buf[8] = {0};
-			nvt_set_page(ts->mmap->EVENT_BUF_ADDR | EVENT_MAP_RESET_COMPLETE);
-			state_buf[0] = EVENT_MAP_RESET_COMPLETE;
-			if (CTP_SPI_READ(ts->client, state_buf, 6) == 0) {
-				if (state_buf[1] >= RESET_STATE_INIT && state_buf[1] <= RESET_STATE_MAX) {
-					NVT_LOG("FW resident in SRAM (0x%02X), instant wake!\n", state_buf[1]);
-					need_fw_download = false;
-				}
-			}
-		}
-		if (need_fw_download) {
-			NVT_LOG("FW not resident, downloading firmware...\n");
-			if (nvt_update_firmware(BOOT_UPDATE_FIRMWARE_NAME)) {
-				NVT_ERR("download firmware failed\n");
-			}
-		}
-	}
+	/* Reset invalidates SRAM. Keep the existing three download attempts. */
+	cached = nvt_boot_fw_cached();
+	ret = nvt_update_firmware(BOOT_UPDATE_FIRMWARE_NAME);
+	tb_touch_failed = ret != 0;
+	if (ret) {
+		ts->fw_update_stat = 0;
+		if (cached && nvt_fwu_wq)
+			queue_delayed_work(nvt_fwu_wq, &tb_touch_retry, msecs_to_jiffies(350));
+	}
+	NVT_LOG("TB371FC V10 touch cache=%d rc=%d vote=%d elapsed=%lldms\n",
+		cached, ret, tb_wake_vote,
+		(long long)ktime_ms_delta(ktime_get_boottime(), began));
 
 //#if !WAKEUP_GESTURE
 	nvt_irq_enable(true);
@@ -3338,9 +3381,11 @@
 			msecs_to_jiffies(NVT_TOUCH_ESD_CHECK_PERIOD));
 #endif /* #if NVT_TOUCH_ESD_PROTECT */
 
-	bTouchIsAwake = 1;
+	WRITE_ONCE(bTouchIsAwake, ret == 0);
 
 	mutex_unlock(&ts->lock);
+	if (ret)
+		return ret;
 #if NVT_CUST_PROC_CMD
 	queue_work(nvt_fwu_wq, &ts_restore_cmd_work);
 #endif
@@ -3522,8 +3567,8 @@
 {
 	pr_info("%s:++\n", __func__);
 
-	ts->dev_pm_suspend = true;
 	reinit_completion(&ts->dev_pm_resume_completion);
+	smp_store_release(&ts->dev_pm_suspend, true);
 
 	pr_info("%s:--\n", __func__);
 	return 0;
@@ -3533,8 +3578,8 @@
 {
 	pr_info("%s:++\n", __func__);
 
-	ts->dev_pm_suspend = false;
-	complete(&ts->dev_pm_resume_completion);
+	smp_store_release(&ts->dev_pm_suspend, false);
+	complete_all(&ts->dev_pm_resume_completion);
 
 	if (nvt_hall_pm == 1 && nvt_gesture_flag == 1 && nvt_hall_pm_status == 0) {
 		if ( gpio_get_value(1275) == 0) {
--- a/techpack/display/msm/dsi/dsi_panel.c
+++ b/techpack/display/msm/dsi/dsi_panel.c
@@ -464,11 +464,20 @@
 
 /* Keep cold-boot panel regulator/bias/reset sequencing intact. */
 static bool tb371fc_keep_panel_power = false;
+/* Spinel has one integrated panel/bias IC. Remember the OFF decision,
+ * which can differ from the gesture preference at the next ON. */
+static bool tb_bias_cut;
+#ifdef CONFIG_CPU_BOOST
+extern void tb371fc_blank_boost(bool blank);
+#endif
 
 static int dsi_panel_power_on(struct dsi_panel *panel)
 {
 	int rc = 0;
 
+#ifdef CONFIG_CPU_BOOST
+	tb371fc_blank_boost(false);
+#endif
 	/* A normal blank retained rails/reset; do not duplicate votes or pulse reset. */
 	if (tb371fc_keep_panel_power && panel->tb371fc_power_retained &&
 	    (!panel->power_info.count || panel->power_info.refcount > 0)) {
@@ -493,9 +502,10 @@
 
 #ifdef CONFIG_BACKLIGHT_KTZ8866A
 #ifdef CONFIG_TOUCHSCREEN_NT36532
-	if (!nvt_gesture_flag)
+	if (tb_bias_cut || !READ_ONCE(nvt_gesture_flag))
 #endif
 		lcd_set_bias(true);
+	tb_bias_cut = false;
 	lcd_bl_set_reg();
 	usleep_range(10000, 10010);
 #endif
@@ -535,6 +545,9 @@
 	int rc = 0;
 	bool keep_gpios = false;
 
+#ifdef CONFIG_CPU_BOOST
+	tb371fc_blank_boost(true);
+#endif
 	/* The OFF DCS commands have already run; retain only physical power. */
 	if (tb371fc_keep_panel_power &&
 	    !atomic_read(&panel->esd_recovery_pending)) {
@@ -570,8 +583,10 @@
 
 
 #ifdef CONFIG_BACKLIGHT_KTZ8866A
-	if (!keep_gpios)
+	if (!keep_gpios) {
 		lcd_set_bias(false);
+		tb_bias_cut = true;
+	}
 	usleep_range(100000, 101000);
 #endif
 
--- a/drivers/cpufreq/cpu-boost.c
+++ b/drivers/cpufreq/cpu-boost.c
@@ -203,6 +203,42 @@
 	}
 }
 
+/* Screen blank time includes suspend. Reuse configured input floors, never
+ * force a frequency or change a thermal limit. No work while blanked. */
+static atomic64_t tb_blank_ms = ATOMIC64_INIT(0);
+static atomic64_t tb_draw_until = ATOMIC64_INIT(0);
+
+void tb371fc_blank_boost(bool blank);
+void tb371fc_blank_boost(bool blank)
+{
+	s64 now = ktime_to_ms(ktime_get_boottime());
+	s64 since;
+
+	if (blank) {
+		atomic64_cmpxchg(&tb_blank_ms, 0, now);
+		if (atomic64_xchg(&tb_draw_until, 0) > now && cpu_boost_wq &&
+		    delayed_work_pending(&input_boost_rem))
+			mod_delayed_work(cpu_boost_wq, &input_boost_rem, 0);
+		return;
+	}
+	since = atomic64_xchg(&tb_blank_ms, 0);
+	if (!since || now - since < 60000 || !READ_ONCE(input_boost_enabled) ||
+	    !cpu_boost_wq || !READ_ONCE(input_boost_ms))
+		return;
+	atomic64_set(&tb_draw_until, now + 1450);
+	queue_work(cpu_boost_wq, &input_boost_work);
+	pr_info("TB371FC V10 cold wake blank_ms=%lld window_ms=1450\n",
+		(long long)(now - since));
+}
+
+static unsigned int tb_input_window(void)
+{
+	s64 left = atomic64_read(&tb_draw_until) - ktime_to_ms(ktime_get_boottime());
+
+	return max_t(unsigned int, READ_ONCE(input_boost_ms),
+		     clamp_t(s64, left, 0, 1450));
+}
+
 static void do_input_boost(struct work_struct *work)
 {
 	unsigned int i, ret;
@@ -234,7 +270,7 @@
 	}
 
 	queue_delayed_work(cpu_boost_wq, &input_boost_rem,
-					msecs_to_jiffies(input_boost_ms));
+					msecs_to_jiffies(tb_input_window()));
 }
 
 static void cpuboost_input_event(struct input_handle *handle,
@@ -245,7 +281,7 @@
 	if (!input_boost_enabled)
 		return;
 
-	now = ktime_to_us(ktime_get());
+	now = ktime_to_us(ktime_get_boottime());
 	if (now - last_input_time < MIN_INPUT_INTERVAL)
 		return;
 
@@ -253,7 +289,7 @@
 		return;
 
 	queue_work(cpu_boost_wq, &input_boost_work);
-	last_input_time = ktime_to_us(ktime_get());
+	last_input_time = ktime_to_us(ktime_get_boottime());
 }
 
 static int cpuboost_input_connect(struct input_handler *handler,
--- a/techpack/display/msm/sde/sde_kms.c
+++ b/techpack/display/msm/sde/sde_kms.c
@@ -3036,6 +3036,54 @@
 	return ret;
 }
 
+/* Caller holds every modeset lock. Skip destructive reset/replay only
+ * for an unchanged OFF DSI pipeline. No voting, no fabricated mode and
+ * no change to atomic validation. LP, external and active displays must
+ * still follow the OEM restore path. */
+static bool tb_dsi_unchanged_off(struct drm_atomic_state *saved)
+{
+	struct drm_connector *conn;
+	struct drm_connector_state *cs;
+	struct drm_crtc *crtc;
+	struct drm_crtc_state *old;
+	struct drm_plane *plane;
+	struct drm_plane_state *ps;
+	int i, enabled = 0, dsi = 0;
+
+	if (!saved)
+		return false;
+	for_each_new_crtc_in_state(saved, crtc, old, i) {
+		if (!crtc->state || crtc->state->active || old->active ||
+		    crtc->state->enable != old->enable ||
+		    crtc->state->mode_blob != old->mode_blob)
+			return false;
+		if (old->enable) {
+			if (!old->mode_blob || !old->mode.hdisplay || !old->mode.vdisplay)
+				return false;
+			++enabled;
+		}
+	}
+	if (enabled != 1)
+		return false;
+	for_each_new_connector_in_state(saved, conn, cs, i) {
+		if (!conn->state || cs->crtc != conn->state->crtc)
+			return false;
+		if (!cs->crtc)
+			continue;
+		if (conn->connector_type != DRM_MODE_CONNECTOR_DSI ||
+		    conn->dpms != DRM_MODE_DPMS_OFF || !cs->crtc->state->enable)
+			return false;
+		++dsi;
+	}
+	for_each_new_plane_in_state(saved, plane, ps, i) {
+		if (!plane->state || ps->crtc != plane->state->crtc ||
+		    ps->fb != plane->state->fb ||
+		    (ps->crtc && ps->crtc->state->active))
+			return false;
+	}
+	return dsi == 1;
+}
+
 static int sde_kms_pm_resume(struct device *dev)
 {
 	struct drm_device *ddev;
@@ -3053,8 +3101,6 @@
 	sde_kms = to_sde_kms(ddev_to_msm_kms(ddev));
 
 	SDE_EVT32(sde_kms->suspend_state != NULL);
-
-	drm_mode_config_reset(ddev);
 
 	drm_modeset_acquire_init(&ctx, 0);
 retry:
@@ -3066,6 +3112,21 @@
 		goto end;
 	}
 
+	if (tb_dsi_unchanged_off(sde_kms->suspend_state)) {
+		static atomic_t retained = ATOMIC_INIT(0);
+		unsigned int count = atomic_inc_return(&retained);
+
+		if (count <= 3 || !(count & 63))
+			pr_info("TB371FC V10 DSI off mode preserved count=%u\n", count);
+		drm_atomic_state_put(sde_kms->suspend_state);
+		sde_kms->suspend_state = NULL;
+		sde_kms->suspend_block = false;
+		goto end;
+	}
+	/* Never erase the live mode before acquiring the locks, or when
+	 * there is no snapshot to replay on an aborted suspend. */
+	if (sde_kms->suspend_state)
+		drm_mode_config_reset(ddev);
 	sde_kms->suspend_block = false;
 
 	if (sde_kms->suspend_state) {
```

<a id="v10-ksmbd-diff"></a>
## 2. ksmbd 4.19 포트 전체 diff와 파일 트리

`port/all-changes.diff` 18516바이트, SHA-256 `1d163db1022c80960de4ccaa36c5ba329d64dc7a87773b0ddc52b537c8dec3c7`. 변경 11개 파일: `Kconfig`, `connection.c`, `connection.h`, `mgmt/tree_connect.c`, `mgmt/user_session.c`, `mgmt/user_session.h`, `smb1pdu.c`, `smb2pdu.c`, `tb419.h`, `transport_ipc.c`, `vfs.c`.

V10 `prepare.sh`는 `port/ksmbd` 폴더 전체(74개 파일)를 `fs/ksmbd`로 복사하고, `fs/Kconfig`에 `source "fs/ksmbd/Kconfig"`를, `fs/Makefile`에 `obj-$(CONFIG_SMB_SERVER) += ksmbd/`를 추가한다. 공개 Kernel-OTA `source/v10`에는 커널 `.gitignore`의 `.*` 규칙으로 `.github` 워크플로 1개를 뺀 73개 파일이 추적된다. `all-changes.diff`의 `Kconfig`는 `fs/ksmbd/Kconfig`의 `CRYPTO_LIB_DES`→`CRYPTO_DES` 변경이다. 기능 설명은 [K27](../kernel/K27.md)에 있다.

```diff
diff --git a/Kconfig b/Kconfig
index d87bc3b..72e3e35 100644
--- a/Kconfig
+++ b/Kconfig
@@ -10,7 +10,7 @@ config SMB_SERVER
 	select CRYPTO_MD5
 	select CRYPTO_HMAC
 	select CRYPTO_ECB
-	select CRYPTO_LIB_DES
+	select CRYPTO_DES
 	select CRYPTO_SHA256
 	select CRYPTO_CMAC
 	select CRYPTO_SHA512
diff --git a/connection.c b/connection.c
index 445b53c..1fe3c4e 100644
--- a/connection.c
+++ b/connection.c
@@ -39,7 +39,7 @@ void ksmbd_conn_free(struct ksmbd_conn *conn)
 	hash_del(&conn->hlist);
 	up_write(&conn_list_lock);
 
-	xa_destroy(&conn->sessions);
+	tb_destroy(&conn->sessions);
 	kvfree(conn->request_buf);
 	kfree(conn->preauth_info);
 	if (atomic_dec_and_test(&conn->refcnt)) {
@@ -89,7 +89,7 @@ struct ksmbd_conn *ksmbd_conn_alloc(void)
 	spin_lock_init(&conn->request_lock);
 	spin_lock_init(&conn->credits_lock);
 	ida_init(&conn->async_ida);
-	xa_init(&conn->sessions);
+	tb_init(&conn->sessions);
 
 	spin_lock_init(&conn->llist_lock);
 	INIT_LIST_HEAD(&conn->lock_list);
@@ -182,7 +182,7 @@ void ksmbd_all_conn_set_status(u64 sess_id, u32 status)
 
 	down_read(&conn_list_lock);
 	hash_for_each(conn_list, bkt, conn, hlist) {
-		if (conn->binding || xa_load(&conn->sessions, sess_id))
+		if (conn->binding || tb_load(&conn->sessions, sess_id))
 			WRITE_ONCE(conn->status, status);
 	}
 	up_read(&conn_list_lock);
@@ -205,7 +205,7 @@ retry_idle:
 
 	down_read(&conn_list_lock);
 	hash_for_each(conn_list, bkt, conn, hlist) {
-		if (conn->binding || xa_load(&conn->sessions, sess_id)) {
+		if (conn->binding || tb_load(&conn->sessions, sess_id)) {
 			if (conn == curr_conn)
 				rcount = 2;
 			if (atomic_read(&conn->req_running) >= rcount) {
diff --git a/connection.h b/connection.h
index 78633ad..93f839e 100644
--- a/connection.h
+++ b/connection.h
@@ -6,6 +6,7 @@
 #ifndef __KSMBD_CONNECTION_H__
 #define __KSMBD_CONNECTION_H__
 
+#include "tb419.h"
 #include <linux/list.h>
 #include <linux/ip.h>
 #include <net/sock.h>
@@ -60,7 +61,7 @@ struct ksmbd_conn {
 	struct hlist_node		hlist;
 	struct rw_semaphore		session_lock;
 	/* smb session 1 per user */
-	struct xarray			sessions;
+	struct tb_map			sessions;
 	unsigned long			last_active;
 	/* How many request are running currently */
 	atomic_t			req_running;
diff --git a/mgmt/tree_connect.c b/mgmt/tree_connect.c
index d3483d9..e51cc95 100644
--- a/mgmt/tree_connect.c
+++ b/mgmt/tree_connect.c
@@ -5,7 +5,7 @@
 
 #include <linux/list.h>
 #include <linux/slab.h>
-#include <linux/xarray.h>
+#include "../tb419.h"
 
 #include "../transport_ipc.h"
 #include "../connection.h"
@@ -79,7 +79,7 @@ ksmbd_tree_conn_connect(struct ksmbd_work *work, const char *share_name)
 	status.tree_conn = tree_conn;
 	atomic_set(&tree_conn->refcount, 1);
 
-	ret = xa_err(xa_store(&sess->tree_conns, tree_conn->id, tree_conn,
+	ret = tb_err(tb_store(&sess->tree_conns, tree_conn->id, tree_conn,
 			      KSMBD_DEFAULT_GFP));
 	if (ret) {
 		status.ret = -ENOMEM;
@@ -109,7 +109,7 @@ int ksmbd_tree_conn_disconnect(struct ksmbd_session *sess,
 	int ret;
 
 	write_lock(&sess->tree_conns_lock);
-	xa_erase(&sess->tree_conns, tree_conn->id);
+	tb_erase(&sess->tree_conns, tree_conn->id);
 	write_unlock(&sess->tree_conns_lock);
 
 	ret = ksmbd_ipc_tree_disconnect_request(sess->id, tree_conn->id);
@@ -126,7 +126,7 @@ struct ksmbd_tree_connect *ksmbd_tree_conn_lookup(struct ksmbd_session *sess,
 	struct ksmbd_tree_connect *tcon;
 
 	read_lock(&sess->tree_conns_lock);
-	tcon = xa_load(&sess->tree_conns, id);
+	tcon = tb_load(&sess->tree_conns, id);
 	if (tcon) {
 		if (tcon->t_state != TREE_CONNECTED)
 			tcon = NULL;
@@ -147,7 +147,7 @@ int ksmbd_tree_conn_session_logoff(struct ksmbd_session *sess)
 	if (!sess)
 		return -EINVAL;
 
-	xa_for_each(&sess->tree_conns, id, tc) {
+	tb_for_each(&sess->tree_conns, id, tc) {
 		write_lock(&sess->tree_conns_lock);
 		if (tc->t_state == TREE_DISCONNECTED) {
 			write_unlock(&sess->tree_conns_lock);
@@ -159,6 +159,6 @@ int ksmbd_tree_conn_session_logoff(struct ksmbd_session *sess)
 
 		ret |= ksmbd_tree_conn_disconnect(sess, tc);
 	}
-	xa_destroy(&sess->tree_conns);
+	tb_destroy(&sess->tree_conns);
 	return ret;
 }
diff --git a/mgmt/user_session.c b/mgmt/user_session.c
index 977ea3e..e190b6c 100644
--- a/mgmt/user_session.c
+++ b/mgmt/user_session.c
@@ -6,7 +6,7 @@
 #include <linux/list.h>
 #include <linux/slab.h>
 #include <linux/rwsem.h>
-#include <linux/xarray.h>
+#include "../tb419.h"
 
 #include "ksmbd_ida.h"
 #include "user_session.h"
@@ -32,12 +32,12 @@ static void free_channel_list(struct ksmbd_session *sess)
 	struct channel *chann;
 	unsigned long index;
 
-	xa_for_each(&sess->ksmbd_chann_list, index, chann) {
-		xa_erase(&sess->ksmbd_chann_list, index);
+	tb_for_each(&sess->ksmbd_chann_list, index, chann) {
+		tb_erase(&sess->ksmbd_chann_list, index);
 		kfree(chann);
 	}
 
-	xa_destroy(&sess->ksmbd_chann_list);
+	tb_destroy(&sess->ksmbd_chann_list);
 }
 
 static void __session_rpc_close(struct ksmbd_session *sess,
@@ -57,16 +57,16 @@ static void __session_rpc_close(struct ksmbd_session *sess,
 static void ksmbd_session_rpc_clear_list(struct ksmbd_session *sess)
 {
 	struct ksmbd_session_rpc *entry;
-	long index;
+	unsigned long index;
 
 	down_write(&sess->rpc_lock);
-	xa_for_each(&sess->rpc_handle_list, index, entry) {
-		xa_erase(&sess->rpc_handle_list, index);
+	tb_for_each(&sess->rpc_handle_list, index, entry) {
+		tb_erase(&sess->rpc_handle_list, index);
 		__session_rpc_close(sess, entry);
 	}
 	up_write(&sess->rpc_lock);
 
-	xa_destroy(&sess->rpc_handle_list);
+	tb_destroy(&sess->rpc_handle_list);
 }
 
 static int __rpc_method(char *rpc_name)
@@ -110,15 +110,15 @@ int ksmbd_session_rpc_open(struct ksmbd_session *sess, char *rpc_name)
 		goto free_entry;
 
 	down_write(&sess->rpc_lock);
-	old = xa_store(&sess->rpc_handle_list, id, entry, KSMBD_DEFAULT_GFP);
-	if (xa_is_err(old)) {
+	old = tb_store(&sess->rpc_handle_list, id, entry, KSMBD_DEFAULT_GFP);
+	if (tb_is_err(old)) {
 		up_write(&sess->rpc_lock);
 		goto free_id;
 	}
 
 	resp = ksmbd_rpc_open(sess, id);
 	if (!resp) {
-		xa_erase(&sess->rpc_handle_list, entry->id);
+		tb_erase(&sess->rpc_handle_list, entry->id);
 		up_write(&sess->rpc_lock);
 		goto free_id;
 	}
@@ -138,7 +138,7 @@ void ksmbd_session_rpc_close(struct ksmbd_session *sess, int id)
 	struct ksmbd_session_rpc *entry;
 
 	down_write(&sess->rpc_lock);
-	entry = xa_erase(&sess->rpc_handle_list, id);
+	entry = tb_erase(&sess->rpc_handle_list, id);
 	if (entry)
 		__session_rpc_close(sess, entry);
 	up_write(&sess->rpc_lock);
@@ -149,7 +149,7 @@ int ksmbd_session_rpc_method(struct ksmbd_session *sess, int id)
 	struct ksmbd_session_rpc *entry;
 
 	lockdep_assert_held(&sess->rpc_lock);
-	entry = xa_load(&sess->rpc_handle_list, id);
+	entry = tb_load(&sess->rpc_handle_list, id);
 
 	return entry ? entry->method : 0;
 }
@@ -192,12 +192,12 @@ static void ksmbd_expire_session(struct ksmbd_conn *conn)
 
 	down_write(&sessions_table_lock);
 	down_write(&conn->session_lock);
-	xa_for_each(&conn->sessions, id, sess) {
+	tb_for_each(&conn->sessions, id, sess) {
 		if (atomic_read(&sess->refcnt) <= 1 &&
 		    (sess->state != SMB2_SESSION_VALID ||
 		     time_after(jiffies,
 			       sess->last_active + SMB2_SESSION_TIMEOUT))) {
-			xa_erase(&conn->sessions, sess->id);
+			tb_erase(&conn->sessions, sess->id);
 #ifdef CONFIG_SMB_INSECURE_SERVER
 			if (hash_hashed(&sess->hlist))
 				hash_del(&sess->hlist);
@@ -218,14 +218,14 @@ int ksmbd_session_register(struct ksmbd_conn *conn,
 	sess->dialect = conn->dialect;
 	memcpy(sess->ClientGUID, conn->ClientGUID, SMB2_CLIENT_GUID_SIZE);
 	ksmbd_expire_session(conn);
-	return xa_err(xa_store(&conn->sessions, sess->id, sess, KSMBD_DEFAULT_GFP));
+	return tb_err(tb_store(&conn->sessions, sess->id, sess, KSMBD_DEFAULT_GFP));
 }
 
 static int ksmbd_chann_del(struct ksmbd_conn *conn, struct ksmbd_session *sess)
 {
 	struct channel *chann;
 
-	chann = xa_erase(&sess->ksmbd_chann_list, (long)conn);
+	chann = tb_erase(&sess->ksmbd_chann_list, (long)conn);
 	if (!chann)
 		return -ENOENT;
 
@@ -245,7 +245,7 @@ void ksmbd_sessions_deregister(struct ksmbd_conn *conn)
 
 		hash_for_each_safe(sessions_table, bkt, tmp, sess, hlist) {
 			if (!ksmbd_chann_del(conn, sess) &&
-			    xa_empty(&sess->ksmbd_chann_list)) {
+			    tb_empty(&sess->ksmbd_chann_list)) {
 #ifdef CONFIG_SMB_INSECURE_SERVER
 				if (hash_hashed(&sess->hlist))
 					hash_del(&sess->hlist);
@@ -253,7 +253,7 @@ void ksmbd_sessions_deregister(struct ksmbd_conn *conn)
 				hash_del(&sess->hlist);
 #endif
 				down_write(&conn->session_lock);
-				xa_erase(&conn->sessions, sess->id);
+				tb_erase(&conn->sessions, sess->id);
 				up_write(&conn->session_lock);
 				if (atomic_dec_and_test(&sess->refcnt))
 					ksmbd_session_destroy(sess);
@@ -262,18 +262,18 @@ void ksmbd_sessions_deregister(struct ksmbd_conn *conn)
 	}
 
 	down_write(&conn->session_lock);
-	xa_for_each(&conn->sessions, id, sess) {
+	tb_for_each(&conn->sessions, id, sess) {
 		unsigned long chann_id;
 		struct channel *chann;
 
-		xa_for_each(&sess->ksmbd_chann_list, chann_id, chann) {
+		tb_for_each(&sess->ksmbd_chann_list, chann_id, chann) {
 			if (chann->conn != conn)
 				ksmbd_conn_set_exiting(chann->conn);
 		}
 
 		ksmbd_chann_del(conn, sess);
-		if (xa_empty(&sess->ksmbd_chann_list)) {
-			xa_erase(&conn->sessions, sess->id);
+		if (tb_empty(&sess->ksmbd_chann_list)) {
+			tb_erase(&conn->sessions, sess->id);
 #ifdef CONFIG_SMB_INSECURE_SERVER
 			if (hash_hashed(&sess->hlist))
 				hash_del(&sess->hlist);
@@ -294,7 +294,7 @@ bool is_ksmbd_session_in_connection(struct ksmbd_conn *conn,
 	struct ksmbd_session *sess;
 
 	down_read(&conn->session_lock);
-	sess = xa_load(&conn->sessions, id);
+	sess = tb_load(&conn->sessions, id);
 	if (sess) {
 		up_read(&conn->session_lock);
 		return true;
@@ -310,7 +310,7 @@ struct ksmbd_session *ksmbd_session_lookup(struct ksmbd_conn *conn,
 	struct ksmbd_session *sess;
 
 	down_read(&conn->session_lock);
-	sess = xa_load(&conn->sessions, id);
+	sess = tb_load(&conn->sessions, id);
 	if (sess) {
 		sess->last_active = jiffies;
 		ksmbd_user_session_get(sess);
@@ -469,9 +469,9 @@ static struct ksmbd_session *__session_create(int protocol)
 	sess->last_active = jiffies;
 	sess->state = SMB2_SESSION_IN_PROGRESS;
 	set_session_flag(sess, protocol);
-	xa_init(&sess->tree_conns);
-	xa_init(&sess->ksmbd_chann_list);
-	xa_init(&sess->rpc_handle_list);
+	tb_init(&sess->tree_conns);
+	tb_init(&sess->ksmbd_chann_list);
+	tb_init(&sess->rpc_handle_list);
 	sess->sequence_number = 1;
 	rwlock_init(&sess->tree_conns_lock);
 	atomic_set(&sess->refcnt, 2);
diff --git a/mgmt/user_session.h b/mgmt/user_session.h
index 6b68d08..4fdaec7 100644
--- a/mgmt/user_session.h
+++ b/mgmt/user_session.h
@@ -7,7 +7,7 @@
 #define __USER_SESSION_MANAGEMENT_H__
 
 #include <linux/hashtable.h>
-#include <linux/xarray.h>
+#include "../tb419.h"
 
 #include "../smb_common.h"
 #include "../ntlmssp.h"
@@ -52,10 +52,10 @@ struct ksmbd_session {
 	char				sess_key[CIFS_KEY_SIZE];
 
 	struct hlist_node		hlist;
-	struct xarray			ksmbd_chann_list;
-	struct xarray			tree_conns;
+	struct tb_map			ksmbd_chann_list;
+	struct tb_map			tree_conns;
 	struct ida			tree_conn_ida;
-	struct xarray			rpc_handle_list;
+	struct tb_map			rpc_handle_list;
 
 	__u8				smb3encryptionkey[SMB3_ENC_DEC_KEY_SIZE];
 	__u8				smb3decryptionkey[SMB3_ENC_DEC_KEY_SIZE];
diff --git a/smb1pdu.c b/smb1pdu.c
index 4b37925..292d441 100644
--- a/smb1pdu.c
+++ b/smb1pdu.c
@@ -330,7 +330,7 @@ int smb_check_user_session(struct ksmbd_work *work)
 	if (!ksmbd_conn_good(conn))
 		return -EINVAL;
 
-	if (xa_empty(&conn->sessions)) {
+	if (tb_empty(&conn->sessions)) {
 		ksmbd_debug(SMB, "NO sessions registered\n");
 		return -EINVAL;
 	}
@@ -367,7 +367,7 @@ int smb_get_ksmbd_tcon(struct ksmbd_work *work)
 		return 0;
 	}
 
-	if (xa_empty(&work->sess->tree_conns)) {
+	if (tb_empty(&work->sess->tree_conns)) {
 		ksmbd_debug(SMB, "NO tree connected\n");
 		return -ENOENT;
 	}
@@ -1375,7 +1375,7 @@ out_err:
 	rsp->resp.hdr.WordCount = 0;
 	rsp->resp.ByteCount = 0;
 	if (rc < 0 && sess) {
-		xa_erase(&conn->sessions, sess->id);
+		tb_erase(&conn->sessions, sess->id);
 		hash_del(&sess->hlist);
 		ksmbd_session_destroy(sess);
 		work->sess = NULL;
diff --git a/smb2pdu.c b/smb2pdu.c
index 9175851..2c10bba 100644
--- a/smb2pdu.c
+++ b/smb2pdu.c
@@ -84,7 +84,7 @@ static inline bool check_session_id(struct ksmbd_conn *conn, u64 id)
 
 struct channel *lookup_chann_list(struct ksmbd_session *sess, struct ksmbd_conn *conn)
 {
-	return xa_load(&sess->ksmbd_chann_list, (long)conn);
+	return tb_load(&sess->ksmbd_chann_list, (long)conn);
 }
 
 /**
@@ -107,7 +107,7 @@ int smb2_get_ksmbd_tcon(struct ksmbd_work *work)
 		return 0;
 	}
 
-	if (xa_empty(&work->sess->tree_conns)) {
+	if (tb_empty(&work->sess->tree_conns)) {
 		ksmbd_debug(SMB, "NO tree connected\n");
 		return -ENOENT;
 	}
@@ -1576,11 +1576,11 @@ binding_session:
 				return -ENOMEM;
 
 			chann->conn = conn;
-			old = xa_store(&sess->ksmbd_chann_list, (long)conn, chann,
+			old = tb_store(&sess->ksmbd_chann_list, (long)conn, chann,
 					KSMBD_DEFAULT_GFP);
-			if (xa_is_err(old)) {
+			if (tb_is_err(old)) {
 				kfree(chann);
-				return xa_err(old);
+				return tb_err(old);
 			}
 		}
 	}
@@ -1675,11 +1675,11 @@ binding_session:
 				return -ENOMEM;
 
 			chann->conn = conn;
-			old = xa_store(&sess->ksmbd_chann_list, (long)conn,
+			old = tb_store(&sess->ksmbd_chann_list, (long)conn,
 					chann, KSMBD_DEFAULT_GFP);
-			if (xa_is_err(old)) {
+			if (tb_is_err(old)) {
 				kfree(chann);
-				return xa_err(old);
+				return tb_err(old);
 			}
 		}
 	}
@@ -8410,7 +8410,8 @@ static __be32 idev_ipv4_address(struct in_device *idev)
 	struct in_ifaddr *ifa;
 
 	rcu_read_lock();
-	in_dev_for_each_ifa_rcu(ifa, idev) {
+	for (ifa = rcu_dereference(idev->ifa_list); ifa;
+	     ifa = rcu_dereference(ifa->ifa_next)) {
 		if (ifa->ifa_flags & IFA_F_SECONDARY)
 			continue;
 
@@ -9007,7 +9008,9 @@ int smb2_ioctl(struct ksmbd_work *work)
 		 * the flag DUPLICATE_EXTENTS_DATA_EX_SOURCE_ATOMIC is set.
 		 */
 		cloned = vfs_clone_file_range(fp_in->filp, src_off,
-					      fp_out->filp, dst_off, length, 0);
+					      fp_out->filp, dst_off, length);
+		if (!cloned)
+			cloned = length;
 		if (cloned == -EXDEV || cloned == -EOPNOTSUPP) {
 			ret = -EOPNOTSUPP;
 			goto dup_ext_out;
diff --git a/tb419.h b/tb419.h
new file mode 100755
index 0000000..e4688a2
--- /dev/null
+++ b/tb419.h
@@ -0,0 +1,111 @@
+/* SPDX-License-Identifier: GPL-2.0-or-later */
+#ifndef _KSMBD_TB419_H
+#define _KSMBD_TB419_H
+#include <linux/radix-tree.h>
+#include <linux/err.h>
+#include <linux/lockdep.h>
+
+/* Only ksmbd pointer entries. Channel keys are full-width addresses.
+ * The driver retains its own lifetime and session locking. Never keep a
+ * radix slot across callbacks: logoff can erase the current entry. */
+struct tb_map {
+	struct radix_tree_root root;
+	spinlock_t lock;
+};
+
+static inline void tb_init(struct tb_map *m)
+{
+	INIT_RADIX_TREE(&m->root, GFP_ATOMIC);
+	spin_lock_init(&m->lock);
+}
+
+static inline void *tb_store(struct tb_map *m, unsigned long key, void *p, gfp_t flags)
+{
+	void __rcu **slot;
+	void *old = NULL;
+	int rc;
+
+	if (WARN_ON_ONCE(!p || IS_ERR(p) || (unsigned long)p & 3))
+		return ERR_PTR(-EINVAL);
+	spin_lock(&m->lock);
+	slot = radix_tree_lookup_slot(&m->root, key);
+	if (slot) {
+		old = rcu_dereference_protected(*slot, lockdep_is_held(&m->lock));
+		radix_tree_replace_slot(&m->root, slot, p);
+	} else {
+		rc = radix_tree_insert(&m->root, key, p);
+		if (rc)
+			old = ERR_PTR(rc);
+	}
+	spin_unlock(&m->lock);
+	return old;
+}
+
+static inline void *tb_load(struct tb_map *m, unsigned long key)
+{
+	void *p;
+
+	spin_lock(&m->lock);
+	p = radix_tree_lookup(&m->root, key);
+	spin_unlock(&m->lock);
+	return p;
+}
+
+static inline void *tb_erase(struct tb_map *m, unsigned long key)
+{
+	void *p;
+
+	spin_lock(&m->lock);
+	p = radix_tree_delete(&m->root, key);
+	spin_unlock(&m->lock);
+	return p;
+}
+
+static inline bool tb_empty(struct tb_map *m)
+{
+	bool empty;
+
+	spin_lock(&m->lock);
+	empty = radix_tree_empty(&m->root);
+	spin_unlock(&m->lock);
+	return empty;
+}
+
+static inline void *tb_find(struct tb_map *m, unsigned long *key)
+{
+	struct radix_tree_iter iter;
+	void __rcu **slot;
+	void *p = NULL;
+
+	spin_lock(&m->lock);
+	radix_tree_for_each_slot(slot, &m->root, &iter, *key) {
+		*key = iter.index;
+		p = rcu_dereference_protected(*slot, lockdep_is_held(&m->lock));
+		break;
+	}
+	spin_unlock(&m->lock);
+	return p;
+}
+
+#define tb_for_each(m, i, val) \
+	for ((i) = 0, (val) = tb_find((m), &(i)); (val); \
+	     (val) = (i) == ULONG_MAX ? NULL : (++(i), tb_find((m), &(i))))
+
+static inline void tb_destroy(struct tb_map *m)
+{
+	unsigned long key = 0;
+
+	while (tb_find(m, &key))
+		tb_erase(m, key);
+}
+
+#define tb_is_err(p) IS_ERR(p)
+#define tb_err(p) PTR_ERR_OR_ZERO(p)
+#ifndef lockdep_assert_not_held
+#ifdef CONFIG_LOCKDEP
+#define lockdep_assert_not_held(l) WARN_ON_ONCE(debug_locks && lockdep_is_held(l))
+#else
+#define lockdep_assert_not_held(l) do { } while (0)
+#endif
+#endif
+#endif
diff --git a/transport_ipc.c b/transport_ipc.c
index dcda56c..40daea7 100644
--- a/transport_ipc.c
+++ b/transport_ipc.c
@@ -222,10 +222,7 @@ static void ksmbd_nl_init_fixup(void)
 	int i;
 
 	for (i = 0; i < ARRAY_SIZE(ksmbd_genl_ops); i++)
-		ksmbd_genl_ops[i].validate = GENL_DONT_VALIDATE_STRICT |
-						GENL_DONT_VALIDATE_DUMP;
-
-	ksmbd_genl_family.policy = ksmbd_nl_policy;
+		ksmbd_genl_ops[i].policy = ksmbd_nl_policy;
 }
 
 static int rpc_context_flags(struct ksmbd_session *sess)
diff --git a/vfs.c b/vfs.c
index d409ca4..1d1216b 100644
--- a/vfs.c
+++ b/vfs.c
@@ -3441,7 +3441,7 @@ void ksmbd_vfs_posix_lock_wait(struct file_lock *flock)
 #if LINUX_VERSION_CODE >= KERNEL_VERSION(6, 9, 0)
 	wait_event(flock->c.flc_wait, !flock->c.flc_blocker);
 #else
-	wait_event(flock->fl_wait, !flock->fl_blocker);
+	wait_event(flock->fl_wait, !READ_ONCE(flock->fl_next));
 #endif
 }
 
@@ -3452,14 +3452,14 @@ int ksmbd_vfs_posix_lock_wait_timeout(struct file_lock *flock, long timeout)
 						!flock->c.flc_blocker,
 #else
 	return wait_event_interruptible_timeout(flock->fl_wait,
-						!flock->fl_blocker,
+						!READ_ONCE(flock->fl_next),
 #endif
 						timeout);
 }
 
 void ksmbd_vfs_posix_lock_unblock(struct file_lock *flock)
 {
-	locks_delete_block(flock);
+	posix_unblock_lock(flock);
 }
 
 #if LINUX_VERSION_CODE >= KERNEL_VERSION(6, 3, 0)
```

<a id="v10-platform-diff"></a>
## 3. V9→V10 플랫폼 변경

V9 `platform/`과 V10 `platform/`을 직접 비교했다. 아래 diff에서 가드 파일 경로와 토큰 접두 문자열은 공개 소스 기준으로 가려 `<V9/V10 guard path>`·`<V9/V10 token prefix>`로 표시했다. `bind.inc`와 `vendor-build.prop`는 바이트 단위로 같다. `tbntfs.img`는 텍스트가 아닌 이미지라 diff 대신 `volume.json`의 이미지·스크립트 해시로 확인한다. V9 플랫폼은 R14.1 릴리스(38/142) 기준이고, V10은 R14.2 릴리스(39/143) 기준 토큰·가드·검증 스크립트를 사용한다.

### 3.1 `platform/abi.inc`

```diff
--- V9/platform/abi.inc
+++ V10/platform/abi.inc
@@ -6,5 +6,5 @@
  * pinned read-only single-file bind mounts independent of NTFS overlay status. */
 #include "tb141_pins.h"
-#define TB141_ARM "<V9 guard path>"
+#define TB141_ARM "<V10 guard path>"
 #define SROOT "/system/system"
 #define TB141_OTA SROOT "/etc/init/xgsi-ota.rc"
@@ -71,5 +71,5 @@
 
 	if (!tbntfs_pin(SROOT "/build.prop", mnt, TB141_PROP)) {
-		pr_info("TB371FC V9: system build.prop differs, keeping original\n");
+		pr_info("TB371FC V10: system build.prop differs, keeping original\n");
 		return;
 	}
@@ -89,17 +89,17 @@
 			ret = tb141_bind_ro(SLOT "/build.prop", SROOT "/build.prop");
 		if (ret)
-			pr_warn("TB371FC V9: ABI configuration unavailable (%d)\n", ret);
+			pr_warn("TB371FC V10: ABI configuration unavailable (%d)\n", ret);
 		else
-			pr_info("TB371FC V9: mixed ABI requested, awaiting OTA verification\n");
+			pr_info("TB371FC V10: mixed ABI requested, awaiting OTA verification\n");
 		return;
 	}
-	pr_info("TB371FC V9: no matching one-boot request, retaining ARM64\n");
+	pr_info("TB371FC V10: no matching one-boot request, retaining ARM64\n");
 	ret = tbntfs_ensure_slot();
 	if (!ret)
 		ret = tb141_bind_ro(SLOT "/build-arm64.prop", SROOT "/build.prop");
 	if (ret)
-		pr_warn("TB371FC V9: attestation property bind failed (%d)\n", ret);
+		pr_warn("TB371FC V10: attestation property bind failed (%d)\n", ret);
 	else
-		pr_info("TB371FC V9: ARM64 attestation properties aligned\n");
+		pr_info("TB371FC V10: ARM64 attestation properties aligned\n");
 }
 
@@ -119,5 +119,5 @@
 	}
 	if (!tbntfs_pin(VROOT "/build.prop", vnd.mnt, TB141_VENDOR_PROP)) {
-		pr_info("TB371FC V9: vendor build.prop differs, keeping original\n");
+		pr_info("TB371FC V10: vendor build.prop differs, keeping original\n");
 		goto out;
 	}
@@ -126,7 +126,7 @@
 		ret = tb141_bind_ro(SLOT "/vendor.prop", VROOT "/build.prop");
 	if (ret)
-		pr_warn("TB371FC V9: vendor security_patch bind failed (%d)\n", ret);
+		pr_warn("TB371FC V10: vendor security_patch bind failed (%d)\n", ret);
 	else
-		pr_info("TB371FC V9: vendor security_patch aligned to 2026-11-05\n");
+		pr_info("TB371FC V10: vendor security_patch aligned to 2026-11-05\n");
 out:
 	path_put(&vnd);
```

### 3.2 `platform/install.py`

```diff
--- V9/platform/install.py
+++ V10/platform/install.py
@@ -165,6 +165,6 @@
 def install():
     dst = Path((K / "location.txt").read_text().strip())
-    require(re.fullmatch(r"/var/tmp/tb371fc-v9pen-[A-Za-z0-9]+", str(dst)) and
-            dst.resolve(strict=True) == dst, "Require a separate R25 tree")
+    require(re.fullmatch(r"/var/tmp/tb371fc-v10-r28[A-Za-z0-9]{8}", str(dst)) and
+            dst.resolve(strict=True) == dst, "Require a separate V10 tree")
     fs = dst / "src/fs"
     require(fs.resolve(strict=True) == fs, "Redirected source")
```

### 3.3 `platform/r25_config.py`

```diff
--- V9/platform/r25_config.py
+++ V10/platform/r25_config.py
@@ -67,7 +67,9 @@
     require(set(pins) == set(NAMES) and all(re.fullmatch("[0-9a-f]{64}", p)
             for p in pins.values()), "Incomplete ABI inputs")
-    release = json.loads((W / "r14-1-editor/release.json").read_bytes())
+    release = json.loads((W / "r14-2/release.json").read_bytes())
     require(pins["FRAMEWORK"] == release["framework_sha256"], "Wrong framework")
-    return "<V9 token prefix>" + ":".join(pins[n] for n in NAMES) + "\n"
+    require((release['version_code'], release['app_code']) == (39,900000143), 'R14.2 metadata')
+    require('[ "$(cat "$receipt")" = 39 ]' in (HERE / 'verify.sh').read_text(), 'R14.2 early version')
+    return "<V10 token prefix>" + ":".join(pins[n] for n in NAMES) + "\n"
 
 
```

### 3.4 `platform/verify.sh`

```diff
--- V9/platform/verify.sh
+++ V10/platform/verify.sh
@@ -21,5 +21,5 @@
 [ -f "$receipt" ] && [ ! -L "$receipt" ] || exit 1
 [ "$(stat -c '%u:%a' "$receipt")" = 0:600 ]
-[ "$(cat "$receipt")" = 38 ]
+[ "$(cat "$receipt")" = 39 ]
 [ -x /system/bin/app_process32 ]
 [ -x /apex/com.android.runtime/bin/linker ]
```

### 3.5 `platform/volume.json`

```diff
--- V9/platform/volume.json
+++ V10/platform/volume.json
@@ -5,9 +5,9 @@
     "TOUCH": "a40688d6677d8eb1b32bcbbd40cdfcffc6f09084b040b367a3a4b357c1f9defb"
   },
-  "header": "5e650cb7763d239da92485437faf4262ddef38ceee2595c5f07ed3a3b11e031e",
+  "header": "8ea15a07a17294b243c04679d355fccd550dbebdae29eb2ed7cba54b4bd1aa14",
   "sources": {
-    "abi.inc": "1e75a92e6a9fcda4c176c30996884ad75e04195ff7977d8ba0cb9c39911021fe",
+    "abi.inc": "8995fd9afa371a46d515349a982f8a34c709e5177e53541a791cef520f70b1f4",
     "bind.inc": "606f820d5d49716140252fb00c4eae813848357506795025e1715c9e67c6d0d0",
-    "install.py": "9f466f1fd7598ac319aca20b9688106c541be230805b85b00861e298a0b40c57",
+    "install.py": "c1fae7d38d72bcf2c039258a0b28b0884cd3d9afac774cbdbf5f66d1aec530b6",
     "vendor-build.prop": "c550a60428655ec639db9b304033aaaa1b41917bb72150a33337a26277aad69e"
   },
@@ -30,8 +30,8 @@
     ],
     "bin/tb141-verify.sh": [
-      "834b1102ccedd225765249f75d279b561188fc573fdc8f77e11f65eed0aff502",
+      "ea9c9c56265d0edf2f68524f1903371be9808086bf8ff0747f0521a1c4ec4554",
       "0644"
     ]
   },
-  "image": "a3fd86266c4a8b5ae342cf7cb732076ae196b1c42f5541b39c1c122a622d2b09"
+  "image": "d9bd0fcfce0598d8825c5711718c38e425eaae4397e5efdd2c1db9eaed090535"
 }
```

### 3.6 `kernel/fs`에 반영된 플랫폼 파일

V9 `src`와 V10 `src`를 직접 비교하면 위 플랫폼 스크립트 결과로 `fs/`의 파일 3개도 달라진다. 전체 소스 트리에서 V9와 V10이 다른 파일은 `v10.diff` 6개, `fs/Kconfig`·`fs/Makefile` 2개, 아래 3개, 그리고 새 `fs/ksmbd/` 폴더다.

| 파일 | V9→V10 변화 |
| --- | --- |
| `fs/tb141_pins.h` | `TB141_TOKEN` 값이 V10 릴리스 식별자(39/143/V10)로 갱신. 토큰 원문은 공개 문서에서 생략 |
| `fs/tbntfs.c` | `TB141_ARM` 가드 경로와 `TB371FC V9:`→`TB371FC V10:` 로그 문자열 갱신. ABI·attestation 바인딩 로직은 동일 |
| `fs/tbntfs.img` | 갱신된 `verify.sh`(수령 버전 39)를 담아 재생성된 바이너리 이미지. `volume.json`의 `image` 해시가 `d9bd0fcf…`로 바뀜 |

<a id="v10-config-diff"></a>
## 4. V9→V10 커널 설정

V9 `kernel-v9-editor/verified/*/.config`와 V10 `kernel-v10-r29/verified/*/.config`에서 값이 달라진 비주석 항목은 두 변형 모두 다음 4개다.

| 옵션 | V9 | V10 | 연결 |
| --- | --- | --- | --- |
| `CONFIG_CIFS` | 없음 | `y` | CIFS 클라이언트 |
| `CONFIG_CRYPTO_MD4` | 없음 | `y` | CIFS 인증 |
| `CONFIG_SMB_SERVER` | 없음 | `y` | 커널 내장 SMB 서버 |
| `CONFIG_SMB_SERVER_CHECK_CAP_NET_ADMIN` | 없음 | `y` | SMB 서버 관리 권한 검사 |

V10 최종 설정에서 `CONFIG_SMB_INSECURE_SERVER`, `CONFIG_SMB_SERVER_SMBDIRECT`, `CONFIG_CIFS_ALLOW_INSECURE_LEGACY`는 `not set`이다. r28 빌드는 `cifs.config`로 CIFS와 MD4를 먼저 켜고, r29 `prepare.sh`가 `SMB_SERVER`를 켜고 `SMB_INSECURE_SERVER`·`SMB_SERVER_SMBDIRECT`를 끈다. r29 `build.sh`는 V10 r28의 `.config`를 그대로 이어받고 변형별 서명 인증서가 같은지 확인한다.

<a id="v10-verify"></a>
## 5. 확인 범위와 한계

- V10은 V9 소스 트리 + 1장 `v10.diff` + 2장 ksmbd 포트 + 3장 플랫폼 + 4장 설정으로 구성된다는 기록이다. 각 단계의 빌드·서명 산출물은 `kernel-v10`, `kernel-v10-r27`, `kernel-v10-r28`, `kernel-v10-r29`의 기록에 남아 있다.
- V10의 디스플레이·터치·부스트 변경은 PC 정적·모의 검증과 V10 이전 실기 관찰이 근거다. 최종 r29 공개 뒤 추가 실기기 조작은 하지 않았다.
- ksmbd는 VM에서 로컬 CIFS 클라이언트로 SMB3.11·NTLMSSP·UTF-8 2MiB 쓰기·동기화·마운트 해제·서버 비교·재마운트·읽기·삭제와 3회 재시작을 통과했다. r28·#108 대조군은 마운트가 `ENODEV`로 실패했다.
- 삼성 `ksmbd.tools` 3.5.3과의 정적 IPC 대조는 이벤트 17종·플래그 23개·오프셋 36곳을 확인했을 뿐, 실제 공유 연결·SELinux 허용·승인 화면·네트워크 경로를 보장하지 않는다.
- 커널 모듈 심볼 13,593개 대조·BTF·AVB·KMI 서명 검증과 실기 시험은 [V10 상세](../kernel/V10.md)와 [K28](../kernel/K28.md)에 있다.
- `headers/`, `abi-ksmbd/`, `vm/`, `verified/`, `pack/`과 각종 빌드 로그·검증 스크립트는 위 소스 델타에 들어가지 않는 검증·패키징 보조 자료다. 커널 Image에 포함되는 소스 변경은 1~4장의 범위다.
- 이 문서는 소스 기록이며 완전한 빌드 절차·비공개 키·서명 설정·대용량 바이너리 이미지를 포함하지 않는다. 다른 기기나 커널 버전에 적용할 때는 대상 커널의 API와 해당 GPL 조건을 먼저 확인한다.
