package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Compact only exact repeat vendor-key errors in the diagnostic ZIP.
 * Preserve original bytes outside matched lines, including long/binary records. */
final class CaptureLog {
    private static final Pattern KEY = Pattern.compile(
        "[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2}\\.[0-9]{3} +[0-9]+ +[0-9]+ E SemCapture(Result|Request): UnsupportedOperationException - Capture(Result|Request)\\.Key\\(samsung\\.android\\.[a-zA-Z0-9_.]+\\) is not supported - [^\\r\\n]+\\r?\\n");
    private static final class Sample {
        int n;
        String last;
    }
    static void copy(InputStream input, OutputStream out) throws IOException {
        Map<String,Sample> seen=new LinkedHashMap<>();
        byte[] buf=new byte[32768], line=new byte[2048];
        int n=0;
        boolean longLine=false;
        for(int size;(size=input.read(buf))!=-1;){
            for(int i=0;i<size;i++){
                byte b=buf[i];
                line[n++]=b;
                if(b!='\n' && n<line.length)continue;
                boolean keep=true;
                if(!longLine && b=='\n' && n>100){
                    String s=new String(line,0,n,StandardCharsets.ISO_8859_1);
                    if(s.contains(" E SemCapture") && KEY.matcher(s).matches()){
                        String key=s.substring(18);
                        Sample sample=seen.get(key);
                        if(sample==null && seen.size()<768){
                            sample=new Sample();
                            seen.put(key,sample);
                        }
                        if(sample!=null){
                            sample.last=s.substring(0,18);
                            keep=++sample.n<=3;
                        }
                    }
                }
                if(keep)out.write(line,0,n);
                longLine=b!='\n';
                n=0;
            }
        }
        if(n!=0)out.write(line,0,n);
        for(Map.Entry<String,Sample> e:seen.entrySet()){
            Sample sample=e.getValue();
            if(sample.n>3)out.write(("\n# Camera repeats omitted="+(sample.n-3)+" last="+sample.last+e.getKey()).getBytes(StandardCharsets.ISO_8859_1));
        }
    }
}
