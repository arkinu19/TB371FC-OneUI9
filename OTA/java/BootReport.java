package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Read only the service's redacted boot event report after explicit consent. */
final class BootReport {
    static final String CONSENT="직전 부팅 이벤트 요약을 이 문의에 첨부";
    private static final String HEADER="BOOTREPORT/1\n";
    private static final int MAX_TEXT=24000;
    private static final Pattern EVENT=Pattern.compile("[0-9]{1,12} [a-z_]{1,32}( [a-zA-Z0-9_.,=-]{1,100})?");

    static byte[] read(){
        // The privileged service exchange is omitted from the public source.
        return null;
    }
    static byte[] parse(String reply){
            if(!reply.startsWith(HEADER)||reply.length()>HEADER.length()+MAX_TEXT)return null;
            String body=reply.substring(HEADER.length());
            if(!body.endsWith("\n"))return null;
            String[] events=body.substring(0,body.length()-1).split("\n",-1);
            for(String event:events){
                if(!EVENT.matcher(event).matches())return null;
            }
            return reply.getBytes(StandardCharsets.US_ASCII);
    }

    static void writeEntry(ZipOutputStream zip,byte[] report)throws IOException{
        zip.putNextEntry(new ZipEntry("previous-boot-events.txt"));
        zip.write(report);
        zip.closeEntry();
    }
}
