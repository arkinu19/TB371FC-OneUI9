package com.idm.fotaagent.enabler.ui.userinit;

import java.net.URI;
import java.util.regex.Pattern;

/** Product releases are never members of the legacy file-overlay queue. */
final class ProductSystemOtaPolicy {
    static final String KIND = "product-system-v1";
    static final String TRANSPORT = "recovery-ab-signed-v1";
    static final String RECOVERY_TYPE = "AB";
    // Build identities, the approved baseline and the release origin are omitted from the public source.
    private static final int MIN_BASELINE = Integer.MAX_VALUE;
    static final String RECOVERY_SOURCE = "";
    static final String RECOVERY_INCREMENTAL = "";
    static final String MODEL = "TB371FC";
    static final String BOARD = "spinel";
    static final String USER_DATA = "preserve";
    private static final String ORIGIN = "";
    private static final Pattern FP = Pattern.compile("[A-Za-z0-9._:/-]{15,240}");
    private static final Pattern APK_LEAF = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,137}\\.zip");
    private static final Pattern TAG = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,100}");
    private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");

    private ProductSystemOtaPolicy() {}

    static boolean legacy(boolean hasExplicitKind) { return !hasExplicitKind; }

    static boolean recoveryProfile(String kind,String type,String device,String source,String target,String revision) {
        return !RECOVERY_SOURCE.isEmpty() && !RECOVERY_INCREMENTAL.isEmpty() && TRANSPORT.equals(kind) && RECOVERY_TYPE.equals(type) && MODEL.equals(device)
            && RECOVERY_SOURCE.equals(source) && RECOVERY_INCREMENTAL.equals(revision)
            && target!=null && FP.matcher(target).matches() && !target.equals(source);
    }

    static boolean admitted(String kind,String transport,String model,String preservation,
                            String source,String target,int baseVersion,int version,String leaf,String url,
                            long length,String hash,String device,String board,String running,
                            int authorizedVersion) {
        if (!KIND.equals(kind) || !TRANSPORT.equals(transport) || !USER_DATA.equals(preservation)
                || !MODEL.equals(model) || !MODEL.equals(device) || !BOARD.equals(board)
                || authorizedVersion < MIN_BASELINE || baseVersion != authorizedVersion
                || version <= authorizedVersion || !FP.matcher(source).matches()
                || !FP.matcher(target).matches() || !source.equals(running) || target.equals(source)
                || !APK_LEAF.matcher(leaf).matches() || leaf.contains("..")
                || length <= 0 || length > 2147483648L || !SHA.matcher(hash).matches()) return false;
        try {
            if (ORIGIN.isEmpty() || !url.startsWith(ORIGIN)) return false;
            URI u = new URI(url);
            if (!"https".equals(u.getScheme()) || !"github.com".equals(u.getHost())
                || u.getPort()!=-1 || u.getRawUserInfo()!=null || u.getRawQuery()!=null
                || u.getRawFragment()!=null) return false;
            String tail=url.substring(ORIGIN.length());
            int cut=tail.indexOf('/');
            return cut>0 && TAG.matcher(tail.substring(0,cut)).matches()
                && !tail.substring(0,cut).contains("..") && tail.substring(cut+1).equals(leaf);
        } catch(Exception bad) { return false; }
    }
}
