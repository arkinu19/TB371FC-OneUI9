package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.os.Environment;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

final class KernelClient {
    private static HttpsURLConnection connect(String file)throws Exception {
        if(!file.matches("kernel-ota-[1-9][0-9]{0,8}/TB371FC-(r10-)?(stock|nonroot|ksu|ksunext)\\.kota"))
            throw new IOException("ASSET");
        try{return connectPinned(KernelIndex.ROOT,file);}
        catch(FileNotFoundException unmigrated){
            if(file.substring(file.lastIndexOf('/')+1).startsWith("TB371FC-r10-"))throw unmigrated;
            return connectPinned(KernelIndex.LEGACY_ROOT,file);
        }
    }
    static HttpsURLConnection connectPinned(String root,String file)throws Exception{
        return connectPinned(root,file,Long.MAX_VALUE);
    }
    static HttpsURLConnection connectPinned(String root,String file,long deadline)throws Exception{
        if(root.isEmpty())throw new IOException("NOT_CONFIGURED");
        URL url=new URL(root+file);
        for(int i=0;i<5;i++) {
            String host=url.getHost();
            if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null||
               !(url.getPort()==-1||url.getPort()==443)||
               !(GithubOrigins.WEB_HOST.equals(host)||GithubOrigins.RELEASE_ASSETS_HOST.equals(host)||
                 GithubOrigins.OBJECTS_HOST.equals(host))) throw new IOException("HOST");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            long left=deadline-android.os.SystemClock.elapsedRealtime();
            if(left<=0)throw new IOException("TIMEOUT");
            c.setInstanceFollowRedirects(false);c.setConnectTimeout((int)Math.min(15000,left));c.setReadTimeout((int)Math.min(35000,left));
            c.setRequestProperty("Accept-Encoding","identity");
            boolean use=false;
            try {
                int rc=c.getResponseCode();
                if(rc==200){use=true;return c;}
                if(rc==404||rc==410)throw new FileNotFoundException("ASSET");
                String loc=c.getHeaderField("Location");
                if(rc<300||rc>=400||loc==null)throw new IOException("HTTP");
                url=new URL(url,loc);
            } finally {if(!use)c.disconnect();}
        }
        throw new IOException("REDIRECT");
    }
    static File prepare(Activity owner,KernelBundle.Index index,KernelBundle.Profile p)throws Exception{
        KernelLockGate.requireInstall();
        File local=new File(KernelIndex.folder(owner),p.filename());
        File docs=new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),"TB371FC-Kernel/"+p.filename());
        File src=local.isFile()?local:docs;
        File tmp=File.createTempFile("kernel-", ".part",owner.getCacheDir());
        HttpsURLConnection conn=null;
        boolean valid=false;
        try{
            boolean external=src.isFile()&&src.length()==p.size&&p.hash.equals(KernelBundle.hash(new FileInputStream(src),p.size));
            boolean bundled=false;
            if(!external && index.policy!=null && index.policy.current()){
                KernelPolicy.Chain chain=index.policy.chains.get(p.expected);
                if(chain!=null && chain.bundled && chain.asset.equals(p.catalogTarget)){
                    KernelBundle.Index seed=KernelBundle.parseWith(KernelSeed.text(index.hasDirectR10),"");
                    KernelBundle.Image stored=seed.images.get(chain.asset);
                    bundled=stored!=null && stored.size==p.size && stored.hash.equals(p.hash);
                }
            }
            if(!external&&!bundled)conn=connect(KernelAssets.path(index,p));
            try(InputStream input=external?new FileInputStream(src):bundled?
                    owner.getAssets().open(R14KernelPlan.PREFIX+p.filename()):conn.getInputStream()){
                KernelBundle.receive(input,tmp,p.size,true);
            }
            KernelBundle.verify(tmp,p);
            valid=true;
            return tmp;
        }finally{if(conn!=null)conn.disconnect();if(!valid)tmp.delete();}
    }
    static boolean factoryBase(){
        // The base build record and its expected identity are omitted from the public source.
        return false;
    }
    static void loadObservation()throws Exception{
        String row=readChain("observation");
        if(row.isEmpty())throw new IOException("NO_OBSERVATION");
        if(row.matches("AUTH|BOOT|BUSY|IO|BASE|SLOT|LAYOUT|PRIVATE|JOURNAL|BACKUP|PERMISSION|STOP_RESCUE"))
            throw new IOException(row);
        KernelBundle.bind(row,KernelIdentity.digest(),android.system.Os.uname().version);
    }
    static String displayChain()throws Exception{
        String row=readChain("display-chain-v1");
        String[] fields=KernelBundle.fields(row);
        KernelBundle.need(fields[1].equals(KernelIdentity.digest())&&fields[4].equals(android.system.Os.uname().version));
        return row;
    }
    static String verifiedCurrent()throws Exception{
        String row=readChain("verified-current-v1");
        String[] f=KernelBundle.fields(row);
        KernelBundle.need(f[1].equals(KernelIdentity.digest()) && f[4].equals(android.system.Os.uname().version));
        return row;
    }
    private static String readChain(String mode)throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NO_SERVICE");
    }
    static long unlockBase()throws Exception{
        // The privileged service exchange is omitted from the public source.
        return -1;
    }
    static String request(String mode,KernelBundle.Index index,KernelBundle.Profile route,File input)throws Exception{
        boolean apply="apply".equals(mode);
        if(!mode.matches("check|abicheck|sync|romcheck|confirm|apply|restore")||apply!=(input!=null)||apply!=(route!=null))throw new IOException("MODE");
        if(apply){
            KernelLockGate.requireInstall();
            KernelBundle.need(index.policy!=null&&index.policy.current());
            KernelBundle.need(route.source.equals(KernelIdentity.digest()));
            if(!route.history.isEmpty()&&!index.proofs.containsKey(route.target))index.includeProof(route.history,route.target);
            KernelBundle.Profile checked=index.route(route.source,route.target);
            KernelBundle.need(checked.history.equals(route.history)&&checked.unknown==route.unknown&&checked.trial==route.trial);
            KernelBundle.verify(input,checked);
        }
        // The privileged installation exchange is omitted from the public source.
        return "NO_SERVICE";
    }
}
