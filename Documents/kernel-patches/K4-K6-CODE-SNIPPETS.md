<a id="code-top"></a>

# V4–V6 실제 코드: 33개 감사 항목에 대응하는 원본 발췌

[커널 상위 목차](../01-ONEUI-KERNEL-INVENTORY.md) · [V4–V6 코드 감사와 검증](K4-K6-CODE-AUDIT.md)

아래의 `+`/`-` 줄은 당시 보관한 unified diff의 **실제 원문**이다. 바뀐 내용을 설명하기 위해 다시 쓴 예제는 포함하지 않았다. 완전한 hunk, 일부 정확한 행, 프로젝트 생성 스크립트에서 일치한 추가부를 따로 표시한다. 패치 파일 이름·커널 트리의 상대 경로·원래 hunk 헤더·보관 파일 해시 접두어·줄 번호가 함께 있다. `c` 추가부 블록은 원문 각 줄의 diff 표시 `+`만 제거했다. 원문 인용 뒤에 별도 PC·실기·공개 수준을 표시한다.

**적용 범위:** 이 부록은 원본을 못 본 코드의 빈칸을 채운 의사코드나 전체 적용 패치가 아니다. 같은 파일 이름의 다른 버전 또는 통합 이미지에서 당시 hunk가 맞는지는 본문 방식대로 소스·버전·관련 hunk를 함께 확인해야 한다. 미출시 V5 GPU 시험은 기존 제한을 유지하거나 부적격 요청을 거절하는 실제 대표 조각만 보였다. 시험을 켜는 방법이나 보호 한계를 바꾸는 절차는 싣지 않았다. 부모/자식 관계가 확인되지 않은 후보의 추정 구현, 담당 범위 밖 ROM·벤더 코드, 운영·개인 데이터 및 전체 제3자 소스도 제외한다. 보관 GPL 헤더로 확인한 파일의 라이선스·저작권 표시를 남겼고, 확인하지 못한 원본 문맥은 재현하지 않았다. 이 문서를 만들며 코드를 다시 빌드하거나 기기에 적용하지 않았다.

| 감사 ID | 항목 | 포함한 증거 |
|---|---|---|
| [K4-01](#k4-01) | 공유 CD 핀의 SD 우선 | 실제 프로젝트 원본 추가문 |
| [K4-02](#k4-02) | 포고 키보드의 최초 전원 응답 복구 | 실제 프로젝트 원본 추가문 |
| [K4-03](#k4-03) | charge_disable 사용자 요청 조회 | 정확 hunk |
| [K4-04](#k4-04) | LZ4 선택 항목 추가 | 실제 빌드 구문 |
| [K4-05](#k4-05) | ADM V6 실패에만 메타데이터 | 실제 프로젝트 원본 추가문 |
| [K4-06](#k4-06) | noirq 절전 취소 이유 | 실제 프로젝트 원본 추가문 |
| [K4-07](#k4-07) | ADM 하위 반환 결과 전달 | 실제 변경문만 |
| [K4-08](#k4-08) | AFE 빈 자료에 대한 별도 반환 | 실제 변경문만 |
| [K4-09](#k4-09) | 음성 모델 등록의 헤더 길이 분리 | 실제 변경문만 |
| [K4-10](#k4-10) | APR 외부 길이 정렬 별도 실험 | 원본 일부 공개 보류 |
| [K4-11](#k4-11) | DWC3 probe 실패의 공통 정리 | 실제 변경문만 |
| [K4-12](#k4-12) | DWC3 부모가 PHY를 먼저 확보 | 정확 hunk |
| [K4-13](#k4-13) | PD USB 공급자 등록을 기다림 | 정확 hunk |
| [K4-14](#k4-14) | redriver 초기화와 전원 읽기 실패 분리 | 정확 hunk |
| [K4-15](#k4-15) | redriver의 상태 전이와 재개 작업 큐 | 정확 hunk |
| [K4-16](#k4-16) | 정상 DP Configure ACK에서만 USB2 복구 | 정확 hunk |
| [K4-17](#k4-17) | SDHC 복귀에서 실제 오류 반환 | 실제 변경문만 |
| [K4-18](#k4-18) | ROM·벤더 동반 보완/미해결 | 원본 일부 공개 보류 |
| [K5-01](#k5-01) | PPS 실제 전송 단위로 먼저 정규화 | GPL hunk 부분 발췌 |
| [K5-02](#k5-02) | 정상 Fixed PDO 메시지 수준만 조정 | 정확 hunk 부분 |
| [K5-03](#k5-03) | ADC·MM8013 분석에서 새 패치 없음 | 변경 없음/별도 코드 없음 |
| [K5-04](#k5-04) | #52 실험 표의 기기 적격성 체크 | 정확 hunk 부분 |
| [K5-05](#k5-05) | #53 고클럭 제거와 단계 정보 표시 | 정확 hunk + 부분 |
| [K5-06](#k5-06) | #54 보드 프로필을 검증 인자에 연결 | 정확 hunk |
| [K5-07](#k5-07) | #55 정책 상한 보존 | 정확 hunk 부분 |
| [K5-08](#k5-08) | #56 요청 상한과 초기 표를 분리 | 정확 hunk 부분 |
| [K5-09](#k5-09) | #57 오류 있는 요청을 폐기 | 정확 hunk 부분 |
| [K5-10](#k5-10) | #58/#59 공개는 KOTA 패키지 경계 | 변경 없음/별도 코드 없음 |
| [K6-01](#k6-01) | 정상 BH201 튜닝 trace 수준 | 실제 변경문만 |
| [K6-02](#k6-02) | 저하 카운터가 0일 때 로그 생략 | 실제 변경문만 |
| [K6-03](#k6-03) | 유효하지 않은 JEITA 자료의 진단 종료 | 정확 hunk |
| [K6-04](#k6-04) | USB 공급자가 생긴 뒤 정상 속성 읽기 | 정확 hunk 부분 |
| [K6-05](#k6-05) | 제어 속성의 불필요한 전체쓰기 축소 | 실제 변경문만 |

<a id="k4-01"></a>

## K4-01 · 공유 CD 핀의 SD 우선

**소스·빌드:** spinel_shared_cd / spinel_board_probe · #28/#29에서 도입한 V4 누적 계열. [감사 근거 K4-01](K4-K6-CODE-AUDIT.md#k4-01).

기존 트레이 감지 요청이 SD 카드 감지와 동일한 줄을 선점했다. `prepare.py`가 생성한 추가 함수와 조건은 활성 컨트롤러의 GPIO 공급자·핀을 비교하고, 일치하면 트레이 진단 분기만 나간다.

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `drivers/misc/tb371fc-board.c` · `spinel-v4.patch` · `@@ -45,6 +45,35 @@` · 원문 86–114행 · SHA-256 접두어 `dee281cc3061bca8`.

```c
/* The tray indicator is optional. The removable SD host needs
 * exclusive ownership of CD for input configuration and its IRQ.
 * Compare controller and pin, independent of active-low flags and
 * probe order. Never temporarily request the line to inspect it.
 */
static bool spinel_shared_cd(struct device_node *tray)
{
	struct of_phandle_args a, b;
	struct device_node *sd = of_find_node_by_path("sdhc2");
	bool shared = false;

	if (!sd)
		return false;
	if (!of_device_is_available(sd) ||
	    !of_device_is_compatible(sd, "qcom,sdhci-msm-v5"))
		goto out;
	if (of_parse_phandle_with_args(tray, "cd-gpios", "#gpio-cells", 0, &a))
		goto out;
	if (!of_parse_phandle_with_args(sd, "cd-gpios", "#gpio-cells", 0, &b)) {
		shared = a.np == b.np && a.args_count > 0 && b.args_count > 0 &&
			 a.args[0] == b.args[0];
		of_node_put(b.np);
	}
	of_node_put(a.np);
out:
	of_node_put(sd);
	return shared;
}

```

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `drivers/misc/tb371fc-board.c` · `spinel-v4.patch` · `@@ -56,6 +85,10 @@` · 원문 122–125행 · SHA-256 접두어 `dee281cc3061bca8`.

```c
		if (spinel_shared_cd(np)) {
			dev_info(dev, "TB371FC: reserving shared CD for sdhc2\n");
			return -ENODEV;
		}
```

**기존 검증:** PC 분기 128건, 후속 #42/#43 및 #46/#47 시험 카드 기록. 모든 카드·물리 재장착은 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-01).

<a id="k4-02"></a>

## K4-02 · 포고 키보드의 최초 전원 응답 복구

**소스·빌드:** i2c_hid_command의 hid_set_power_cmd 실패 후 분기 · #28/#29 및 후속 V4. [감사 근거 K4-02](K4-K6-CODE-AUDIT.md#k4-02).

준비 중인 특정 Spinel MCU가 첫 ON 요청을 거부했다. `prepare.py`에 있는 실제 추가부가 짧게 재시도하고 성공하면 기존 처리로 복귀한다. 강제 리셋은 하지 않는다.

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `drivers/hid/i2c-hid/i2c-hid-core.c` · `spinel-v4.patch` · `@@ -454,6 +454,27 @@` · 원문 7–26행 · SHA-256 접두어 `dee281cc3061bca8`.

```c
		/*
		 * Spinel's MCU may NACK its wake command while starting.
		 * Match the stock delayed power transfers, but never force
		 * a GPIO reset here. Leave the final transfer and the
		 * successful 60 ms settle delay on the shared path.
		 */
		if (ihid->spinel_keyboard && ihid->hid &&
		    ihid->hid->vendor == VID_KB_LENOVO &&
		    ihid->hid->product == PID_KB_LENOVO_SPINEL) {
			int attempt;

			for (attempt = 0; attempt < 3; attempt++) {
				msleep(10);
				ret = i2c_hid_command(client,
						      &hid_set_power_cmd, NULL, 0);
				if (!ret)
					goto set_pwr_exit;
			}
			msleep(10);
		}
```

**기존 검증:** PC 10건, 전체 반복 장착·깊은 절전 이후 입력은 독립 실기 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-02).

<a id="k4-03"></a>

## K4-03 · charge_disable 사용자 요청 조회

**소스·빌드:** POWER_SUPPLY_PROP_CHARGE_DISABLE 읽기 switch · #28/#29에서 도입, V4 공개 #48/#49의 이전 계보. [감사 근거 K4-03](K4-K6-CODE-AUDIT.md#k4-03).

이전에는 같은 속성의 쓰기에 대응하는 읽기 분기가 없었다. 추가 분기는 사용자 투표만 읽고 포인터가 아직 없으면 `-ENODATA`로 보고한다. 하드웨어 보호 투표나 쓰기를 바꾸지 않는다.

**출처·라이선스:** 보관 `qpnp-smb5.c`의 GPL-2.0-only, © The Linux Foundation 2018–2021.

**정확한 원본 unified hunk.** `drivers/power/supply/qcom/qpnp-smb5.c` · `spinel-v4.patch` · `@@ -1952,6 +1952,15 @@` · 원문 33–48행 · SHA-256 접두어 `dee281cc3061bca8`.

```diff
@@ -1952,6 +1952,15 @@
 		val->intval = chg->recharge_mv;
 		break;
 #ifdef CONFIG_SPINEL_CHARGER
+	case POWER_SUPPLY_PROP_CHARGE_DISABLE:
+		/* Mirror smblib_set_prop_charge_disable's USER_VOTER only.
+		 * CHARGING_ENABLED above reflects all protection votes.
+		 */
+		if (!chg->chg_disable_votable)
+			return -ENODATA;
+		val->intval = is_client_vote_enabled(chg->chg_disable_votable,
+						    USER_VOTER);
+		break;
 	case POWER_SUPPLY_PROP_MAIN_CHARGE_INFO:
 		val->intval = POWER_SUPPLY_MAIN_CHARGEIC;
 		break;
```

**기존 검증:** PC 3건. 후속 실기에서 기존 사용자 보호 조건 적용·해제 후 전류 관측.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-03).

<a id="k4-04"></a>

## K4-04 · LZ4 선택 항목 추가

**소스·빌드:** V4 프로젝트 빌더 build.sh의 kernel Kconfig 설정·검사 · #28/#29 및 후속 V4. [감사 근거 K4-04](K4-K6-CODE-AUDIT.md#k4-04).

LZO가 기본인 설정에 LZ4를 추가한다. 두 원문 줄은 빌더의 다른 위치에 있고, 파일 23행이 옵션을 켜며 30행이 만들어진 설정을 검증한다. 아래 줄들은 빌더 전체나 단독 실행 절차가 아니다.

**프로젝트 빌더 실제 원문.** `build.sh` 23행, 보관 SHA-256 접두어 `5e38070b5e3c6332`.

```bash
  src/scripts/config --file "$v/.config" -e CRYPTO_LZ4
```

**프로젝트 빌더 실제 원문.** `build.sh` 30행, 보관 SHA-256 접두어 `5e38070b5e3c6332`.

```bash
 grep -qx 'CONFIG_CRYPTO_LZ4=y' "$v/.config"
```

**기존 검증:** 기존 CRC 13,545개 동일, LZ4 6개 증가. 성능 실기 아님.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-04).

<a id="k4-05"></a>

## K4-05 · ADM V6 실패에만 메타데이터

**소스·빌드:** q6adm.c의 ADM_CMD_SET_PP_PARAMS_V6 실패 경로 · #28/#29 초기 진단 및 V4 계보. [감사 근거 K4-05](K4-K6-CODE-AUDIT.md#k4-05).

오디오 오류에서 실제 보내지 못한 조건과 버퍼 형식이 구별되지 않았다. `prepare.py`가 실제 넣은 분기는 실패에서만 이미 있는 인밴드 첫 헤더 내용을 제한적으로 읽고 외부 버퍼는 열지 않는다. 아래 문자열은 정적 포맷 소스이지 수집 로그가 아니다.

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `techpack/audio/dsp/q6adm.c` · `spinel-v4.patch` · `@@ -1007,6 +1007,28 @@` · 원문 55–76행 · SHA-256 접두어 `dee281cc3061bca8`.

```c
	/* Failure-only metadata. Never map an external payload, log audio
	 * data or assume the first header identifies the rejected item.
	 */
	if (ret < 0 && adm_set_params->apr_hdr.opcode == ADM_CMD_SET_PP_PARAMS_V6) {
		struct param_hdr_v3 first;
		const struct apr_hdr *hdr = &adm_set_params->apr_hdr;

		if (!mem_hdr && param_size >= sizeof(first)) {
			memcpy(&first, &adm_set_params->param_data, sizeof(first));
			if (!first.reserved &&
			    first.param_size <= param_size - sizeof(first)) {
				pr_warn_ratelimited("TB371FC ADM V6 ret=%d port=0x%x copp=%d dest=%u bytes=%u mode=inband first_module=0x%x first_instance=%u first_param=0x%x first_size=%u\n",
					ret, port_id, copp_idx, hdr->dest_port, param_size,
					first.module_id, first.instance_id,
					first.param_id, first.param_size);
				goto done;
			}
		}
		pr_warn_ratelimited("TB371FC ADM V6 ret=%d port=0x%x copp=%d dest=%u bytes=%u mode=%s\n",
			ret, port_id, copp_idx, hdr->dest_port, param_size,
			mem_hdr ? "oob" : "unknown");
	}
```

**기존 검증:** PC 분기 6건 및 과거 기기에서 거절 관측. 음질, DSP 거절 해결 아님.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-05).

<a id="k4-06"></a>

## K4-06 · noirq 절전 취소 이유

**소스·빌드:** pm_wakeup_pending / log_suspend_abort_reason · #28/#29 이후 V4 suspend 분기. [감사 근거 K4-06](K4-K6-CODE-AUDIT.md#k4-06).

취소 시 이전 드라이버 실패 이름이 남던 경우에 현재 wake IRQ를 기록한다. `prepare_pm.py`의 추가부는 두 곳에 나뉘며 중간에 있던 변경 없는 에러 반환은 아래에 실지 않는다.

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `drivers/base/power/main.c` · `pm-reason.patch` · `@@ -1338,7 +1338,17 @@` · 원문 7행 · SHA-256 접두어 `f7d7a16ee2dfdb7d`.

```c
		unsigned int wake_irq = READ_ONCE(pm_wakeup_irq);
```

**정확한 프로젝트 생성 추가부 (+ 표시만 제거).** `drivers/base/power/main.c` · `pm-reason.patch` · `@@ -1338,7 +1338,17 @@` · 원문 10–17행 · SHA-256 접두어 `f7d7a16ee2dfdb7d`.

```c
		/* No callback failed here. Preserve any more specific reason
		 * already recorded and do not blame the previous failed_dev.
		 */
		if (wake_irq)
			log_suspend_abort_reason("noirq: wakeup pending, IRQ %u",
						 wake_irq);
		else
			log_suspend_abort_reason("noirq: wakeup pending");
```

**기존 검증:** PC 6건, 실제 대기 전력 변화는 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-06).

<a id="k4-07"></a>

## K4-07 · ADM 하위 반환 결과 전달

**소스·빌드:** send_adm_cal_block · #30/#31 후속 오디오 후보. [감사 근거 K4-07](K4-K6-CODE-AUDIT.md#k4-07).

예전에는 반환을 사용하지 않았다. 저장된 변경문은 기존 전달 호출의 결과를 상위에서 사용할 기존 결과 변수에 넣는다. AFE 진단 및 후속 매핑 순서 전체는 이 한 조각으로 귀속하지 않는다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `techpack/audio/dsp/q6adm.c` · `adm-afe-cal.patch` · `@@ -2169,7 +2169,8 @@ static int send_adm_cal_block(int port_id, int copp_idx,` · 원문 8–10행 · SHA-256 접두어 `da96e17512e98d78`.

```diff
-	adm_set_pp_params(port_id, copp_idx, &mem_hdr, NULL, payload_size);
+	result = adm_set_pp_params(port_id, copp_idx, &mem_hdr, NULL,
+				   payload_size);
```

**기존 검증:** 당시 실제 C 분기 16건 PC. 최종 배포 소스의 첫 전송 수정 hunk는 아직 미대응.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-07).

<a id="k4-08"></a>

## K4-08 · AFE 빈 자료에 대한 별도 반환

**소스·빌드:** q6afe.c의 cal_block 크기 진단 분기 · #32/#33 PC 후보. [감사 근거 K4-08](K4-K6-CODE-AUDIT.md#k4-08).

자료가 비어 있을 때 성공이나 실제 DSP 거절과 섞이지 않도록 오류 종류를 따로 낸다. 아래는 프로젝트가 추가한 두 제어문만이며, 다른 버퍼 검사의 기술 상세나 DSP 데이터는 싣지 않는다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `techpack/audio/dsp/q6afe.c` · `audvol-afe.patch` · `@@ -2186,11 +2186,11 @@` · 원문 64–65행 · SHA-256 접두어 `2c03c4dcc2c8a5ef`.

```diff
+	if (!cal_block->cal_data.size)
+		return -ENODATA;
```

**기존 검증:** 당시 실제 C 21건 PC. 청감·DSP 거절·실기 공개 성립 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-08).

<a id="k4-09"></a>

## K4-09 · 음성 모델 등록의 헤더 길이 분리

**소스·빌드:** q6lsm_set_one_param · #30/#31 진단 후보. [감사 근거 K4-09](K4-K6-CODE-AUDIT.md#k4-09).

전송 길이 계산을 바꾸지 않고 헤더 길이를 따로 갖게 한 뒤 기존 총길이를 계산해 진단에 쓸 수 있게 했다. 여기에는 모델이나 원시 진단 값이 없다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `techpack/audio/dsp/q6lsm.c` · `lsm-model-diagnostic.patch` · `@@ -2360,14 +2360,13 @@ int q6lsm_set_one_param(struct lsm_client *client,` · 원문 17–20행 · SHA-256 접두어 `42c88834418c5d6a`.

```diff
-			payload_size = p_info->param_size +
-				       sizeof(struct param_hdr_v2);
+			header_size = sizeof(struct param_hdr_v2);
+		payload_size = p_info->param_size + header_size;
```

**기존 검증:** 당시 적용 점검과 로그 중복 분류 2건; 모델 등록 성공을 입증하지 않는다.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-09).

<a id="k4-10"></a>

## K4-10 · APR 외부 길이 정렬 별도 실험

**소스·빌드:** q6lsm.c의 Qualcomm SVA V3 외부 APR 길이 분기 · #32/#33 PC 실험. [감사 근거 K4-10](K4-K6-CODE-AUDIT.md#k4-10).

실제 차이와 시험은 있으나 대응 원본의 라이선스/권리 및 실험 한정 경로의 독립 이식 적격성이 확인되지 않았다.

**공개 코드 없음:** 보존 실제 diff 있음. 출처 권리 미확인과 모델 의존 실험이라는 이유로 제3자 문맥·설정은 인용하지 않는다.

**기존 검증:** 기존 helper PC 33건과 ARM64 컴파일; 실기 미설치/미공개.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-10).

<a id="k4-11"></a>

## K4-11 · DWC3 probe 실패의 공통 정리

**소스·빌드:** core.c의 clk_bulk_get / destroy_wq 분기 · #39 후속 USB 공급자 보완, #40/#41 결합. [감사 근거 K4-11](K4-K6-CODE-AUDIT.md#k4-11).

defer에서 직접 빠져나오는 대신 기존 삭제 경로를 쓰도록 바꿨다. 정확한 두 변경문만 보이며 나머지 공급자 조건·레이블과 사본 전체는 별도다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `drivers/usb/dwc3/core.c` · `usb-probe-dependencies.patch` · `@@ -1525,7 +1525,7 @@` · 원문 7–8행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
-			return ret;
+			goto destroy_wq;
```

**기존 검증:** 당시 PC 공급자 순서와 후속 직결/허브 기록. 모든 DWC3 초기화를 보장하지 않음.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-11).

<a id="k4-12"></a>

## K4-12 · DWC3 부모가 PHY를 먼저 확보

**소스·빌드:** dwc3_msm_get_phy / dwc3_msm_probe · #40/#41 V4 USB 보완. [감사 근거 K4-12](K4-K6-CODE-AUDIT.md#k4-12).

부모에서 두 PHY 참조를 갖지 않고 자식을 만들던 순서를 바꿨다. 두 번째 hunk에서 `of_platform_populate`가 새 조회 다음으로 오는 것을 확인할 수 있다. QMP notifier 쪽 코드는 아래와 별개다.

**출처·라이선스:** 보관 `dwc3-msm.c`의 GPL-2.0-only, © The Linux Foundation 2012–2021.

**정확한 원본 unified hunk.** `drivers/usb/dwc3/dwc3-msm.c` · `usb-probe-dependencies.patch` · `@@ -3763,6 +3763,21 @@` · 원문 22–43행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
@@ -3763,6 +3763,21 @@
 
 	return NOTIFY_OK;
 }
+static struct usb_phy *dwc3_msm_get_phy(struct device *dev,
+		struct device_node *dwc3_node, int index)
+{
+	struct device_node *phy_node;
+	struct usb_phy *phy;
+
+	phy_node = of_parse_phandle(dwc3_node, "usb-phy", index);
+	if (!phy_node)
+		return ERR_PTR(-ENODEV);
+
+	phy = devm_usb_get_phy_by_node(dev, phy_node, NULL);
+	of_node_put(phy_node);
+	return phy;
+}
+
 static int dwc3_msm_probe(struct platform_device *pdev)
 {
 	struct device_node *node = pdev->dev.of_node, *dwc3_node;
```

**정확한 원본 unified hunk.** `drivers/usb/dwc3/dwc3-msm.c` · `usb-probe-dependencies.patch` · `@@ -3974,6 +3989,20 @@` · 원문 44–64행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
@@ -3974,6 +3989,20 @@
 		goto err;
 	}
 
+	/* Resolve external PHY suppliers before registering the DWC3/USB BAM children. */
+	mdwc->hs_phy = dwc3_msm_get_phy(dev, dwc3_node, 0);
+	if (IS_ERR(mdwc->hs_phy)) {
+		ret = PTR_ERR(mdwc->hs_phy);
+		dev_err(dev, "unable to get hsphy device: %d\n", ret);
+		goto put_dwc3_node;
+	}
+	mdwc->ss_phy = dwc3_msm_get_phy(dev, dwc3_node, 1);
+	if (IS_ERR(mdwc->ss_phy)) {
+		ret = PTR_ERR(mdwc->ss_phy);
+		dev_err(dev, "unable to get ssphy device: %d\n", ret);
+		goto put_dwc3_node;
+	}
+
 	ret = of_platform_populate(node, NULL, NULL, &pdev->dev);
 	if (ret) {
 		dev_err(&pdev->dev,
```

**기존 검증:** 당시 앱·USB 경계 시험, 후속 #40/#41 PC와 기기 직결/독. 이 발췌만으로 다른 SoC는 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-12).

<a id="k4-13"></a>

## K4-13 · PD USB 공급자 등록을 기다림

**소스·빌드:** usbpd_create에서 device_initialize 앞 · #40/#41 V4 USB 보완. [감사 근거 K4-13](K4-K6-CODE-AUDIT.md#k4-13).

공급자가 아직 없으면 PD 객체 등록 전에 `-EPROBE_DEFER`를 반환한다. 아래는 공급자를 잡는 대표 hunk이며 참조 해제와 별도 PD PHY IRQ 파일은 이 발췌와 독립적이다. 협상 값·한계를 바꾸지 않는다.

**출처·라이선스:** 보관 `policy_engine.c`의 GPL-2.0-only, © The Linux Foundation 2016–2021.

**정확한 원본 unified hunk.** `drivers/usb/pd/policy_engine.c` · `usb-probe-dependencies.patch` · `@@ -4826,6 +4826,12 @@` · 원문 222–234행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
@@ -4826,6 +4826,12 @@
 	if (!pd)
 		return ERR_PTR(-ENOMEM);
 
+	pd->usb_psy = power_supply_get_by_name("usb");
+	if (!pd->usb_psy) {
+		kfree(pd);
+		return ERR_PTR(-EPROBE_DEFER);
+	}
+
 	device_initialize(&pd->dev);
 	pd->dev.class = &usbpd_class;
 	pd->dev.parent = parent;
```

**기존 검증:** PC 지연 등록과 IRQ 가지 시험, 후속 허브 실기 조합. 모든 VDM 로그 해결 아님.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-13).

<a id="k4-14"></a>

## K4-14 · redriver 초기화와 전원 읽기 실패 분리

**소스·빌드:** ssusb_redriver_get_extcon / POWER_SUPPLY_PROP_PRESENT · #40/#41 V4 USB 보완. [감사 근거 K4-14](K4-K6-CODE-AUDIT.md#k4-14).

전원·상태 공급자를 먼저 받아 레지스터 초기화 전 확인한다. 상태 읽기 오류를 실제 분리와 같게 처리하지 않는다.

**출처·라이선스:** 보관 `ssusb-redriver-ps5169.c`의 GPL-2.0-only.

**정확한 원본 unified hunk.** `drivers/usb/misc/ssusb-redriver-ps5169.c` · `usb-probe-dependencies.patch` · `@@ -635,6 +644,12 @@` · 원문 168–180행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
@@ -635,6 +644,12 @@
 	redriver->dev = &client->dev;
 	redriver->client = client;
 	redriver->typec_orientation = ORIENTATION_NONE;
+
+	/* Provider binding must precede the PS5169 register writes. */
+	ret = ssusb_redriver_get_extcon(redriver);
+	if (ret)
+		return ret;
+
 	INIT_WORK(&redriver->config_work, ssusb_redriver_config_work);
 
 	redriver->redriver_wq = alloc_ordered_workqueue("redriver_wq",
```

**정확한 원본 unified hunk.** `drivers/usb/misc/ssusb-redriver-ps5169.c` · `usb-probe-dependencies.patch` · `@@ -667,11 +682,12 @@` · 원문 181–197행 · SHA-256 접두어 `5a515774ab63e761`.

```diff
@@ -667,11 +682,12 @@
 	redriver->usb_psy = power_supply_get_by_name("usb");
 	if (!redriver->usb_psy) {
 		dev_warn(&client->dev, "Could not get usb power_supply\n");
-		pval.intval = -EINVAL;
 	} else {
-		power_supply_get_property(redriver->usb_psy,
-					  POWER_SUPPLY_PROP_PRESENT, &pval);
-		if (!pval.intval)
+		ret = power_supply_get_property(redriver->usb_psy,
+						POWER_SUPPLY_PROP_PRESENT, &pval);
+		if (ret)
+			dev_warn(&client->dev, "Could not read USB presence: %d\n", ret);
+		else if (!pval.intval)
 			ssusb_redriver_gen_dev_set(redriver, false);
 	}
 
```

**기존 검증:** 당시 로컬 DT·로그 순서와 적용 검사. DP 방향 복구의 단독 실기로 계산하지 않음.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-14).

<a id="k4-15"></a>

## K4-15 · redriver의 상태 전이와 재개 작업 큐

**소스·빌드:** ssusb-redriver-ps5169.c의 모드 알림 및 resume · #39 문제 분석→#40/#41 후보·통합. [감사 근거 K4-15](K4-K6-CODE-AUDIT.md#k4-15).

모드 읽기/쓰기를 명시적으로 한 번씩 수행하고 resume도 같은 작업 큐에 보내 낡은 방향 사용과 분기 차이를 줄였다. 아래는 작업 큐 연동 대표 두 hunk이며 실제 방향 샘플 선택 등은 다른 hunk다.

**출처·라이선스:** 보관 redriver 파일 GPL-2.0-only.

**정확한 원본 unified hunk.** `drivers/usb/misc/ssusb-redriver-ps5169.c` · `ps5169-dp-orientation.patch` · `@@ -393,10 +449,10 @@` · 원문 202–214행 · SHA-256 접두어 `99d602855f622078`.

```diff
@@ -393,10 +449,10 @@
 		return NOTIFY_DONE;
 	}
 
-	if (redriver->op_mode == op_mode)
+	if (READ_ONCE(redriver->op_mode) == op_mode)
 		return NOTIFY_DONE;
 
-	redriver->op_mode = op_mode;
+	WRITE_ONCE(redriver->op_mode, op_mode);
 	queue_work(redriver->redriver_wq, &redriver->config_work);
 	return NOTIFY_DONE;
 }
```

**정확한 원본 unified hunk.** `drivers/usb/misc/ssusb-redriver-ps5169.c` · `ps5169-dp-orientation.patch` · `@@ -748,9 +804,9 @@` · 원문 241–253행 · SHA-256 접두어 `99d602855f622078`.

```diff
@@ -748,9 +804,9 @@
 	struct i2c_client *client = to_i2c_client(dev);
 	struct ssusb_redriver *redriver = i2c_get_clientdata(client);
 
-	if (redriver->host_active &&
-	    redriver->op_mode == OP_MODE_USB_AND_DP)
-		ssusb_redriver_gen_dev_set(redriver, true);
+	if (READ_ONCE(redriver->host_active) &&
+	    READ_ONCE(redriver->op_mode) == OP_MODE_USB_AND_DP)
+		queue_work(redriver->redriver_wq, &redriver->config_work);
 
 	flush_workqueue(redriver->redriver_wq);
 	return 0;
```

**기존 검증:** 전체 당시 C 25건과 통합 허브 양 방향 기록. 모든 방향 전환/디스플레이 모델 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-15).

<a id="k4-16"></a>

## K4-16 · 정상 DP Configure ACK에서만 USB2 복구

**소스·빌드:** spinel_dp_config_ack / handle_vdm_rx · #39 실패 후 #40/#41 제한적 복구. [감사 근거 K4-16](K4-K6-CODE-AUDIT.md#k4-16).

아무 상태 응답으로 호스트를 켜지 않고 실제 보낸 요청에 해당하는 ACK와 역할·전원 조건을 확인한 뒤 원래 콜백을 호출한다. 소스 조각은 검증과 호출 순서이며 다른 하드웨어용 강제 역할 전환 절차가 아니다.

**출처·라이선스:** 보관 PD 코드 GPL-2.0-only, © The Linux Foundation 2016–2021.

**정확한 원본 unified hunk.** `drivers/usb/pd/policy_engine.c` · `spinel-dp-usb2.patch` · `@@ -1662,6 +1724,27 @@` · 원문 153–180행 · SHA-256 접두어 `bcd70a0440fb7a49`.

```diff
@@ -1662,6 +1724,27 @@
 	}
 
 }
+static bool spinel_dp_config_ack(struct usbpd *pd, struct rx_msg *rx_msg,
+				 u32 hdr, const struct usbpd_svid_handler *handler,
+				 ktime_t now)
+{
+	u32 tx = pd->spinel_dp_config;
+
+	if (!tx || rx_msg->sop != SOP_MSG || !handler || !handler->discovered ||
+	    VDM_HDR_SVID(hdr) != SPINEL_DP_SVID || !VDM_IS_SVDM(hdr) ||
+	    SVDM_HDR_VER(hdr) > 1 || SVDM_HDR_CMD(hdr) != SPINEL_DP_CONFIGURE ||
+	    SVDM_HDR_CMD_TYPE(hdr) != SVDM_CMD_TYPE_RESP_ACK ||
+	    !SVDM_HDR_OBJ_POS(hdr) ||
+	    SVDM_HDR_OBJ_POS(hdr) != SVDM_HDR_OBJ_POS(tx) ||
+	    PD_MSG_HDR_COUNT(rx_msg->hdr) != 1 ||
+	    ktime_before(now, pd->spinel_dp_config_tx) ||
+	    ktime_ms_delta(now, pd->spinel_dp_config_tx) > MAX_VDM_RESPONSE_TIME)
+		return false;
+
+	pd->spinel_dp_config = 0;
+	return spinel_dp_usb2_attached(pd);
+}
+
 static void handle_vdm_rx(struct usbpd *pd, struct rx_msg *rx_msg)
 {
 	int ret;
```

**정확한 원본 unified hunk.** `drivers/usb/pd/policy_engine.c` · `spinel-dp-usb2.patch` · `@@ -1715,7 +1798,15 @@` · 원문 181–196행 · SHA-256 접두어 `bcd70a0440fb7a49`.

```diff
@@ -1715,7 +1798,15 @@
 		start_src_ams(pd, false);
 
 	if (handler && handler->svdm_received) {
+		bool recover_usb2 = spinel_dp_config_ack(pd, rx_msg, vdm_hdr,
+						       handler, recvd_time);
+		bool two_lane = recover_usb2 && pd->spinel_dp_pins == DP_CONFIG_PIN_D;
+
+		pd->spinel_dp_usb2_four_lane_ack = recover_usb2 && !two_lane;
 		handler->svdm_received(handler, cmd, cmd_type, vdos, num_vdos);
+		pd->spinel_dp_usb2_four_lane_ack = false;
+		if (two_lane)
+			spinel_dp_usb2_start(pd);
 
 		/* handle any previously queued TX */
 		if (pd->vdm_tx && !pd->sm_queued)
```

**기존 검증:** 당시 PC 5건. #40/#41에서 일부 USB2·영상·충전은 기록, #40 충전기 후연결 이탈은 남음.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-16).

<a id="k4-17"></a>

## K4-17 · SDHC 복귀에서 실제 오류 반환

**소스·빌드:** sdhci_msm_runtime_resume · #42/#43 V4 실험·후속. [감사 근거 K4-17](K4-K6-CODE-AUDIT.md#k4-17).

기존 코드는 클럭 실패 뒤 성공값을 반환할 수 있었다. 아래는 오류를 반환하는 실제 변경문만이다. 클럭 실패일 때 후속 접근을 건너뛰는 hunk와 SDIO wake 해제는 기존 감사 항목을 참조한다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `drivers/mmc/host/sdhci-msm.c` · `sdhci-resume-error.patch` · `@@ -6287,9 +6288,10 @@` · 원문 28–29행 · SHA-256 접두어 `3e47666ff46e747d`.

```diff
-	return 0;
+	return ret;
```

**기존 검증:** PC 실제 분기 6건. #42/#43 실기에서 카드 접근 확인, 해당 클럭 오류 자체 미재현.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-17).

<a id="k4-18"></a>

## K4-18 · ROM·벤더 동반 보완/미해결

**소스·빌드:** HWC 외부 화면 등록 및 ROM 수집기 · #40 및 #46/#47 등 교차 조합. [감사 근거 K4-18](K4-K6-CODE-AUDIT.md#k4-18).

커널 원본과 별개의 구현이다. 외부 화면 등록, ROM 배터리 수집기, 센서 보완을 커널 소스 diff 및 출고 수에 이중 계수하지 않는다.

**공개 코드 없음:** 커널 코드 항목 아님. 벤더 ELF 원문과 보호·운영 관련 비교는 공개하지 않음.

**기존 검증:** 역사 로그에 관측된 증상별 결과만 기록. DRM·바이너리·운영 진단 원문 없음.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k4-18).

<a id="k5-01"></a>

## K5-01 · PPS 실제 전송 단위로 먼저 정규화

**소스·빌드:** policy_engine.c 요청 분기의 APDO 범위 검사 다음 · #50 KSU/#51 nonroot에서 도입 후 #58/#59 V5 계보. [감사 근거 K5-01](K4-K6-CODE-AUDIT.md#k5-01).

이전 원시값으로 계산한 요청 분기와 실제 RDO 단위가 다를 수 있었다. 기존 범위 검사 뒤 먼저 정규화한 값이 기존 보호 상한 분기에 들어간다. 새로 제한을 올리거나 제거하지 않는다.

**출처·라이선스:** 보관 PD 코드 GPL-2.0-only, © The Linux Foundation 2016–2021.

**GPL 원본 hunk 부분 발췌.** 아래는 전송 단위로 내림하는 원본 한 줄이며 hunk 전체가 아니다. `drivers/usb/pd/policy_engine.c` · `pps-rdo.patch` · `@@ -1028,6 +1028,8 @@` · 원본 diff 8행 · SHA-256 접두어 `63844c91c7bce07d`.

```diff
+		uv = uv / 20000 * 20000;
```

**기존 검증:** 호스트 유효 42,000,007건·거부 4건. 실제 PPS 전력과 재협상 주기는 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-01).

<a id="k5-02"></a>

## K5-02 · 정상 Fixed PDO 메시지 수준만 조정

**소스·빌드:** policy_engine.c의 Fixed PDO 정상 요청 로그 · #50/#51 별도 후보 및 최종 #58/#59. [감사 근거 K5-02](K4-K6-CODE-AUDIT.md#k5-02).

정상 선택이 오류처럼 기록되던 한 줄의 로그 등급만 바뀌었다. 아래는 정확한 변경문이며 오류·보호·협상은 유지했다.

**출처·라이선스:** 보관 PD 코드 GPL-2.0-only, © The Linux Foundation 2016–2021.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/usb/pd/policy_engine.c` · `fixed-pdo-debug.patch` · `@@ -1014,7 +1014,7 @@` · 원문 8–9행 · SHA-256 접두어 `91e3a270bebad099`.

```diff
+		usbpd_dbg(&pd->dev, "fix pdo requested_voltage:%d\n", pd->requested_voltage);
 	} else if (type == PD_SRC_PDO_TYPE_AUGMENTED) {
```

**기존 검증:** 최종 재빌드 PC, #59 부팅 확인. 충전 성능 변경 증거 아님.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-02).

<a id="k5-03"></a>

## K5-03 · ADC·MM8013 분석에서 새 패치 없음

**소스·빌드:** ADC 보정 속성과 전지 SOC 조회 · #50–#59 V5 조사. [감사 근거 K5-03](K4-K6-CODE-AUDIT.md#k5-03).

보존 원본에서 ADC 기준과 속성 미지원 경로를 구분했으나 임의 보정 속성이나 SOC 합성을 적용하지 않았다.

**공개 코드 없음:** 이 항목에서 새로 적용한 소스 차이가 없으므로 없음.

**기존 검증:** 기존 PC 정합과 순정 소스 대조만. 087 편입이나 기기 해결 아님.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-03).

<a id="k5-04"></a>

## K5-04 · #52 실험 표의 기기 적격성 체크

**소스·빌드:** tb371fc_gpu.h / tb_supported · #52 미배포. [감사 근거 K5-04](K4-K6-CODE-AUDIT.md#k5-04).

새 파일 중 실험 하드웨어와 순정 주파수 표가 일치하는지를 확인하는 프로젝트 GPL 함수만 싣는다. 높은 클럭을 적용하는 부분·사용 설정 절차는 발췌하지 않는다.

**출처·라이선스:** 보존 diff의 새 헤더 첫 줄 및 실제 파일 GPL-2.0-only.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu52.patch` · `@@ -0,0 +1,179 @@` · 원문 69–91행 · SHA-256 접두어 `7d19ed86a1131bf2`.

```diff
+static bool tb_supported(struct kgsl_device *device, struct gmu_device *gmu)
+{
+	static const u32 hz[] = { 0, 305000000, 400000000, 441600000,
+		490000000, 525000000, 587000000, 670000000 };
+	int i;
+
+	if (!adreno_is_a650(ADRENO_DEVICE(device)) ||
+	    GMU_VER_MAJOR(gmu->ver.hfi) < 2 ||
+	    device->pwrctrl.num_pwrlevels != ARRAY_SIZE(hz) ||
+	    gmu->num_gpupwrlevels != ARRAY_SIZE(hz))
+		return false;
+	for (i = 0; i < ARRAY_SIZE(hz); i++) {
+		u32 vote = gmu->rpmh_votes.gx_votes[i];
+
+		if (gmu->gpu_freqs[i] != hz[i] ||
+		    device->pwrctrl.pwrlevels[7-i].gpu_freq != hz[i] ||
+		    (i && (!ARC_VOTE_GET_VLVL(vote) ||
+		     ARC_VOTE_GET_VLVL(vote) <
+		     ARC_VOTE_GET_VLVL(gmu->rpmh_votes.gx_votes[i-1]))))
+			return false;
+	}
+	return true;
+}
```

**기존 검증:** 부하 재부팅 제보가 있어 성공·출시로 세지 않는다.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-04).

<a id="k5-05"></a>

## K5-05 · #53 고클럭 제거와 단계 정보 표시

**소스·빌드:** tb_valid / 상태 출력 gx_levels·mx_levels · #53 미배포. [감사 근거 K5-05](K4-K6-CODE-AUDIT.md#k5-05).

기존 실험은 최고값을 교체할 수 있었다. 실제 변경문은 순정 클럭만 받아들이고 단계 배열은 상한이 있는 루프로 표시한다. 단계 숫자는 실제 전압이 아니다.

**출처·라이선스:** 보관 프로젝트 GPU 헤더 GPL-2.0-only.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu53.patch` · `@@ -38,19 +38,13 @@` · 원문 46–48행 · SHA-256 접두어 `c265f0a180c41ffb`.

```diff
-	if (request[0] != 670 && request[1] != stock[1])
+	if (request[0] != 670)
 		return false;
```

**정확한 원본 unified hunk.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu53.patch` · `@@ -145,9 +140,16 @@` · 원문 59–76행 · SHA-256 접두어 `c265f0a180c41ffb`.

```diff
@@ -145,9 +140,16 @@
 		mhz = level ? gmu->gpu_freqs[7-level] / 1000000 : applied[0];
 	n = scnprintf(buf, PAGE_SIZE,
 		"supported=1 stock=" TB_FORMAT " requested=" TB_FORMAT
-		" applied=" TB_FORMAT " pending=%d hfi=%d current_mhz=%u resets=%d faults=%u\n",
+		" applied=" TB_FORMAT " pending=%d hfi=%d current_mhz=%u resets=%d faults=%u",
 		TB_ARGS(stock), TB_ARGS(req), TB_ARGS(applied), pending, on,
 		mhz, device->reset_counter, gmu->fault_count);
+	n += scnprintf(buf+n, PAGE_SIZE-n, " gx_levels=");
+	for (i = 0; i < gmu->tb_num_gx && i < MAX_GX_LEVELS; i++)
+		n += scnprintf(buf+n, PAGE_SIZE-n, "%s%u", i ? "," : "", gmu->tb_gx[i]);
+	n += scnprintf(buf+n, PAGE_SIZE-n, " mx_levels=");
+	for (i = 0; i < gmu->tb_num_mx && i < MAX_GX_LEVELS; i++)
+		n += scnprintf(buf+n, PAGE_SIZE-n, "%s%u", i ? "," : "", gmu->tb_mx[i]);
+	n += scnprintf(buf+n, PAGE_SIZE-n, "\n");
 out:
 	mutex_unlock(&device->mutex);
 	return n;
```

**기존 검증:** 64,064개 중 순정 클럭 64개 허용 및 배열/복귀 검사. V5 최종 공개와 분리.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-05).

<a id="k5-06"></a>

## K5-06 · #54 보드 프로필을 검증 인자에 연결

**소스·빌드:** tb_stock / tb_valid(gmu, request, stock) · #54 PC·081 실험, 미배포. [감사 근거 K5-06](K4-K6-CODE-AUDIT.md#k5-06).

요청 내용만 보던 호출을 기존 실제 GMU 정보까지 함께 검증하도록 바꿨다. 높은 클럭·전압 요청의 사용법은 제공하지 않는다.

**출처·라이선스:** 보관 프로젝트 GPU 헤더 GPL-2.0-only.

**정확한 원본 unified hunk.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu54.patch` · `@@ -101,7 +129,7 @@` · 원문 53–61행 · SHA-256 접두어 `66c22703dd605957`.

```diff
@@ -101,7 +129,7 @@
 	tb_stock(gmu, stock);
 	if (restore)
 		memcpy(request, stock, sizeof(request));
-	if (!tb_valid(request, stock)) {
+	if (!tb_valid(gmu, request, stock)) {
 		ret = -ERANGE;
 		goto out;
 	}
```

**기존 검증:** 당시 PC 512,512 조합 등, 장치에서는 높은 클럭 부하가 시작 전 실패.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-06).

<a id="k5-07"></a>

## K5-07 · #55 정책 상한 보존

**소스·빌드:** tb55_limit의 초기 순정/열 상한 적용부 · #55 최종 소스 후보, 중단/폐기 스냅숏 둘과 구분. [감사 근거 K5-07](K4-K6-CODE-AUDIT.md#k5-07).

9단계 레이아웃에서만 보완하며 순정 열/정책 상한을 같이 반영한다. 이 범위의 함수 앞부분만 인용한다. 다음 조건 및 HFI·DTB는 개별 입증 대상이다.

**출처·라이선스:** 보관 프로젝트 GPU 헤더 GPL-2.0-only.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu55.patch` · `@@ -107,6 +108,27 @@` · 원문 121–129행 · SHA-256 접두어 `3b3a9ee8391861e9`.

```diff
+unsigned int tb55_limit(struct kgsl_device *device, unsigned int level)
+{
+	struct kgsl_pwrctrl *pwr = &device->pwrctrl;
+	struct gmu_device *gmu;
+	unsigned int ceiling;
+
+	if (level || pwr->num_pwrlevels != 9)
+		return level;
+	ceiling = max_t(unsigned int, pwr->thermal_pwrlevel, pwr->max_pwrlevel);
```

**기존 검증:** 상한 모형과 별개 컴파일, 성공 실기·공개 불가.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-07).

<a id="k5-08"></a>

## K5-08 · #56 요청 상한과 초기 표를 분리

**소스·빌드:** tb56_limit 초기부 · #56 082 실험, 부팅 실패 후 원복. [감사 근거 K5-08](K4-K6-CODE-AUDIT.md#k5-08).

요청 측 코드에서 8단계와 상한을 확인한 정확한 함수 앞부분이다. 이는 초기 전송 전체를 순정으로 복구하지 못했으며, 요청 상한에 합격했다고 HFI 부팅도 성공하는 것은 아니다.

**출처·라이선스:** 보관 프로젝트 GPU 헤더 GPL-2.0-only.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu56.patch` · `@@ -107,6 +94,27 @@` · 원문 137–145행 · SHA-256 접두어 `6f0f02e36c5acacc`.

```diff
+unsigned int tb56_limit(struct kgsl_device *device, unsigned int level)
+{
+	struct kgsl_pwrctrl *pwr = &device->pwrctrl;
+	struct gmu_device *gmu;
+	unsigned int ceiling;
+
+	if (level || pwr->num_pwrlevels != 8 || pwr->pwrlevels[0].gpu_freq != 700000000)
+		return level;
+	ceiling = max_t(unsigned int, pwr->thermal_pwrlevel, pwr->max_pwrlevel);
```

**기존 검증:** 과거 기기 로그에서 OOB가 HFI timeout에 앞섰고 원복. 미배포.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-08).

<a id="k5-09"></a>

## K5-09 · #57 오류 있는 요청을 폐기

**소스·빌드:** tb_store / tb_prepare · #57 미배포, 초기 일부 개선/부하 실패. [감사 근거 K5-09](K4-K6-CODE-AUDIT.md#k5-09).

오류 이후 실험 요청을 허용하지 않고 부팅용 준비 단계에서 재설정·오류·프로필 검증 실패면 기존 요청을 제거하는 실제 변경이다. 준비 표의 실험 상단 설정이나 반복 사용 절차는 제외한다.

**출처·라이선스:** 보관 프로젝트 GPU 헤더 GPL-2.0-only.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu57.patch` · `@@ -129,12 +137,14 @@` · 원문 206–213행 · SHA-256 접두어 `6401041cfa085b76`.

```diff
 	tb_stock(gmu, stock);
 	if (restore)
 		memcpy(request, stock, sizeof(request));
-	if (!tb_valid(gmu, request, stock)) {
+	if (!tb_valid(gmu, request, stock) || (gmu->fault_count && request[1] == 384)) {
 		ret = -ERANGE;
 		goto out;
 	}
```

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/gpu/msm/tb371fc_gpu.h` · `gpu57.patch` · `@@ -185,30 +195,27 @@` · 원문 265–273행 · SHA-256 접두어 `6401041cfa085b76`.

```diff
+    struct kgsl_device *device = gmu->hfi.kgsldev;
+    u32 stock[8], *q = gmu->tb_request;
+
+    if (!tb_supported(device, gmu))
+        return;
+    tb_stock(gmu, stock);
+    if (device->state == KGSL_STATE_RESET || gmu->fault_count ||
+        !tb_valid(gmu, q, stock))
+        memset(q, 0, sizeof(gmu->tb_request));
```

**기존 검증:** 초기 OOB 재현 안 됨; 실제 고부하에서 재부팅. firmware 내부 원인은 미확정.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-09).

<a id="k5-10"></a>

## K5-10 · #58/#59 공개는 KOTA 패키지 경계

**소스·빌드:** KOTA 13 빌드 원장과 Fixed PDO Image · #58 nonroot / #59 KSU 공개, 083 ROM 미공개. [감사 근거 K5-10](K4-K6-CODE-AUDIT.md#k5-10).

K5-01/02의 커널 Image 계보를 패키징한 별도 근거다. GPU 시험이 새 커널 코드로 들어간 것이 아니므로 중복 코드를 만들지 않는다.

**공개 코드 없음:** 별도 런타임 코드 없음. 패키징·검증 내부 구현, 키 및 부팅 개인 기록은 제외.

**기존 검증:** 당시 ROM 시험 #59 부팅만. #58 실기·PPS 종단 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k5-10).

<a id="k6-01"></a>

## K6-01 · 정상 BH201 튜닝 trace 수준

**소스·빌드:** sdhci-bh201.c의 PrintMsg 매크로 · #60 nonroot/#61 KSU V6 미배포. [감사 근거 K6-01](K4-K6-CODE-AUDIT.md#k6-01).

정상 단계 trace만 debug로 이동한다. 기존 오류를 유지하는 DbgErr 가지들은 이 단순 매크로 변경문과 별도다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `drivers/mmc/host/sdhci-bh201.c` · `v6.patch` · `@@ -30,8 +30,9 @@` · 원문 9–10행 · SHA-256 접두어 `3ba98612b262ab73`.

```diff
-#define PrintMsg  pr_err
+#define PrintMsg  pr_debug
```

**기존 검증:** #61 101초 비교에서 일반 메시지 735→0, 실제 오류 4→4.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k6-01).

<a id="k6-02"></a>

## K6-02 · 저하 카운터가 0일 때 로그 생략

**소스·빌드:** sd.c의 host->degrade_count 진단 조건 · #60/#61 V6 미배포. [감사 근거 K6-02](K4-K6-CODE-AUDIT.md#k6-02).

프로젝트가 추가한 실제 조건 한 줄이다. 카운터 자체를 리셋·수정하거나 카드를 튜닝하는 변경은 아니며 기존 문자열·업체 문맥은 인용하지 않는다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `drivers/mmc/core/sd.c` · `v6.patch` · `@@ -1345,7 +1345,8 @@` · 원문 104행 · SHA-256 접두어 `3ba98612b262ab73`.

```diff
+	if (host->degrade_count)
```

**기존 검증:** #61 단기 카드 사용 기록만. 장기·핫플러그 및 #60 실기 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k6-02).

<a id="k6-03"></a>

## K6-03 · 유효하지 않은 JEITA 자료의 진단 종료

**소스·빌드:** lenovo-jeita.c에서 config_is_read 설정 뒤 sw_jeita_cfg_valid 분기 · #60/#61 V6 미배포. [감사 근거 K6-03](K4-K6-CODE-AUDIT.md#k6-03).

기존 유효성 판정이 실패한 경우 로그를 남기고 설정 덤프를 끝낸다. 유효한 보호 설정을 끄는 코드나 공장 임계값·기기별 우회 절차가 아니다. 원래 순정 보호의 복원으로도 판정하지 않았다.

**출처·라이선스:** 보관 `lenovo-jeita.c`의 GPL-2.0-only, © The Linux Foundation 2017–2019.

**정확한 원본 unified hunk.** `drivers/power/supply/qcom/lenovo-jeita.c` · `v6.patch` · `@@ -377,6 +377,10 @@` · 원문 111–121행 · SHA-256 접두어 `3ba98612b262ab73`.

```diff
@@ -377,6 +377,10 @@
 	}
 
 	chip->config_is_read = true;
+	if (!chip->sw_jeita_cfg_valid) {
+		pr_info("no valid battery profile, sw jeita stays inactive\n");
+		return;
+	}
 	for (i = 0; i < JEITA_STEP; i++)
 		pr_err("jeita-fcc-cfg: %ddecidegree ~ %ddecidegre, %duA\n",
 			chip->jeita_fcc_config->fcc_cfg[i].low_threshold,
```

**기존 검증:** PC diff 확인, OEM #1 원본을 비교한 기록은 별개. 실기 열 정책 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k6-03).

<a id="k6-04"></a>

## K6-04 · USB 공급자가 생긴 뒤 정상 속성 읽기

**소스·빌드:** lenovo-jeita.c의 POWER_SUPPLY_PROP_REAL_TYPE 조회 · #60/#61 V6 미배포. [감사 근거 K6-04](K4-K6-CODE-AUDIT.md#k6-04).

공급자 객체가 없으면 등록된 객체를 다시 찾아, 존재할 때만 읽는다. 정상 진단 로그를 debug로 내리되 협상·온도·전류 한도는 바꾸지 않는다.

**출처·라이선스:** 보관 JEITA 소스 GPL-2.0-only, © The Linux Foundation 2017–2019.

**정확한 GPL hunk 부분 발췌, 전체 hunk가 아님.** `drivers/power/supply/qcom/lenovo-jeita.c` · `v6.patch` · `@@ -534,8 +538,11 @@` · 원문 126–132행 · SHA-256 접두어 `3ba98612b262ab73`.

```diff
-	power_supply_get_property(chip->usb_psy, POWER_SUPPLY_PROP_REAL_TYPE, &pval);
-	pr_err("%s : POWER_SUPPLY_PROP_REAL_TYPE : %d\n", __FUNCTION__, pval.intval);
+	if (!chip->usb_psy)
+		chip->usb_psy = power_supply_get_by_name("usb");
+	if (chip->usb_psy)
+		power_supply_get_property(chip->usb_psy, POWER_SUPPLY_PROP_REAL_TYPE, &pval);
+	pr_debug("%s : POWER_SUPPLY_PROP_REAL_TYPE : %d\n", __FUNCTION__, pval.intval);
```

**기존 검증:** #61 짧은 관측에서 일반 로그 20→0 및 충전 중지/복귀. PPS/PD 장기간 미검증.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k6-04).

<a id="k6-05"></a>

## K6-05 · 제어 속성의 불필요한 전체쓰기 축소

**소스·빌드:** power_supply_sysfs.c의 CHARGE_DISABLE/BM_ENABLE/BM2_ENABLE 모드 반환 · #60/#61 V6 미배포. [감사 근거 K6-05](K4-K6-CODE-AUDIT.md#k6-05).

이전 전원 제어 모드에서 모든 대상의 쓰기를 제거하는 방어적 변경이다. 새 권한 부여·검증 해제 예시가 아니다. 실제 두 모드 반환문만 싣는다.

**보존 diff의 정확한 변경문만, 나머지 원본 문맥은 비인용.** `drivers/power/supply/power_supply_sysfs.c` · `v6.patch` · `@@ -549,7 +549,7 @@` · 원문 142–143행 · SHA-256 접두어 `3ba98612b262ab73`.

```diff
-				return 0666;
+				return 0664;
```

**기존 검증:** #61 권한 경고 3→0 및 정상 중지/복귀. 다른 앱·권한 조합과 #60 실기 미확인.

[코드 목차](#code-top) · [커널 감사 근거](K4-K6-CODE-AUDIT.md#k6-05).

## 발췌 대조 결과

- 감사 항목 33개 대응, 실제 코드가 있는 항목 29개, 코드 비인용·해당 없음 4개.
- 원본과 일치한 코드 블록 38개: 완전한 hunk 13, GPL hunk의 정확한 부분 9, 프로젝트 생성 추가부 6, 변경문만 8, 빌더 원문 2. 블록 수·수정 항목 수는 출시 커널 패치 수가 아니다.
- 전체 diff 원본에서 각 hunk의 변경 전·후 줄 수를 확인했다. 저장 뒤에는 Markdown 코드 블록의 본문을 같은 자료에서 읽은 줄 배열과 다시 비교한다.

라이선스 원문(해당 SPDX 원본에만 적용): [GNU GPL v2](../licenses/GPL-2.0.txt).
