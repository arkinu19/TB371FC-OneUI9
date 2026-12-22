package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Strict allowlist parser and state store for on-demand diagnostic requests in developer replies. */
final class DiagRequestHelper {
    static final String STATUS_APPROVED = "approved";
    static final String STATUS_DECLINED = "declined";
    private static final String PREFS = "tb371fc_diag_req_state";

    private static final Set<String> PRESETS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "wqdb_battery", "dolby_audio", "usb_mtp", "zram_mem", "face_hal", "full_r91"
    )));

    private static final Set<String> ALLOWED_DUMPSYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "battery", "batterystats", "audio", "media.audio_flinger", "usb",
            "face", "bluetooth_manager", "input", "wallpaper", "window",
            "activity", "power", "display", "meminfo"
    )));

    private static final Pattern TAG_RE = Pattern.compile("[A-Za-z0-9._-]{1,40}");
    private static final Pattern MARKER_RE = Pattern.compile(
            "(?:^|\\n)\\[\\[TB371FC_DIAG_REQ:v1:([^\\[\\]\\n:]+(?::[^\\[\\]\\n]+)?):(req_[0-9a-f]{8})\\]\\]\\s*$");

    static final class ParsedRequest {
        final String cleanText;
        final String spec;
        final String reqId;

        ParsedRequest(String cleanText, String spec, String reqId) {
            this.cleanText = cleanText;
            this.spec = spec;
            this.reqId = reqId;
        }
    }

    private DiagRequestHelper() {}


    static boolean isValidSpec(String spec) {
        if (spec == null) return false;
        String s = spec.trim();
        if (s.isEmpty() || s.length() > 200) return false;
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) return false;
        }
        if (PRESETS.contains(s)) return true;
        if (s.startsWith("logcat:")) {
            String rest = s.substring("logcat:".length());
            if (rest.isEmpty()) return false;
            String[] tags = rest.split(",", -1);
            if (tags.length < 1 || tags.length > 8) return false;
            for (String t : tags) {
                if (t.startsWith("-") || !TAG_RE.matcher(t).matches()) return false;
            }
            return true;
        }
        if (s.startsWith("dumpsys:")) {
            return ALLOWED_DUMPSYS.contains(s.substring("dumpsys:".length()));
        }
        return false;
    }

    static ParsedRequest parse(String devReplyText) {
        if (devReplyText == null || devReplyText.isEmpty()) return null;
        Matcher m = MARKER_RE.matcher(devReplyText);
        if (!m.find()) return null;
        String spec = m.group(1).trim();
        if (!isValidSpec(spec)) return null;
        String clean = devReplyText.substring(0, m.start()).trim();
        return new ParsedRequest(clean, spec, m.group(2));
    }

    static String describe(Locale locale, String spec) {
        if (!isValidSpec(spec)) return "";
        String request = spec.trim();
        int colon = request.indexOf(':');
        String kind = colon < 0 ? request : request.substring(0, colon);
        String label = QaLocale.get(locale, "diag_" + kind);
        return colon < 0 ? label : label + " (" + request.substring(colon + 1) + ")";
    }

    static String getStatus(Context ctx, String reqId) {
        if (ctx == null || reqId == null || reqId.isEmpty()) return "";
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getString(reqId, "");
    }

    static void setStatus(Context ctx, String reqId, String status) {
        if (ctx == null || reqId == null || reqId.isEmpty() || status == null) return;
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(reqId, status).commit();
    }
}
