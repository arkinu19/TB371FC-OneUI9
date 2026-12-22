package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class BugReportRelay {
    private static final String PREFS = "tb371fc_report_relay_v1";
    private static final Set<String> ACTIVE = new HashSet<>();
    private static final SecureRandom RANDOM = new SecureRandom();

    static final class Pending {
        final SharedPreferences store;
        final String key, kind, ticket, request, capability;
        Pending(SharedPreferences store, String key, String kind, String ticket, String request, String capability) {
            this.store=store; this.key=key; this.kind=kind; this.ticket=ticket;
            this.request=request; this.capability=capability;
        }
        void finish() throws IOException {
            if (!store.edit().putString("ticket/"+ticket,capability).remove(key)
                    .remove("drafttime/"+key.substring("draft/".length())).commit())
                throw new IOException("Could not save report receipt locally");
        }
        void close() { synchronized (BugReportRelay.class) { ACTIVE.remove(key); } }
    }

    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    private static String hex(byte[] bytes) {
        StringBuilder out=new StringBuilder(bytes.length*2);
        for (byte b:bytes) out.append(Character.forDigit((b>>4)&15,16)).append(Character.forDigit(b&15,16));
        return out.toString();
    }
    private static String random(int n) { byte[] b=new byte[n]; RANDOM.nextBytes(b); return hex(b); }
    private static String value(String s, int max, boolean multiline) {
        if (s==null) return "";
        StringBuilder out=new StringBuilder();
        for (int i=0;i<s.length() && out.length()<max;) {
            int cp=s.codePointAt(i);
            if (cp>=32 || multiline && (cp=='\n' || cp=='\t')) {
                if (out.length()+Character.charCount(cp)>max) break;
                if (cp>=0xd800 && cp<=0xdfff) out.append('\uFFFD'); else out.appendCodePoint(cp);
            }
            i+=Character.charCount(cp);
        }
        return out.toString();
    }
    static URL endpoint(Context context) throws IOException {
        return RelayTransport.endpoint("",false);
    }
    static boolean hasCapability(Context ctx,String ticket){
        return ticket!=null && ticket.matches("[0-9]{6}-[A-Z0-9]{4}") &&
                ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString("ticket/"+ticket,"").matches("[a-f0-9]{64}");
    }
    static synchronized Pending begin(Context ctx, String kind, String existing, String... form) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        digest.update(bytes(kind+":"+existing+":"));
        for (String field:form) {
            byte[] value=bytes(field==null ? "" : field);
            digest.update(bytes(value.length+":"));
            digest.update(value);
        }
        String key="draft/"+hex(digest.digest());
        if (!ACTIVE.add(key)) throw new IOException("Report already being sent");
        try {
            SharedPreferences sp=ctx.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
            String cached=sp.getString(key,"");
            String[] f=cached.split(":",-1);
            if (f.length!=3 || !f[0].matches("[0-9]{6}-[A-Z0-9]{4}") || !f[1].matches("[a-f0-9]{32}")
                    || !f[2].matches("[a-f0-9]{64}")) {
                String ticket="new".equals(kind) ? BugReplyManager.generateTicketId() : existing;
                String op=random(16);
                String cap=sp.getString("ticket/"+ticket,"");
                if (!cap.matches("[a-f0-9]{64}")) cap=random(32);
                f=new String[]{ticket,op,cap};
                SharedPreferences.Editor edit=sp.edit();
                // Bound pending state without deleting a currently in-flight report.
                long cutoff=System.currentTimeMillis()-30L*24L*60L*60L*1000L;
                for (String k:sp.getAll().keySet()) if (k.startsWith("drafttime/")) {
                    String pending="draft/"+k.substring("drafttime/".length());
                    if (!ACTIVE.contains(pending) && sp.getLong(k,0)<cutoff) edit.remove(k).remove(pending);
                }
                edit.putLong("drafttime/"+key.substring("draft/".length()),System.currentTimeMillis());
                if (!edit.putString(key,ticket+":"+op+":"+cap).commit())
                    throw new IOException("Could not save report request locally");
            }
            return new Pending(sp,key,kind,f[0],f[1],f[2]);
        } catch (Exception error) {
            ACTIVE.remove(key);
            throw error;
        }
    }
    static void upload(URL endpoint, Pending pending, String category, String name, String version, String text,
                       String fcmToken, List<File> files) throws Exception {
        upload(endpoint, pending, category, name, version, text, fcmToken, "", "", files);
    }
    static void upload(URL endpoint, Pending pending, String category, String name, String version, String text,
                       String fcmToken, String kernel, String userId, List<File> files) throws Exception {
        upload(endpoint,pending,category,name,version,text,fcmToken,kernel,userId,files,null);
    }
    static void upload(URL endpoint, Pending pending, String category, String name, String version, String text,
                       String fcmToken, String kernel, String userId, List<File> files,ChatFileUpload attachment) throws Exception {
        JSONObject report=new JSONObject();
        report.put("ticket_id",pending.ticket);
        report.put("request_id",pending.request);
        report.put("kind",pending.kind);
        report.put("capability",pending.capability);
        report.put("category",value(category,80,false));
        report.put("author",value(name,80,false));
        report.put("version",value(version,160,false));
        report.put("body",value(text,1300,true));
        report.put("fcm_token", fcmToken!=null && fcmToken.matches("[A-Za-z0-9_:\\-]{1,512}") ? fcmToken : "");
        if (kernel != null && !kernel.isEmpty()) report.put("kernel", value(kernel, 120, false));
        if (userId != null && !userId.isEmpty()) report.put("user_id", value(userId, 32, false));
        if(attachment!=null){
            attachment.send(endpoint,pending);
            report.put("file_sha256",attachment.sha256);
        }
        RelayTransport.send(endpoint,false,report.toString(),pending.ticket,pending.request,files,attachment!=null);
    }
}
