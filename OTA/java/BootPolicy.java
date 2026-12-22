package com.idm.fotaagent.enabler.ui.userinit;

/** Boot properties are a prerequisite. Signed profile and actual partition checks follow independently. */
final class BootPolicy {
    enum State { LOCKED, UNLOCKED, UNVERIFIED }
    interface Props { String get(String name) throws Exception; }
    static State read(Props props) throws Exception {
        return evaluate(props.get("ro.boot.flash.locked"),props.get("ro.boot.verifiedbootstate"),
                        props.get("ro.boot.veritymode"),props.get("ro.boot.vbmeta.device_state"));
    }
    static State evaluate(String flash,String color,String verity,String device){
        if("enforcing".equals(verity)){
            if("1".equals(flash)&&"green".equals(color)&&"locked".equals(device))return State.LOCKED;
            if("0".equals(flash)&&"orange".equals(color)&&"unlocked".equals(device))return State.UNLOCKED;
        }
        return State.UNVERIFIED;
    }
    static boolean supported(Props props) throws Exception {return read(props)!=State.UNVERIFIED;}
}
