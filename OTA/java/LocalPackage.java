package com.idm.fotaagent.enabler.ui.userinit;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.json.JSONObject;

/**
 * A ROM package the user copied into the OTA folder. The archive comment carries a signature
 * by the key that signs this app. Shared storage supplies bytes only: the signature supplies
 * the identity, and installation still needs the same confirmation, service and boot checks.
 */
final class LocalPackage {
    static final String TAG="TB371FC-OTA-V1 ";
    static final String DOMAIN="TB371FC-OTA-PACKAGE-V1\n";
    private static final int SIGNATURE=344,COMMENT=TAG.length()+SIGNATURE,TAIL=22+COMMENT;
    private static final long LIMIT=2147483647L;
    // The package verification key is omitted from the public source.
    private static final String KEY="";
    private LocalPackage(){}

    static PublicKey key()throws Exception{
        if(KEY.isEmpty())throw new IOException("NOT_CONFIGURED");
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(KEY)));
    }
    private static boolean plain(File file){
        return Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS)&&file.length()>TAIL&&file.length()<=LIMIT;
    }
    /** Cheap look at the end of the file. Null when there is no complete signature comment. */
    static String signature(File file){
        if(!plain(file))return null;
        byte[] tail=new byte[TAIL];
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            in.seek(in.length()-TAIL);in.readFully(tail);
        }catch(IOException unreadable){return null;}
        if(tail[0]!='P'||tail[1]!='K'||tail[2]!=5||tail[3]!=6||((tail[20]&255)|(tail[21]&255)<<8)!=COMMENT)return null;
        String comment=new String(tail,22,COMMENT,StandardCharsets.US_ASCII);
        return comment.startsWith(TAG)&&comment.substring(TAG.length()).matches("[A-Za-z0-9+/]{342}==")?comment.substring(TAG.length()):null;
    }
    static RollbackCatalog.Pin pinned(File file){
        if(plain(file))for(RollbackCatalog.Pin p:RollbackCatalog.RELEASES)if(p.size==file.length())return p;
        return null;
    }
    /** True when a full check is worthwhile. */
    static boolean candidate(File file){
        String name=file.getName().toLowerCase(Locale.ROOT);
        return !name.startsWith(".")&&name.endsWith(".zip")&&(signature(file)!=null||pinned(file)!=null);
    }
    /** Newest first. */
    static java.util.List<File> all(File dir){
        java.util.List<File> found=new java.util.ArrayList<>();
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files)if(candidate(f))found.add(f);
        found.sort((a,b)->Long.compare(b.lastModified(),a.lastModified()));
        return found;
    }
    static boolean stray(File dir){
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files)if(f.getName().toLowerCase(Locale.ROOT).endsWith(".zip")&&!candidate(f))return true;
        return false;
    }
    /** The release row of a package that is signed by us or is a pinned official release. Throws otherwise. */
    static JSONObject inspect(File file,PublicKey key)throws Exception{
        if(!plain(file))throw new IOException("Not a package");
        long size=file.length(),signed=size-COMMENT-2,count=0;
        MessageDigest whole=MessageDigest.getInstance("SHA-256"),body=MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[128*1024];
        try(InputStream in=Files.newInputStream(file.toPath(),LinkOption.NOFOLLOW_LINKS)){
            for(int n;(n=in.read(buffer))!=-1;count+=n){
                whole.update(buffer,0,n);
                if(count<signed)body.update(buffer,0,(int)Math.min(n,signed-count));
            }
        }
        if(count!=size||file.length()!=size)throw new IOException("Package changed");
        String sha=hex(whole.digest());
        RollbackCatalog.Pin pin=pinned(file);
        if(pin!=null&&pin.hash.equals(sha))
            return new JSONObject().put("version_code",pin.code).put("version_name",pin.name).put("file_name",pin.file)
                .put("size_bytes",size).put("sha256",sha)
                .put("download_url",GithubOrigins.otaReleaseAsset(pin.code,pin.file));
        String proof=signature(file);
        if(proof==null)throw new Unsigned();
        Signature verifier=Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update((DOMAIN+hex(body.digest())+"\n").getBytes(StandardCharsets.US_ASCII));
        if(!verifier.verify(Base64.getDecoder().decode(proof)))throw new Unsigned();
        JSONObject meta;
        try(ZipFile zip=new ZipFile(file)){
            PatchMeta patch=PatchMeta.read(zip);
            if(patch!=null)return new JSONObject().put("patch_id",patch.id).put("version_name",patch.title+" "+patch.version)
                .put("base_min",patch.min).put("base_max",patch.max).put("file_name",patch.file()).put("size_bytes",size).put("sha256",sha);
            ZipEntry entry=zip.getEntry("ota_meta.json");
            if(entry==null||entry.getSize()<2||entry.getSize()>4096||zip.getEntry("system/bin/x810-ota-apply")==null)
                throw new IOException("Not a full package");
            byte[] raw=new byte[(int)entry.getSize()];
            try(java.io.DataInputStream in=new java.io.DataInputStream(zip.getInputStream(entry))){in.readFully(raw);}
            meta=new JSONObject(new String(raw,StandardCharsets.UTF_8));
        }
        int code=meta.getInt("version_code");
        String name=meta.getString("version_name");
        if(code<=0||code>999999999||!name.matches("R[0-9]{1,3}([.][0-9]{1,3}){0,3}"))throw new IOException("Package identity");
        return new JSONObject().put("version_code",code).put("version_name",name)
            .put("file_name","TB371FC_OneUI9.0_"+name+"_v"+code+"_OTA.zip").put("size_bytes",size).put("sha256",sha)
            .put("release_date",meta.optString("applied_at","-"));
    }
    /**
     * The complete package for a forced reinstall that is already on the tablet: the one kept after the last
     * update, or one copied into the OTA folder. Never an older release. Null when there is none.
     */
    static JSONObject stageKept(File dir,int installed,PublicKey key)throws Exception{
        // A fresh, verified copy wins ties. Version order still takes precedence.
        java.util.List<File> files=all(dir);
        files.addAll(all(new File(dir,"applied")));
        File best=null;JSONObject row=null;
        for(File file:files){
            RollbackCatalog.Pin pin=pinned(file);
            if(pin!=null&&pin.code<installed)continue;
            try{
                JSONObject found=inspect(file,key);
                if(found.has("patch_id")||found.getInt("version_code")<installed)continue;
                if(row==null||found.getInt("version_code")>row.getInt("version_code")){best=file;row=found;}
            }catch(Exception damaged){/* The next one may be good. */}
        }
        if(best==null)return null;
        checkReserved(dir,row);
        if(!dir.equals(best.getParentFile())){
            // The kept file stays where it is until the reinstall has succeeded.
            File part=new File(dir,row.getString("file_name")+".part");
            if(dir.getUsableSpace()<best.length()+(64L<<20))throw new IOException("No space left for the kept package");
            try{Files.copy(best.toPath(),part.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            catch(IOException failed){Files.deleteIfExists(part.toPath());throw failed;}
            best=part;
        }
        stage(dir,best,row);
        return row;
    }
    /** A copied package must not displace an already staged selection. */
    static void checkReserved(File dir,JSONObject row)throws Exception{
        File reserved=RomQueue.ready(dir,row.getString("file_name"));
        if(!Files.notExists(reserved.toPath(),LinkOption.NOFOLLOW_LINKS))
            RomQueue.checkRestore(dir,reserved,row.getString("sha256"),row.getLong("size_bytes"));
    }
    static final class Unsigned extends IOException { Unsigned(){super("Package signature");} }
    static final class Unfit extends IOException { Unfit(){super("Patch is for another release");} }
    static boolean fits(JSONObject row,int installed){
        return !row.has("patch_id")||installed>=row.optInt("base_min",Integer.MAX_VALUE)&&installed<=row.optInt("base_max",0);
    }
    /** A patch keeps the installed version number. */
    static JSONObject fit(JSONObject row,int installed)throws Exception{
        if(!fits(row,installed))throw new Unfit();
        return row.has("patch_id")?row.put("version_code",installed):row;
    }
    /** Give the verified bytes their official name and move them out of the boot scanner's sight. */
    static File stage(File dir,File file,JSONObject row)throws Exception{
        String name=row.getString("file_name");
        File ready=RomQueue.ready(dir,name),part=new File(dir,name+".part");
        if(!dir.equals(file.getParentFile())||!plain(file))throw new IOException("Package location");
        if(!file.equals(part)){
            Files.deleteIfExists(part.toPath());
            Files.move(file.toPath(),part.toPath());
        }
        try{ready=RomQueue.stage(dir,part,name,row.getString("sha256"),row.getLong("size_bytes"));}
        catch(Exception failed){
            // Leave the user's file where it was.
            if(part.exists()&&!file.exists())Files.move(part.toPath(),file.toPath());
            throw failed;
        }
        Files.deleteIfExists(part.toPath()); // An identical copy was already staged.
        return ready;
    }
    private static String hex(byte[] b){
        StringBuilder s=new StringBuilder(64);
        for(byte x:b)s.append(Character.forDigit(x>>4&15,16)).append(Character.forDigit(x&15,16));
        return s.toString();
    }
}
