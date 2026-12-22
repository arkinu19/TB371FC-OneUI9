package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class RelayTransport {
    static final String PATH = "/api/v1/tb371fc/reports";
    static final long ZIP_MAX = 8L * 1024L * 1024L;
    static final long IMAGE_MAX = 3L * 1024L * 1024L;
    static final class Status extends IOException {
        final int code;
        Status(int code) { super("Report relay HTTP " + code); this.code = code; }
    }

    private static byte[] utf8(String text) { return text.getBytes(StandardCharsets.UTF_8); }
    private static byte[] head(String boundary, String name, String filename, String mime) {
        return utf8("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\""
                + (filename==null ? "" : "; filename=\"" + filename + "\"")
                + "\r\nContent-Type: " + mime + "\r\n\r\n");
    }

    static URL endpoint(String text, boolean loopbackTest) throws IOException {
        if (text==null || text.trim().isEmpty()) throw new IOException("Report relay not configured");
        URL url = new URL(text.trim());
        String protocol = url.getProtocol();
        boolean local = loopbackTest && protocol.equals("http") && url.getHost().equals("127.0.0.1");
        if ((!protocol.equals("https") && !local) || url.getHost().isEmpty()
                || url.getUserInfo()!=null || url.getQuery()!=null || url.getRef()!=null
                || !PATH.equals(url.getPath())) throw new IOException("Invalid report relay endpoint");
        return url;
    }

    static void send(URL target, boolean loopbackTest, String json, String ticket, String op, List<File> attachments)
            throws IOException {
        send(target,loopbackTest,json,ticket,op,attachments,false);
    }
    static void send(URL target, boolean loopbackTest, String json, String ticket, String op, List<File> attachments,
                     boolean hasOriginalFile) throws IOException {
        URL url = endpoint(target.toExternalForm(), loopbackTest);
        byte[] payload = utf8(json);
        if (payload.length==0 || payload.length>8192 || attachments.size()>2
                || !ticket.matches("[0-9]{6}-[A-Z0-9]{4}") || !op.matches("[a-f0-9]{32}"))
            throw new IOException("Invalid report size or identifier");
        String boundary = "TB371FCRelay" + UUID.randomUUID().toString().replace("-", "");
        byte[] sep = utf8("\r\n"), end = utf8("--" + boundary + "--\r\n");
        byte[] meta = head(boundary,"report",null,"application/json");
        byte[][] fileHeads = new byte[attachments.size()][];
        long[] fileLengths = new long[attachments.size()];
        long total = payload.length;
        boolean photo=false, zip=false;
        if (!attachments.isEmpty()) {
            total += meta.length + sep.length + end.length;
            for (int i=0; i<attachments.size(); i++) {
                File f = attachments.get(i);
                String name = f.getName().toLowerCase(Locale.ROOT);
                boolean jpg = name.endsWith(".jpg") || name.endsWith(".jpeg");
                boolean log = name.endsWith(".zip");
                long length = f.length();
                if (!f.isFile() || length<=0 || (!jpg && !log) || (jpg && (photo || length>IMAGE_MAX))
                        || (log && (zip || length>ZIP_MAX))) throw new IOException("Unsupported or oversized attachment");
                photo |= jpg;
                zip |= log;
                fileHeads[i] = jpg ? head(boundary,"image","attachment.jpg","image/jpeg")
                                   : head(boundary,"logs","logs.zip","application/zip");
                fileLengths[i] = length;
                total += fileHeads[i].length + length + sep.length;
            }
        }
        HttpURLConnection conn = (HttpURLConnection)url.openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(hasOriginalFile?180000:60000);
            conn.setFixedLengthStreamingMode(total);
            conn.setRequestProperty("User-Agent","TB371FC-OneUI9-ReportRelay/1");
            conn.setRequestProperty("Accept","application/json");
            conn.setRequestProperty("Content-Type", attachments.isEmpty() ? "application/json; charset=UTF-8"
                    : "multipart/form-data; boundary="+boundary);
            try (OutputStream out = conn.getOutputStream()) {
                if (attachments.isEmpty()) out.write(payload);
                else {
                    out.write(meta); out.write(payload); out.write(sep);
                    for (int i=0; i<attachments.size(); i++) {
                        out.write(fileHeads[i]);
                        try (InputStream in = new BufferedInputStream(new FileInputStream(attachments.get(i)))) {
                            long remain=fileLengths[i];
                            byte[] buffer=new byte[16384];
                            while (remain>0) {
                                int n=in.read(buffer,0,(int)Math.min(remain,buffer.length));
                                if (n<0) throw new IOException("Attachment changed during upload");
                                out.write(buffer,0,n);
                                remain-=n;
                            }
                            if (in.read()!=-1) throw new IOException("Attachment changed during upload");
                        }
                        out.write(sep);
                    }
                    out.write(end);
                }
            }
            int code=conn.getResponseCode();
            if (code!=200) throw new Status(code);
            String mime=conn.getContentType();
            if (mime==null || !mime.split(";",2)[0].trim().equalsIgnoreCase("application/json"))
                throw new IOException("Invalid report receipt");
            ByteArrayOutputStream receipt=new ByteArrayOutputStream();
            try (InputStream in=conn.getInputStream()) {
                byte[] buffer=new byte[512];
                for (int n; (n=in.read(buffer))!=-1;) {
                    if (receipt.size()+n>2048) throw new IOException("Invalid report receipt");
                    receipt.write(buffer,0,n);
                }
            }
            String expected="{\"ok\":true,\"ticket_id\":\""+ticket+"\",\"request_id\":\""+op+"\"}";
            if (!expected.equals(new String(receipt.toByteArray(),StandardCharsets.UTF_8).trim()))
                throw new IOException("Invalid report receipt");
        } finally { conn.disconnect(); }
    }
}
