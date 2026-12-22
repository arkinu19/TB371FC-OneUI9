package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** UI preflight only. The privileged service independently checks the same
 * boot trust and retains final authority over every write. */
final class KernelLockGate {
    enum State { LOCKED, UNLOCKED, UNVERIFIED }

    static State evaluate(String flash,String verified,String verity,String vbmeta){
        return State.valueOf(BootPolicy.evaluate(flash,verified,verity,vbmeta).name());
    }
    static State read(){
        return evaluate(property("ro.boot.flash.locked"),property("ro.boot.verifiedbootstate"),
                property("ro.boot.veritymode"),property("ro.boot.vbmeta.device_state"));
    }
    static void requireInstall()throws IOException{
        State state=read();
        if(state==State.UNVERIFIED)throw new IOException("BOOT_UNVERIFIED");
    }
    private static String property(String key){
        Process p=null;
        try{
            p=new ProcessBuilder("/system/bin/getprop",key).redirectErrorStream(true).start();
            if(!p.waitFor(1,TimeUnit.SECONDS)||p.exitValue()!=0)return null;
            try(InputStream stream=p.getInputStream()){
                byte[] buffer=new byte[33];int i=0;
                for(int n;i<buffer.length&&(n=stream.read())!=-1;i++)buffer[i]=(byte)n;
                if(i==0||i>=buffer.length||buffer[i-1]!='\n')return null;
                String value=new String(buffer,0,i-1,StandardCharsets.US_ASCII);
                return value.matches("[a-z0-9]*")?value:null;
            }
        }catch(InterruptedException e){Thread.currentThread().interrupt();return null;}
        catch(IOException|SecurityException e){return null;}
        finally{if(p!=null)p.destroy();}
    }
}
