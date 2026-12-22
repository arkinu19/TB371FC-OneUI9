package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.util.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.nio.charset.StandardCharsets;
import static com.idm.fotaagent.enabler.ui.userinit.OtaPatchCatalogCore.*;

/** RC key is pinned in the signed app. Only trust the loader and app together after verification. */
final class R11Pins {
    // Operational value omitted from the public source.
    private static final String PUBLIC="";
    static String verify(byte[] file)throws Exception {
        int n=file.length;
        if(n<500||n>2097152||file[n-1]!='\n')throw new SignatureException();
        int i=n-2;
        while(i>=0&&file[i]!='\n'&&n-i<600)i--;
        if(i<1||file[i]!='\n')throw new SignatureException();
        String line=new String(file,i+1,n-i-2,StandardCharsets.US_ASCII);
        if(!line.matches(java.util.regex.Pattern.quote(ReleaseInfo.MARKER)+"[a-f0-9]{64} [a-f0-9]{64} [A-Za-z0-9+/]{342}=="))throw new SignatureException();
        String[] fields=line.split(" ");
        Signature verifier=Signature.getInstance("SHA256withRSA");
        verifier.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC))));
        verifier.update(line.substring(0,line.lastIndexOf(' ')).getBytes(StandardCharsets.US_ASCII));
        byte[] sig=Base64.getDecoder().decode(fields[4]);
        if(!verifier.verify(sig)||!fields[4].equals(Base64.getEncoder().encodeToString(sig))||
           !fields[3].equals(sha(Arrays.copyOf(file,i+1))))throw new SignatureException();
        return fields[2];
    }
    static OtaPatchCatalogCore catalog(byte[] loader)throws Exception {
        EnumMap<Part,String> h=new EnumMap<>(Part.class);
        h.put(Part.OTA_SYSTEM_APK,verify(loader));
        h.put(Part.OTA_APPLY,sha(loader));
        // The approved per-file digests are omitted, so the completeness check below always rejects.
        if(h.size()!=Part.values().length)throw new SignatureException();
        return new OtaPatchCatalogCore(ReleaseInfo.CODE,ReleaseInfo.NAME,"",h);
    }
}
