# V10 커널에서 실제로 바뀐 코드

[커널 기능 목차](../01-ONEUI-KERNEL-INVENTORY.md) · [V10 커널 상세](../kernel/V10.md) · [초기 커널 실제 코드](K-EARLY-VERIFIED-CODE.md)

아래는 R14.2용 V10 커널에 보존된 두 변경 diff에서 가져온 **원래 줄**이다. `-`는 수정 전 삭제 행, `+`는 수정 후 추가 행, 앞 공백은 원본 문맥이다. 발췌 사이의 줄을 추정해서 이어 붙이지 않았고, 각 블록은 원본 diff의 hunk를 그대로 옮겼다.

- **디스플레이·터치·부스트 변경:** `v10.diff` 17,732바이트, SHA-256 `2d9c2095fbfd4142f88a2fa0a7c1f09e756ca556926391ca82f4aff8a1273847`. NT36532 터치 펌웨어 보관·복구, DSI panel bias 보존, SDE OFF 파이프라인 유지, CPU blank 부스트 시간 확장.
- **ksmbd 4.19 포트:** `all-changes.diff` 18,516바이트, SHA-256 `1d163db1022c80960de4ccaa36c5ba329d64dc7a87773b0ddc52b537c8dec3c7`. xarray→radix-tree 호환 맵, netlink 정책, VFS 잠금 API와 SMB2 호환 조정.

**집계:** V10은 별도 커널 릴리스다. 이 문서는 공개된 변경 diff에서 선택한 hunk만 싣고, 전체 커널 소스나 모든 파일을 재현하지 않는다. 디스플레이·터치·부스트 diff의 6개 파일과 ksmbd 포트 diff의 11개 파일 중 아래 블록만 인용했다. 빌드·기기 검증 결과는 [V10 커널 상세](../kernel/V10.md)에 있다.

**출처와 권리:** 발췌 출처는 TB371FC One UI 9 프로젝트에 보존된 V10 변경 diff다. Linux 커널과 파생 ksmbd 코드에는 해당 GPL 조건이 적용되며, 새 파일 `tb419.h`에는 `GPL-2.0-or-later` SPDX가 명시돼 있다. 라이선스 전문: [GNU GPL v2](../licenses/GPL-2.0.txt). 이 문서는 수정의 근거 일부만 보여 주며 독립 빌드용 완전한 패치가 아니다.

## 1. 터치 펌웨어 보관과 복구

### 1.1 헤더와 보관 이미지

`drivers/input/touchscreen/nt36532/nt36xxx.h`와 `nt36xxx_fw_update.c`는 성공적으로 설치한 부팅 펌웨어를 SPI teardown까지 보관하고, 다운로드할 때마다 파싱·검증은 그대로 수행한다.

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
```

### 1.2 실패 뒤 재시도와 확인

```diff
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
 
```

### 1.3 깨우기 투표와 suspend 진입 조건

`nt36xxx.c`는 깨우기 IRQ 투표를 상태가 바뀔 때만 수행하고, 지연된 펌웨어 재시도와 suspend/wake 경합을 정리한다.

```diff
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
```

```diff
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
 
```

## 2. 디스플레이·절전·부스트

### 2.1 DSI panel bias 결정 보존

`techpack/display/msm/dsi/dsi_panel.c`는 OFF 때의 bias 차단 결정을 다음 ON에 반영하고, blank 구간에 CPU 부스트에 알린다.

```diff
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
 
```

### 2.2 화면 OFF 뒤 첫 그리기 구간 부스트

`drivers/cpufreq/cpu-boost.c`는 꺼진 시간이 60초 이상일 때만 설정된 입력 부스트를 재사용해 최대 1,450ms 창을 연장한다. 강제 주파수나 열 제한은 바꾸지 않는다.

```diff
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
```

### 2.3 바뀌지 않은 OFF DSI 파이프라인의 reset/replay 생략

`techpack/display/msm/sde/sde_kms.c`는 모든 modeset 잠금을 잡은 상태에서, 바뀌지 않은 OFF DSI 파이프라인에만 OEM 복원 경로의 reset/replay를 건너뛴다. LP·외부·활성 화면이나 바뀐 상태는 기존 경로를 따른다.

```diff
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
```

```diff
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

## 3. ksmbd의 4.19 호환층

### 3.1 xarray 대체 맵 `tb419.h`

새 ksmbd는 xarray를 쓰지만 4.19에는 해당 API가 없다. `tb419.h`는 포인터 항목 전용 radix-tree 맵을 세션·채널·RPC·tree 연결에 제공한다. 콜백 도중 슬롯을 오래 잡지 않는다는 전제는 주석에 그대로 남아 있다.

```diff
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
```

### 3.2 Generic Netlink 정책 등록

```diff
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
```

### 3.3 POSIX 잠금 API 호환

`vfs.c`는 4.19의 `fl_next`·`posix_unblock_lock`을 사용하도록 대기·해제 경로를 맞춘다.

```diff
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

## 4. 확인 범위와 한계

- `v10.diff`의 변경은 [V10 상세](../kernel/V10.md)의 절전·터치 절에 요약했다. PC 정적·모의 검증과 이전 실기 관찰이 근거이며, r29 공개 뒤 추가 실기기 조작은 하지 않았다.
- ksmbd 포트는 R14.2의 최종 r29 소스에서 빌드됐다. 4.19 호환을 위해 xarray뿐 아니라 VFS file lock, `in_dev_for_each_ifa_rcu`, `vfs_clone_file_range`, Generic Netlink 정책 주변을 함께 조정했다.
- 삼성 `ksmbd.tools` 3.5.3과의 정적 IPC 대조는 이벤트 17종·플래그 23개·오프셋 36곳을 확인했을 뿐, 실제 공유 연결·SELinux 허용·승인 화면·네트워크 경로를 보장하지 않는다.
- 이 발췌는 소스 기록이며 완전한 빌드 절차·비공개 키·서명 설정을 포함하지 않는다. 다른 기기나 커널 버전에 적용할 때는 대상 커널의 API와 해당 GPL 조건을 먼저 확인한다.
