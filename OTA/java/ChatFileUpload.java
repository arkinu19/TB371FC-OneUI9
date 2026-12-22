package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.ContentResolver;
import android.net.Uri;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;

/** The selected attachment is separate from the report's image and logs. */
final class ChatFileUpload implements AutoCloseable {
    static final int MAX_BYTES=64*1024*1024, PART_BYTES=7*1024*1024;
    static final class Limit extends IOException {}
    final String name,sha256;
    final int size;
    private final File staged;

    private ChatFileUpload(File path,String name,byte[] digest,int size){
        staged=path;
        this.name=name;
        this.size=size;
        StringBuilder hex=new StringBuilder(64);
        for(byte b:digest)hex.append(Character.forDigit((b>>4)&15,16)).append(Character.forDigit(b&15,16));
        sha256=hex.toString();
    }
    static ChatFileUpload stage(Context ctx,Uri uri)throws Exception{
        if(uri==null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
            throw new IOException("Content URI required");
        String name=ChatFileBundle.name(ctx,uri);
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        File path=File.createTempFile("chat-send-", ".part",ctx.getCacheDir());
        boolean complete=false;
        try{
            int size=0;
            try(InputStream in=ctx.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(path)){
                if(in==null)throw new IOException("Attachment unavailable");
                byte[] buffer=new byte[65536];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(n==0)throw new IOException("Attachment read stalled");
                    if(n>MAX_BYTES-size)throw new Limit();
                    out.write(buffer,0,n);
                    hash.update(buffer,0,n);
                    size+=n;
                }
            }
            if(size==0)throw new Limit();
            ChatFileUpload file=new ChatFileUpload(path,name,hash.digest(),size);
            complete=true;
            return file;
        }finally{if(!complete)path.delete();}
    }
    @Override public void close(){staged.delete();}

    void send(URL endpoint,BugReportRelay.Pending pending)throws Exception{
        if(!"followup".equals(pending.kind)||!pending.ticket.matches("[0-9]{6}-[A-Z0-9]{4}")
                || !pending.request.matches("[0-9a-f]{32}")||!pending.capability.matches("[0-9a-f]{64}")
                || !pending.capability.equals(pending.store.getString("ticket/"+pending.ticket,"")))
            throw new RelayTransport.Status(403);
        URL target=RelayTransport.endpoint(endpoint.toExternalForm(),false);
        byte[] buffer=new byte[65536];
        try(InputStream in=new FileInputStream(staged)){
            for(int offset=0,index=0;offset<size;offset+=PART_BYTES,index++){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                JSONObject meta=new JSONObject();
                meta.put("ticket_id",pending.ticket);
                meta.put("capability",pending.capability);
                meta.put("request_id",pending.request);
                meta.put("name",name);
                meta.put("size",size);
                meta.put("sha256",sha256);
                meta.put("index",index);
                byte[] json=meta.toString().getBytes(StandardCharsets.UTF_8);
                int length=Math.min(PART_BYTES,size-offset);
                HttpURLConnection conn=(HttpURLConnection)target.openConnection();
                try{
                    conn.setInstanceFollowRedirects(false);
                    conn.setUseCaches(false);
                    conn.setRequestMethod("POST");
                    conn.setDoOutput(true);
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(60000);
                    conn.setFixedLengthStreamingMode(4+json.length+length);
                    conn.setRequestProperty("User-Agent","TB371FC-OneUI9-ReportRelay/1");
                    conn.setRequestProperty("Accept","application/json");
                    conn.setRequestProperty("Content-Type","application/octet-stream");
                    conn.setRequestProperty("X-TB371FC-Files","part");
                    try(DataOutputStream out=new DataOutputStream(conn.getOutputStream())){
                        out.writeInt(json.length);
                        out.write(json);
                        for(int left=length;left>0;){
                            int n=in.read(buffer,0,Math.min(left,buffer.length));
                            if(n<=0)throw new EOFException();
                            out.write(buffer,0,n);
                            left-=n;
                        }
                    }
                    int code=conn.getResponseCode();
                    if(code!=200)throw new RelayTransport.Status(code);
                    String mime=conn.getContentType();
                    if(mime==null||!"application/json".equalsIgnoreCase(mime.split(";",2)[0].trim()))
                        throw new IOException("Expected file receipt");
                    ByteArrayOutputStream receipt=new ByteArrayOutputStream();
                    try(InputStream reply=conn.getInputStream()){
                        for(int n;(n=reply.read(buffer,0,2048))!=-1;){
                            if(n==0||receipt.size()+n>2048)throw new IOException("Invalid file receipt");
                            receipt.write(buffer,0,n);
                        }
                    }
                    JSONObject ack=new JSONObject(new String(receipt.toByteArray(),StandardCharsets.UTF_8));
                    if(!Boolean.TRUE.equals(ack.opt("ok")) || !Integer.valueOf(index).equals(ack.opt("index"))
                            || !pending.request.equals(ack.opt("request_id")))
                        throw new IOException("Unconfirmed file part");
                }finally{conn.disconnect();}
            }
            if(in.read()!=-1)throw new IOException("Attachment length changed");
        }
    }
}
