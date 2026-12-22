package com.idm.fotaagent.enabler.ui.userinit;

/** Numeric identity and monotonic updates; name is display only. */
final class R11ReleaseDecision {
    private R11ReleaseDecision() {}
    static boolean blocksTarget(int installed,int target) {
        return installed<=0 || target<=0 || target<installed;
    }
    static boolean agreed(int protectedCode, int visibleCode, int backingCode, int renderedCode) {
        return protectedCode>0 && protectedCode==visibleCode &&
                protectedCode==backingCode && protectedCode==renderedCode;
    }
}
