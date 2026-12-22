package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.cert.CertificateFactory;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.HashSet;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONObject;

/** Use the already-authorized Fota package and verify against existing Recovery trust. */
final class DirectProductRecoveryPolicy {
    // Recovery trust data, build identities and approval identifiers are omitted from the public source.
    private static final String APPROVAL_FORMAT="",LEGACY_SHA="";
    private static final String RECOVERY_SHA="";
    static final String RECOVERY_DEVICE="TB371FC";
    static final String RECOVERY_SOURCE="";
    static final String RECOVERY_INCREMENTAL="";
    private static final String RECOVERY_PUBLIC_ARCHIVE="";
    private static final String[] TEXT={"install_kind","transport","model","source_fingerprint",
       "target_fingerprint","file_name","download_url","sha256","user_data","recovery_source_fingerprint",
       "recovery_target_fingerprint","recovery_source_incremental","pre_device","recovery_ota_type"};
    private static final Set<String> FIELDS=new HashSet<>(Arrays.asList(TEXT));
    static {
        FIELDS.add("protocol"); FIELDS.add("source_version_code"); FIELDS.add("version_code"); FIELDS.add("size_bytes");
    }
    static class Rule {
        final String url, source, target, hash;
        final long length;
        final int baseline, version;
        final Bundle reviewed;
        Rule(ProductSystemOta.Release release, Bundle request) {
            url=release.url; source=release.source; target=release.target; hash=release.sha;
            length=release.size; baseline=release.baseVersion; version=release.version;
            reviewed=new Bundle(request);
        }
    }
    static class SignedRecovery {
        final String device, source, target, incremental;
        SignedRecovery(String d,String s,String t,String i) { device=d; source=s; target=t; incremental=i; }
    }

    static void check(boolean ok,String reason) throws IOException {
        if(!ok) throw new IOException(reason);
    }
    static String hex(byte[] bytes) {
        char[] h="0123456789abcdef".toCharArray(), out=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){out[i*2]=h[(bytes[i]&255)>>>4];out[i*2+1]=h[bytes[i]&15];}
        return new String(out);
    }
    static String sha(byte[] bytes) throws Exception { return hex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    static byte[] bounded(InputStream in, int limit) throws IOException {
        byte[] b=new byte[4096]; int n;
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        while((n=in.read(b))!=-1){check(n>0 && out.size()+n<=limit,"data limit");out.write(b,0,n);}
        return out.toByteArray();
    }
    static Map<String,String> props(InputStream in) throws IOException {
        Map<String,String> r=new LinkedHashMap<>();
        for(String line:new String(bounded(in,65536),StandardCharsets.US_ASCII).split("\n")){
            if(line.isEmpty()||line.startsWith("#"))continue;
            int k=line.indexOf('=');
            check(k>0 && r.put(line.substring(0,k),line.substring(k+1))==null,"metadata duplicate");
        }
        return r;
    }
    private static byte[] anchor() throws Exception {
        check(!RECOVERY_SHA.isEmpty() && !RECOVERY_PUBLIC_ARCHIVE.isEmpty(),"Recovery trust not configured");
        byte[] bytes=Base64.getDecoder().decode(RECOVERY_PUBLIC_ARCHIVE);
        check(RECOVERY_SHA.equals(sha(bytes)),"current Recovery trust pin");
        return bytes;
    }
    static File trustFile(File cache) throws Exception {
        File url=File.createTempFile("product-recovery-public-",".zip",cache);
        try (FileOutputStream out=new FileOutputStream(url)) {
            out.write(anchor());
        } catch (Exception e) {
            url.delete();
            throw e;
        }
        return url;
    }
    static Rule require(Context c, Bundle request) throws Exception {
        ProductSystemOta.requireRecovery(c);
        check(request!=null && request.keySet().equals(FIELDS) && request.getInt("protocol")==1,"product review schema");
        JSONObject row=new JSONObject();
        for(String n:TEXT){
            String value=request.getString(n);
            check(value!=null && !value.isEmpty() && value.length()<=400 && value.matches("[ -~]+"),"release field");
            row.put(n,value);
        }
        int baseline=request.getInt("source_version_code");
        int authority=R11OtaAuthority.productSourceVersion(baseline);
        row.put("source_version_code",baseline);
        row.put("version_code",request.getInt("version_code"));
        row.put("size_bytes",request.getLong("size_bytes"));
        ProductSystemOta.Release release=new ProductSystemOta.Release(row);
        check(authority==baseline && release.permits(ProductSystemOta.device(),authority),"current device/approved source release changed");
        return new Rule(release,request);
    }

    static PublicKey recoveryAnchorKey() throws Exception {
        try(ZipInputStream trust=new ZipInputStream(new ByteArrayInputStream(anchor()))){
            ZipEntry entry=trust.getNextEntry();
            check(entry!=null && "releasekey.x509.pem".equals(entry.getName()) && !entry.isDirectory(),
                  "invalid Recovery certificate entry");
            byte[] certificate=bounded(trust,8192);
            check(certificate.length>0 && trust.getNextEntry()==null,"unexpected Recovery certificate set");
            return CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(certificate)).getPublicKey();
        }
    }

    static SignedRecovery authenticateApproval(Rule r, byte[] approval, byte[] signature) throws Exception {
        check(approval.length>0 && approval.length<=16384 && signature.length>0 &&
              signature.length<=2048,"exact OEM signing input");
        PublicKey key=recoveryAnchorKey();
        check(key instanceof RSAPublicKey && ((RSAPublicKey)key).getModulus().bitLength()>=2048 &&
              signature.length==(((RSAPublicKey)key).getModulus().bitLength()+7)/8,"Recovery signer profile");
        java.security.Signature v=java.security.Signature.getInstance("SHA256withRSA");
        v.initVerify(key);v.update(approval);
        check(v.verify(signature),"unapproved product release signature");
        JSONObject p=new JSONObject(new String(approval,StandardCharsets.US_ASCII));
        for(String n:TEXT) check(r.reviewed.getString(n).equals(p.getString(n)),"signed approval differs from review");
        check(APPROVAL_FORMAT.equals(p.getString("format")) &&
            LEGACY_SHA.equals(p.getString("legacy_sha256")) &&
            RECOVERY_DEVICE.equals(p.getString("pre_device")) &&
            RECOVERY_SOURCE.equals(p.getString("recovery_source_fingerprint")) &&
            RECOVERY_INCREMENTAL.equals(p.getString("recovery_source_incremental")) &&
            "AB".equals(p.getString("recovery_ota_type")) && r.baseline==p.getInt("source_version_code") &&
            r.version==p.getInt("version_code") && r.length==p.getLong("size_bytes") &&
            "existing-protection-preserved".equals(p.getString("avb_state")) &&
            p.getBoolean("oem_verifies_system_transition"),"OEM transition policy");
        org.json.JSONArray parts=p.getJSONArray("partition_scope");
        check((parts.length()==1||parts.length()==2) && "system".equals(parts.getString(0)) &&
            (parts.length()==1||"vbmeta_system".equals(parts.getString(1))),"not a system-only product update");
        JSONObject before=p.getJSONObject("rollback_before"),after=p.getJSONObject("rollback_after");
        check(0<before.length() && before.length()==after.length(),"rollback locations");
        java.util.Iterator<String> slots=before.keys();
        while(slots.hasNext()){
            String slot=slots.next();
            check(slot.matches("(?:0|[1-9][0-9]?)") && Integer.parseInt(slot)<32 &&
                before.getLong(slot)>=0 && after.getLong(slot)>=before.getLong(slot),"rollback decreased");
        }
        String target=p.getString("recovery_target_fingerprint");
        check(target.matches("[A-Za-z0-9._:/-]{15,240}") && !RECOVERY_SOURCE.equals(target),"Recovery target fingerprint");
        return new SignedRecovery(RECOVERY_DEVICE,RECOVERY_SOURCE,target,RECOVERY_INCREMENTAL);
    }
}

