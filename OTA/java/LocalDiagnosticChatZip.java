package com.idm.fotaagent.enabler.ui.userinit;
import java.io.*;

final class LocalDiagnosticChatZip {
    static final int DIAG_MAX=8*1024*1024;
    static final class Limit extends IOException {}
    static final class Attachment {
        private final byte[] zip;
        final String digest;
        Attachment(byte[] bytes,String digest){
            if(bytes==null||bytes.length<4||bytes.length>DIAG_MAX||bytes[0]!='P'||bytes[1]!='K')
                throw new IllegalArgumentException("Invalid diagnostic archive");
            zip=bytes.clone();this.digest=digest;
        }
    }
    static boolean useStandardLogs(boolean requested,Attachment diagnostic){
        return requested&&diagnostic==null;
    }
    static File compose(File cache,Attachment reviewed,File existing)throws IOException {
        // Defense in depth: typed diagnostics must never carry an original or pen ZIP.
        if(existing!=null)throw new Limit();
        File file=File.createTempFile("diagnostic-reviewed-",".zip",cache);
        boolean ok=false;
        try {
            try(OutputStream disk=new FileOutputStream(file)){disk.write(reviewed.zip);}
            ok=true;return file;
        } finally {if(!ok)file.delete();}
    }
}
