package com.idm.fotaagent.enabler.ui.userinit;



/**
 * R14 supplemental files delivered via assets/tb084/files and staged by overlay84/scan.sh.
 * Checked locally without network access; permission denials are never treated as matches.
 */
final class R14SupplementalCatalog {


    static final class Entry {
        final String id;
        final String path;
        final String wantSha;
        final String bakedSha;

        Entry(String id, String path, String wantSha, String bakedSha) {
            this.id = id;
            this.path = path;
            this.wantSha = wantSha;
            this.bakedSha = bakedSha;
        }
    }

    // Small files first so background home-screen checks short-circuit quickly on stale files.
    // The measured supplemental file catalog is omitted from the public source.
    static final Entry[] ENTRIES = {};

    static boolean needsExtraRestart(){
        if(!OtaPatchCatalogDevice.target())return false;
        OtaVersionIdentity current=OtaLocalVersion.read();
        if(!ReleaseInfo.matches(current.code,current.name)||!OtaPatchCatalogDevice.hasVerifiedLocalR14())return false;
        return "yes".equals(OtaPatchCatalogDevice.installerRead("verify-restart-v1"));
    }
}
