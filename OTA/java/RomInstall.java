package com.idm.fotaagent.enabler.ui.userinit;

import java.io.File;

/** The only transition from a downloaded ROM to the init scanner's queue. */
final class RomInstall {
    interface Restart { void request() throws Exception; }
    private RomInstall(){}
    static void verify(File dir,File file,String sha,long size,org.json.JSONObject saved)throws Exception{
        String name=saved.getString("file_name");
        if(!sha.equalsIgnoreCase(saved.getString("sha256"))||size!=saved.getLong("size_bytes")||size<=0)
            throw new java.io.IOException("Release mismatch");
        if(file.equals(new File(dir,name)))file=RomQueue.importMatching(dir,name,sha,size);
        if(!RomQueue.ready(dir,name).equals(file))throw new java.io.IOException("Missing ROM");
        RomQueue.checkRestore(dir,file,sha,size);
    }
}
