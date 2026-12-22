package com.idm.fotaagent.enabler.ui.userinit;

import android.system.Os;
import android.system.StructUtsname;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local settings text only. An observed release/build is not an image identity. */
final class KernelDisplayOnly {
    private KernelDisplayOnly() {}

    static String unknownTitle(Locale locale) {
        return QaLocale.text(locale, "미등록 또는 미확인 커널", "Unregistered or unverified kernel",
            "未登録または未確認のカーネル", "未注册或未经验证的内核", "未註冊或未驗證的核心",
            "Nhân chưa đăng ký hoặc chưa xác minh", "Незарегистрированное или непроверенное ядро");
    }

    private static final Pattern RELEASE = Pattern.compile("[0-9]+(?:\\.[0-9]+){1,3}(?:[-.+_][A-Za-z0-9._+-]*)?");
    private static final Pattern BUILD = Pattern.compile("^#[0-9]{1,9}(?=\\s|$)");

    static String format(String release, String version) {
        String r = release != null && release.length() <= 64 && RELEASE.matcher(release).matches() ? release : "";
        String b = "";
        if (version != null && version.length() <= 256) {
            Matcher m = BUILD.matcher(version);
            if (m.find()) b = m.group();
        }
        return r.isEmpty() ? b : b.isEmpty() ? r : r + " " + b;
    }

    static String observed() {
        try {
            StructUtsname u = Os.uname();
            return u == null ? "" : format(u.release, u.version);
        } catch (RuntimeException unavailable) {
            return "";
        }
    }
}
