package com.idm.fotaagent.enabler.ui.userinit;

/** Transport-independent parts of authenticated local Binder set and readback. */
final class SmartViewTimeoutProtocol {
    static final int UNAVAILABLE=-1;
    static final int STALE=-2;
    static final int UNVERIFIED=-3;
    static final int VERSION=1;
    interface Peer {
        int version() throws Exception;
        int read() throws Exception;
        int write(int value) throws Exception;
    }
    private SmartViewTimeoutProtocol(){}
    static boolean valid(int seconds) { return seconds==0 || (seconds>=6 && seconds<=30); }
    static int checkedRead(Peer peer) {
        try {
            if(peer==null || peer.version()!=VERSION)return UNAVAILABLE;
            int result=peer.read();
            return valid(result)?result:UNAVAILABLE;
        }catch(Exception | LinkageError failure){return UNAVAILABLE;}
    }
    static int setAndVerify(Peer peer,int expected,int value){
        if(!valid(expected)||!valid(value))return UNVERIFIED;
        int current=checkedRead(peer);
        if(current==UNAVAILABLE)return UNAVAILABLE;
        if(current!=expected)return STALE;
        if(value==current)return current;
        try {
            if(peer.write(value)!=value)return UNVERIFIED;
            // Same registered Binder identity and protocol, with independent readback.
            return checkedRead(peer)==value ? value : UNVERIFIED;
        }catch(Exception | LinkageError failure){return UNVERIFIED;}
    }
}
