package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

/** A signed map of observed boot images to display strings. Has no installation API. */
final class TestKernelCatalog {
    static final int MAX = KernelBundle.LIST_CAP;
    static final long LIFE = 30L * 24 * 3600;
    final long sequence, issued, expires;
    final Map<String,String> labels;
    final byte[] wire;
    private TestKernelCatalog(long seq, long start, long end, Map<String,String> names, byte[] signed) {
        sequence=seq; issued=start; expires=end; labels=Collections.unmodifiableMap(names); wire=signed;
    }
    static void require(boolean ok) throws IOException {
        if(!ok) throw new IOException("Invalid test display catalog");
    }
    static byte[] bounded(InputStream in, int max, long deadlineNanos) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[2048];
        for(;;){
            require(System.nanoTime()-deadlineNanos < 0);
            int n=in.read(b,0,Math.min(b.length,max+1-out.size()));
            require(System.nanoTime()-deadlineNanos < 0);
            if(n<0)return out.toByteArray();
            require(n>0 && n<=max-out.size());out.write(b,0,n);
        }
    }
    static RSAPublicKey key(byte[] der) throws Exception {
        require(der.length<=640);
        RSAPublicKey k=(RSAPublicKey)KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        require(Arrays.equals(der,k.getEncoded()) && k.getModulus().bitLength()==3072 &&
                k.getPublicExponent().equals(BigInteger.valueOf(65537)));
        return k;
    }
    private static long number(String s) throws IOException {
        require(s.matches("[1-9][0-9]{0,9}")); return Long.parseLong(s);
    }
    static TestKernelCatalog verify(byte[] data, RSAPublicKey pin) throws Exception {
        require(data.length>0 && data.length<=MAX && data[data.length-1]=='\n');
        for(byte b:data)require(b=='\t' || b=='\n' || (b>=32 && b<=126));
        String raw=new String(data,StandardCharsets.US_ASCII);
        String[] lines=raw.split("\n",-1);
        require(lines.length>=8 && lines.length<=200000 && lines[0].equals("TB371FC-TEST-DISPLAY/1") &&
                lines[1].equals("TB371FC") && lines[2].equals(ReleaseInfo.NAME));
        String sig=lines[lines.length-2];
        require(sig.startsWith("sig=") && sig.length()==516);
        byte[] signature=Base64.getDecoder().decode(sig.substring(4));
        require(signature.length==384 && sig.substring(4).equals(Base64.getEncoder().encodeToString(signature)));
        Signature verifier=Signature.getInstance("SHA256withRSA");
        verifier.initVerify(pin); verifier.update(data,0,data.length-sig.length()-1);
        require(verifier.verify(signature));
        long seq=number(lines[3]), start=number(lines[4]), end=number(lines[5]);
        require(seq<=2147483647L && end>start && end-start<=LIFE);
        Map<String,String> result=new LinkedHashMap<>();
        String last="";
        for(int i=6;i<lines.length-2;i++){
            String row=lines[i];
            require(row.length()>=66 && row.length()<=113 && row.charAt(64)=='\t');
            String digest=row.substring(0,64), label=row.substring(65);
            require(digest.matches("[a-f0-9]{64}") && last.compareTo(digest)<0 &&
                    label.matches("[A-Za-z0-9][A-Za-z0-9._+ -]{0,47}"));
            result.put(digest,label);last=digest;
        }
        return new TestKernelCatalog(seq,start,end,result,data.clone());
    }
    static TestKernelCatalog accept(TestKernelCatalog previous, TestKernelCatalog candidate,long now) throws IOException {
        require(now>=candidate.issued && now<candidate.expires);
        require(previous==null || candidate.sequence>previous.sequence ||
                (previous.sequence==candidate.sequence && Arrays.equals(previous.wire,candidate.wire)));
        return candidate;
    }
    String lookup(String localEvidence) {
        // Only a root-authenticated service reply for the active boot can enter this API.
        final String prefix=ReleaseInfo.TEST_PREFIX;
        return localEvidence!=null && localEvidence.startsWith(prefix)
            ? labels.get(localEvidence.substring(prefix.length())) : null;
    }
}
