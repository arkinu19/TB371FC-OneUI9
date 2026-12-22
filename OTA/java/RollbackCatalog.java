package com.idm.fotaagent.enabler.ui.userinit;

/** Reviewed official archives. */
final class RollbackCatalog {
    static final class Pin {
        final int code;
        final String name,file,hash;
        final long size;
        Pin(int code,String name,String file,long size,String hash){
            this.code=code;this.name=name;this.file=file;this.size=size;this.hash=hash;
        }
    }
    static final Pin[] RELEASES={
        // The approved release list is omitted. With no entries, no restore is permitted.
    };
    static boolean known(int code,String name){
        for(Pin p:RELEASES)if(p.code==code)return p.name.equals(name);
        return false;
    }
    static boolean matches(int installed,int base,int target,String name,String file,long size,String hash){
        if(base<=0||installed<=target||target<base)return false;
        for(Pin p:RELEASES)
            if(p.code==target)return p.name.equals(name)&&p.file.equals(file)&&p.size==size&&p.hash.equalsIgnoreCase(hash);
        return false;
    }
}
