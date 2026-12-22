package com.idm.fotaagent.enabler.ui.userinit;

final class KernelPushPolicy {
    static final String TYPE = "kernel_update", ROM = "R11";
    private KernelPushPolicy() {}

    static int revision(String type, String rom, String raw, boolean mixed) {
        if (mixed || !TYPE.equals(type) || (!ROM.equals(rom) && !ReleaseInfo.NAME.equals(rom) && !ReleaseInfo.MAJOR.equals(rom))
                || raw == null || raw.length() > 9 || !raw.matches("[1-9][0-9]*")) return 0;
        return Integer.parseInt(raw);
    }

    static boolean supports(int versionCode, String versionName) {
        if (ReleaseInfo.matches(versionCode,versionName)) return true;
        return versionCode >= 28 && versionName != null && versionName.length() <= 20
                && versionName.matches("R11(?:\\.[0-9]{1,3}){0,2}");
    }

    static boolean novel(int revision, int last) {
        return revision > 0 && revision > last;
    }
}

