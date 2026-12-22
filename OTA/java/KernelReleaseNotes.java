package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import java.io.*;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Presentation only: never supplies a URL, digest, compatibility rule or installer argument. */
final class KernelReleaseNotes {

    private static final int LIMIT=96*1024;
    private static final Set<String> LOCALES=Set.of("ko","en","ja","zh-CN","zh-TW","vi","ru");
    private static final Set<String> VARIANTS=Set.of("stock","nonroot","ksu","ksunext");
    static final KernelReleaseNotes EMPTY=new KernelReleaseNotes(Collections.emptyMap(),Collections.emptyList());

    final Map<String,Map<String,String>> descriptions;
    final List<Release> entries;
    private static volatile KernelReleaseNotes visible;
    static void prime(Context c){
        if(visible==null)visible=load(c,false);
    }
    static boolean lz4Series(String series){
        if(series==null||!series.matches("v[1-9][0-9]{0,4}([.][0-9]{1,4}){0,2}"))return false;
        int dot=series.indexOf('.');
        return Integer.parseInt(series.substring(1,dot<0?series.length():dot))>=4;
    }

    static boolean lz4Eligible(KernelBundle.Image image,String running){
        return image!=null && !"revoked".equals(image.status) && image.matchesVersion(running)
            && ("ksunext".equals(image.variant)||"nonroot".equals(image.variant))
            && lz4Series(displaySeries(image.variant,image.build));
    }

    static String displaySeries(String variant,int build){
        // Public OTA generations 2–4 and the v4 validation/rebuild pairs.
        if("nonroot".equals(variant)){
            switch(build){
                case 18:return "v1";
                case 21:return "v2";
                case 27:return "v3";
                case 47:case 49:return "v4";
            }
        }
        if("ksunext".equals(variant)){
            switch(build){
                case 17:return "v1";
                case 22:return "v2";
                case 26:return "v3";
                case 46:case 48:return "v4";
            }
        }
        KernelReleaseNotes notes=visible;
        if(notes!=null)for(Release r:notes.entries){
            if(!Integer.valueOf(build).equals(r.builds.get(variant)))continue;
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:^| )[vV]([1-9][0-9]{0,4}(?:[.][0-9]{1,4}){0,2})$").matcher(r.title(Locale.ENGLISH));
            if(m.find())return "v"+m.group(1);
            break;
        }
        return "";
    }

    private KernelReleaseNotes(Map<String,Map<String,String>> descriptions,List<Release> entries){
        this.descriptions=Collections.unmodifiableMap(descriptions);
        this.entries=Collections.unmodifiableList(entries);
    }

    static final class Release {
        final String id;
        final Instant published;
        final Map<String,String> title, notes;
        final Map<String,Integer> builds;
        Release(String id, Instant published, Map<String,String> title, Map<String,String> notes,
                Map<String,Integer> builds){
            this.id=id;this.published=published;this.title=title;this.notes=notes;
            this.builds=Collections.unmodifiableMap(builds);
        }
        String title(Locale locale){return local(title,locale);}
        String notes(Locale locale){return local(notes,locale);}
    }

    String description(String variant,Locale locale){return local(descriptions.get(variant),locale);}

    Release forProfile(KernelBundle.Profile item){
        String v=item.targetVersion;
        if(v==null||!v.matches("#[1-9][0-9]{0,5} SMP PREEMPT .*"))return null;
        int n=Integer.parseInt(v.substring(1,v.indexOf(' ')));
        for(Release release:entries) if(Integer.valueOf(n).equals(release.builds.get(item.variant)))return release;
        return null;
    }

    private static String local(Map<String,String> values,Locale locale){
        if(values==null)return "";
        String key=locale.getLanguage();
        if("zh".equals(key))key="TW".equals(locale.getCountry())||"HK".equals(locale.getCountry())||
            "Hant".equals(locale.getScript())?"zh-TW":"zh-CN";
        return values.containsKey(key)?values.get(key):values.get("en");
    }

    private static void need(boolean ok)throws IOException{if(!ok)throw new IOException("kernel notes");}
    private static void keys(JSONObject o,Set<String> expected,boolean exact)throws IOException{
        if(exact)need(o.length()==expected.size());
        for(Iterator<String> i=o.keys();i.hasNext();)need(expected.contains(i.next()));
    }
    private static String plain(Object value,int max,boolean multi)throws IOException{
        need(value instanceof String);
        String s=(String)value;
        need(s.length()<=max&&!s.trim().isEmpty());
        for(int i=0;i<s.length();){
            int cp=s.codePointAt(i);i+=Character.charCount(cp);
            int type=Character.getType(cp);
            need((multi&&cp=='\n')||(type!=Character.CONTROL&&type!=Character.FORMAT&&type!=Character.SURROGATE));
        }
        // Never interpret this display text as markup or a link.
        return s.trim();
    }
    private static Map<String,String> locales(JSONObject o,int max,boolean multi)throws Exception{
        keys(o,LOCALES,false);need(o.has("en"));
        Map<String,String> result=new HashMap<>();
        for(Iterator<String> i=o.keys();i.hasNext();){String id=i.next();result.put(id,plain(o.get(id),max,multi));}
        return Collections.unmodifiableMap(result);
    }

    static KernelReleaseNotes parse(byte[] bytes)throws Exception{
        need(bytes.length>0&&bytes.length<=LIMIT);
        String doc=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        JSONTokener tok=new JSONTokener(doc);
        Object value=tok.nextValue();need(value instanceof JSONObject&&tok.nextClean()==0);
        JSONObject o=(JSONObject)value;
        keys(o,Set.of("schema","rom","descriptions","releases"),true);
        need("tb371fc.kernel-release-notes.v1".equals(o.get("schema"))&&"R10".equals(o.get("rom")));
        JSONObject desc=o.getJSONObject("descriptions");keys(desc,VARIANTS,false);
        Map<String,Map<String,String>> descriptions=new HashMap<>();
        for(Iterator<String> i=desc.keys();i.hasNext();){
            String key=i.next();descriptions.put(key,locales(desc.getJSONObject(key),160,false));
        }
        JSONArray rows=o.getJSONArray("releases");need(rows.length()<=80);
        Set<String> seen=new HashSet<>();
        List<Release> releases=new ArrayList<>();
        for(int n=0;n<rows.length();n++){
            JSONObject row=rows.getJSONObject(n);
            keys(row,Set.of("id","published_at","title","notes","builds"),true);
            String id=plain(row.get("id"),48,false);
            need(id.matches("[a-z0-9][a-z0-9-]{0,47}")&&seen.add(id));
            String date=plain(row.get("published_at"),20,false);
            need(date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z"));
            Instant instant=Instant.parse(date);
            JSONObject b=row.getJSONObject("builds");keys(b,VARIANTS,false);need(b.length()>0);
            Map<String,Integer> builds=new HashMap<>();
            for(Iterator<String> i=b.keys();i.hasNext();){
                String key=i.next();Object v=b.get(key);
                need(v instanceof Integer && (Integer)v>0 && (Integer)v<=999999);
                builds.put(key,(Integer)v);
            }
            releases.add(new Release(id,instant,locales(row.getJSONObject("title"),144,false),
                locales(row.getJSONObject("notes"),1800,true),builds));
        }
        releases.sort(Comparator.<Release,Instant>comparing(x->x.published).reversed().thenComparing(x->x.id));
        return new KernelReleaseNotes(descriptions,releases);
    }

    private static byte[] read(InputStream stream)throws IOException{
        try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){need(n>0&&n<=LIMIT-out.size());out.write(buf,0,n);}
            return out.toByteArray();
        }
    }
    static KernelReleaseNotes load(Context c,boolean refresh){
        File cache=new File(c.getNoBackupFilesDir(),"kernel-notes-display-r10.json");
        KernelReleaseNotes bundled;
        bundled=EMPTY;
        if(cache.isFile())try{
            KernelReleaseNotes cached=parse(read(new FileInputStream(cache)));
            if(!cached.entries.isEmpty()&&(bundled.entries.isEmpty()||!cached.entries.get(0).published.isBefore(bundled.entries.get(0).published)))bundled=cached;
        }catch(Exception invalid){/* ignore invalid cached labels */}
        if(refresh){
            HttpsURLConnection h=null;
            try{
                h=(HttpsURLConnection)new URL(KernelIndex.NOTES).openConnection();
                h.setInstanceFollowRedirects(false);h.setUseCaches(false);
                h.setConnectTimeout(3300);h.setReadTimeout(3700);h.setRequestProperty("Accept-Encoding","identity");
                if(h.getResponseCode()==200){
                    byte[] bytes=read(h.getInputStream());
                    KernelReleaseNotes notes=parse(bytes);
                    if(!bundled.entries.isEmpty()&&(notes.entries.isEmpty()||notes.entries.get(0).published.isBefore(bundled.entries.get(0).published)))return bundled;
                    try{
                        File tmp=File.createTempFile("kernel-notes",".tmp",c.getNoBackupFilesDir());
                        try{
                            try(FileOutputStream out=new FileOutputStream(tmp)){
                                out.write(bytes);out.getFD().sync();
                            }
                            android.system.Os.rename(tmp.getPath(),cache.getPath());
                        }finally{tmp.delete();}
                    }catch(Exception noCache){/* displaying valid fresh notes does not depend on disk */}
                    visible=notes;return notes;
                }
            }catch(Exception unavailable){/* same trusted built-in display fallback */}finally{if(h!=null)h.disconnect();}
        }
        return bundled;
    }
}
