package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

/** Old v26 replaces current_version.json. Its successful package records survive that replacement.
 * This is a UI hint only. No package, install path or permission comes from the history file. */
final class FirstUpgrade {
    // Operational value omitted from the public source.
    private static final String BASE_RECORD="";
    static final String SEEN="r93_to_r10_guide_seen";
    private static final Pattern APPLIED=Pattern.compile(
        "^\\[[0-9: -]+\\] OTA 적용 준비 완료: ([^/\\\\]{1,250}\\.zip) \\(총 오버레이 파일 [1-9][0-9]*개\\)$");
    private static final Pattern FROM=Pattern.compile("(?i)^TB371FC[_. -].*R9[._]3(?:[_. -].*)?\\.zip$");
    private static final Pattern TO=Pattern.compile("(?i)^TB371FC[_. -].*R10(?:[_. -].*)?\\.zip$");
    static boolean transition(String current,String previous,String last,boolean base93){
        if(current==null||!current.matches("(?i)^R10(?:[. _-].*)?$")||last==null)return false;
        if(!TO.matcher(last).matches())return false;
        if(FROM.matcher(last).matches()&&last.toLowerCase(java.util.Locale.ROOT).contains("to_r10"))return true;
        return previous==null?base93:FROM.matcher(previous).matches()&&!TO.matcher(previous).matches();
    }
    static boolean detect(String current,File dir){
        try{
            File f=new File(dir,"ota_result.txt");

            String prior=null,last=null;
            if(f.isFile())try(RandomAccessFile raf=new RandomAccessFile(f,"r")){
                int count=(int)Math.min(raf.length(),1024*1024);
                raf.seek(raf.length()-count);
                byte[] tail=new byte[count];raf.readFully(tail);
                for(String line:new String(tail,StandardCharsets.UTF_8).split("\\r?\\n")){
                    Matcher m=APPLIED.matcher(line);
                    if(m.matches()){prior=last;last=m.group(1);}
                }
            }
            // Some installations rotate the text log but retain the original OTA archives.
            if(last==null||prior==null){
                File[] entries=new File(dir,"applied").listFiles((parent,name)->name.endsWith(".zip"));
                if(entries!=null&&entries.length>0&&entries.length<=512){
                    java.util.Arrays.sort(entries,java.util.Comparator.comparingLong(File::lastModified).reversed());
                    if(last==null)last=entries[0].getName();
                    if(last.equals(entries[0].getName())&&entries.length>1&&entries[0].lastModified()>entries[1].lastModified())
                        prior=entries[1].getName();
                }
            }
            boolean base93=false;
            File base=new File(BASE_RECORD);
            if(prior==null&&!BASE_RECORD.isEmpty()&&base.isFile()&&base.length()<4096){
                try(FileInputStream in=new FileInputStream(base)){
                    String json=new String(in.readAllBytes(),StandardCharsets.UTF_8);
                    base93=json.matches("(?s).*\"version_name\"\\s*:\\s*\"R9\\.3\".*");
                }
            }
            return transition(current,prior,last,base93);
        }catch(Exception e){return false;}
    }
}
