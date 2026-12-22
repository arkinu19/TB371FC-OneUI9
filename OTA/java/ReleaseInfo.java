package com.idm.fotaagent.enabler.ui.userinit;
// Generated from release.json and verified payloads by release_build.py.
final class ReleaseInfo {
    static final int CODE=33;
    static final String NAME="R12.1", MAJOR="R12";
    static final String LABEL=NAME+" v"+CODE;
    static final String MARKER="# TB371FC-"+NAME+"-v"+CODE+" ";
    static final String TEST_PREFIX="TEST-DISPLAY/1 TB371FC "+NAME+" ";
    // Payload size and digests are omitted from the public source.
    static final int SERVICES_SIZE=0;
    static final String SERVICES_SHA="";
    static final String FRAMEWORK_SHA="";
    static final String WFD_SHA="";
    static final String TOUCH_SHA="";
    static final String PEN_SHA="";
    static boolean matches(int code,String name){return CODE==code&&NAME.equals(name);}
}
