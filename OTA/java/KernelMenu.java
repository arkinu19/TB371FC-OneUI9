package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.PowerManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class KernelMenu {
    private static final AtomicBoolean BUSY = new AtomicBoolean();

    private KernelMenu() {}

    static boolean allowReboot(Activity activity) {
        if(!BUSY.get() && !activity.getSharedPreferences("stock16",0).getBoolean("pending",false))return true;
        if(!BUSY.get() && pending(activity))checkPending(activity);
        else show(activity,text("커널 작업이 끝난 후 다시 시도하세요.","Try again when the kernel operation finishes."));
        return false;
    }

    // Serialize ROM preparation with kernel actions in this process. Release
    // in the worker's finally block, even when its activity is destroyed.
    static boolean beginRom(){
        if(!BUSY.compareAndSet(false,true))return false;
        GENERATION.incrementAndGet();
        return true;
    }
    static void endRom(){ BUSY.set(false); }

    private enum UnknownOperation { ROM_DOWNLOAD, ROM_INSTALL, KERNEL_REPLACEMENT }

    static final class RomConsent {
        final Activity owner;
        private final UnknownOperation operation;
        final BooleanSupplier foreground;
        final BooleanSupplier cancelled;
        private final CountDownLatch answered = new CountDownLatch(1);
        private volatile boolean declined;
        private volatile boolean accepted;
        private volatile boolean destroyed;
        private Dialog prompt;
        private KernelIdentity verified;
        private boolean unverified;
        /** Why verifyRom refused. Empty when the user simply declined. */
        volatile String problem = "";

        RomConsent(Activity owner, boolean install, BooleanSupplier foreground, BooleanSupplier cancelled) {
            this.owner = owner;
            this.operation = install ? UnknownOperation.ROM_INSTALL : UnknownOperation.ROM_DOWNLOAD;
            this.foreground = foreground;
            this.cancelled = cancelled;
        }

        boolean usable() {
            return !destroyed && active(owner) && !cancelled.getAsBoolean() && !Thread.currentThread().isInterrupted();
        }

        boolean declined() { return declined; }

        // Main thread. A pending prompt is valid only while its owner stays visible.
        void dismissPrompt() {
            if (prompt == null) return;
            Dialog closing=prompt;
            answer(false);
            closing.dismiss();
        }

        void destroy() {
            destroyed=true;
            dismissPrompt();
        }

        private void answer(boolean allow) {
            if(answered.getCount()==0)return;
            prompt = null;
            declined = !allow;
            accepted = allow;
            answered.countDown();
        }

        private boolean ask(KernelIdentity id) throws InterruptedException {
            owner.runOnUiThread(() -> {
                if (!usable() || !foreground.getAsBoolean() || !owner.hasWindowFocus()) {
                    answer(false);
                    return;
                }
                try {
                    prompt = KernelPanel.consent(owner, id, unknownTitle(owner),
                        unknownWarning(owner, operation), continueLabel(owner),
                        () -> answer(usable() && foreground.getAsBoolean()), () -> answer(false));
                } catch (android.view.WindowManager.BadTokenException unavailable) {
                    answer(false);
                }
            });
            answered.await();
            return accepted && usable();
        }
    }

    /**
     * Only an unfinished kernel change, or a boot state the installer cannot work in, stops a ROM.
     * A kernel that cannot be identified is the user's decision. The boot service checks the
     * transaction record again before it accepts the request.
     */
    static boolean verifyRom(RomConsent consent){
        Activity a=consent.owner;
        if(!consent.usable())return false;
        try{
            KernelIdentity id=null;
            String state;
            try{
                id=KernelIdentity.romCheck(a.getApplicationContext());
                state=id.state;
            }catch(Exception unknown){state="BASE";}
            if(id!=null&&id.image!=null&&("ROMREADY "+id.image.name).equals(state)){
                if(consent.verified!=null&&!sameImage(consent.verified,id)){consent.problem="BUSY";return false;}
                if(consent.verified==null&&!consent.unverified&&id.kind==KernelIdentity.Kind.UNKNOWN&&!consent.ask(id))return false;
                if(!consent.usable()||!id.image.digest.equals(KernelIdentity.digest()))return false;
                consent.verified=id;
                return a.getSharedPreferences("stock16",0).edit().putBoolean("pending",false).commit();
            }
            String code=state.split(" ",2)[0];
            if(code.matches("INCOMPLETE|STOP_RESCUE|BACKUP|JOURNAL|STAGED|UNCONFIRMED")){
                a.getSharedPreferences("stock16",0).edit().putBoolean("pending",true).commit();
                consent.problem=code;
                return false;
            }
            if(code.matches("BUSY|WAIT|NO_SERVICE|AUTH|BOOT|SLOT|MODEL")){
                consent.problem=code;
                return false;
            }
            if(!consent.unverified&&consent.verified==null&&!consent.ask(null))return false;
            consent.unverified=true;
            return consent.usable();
        }catch(InterruptedException cancelled){
            Thread.currentThread().interrupt();
        }catch(Exception unavailable){consent.problem="IO";}
        return false;
    }

    private static boolean sameImage(KernelIdentity first, KernelIdentity next) {
        return next!=null&&first.kind==next.kind&&first.image.name.equals(next.image.name)
            &&first.image.digest.equals(next.image.digest);
    }
    private static String text(String ko, String en) {
        return KernelWords.text(ko, en);
    }

    private static String title() {
        return text("커널 업데이트", "Kernel update");
    }

    static String settingsTitle(Activity activity) {
        return text("커널 설정", "Kernel settings");
    }

    static void settings(Activity activity, Runnable installManager) {
        if (!active(activity)) return;
        String[] actions = {
                text("커널 업데이트 확인", "Check for kernel updates"),
                text("커널 변경", "Change kernel"),
                text("KSU-Manager.apk 설치", "Install KSU-Manager.apk"),
                KernelPanel.historyTitle(activity),
                KernelDiagnostics.title(locale(activity))
        };
        run(activity,text("커널 확인 중…","Checking kernel…"),status("BASE"),
                ()->KernelIdentity.read(activity),id->KernelPanel.settings(activity,id,actions,choice->{
                    Runnable parent=()->settings(activity,installManager);
                    if (choice==0) browse(activity,Browse.UPDATE,parent);
                    if (choice==1) change(activity,id,parent);
                    if (choice==2) installManager.run();
                    if (choice==3) history(activity,parent);
                    if (choice==4) diagnostics(activity,parent);
                }), ignored->{});
    }

    private static void diagnostics(Activity a,Runnable parent){
        run(a,text("커널 확인 중…","Checking kernel…"),status("BASE"),
            ()->KernelDiagnostics.collect(a),report->{
                publishIdentity(a,report.current);
                KernelPanel.diagnostics(a,report,parent);
            },ignored->{});
    }

    private static void publishIdentity(Activity a,KernelIdentity current){
        if(a instanceof UserInitEntryActivity && current!=null)
            ((UserInitEntryActivity)a).onKernelDiagnosed(current);
    }

    static void history(Activity a){
        history(a,null);
    }
    private static void history(Activity a,Runnable parent){
        run(a,text("커널 확인 중…","Checking kernel…"),status("BASE"),
                ()->KernelReleaseNotes.load(a,true),notes->KernelPanel.history(a,notes,parent),ignored->{});
    }
    private static final class CatalogView {
        final KernelIdentity identity;
        final KernelReleaseNotes notes;
        final KernelLockGate.State boot;
        CatalogView(KernelIdentity identity,KernelReleaseNotes notes,KernelLockGate.State boot){this.identity=identity;this.notes=notes;this.boot=boot;}
    }
    private enum Browse { UPDATE, AUTOMATIC, MANUAL }

    static void change(Activity a){ change(a,null,null); }
    private static void change(Activity a,KernelIdentity current,Runnable parent){
        if(!active(a))return;
        KernelPanel.changeMode(a,current,i->browse(a,i==0?Browse.AUTOMATIC:Browse.MANUAL,
            ()->change(a,current,parent)),parent);
    }
    static void open(Activity a){ browse(a,Browse.UPDATE,null); }

    // Keep the update list independent of recovery. A failed status check
    // must not send the user back through the same update-list dialog.
    private static String checkedState(KernelIdentity id){
        if(id==null||id.state==null)return "INVALID_REPLY";
        String state=id.state.split(" ",2)[0];
        if(state.matches("READY|UNCONFIRMED|STAGED|INCOMPLETE|LIVE_VERIFIED")){
            if(id.image==null||!id.state.equals(state+" "+id.image.name))return "INVALID_REPLY";
        }else if(!id.state.equals(state)||!state.matches("WAIT|BUSY|IO|NO_OBSERVATION|NO_SERVICE|AUTH|BOOT|BATTERY|PRIVATE|PERMISSION|SLOT|SPACE|MODEL|ASSET|REVISION|BASE|SOURCE|LAYOUT|READ|BACKUP|JOURNAL|STOP_RESCUE")){
            return "INVALID_REPLY";
        }
        return state;
    }

    private static void checkPending(Activity a){
        if(!pending(a)){show(a,status("READY"));return;}
        run(a,text("커널 상태 확인 중…","Checking kernel status…"),status("IO"),
            ()->{
                // Use the local signed catalog. Recovery must work offline.
                try{return KernelIdentity.sync(a,false);}
                catch(Exception failure){return new KernelIdentity(null,null,false,"IO");}
            },id->{
                String state=checkedState(id);
                if(state.equals("READY")){
                    remember(a,state);
                    show(a,status(pending(a)?"IO":"READY"));return;
                }
                if(state.equals("LIVE_VERIFIED")){show(a,status(state));return;}
                if(state.equals("UNCONFIRMED")){confirmBoot(a);return;}
                if(state.equals("WAIT")){KernelPanel.waiting(a,id,title(),()->checkPending(a));return;}
                if(state.equals("STAGED")||state.equals("INCOMPLETE")){
                    offerRestore(a,state.equals("INCOMPLETE"));return;
                }
                boolean retry=state.matches("NO_SERVICE|NO_OBSERVATION|IO|BUSY|INVALID_REPLY|READ");
                KernelPanel.message(a,text("커널 상태","Kernel status"),status(state)+"\n\n"+state,
                    retry?text("다시 확인","Check again"):a.getString(android.R.string.ok),
                    retry?()->checkPending(a):null);
            },ignored->{});
    }

    static boolean pending(Activity a){
        return a.getSharedPreferences("stock16",0).getBoolean("pending",false);
    }
    // A previous app process may have cached a recovery warning. Only an
    // authenticated, exact ROMREADY response may release the UI reboot guard.
    private static final AtomicBoolean REFRESHING=new AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicLong GENERATION=new java.util.concurrent.atomic.AtomicLong();
    static void refreshPending(Activity a){
        long before=GENERATION.get();
        if(!pending(a)||BUSY.get()||!REFRESHING.compareAndSet(false,true))return;
        new Thread(()->{
            try{
                KernelIdentity id=KernelIdentity.romCheck(a.getApplicationContext());
                if(id.image!=null&&id.kind!=KernelIdentity.Kind.UNKNOWN&&("ROMREADY "+id.image.name).equals(id.state))
                    a.runOnUiThread(()->{
                        if(active(a)&&before==GENERATION.get()&&!BUSY.get()&&pending(a))remember(a,"READY");
                    });
            }catch(Exception ignored){/* keep the guard until verified */}
            finally{REFRESHING.set(false);}
        },"kernel-refresh").start();
    }
    static String name(String variant){
        return OtaPatchCatalogText.get(Locale.getDefault(),"kernel_"+KernelIdentity.key(variant));
    }
    static String display(String variant,int build){
        return display(variant,build,Locale.getDefault());
    }
    static String display(String variant,int build,Locale locale){
        String family=OtaPatchCatalogText.get(locale,"kernel_"+KernelIdentity.key(variant));
        String series=KernelReleaseNotes.displaySeries(variant,build);
        return series.isEmpty()?family:family+" "+series.toUpperCase(Locale.ROOT);
    }
    static String bootBase(KernelBundle.Image image,Locale locale){
        // The image-fingerprint to release-name table is omitted from the public source.
        return "";
    }
    static String display(KernelBundle.Image image){
        return display(image,Locale.getDefault());
    }
    static String display(KernelBundle.Image image,Locale locale){
        if(image==null||"unknown".equals(image.variant))return KernelDisplayOnly.unknownTitle(locale);
        String family=OtaPatchCatalogText.get(locale,"kernel_"+KernelIdentity.key(image.variant));
        String series=KernelReleaseNotes.displaySeries(image);
        String label=series.isEmpty()?family:family+" "+series.toUpperCase(Locale.ROOT);
        return "dual".equals(image.kind)?label+" #"+image.build:label;
    }
    static String display(KernelIdentity current,KernelBundle.Profile route){
        KernelBundle.Image target=current!=null&&current.index!=null?current.index.images.get(route.catalogTarget):null;
        if(target!=null)return display(target);
        int build=Integer.parseInt(route.targetVersion.substring(1,route.targetVersion.indexOf(' ')));
        return display(route.variant,build);
    }
    private static String label(KernelIdentity current){
        return text("현재 커널 · ", "Current kernel · ")+display(current.image);
    }
    private static String local(){
        return QaLocale.text(Locale.getDefault(),"저장된 목록 기준 · 온라인 확인 안 됨","Saved catalog · online check unavailable",
            "保存済みの一覧・オンライン確認不可","已保存的列表 · 未能在线检查","已儲存的清單 · 無法線上檢查",
            "Danh sách đã lưu · chưa kiểm tra trực tuyến","Сохранённый список · нет проверки в сети");
    }
    private static void browse(Activity a,Browse mode,Runnable parent){
        boolean updates=mode==Browse.UPDATE;
        boolean manual=mode==Browse.MANUAL;
        run(a,text("커널 확인 중…","Checking kernel…"),status("BASE"),
            ()->{
                KernelLockGate.State boot=KernelLockGate.read();
                if(boot==KernelLockGate.State.UNVERIFIED){
                    if(manual)return new CatalogView(savedManualIdentity(a),KernelReleaseNotes.EMPTY,boot);
                    return new CatalogView(null,KernelReleaseNotes.load(a,true),boot);
                }
                try{
                    KernelIdentity id=KernelIdentity.catalog(a);
                    return new CatalogView(id,!manual&&id.state.equals("CATALOG")?KernelReleaseNotes.load(a,true):KernelReleaseNotes.EMPTY,null);
                }catch(Exception unavailable){
                    if(!manual)throw unavailable;
                    return new CatalogView(savedManualIdentity(a),KernelReleaseNotes.EMPTY,boot);
                }
            },catalog->{
                if(catalog.boot!=null&&!manual){KernelPanel.readOnly(a,catalog.notes,catalog.boot,parent);return;}
                KernelIdentity current=catalog.identity;
                publishIdentity(a,current);
                boolean catalogOK=catalog.boot==null && current.image!=null && current.state.equals("CATALOG");
                String restriction=pending(a)?text(
                    "커널 작업이 완료됐는지 확인할 때까지 설치와 재부팅이 보류됩니다.",
                    "Installation and restart are paused until the kernel operation is verified."):"";
                boolean ready=catalogOK && restriction.isEmpty();
                if(manual){
                    KernelManual report=new KernelManual(locale(a),current,ready);
                    KernelPanel.manualFamilies(a,report,!restriction.isEmpty()?restriction:current.online?"":local(),(family,route)->
                        reviewRisk(a,null,current,display(current,route)+" · "+route.targetName,
                            report.warning(),()->fetch(a,current,route)),parent,
                        ()->{if(pending(a))checkPending(a);else browse(a,Browse.MANUAL,parent);});
                    return;
                }
                if(!catalogOK){
                    show(a,label(current)+"\n\n"+status(current.state));return;
                }
                java.util.List<KernelBundle.Profile> choices=KernelChoices.list(current.index,current.image,updates);
                if(updates&&choices.isEmpty()&&KernelChoices.current(current.index,current.image)){
                    String result=current.online?QaLocale.text(Locale.getDefault(),
                        "현재 커널이 최신 버전입니다.","Your kernel is up to date.","最新のカーネルです。","当前内核已是最新版本。",
                        "目前的核心已是最新版本。","Nhân hiện tại đã mới nhất.","Установлена последняя версия ядра."):
                        local()+"\n"+QaLocale.text(Locale.getDefault(),
                        "저장된 목록에는 더 높은 빌드가 없습니다.","No newer build in the saved catalog.",
                        "保存済みの一覧に新しいビルドはありません。","已保存的列表中没有更新版本。","已儲存的清單中沒有更新版本。",
                        "Danh sách đã lưu không có bản mới hơn.","В сохранённом списке нет более новой сборки.");
                    KernelPanel.catalogResult(a,current,text("커널 업데이트 확인","Check for kernel updates"),
                        display(current.image)+"  ·  "+result,pending(a)?()->checkPending(a):null);
                    return;
                }
                if(choices.isEmpty()){
                    KernelPanel.catalogResult(a,current,updates?title():text("커널 변경","Change kernel"),
                        (current.online?"":local()+"\n\n")+noPackage(updates),pending(a)?()->checkPending(a):null);
                    return;
                }
                KernelPanel.choices(a,current,updates,choices,updates?text("커널 업데이트 확인","Check for kernel updates"):
                    text("커널 변경","Change kernel"),(current.online?"":local()+"\n")+restriction,catalog.notes,i->fetch(a,current,choices.get(i)),parent);
            },ignored->{});
    }

    private static String noPackage(boolean updates){
        return updates?QaLocale.text(Locale.getDefault(),
            "현재 커널에 적용할 수 있는 업데이트가 없습니다.","No applicable kernel update is available.",
            "この一覧に適用可能な更新はありません。","此列表中没有可用更新。","此清單中沒有可用更新。",
            "Danh sách này không có bản cập nhật phù hợp.","В этом списке нет подходящих обновлений."):
            text("현재 기기에서 변경할 수 있는 커널 패키지가 없습니다.","No compatible replacement kernel is available for this device.");
    }

    private static KernelIdentity savedManualIdentity(Activity a){
        KernelIdentity current=KernelIdentity.read(a);
        if(current.index!=null)return current;
        try{
            KernelIndex saved=KernelIndex.load(a,false);
            return new KernelIdentity(saved.index,null,false,"BASE");
        }catch(Exception unavailable){
            return current;
        }
    }
    private static void remember(Activity a,String state){
        android.content.SharedPreferences prefs=a.getSharedPreferences("stock16",0);
        if(state.matches("READY|RESTORED|CURRENT|CONFIRMED|UNCONFIRMED"))prefs.edit().putBoolean("pending",false).commit();
        if(state.matches("INCOMPLETE|STOP_RESCUE|BACKUP|JOURNAL|STAGED|LIVE_VERIFIED"))prefs.edit().putBoolean("pending",true).commit();
    }
    private static void fetch(Activity a,KernelIdentity current,KernelBundle.Profile p){
        if(pending(a)){checkPending(a);return;}
        run(a,text("커널 상태 확인 중…","Checking kernel status…"),status("BASE"),
            ()->KernelIdentity.sync(a,true),verified->{
                String state=checkedState(verified);
                remember(a,state);
                if(state.equals("STAGED")||state.equals("INCOMPLETE")){offerRestore(a,state.equals("INCOMPLETE"));return;}
                if(state.equals("UNCONFIRMED")){confirmBoot(a);return;}
                if(state.equals("WAIT")){KernelPanel.waiting(a,verified,title(),()->fetch(a,current,p));return;}
                if(!state.equals("READY")||pending(a)){
                    show(a,status(state.equals("READY")?"IO":state));return;
                }
                if(!sameImage(current,verified)||!verified.index.signed.equals(current.index.signed)){
                    show(a,status("REVISION"));return;
                }
                downloadVerified(a,current,p);
            },ignored->{});
    }
    private static void downloadVerified(Activity a,KernelIdentity current,KernelBundle.Profile p){
        run(a,text("패키지 서명 확인 중…","Verifying signature…"),status("ASSET"),
            ()->KernelClient.prepare(a,current.index,p),
            file->reviewInstall(a,file,current,p),KernelMenu::deleteStaged);
    }

    private static boolean active(Activity activity) {
        return !activity.isFinishing() && !activity.isDestroyed();
    }

    private static void show(Activity activity, String message) {
        KernelPanel.message(activity,title(),message,activity.getString(android.R.string.ok),null);
    }

    private static String verifyAgain() {
        return text("상태가 확인될 때까지 설치하거나 재부팅하지 마세요.",
                "Do not install or restart until the status is verified.");
    }

    private static void deleteStaged(File file) {
        if (file != null) file.delete();
    }

    private interface Job<T> {
        T run() throws Exception;
    }

    private static <T> boolean run(Activity activity, String progress, String error, Job<T> job,
                                   Consumer<T> result, Consumer<T> abandon) {
        if (!active(activity)) return false;
        if (!BUSY.compareAndSet(false, true)) {
            Toast.makeText(activity, text("커널 작업이 진행 중입니다.", "A kernel operation is in progress."),
                    Toast.LENGTH_SHORT).show();
            return false;
        }
        GENERATION.incrementAndGet();
        Dialog wait=KernelPanel.loading(activity,title(),progress);
        new Thread(() -> {
            try {
                T value = job.run();
                activity.runOnUiThread(() -> {
                    if(wait.isShowing())wait.dismiss();
                    if (active(activity)) {
                        BUSY.set(false);
                        result.accept(value);
                    } else {
                        BUSY.set(false);
                        abandon.accept(value);
                    }
                });
            } catch (Exception failure) {
                activity.runOnUiThread(() -> {
                    if(wait.isShowing())wait.dismiss();
                    BUSY.set(false);
                    if (active(activity)) show(activity, error);
                });
            }
        }, "tb371fc-kernel-menu").start();
        return true;
    }

    private static void request(Activity activity, String action, File file) {
        request(activity,action,file,null,null);
    }
    private static void request(Activity activity,String action,File file,KernelIdentity current,KernelBundle.Profile route){
        request(activity,action,file,current,route,null);
    }
    private static void request(Activity activity,String action,File file,KernelIdentity current,KernelBundle.Profile route,R14KernelPlan r14){
        boolean writes = !"check".equals(action);
        String progress = writes
                ? text("커널 서비스 작업 중…", "Working with the kernel service…")
                : text("커널 상태 확인 중…", "Checking kernel status…");
        String error = text("커널 서비스의 결과를 확인하지 못했습니다.",
                "The kernel service result could not be confirmed.") + "\n\n" + verifyAgain();
        boolean started = run(activity, progress, error, () -> {
            PowerManager.WakeLock wakeLock = null;
            try {
                if (writes) {
                    PowerManager power = activity.getSystemService(PowerManager.class);
                    if (power == null) throw new IllegalStateException("Power service is unavailable");
                    wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TB371FC:KernelUpdate");
                    wakeLock.acquire(15 * 60 * 1000L);
                }
                KernelIndex fresh=KernelIndex.load(activity,r14==null&&"apply".equals(action));
                if("apply".equals(action)&&fresh.invalidPolicy)return "REVISION";
                KernelBundle.Index index=fresh.index;
                if(current!=null){
                    KernelBundle.Image chosen=current.index.images.get(route.catalogTarget);
                    KernelBundle.Image latest=index.images.get(route.catalogTarget);
                    KernelBundle.Image source=index.images.get(route.source);
                    if(!current.index.signed.equals(index.signed)||chosen==null||latest==null||source==null
                            ||!latest.installable()
                            ||!current.image.variant.equals(source.variant)||!route.family.equals(source.family)
                            ||!chosen.family.equals(latest.family)||!chosen.status.equals(latest.status)
                            ||chosen.minRom!=latest.minRom||!chosen.wake.equals(latest.wake))
                        return "REVISION";
                }
                android.content.SharedPreferences prefs=activity.getSharedPreferences("stock16",0);
                if(r14!=null){
                    if(!"apply".equals(action)||route!=r14.route||current==null||current.index!=r14.index)
                        throw new java.io.IOException("STATE");
                    R14KernelJob.arm(activity,r14);
                }else if(writes&&!prefs.edit().putBoolean("pending",true).commit())throw new java.io.IOException("STATE");
                String reply=KernelClient.request(action,index,route,file);
                remember(activity,reply.split(" ",2)[0]);
                return reply;
            } finally {
                try {
                    deleteStaged(file);
                } finally {
                    if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
                }
            }
        }, reply -> handleReply(activity, action, reply, current), reply -> {});
        if (!started) deleteStaged(file);
    }

    private static void handleReply(Activity activity, String action, String reply, KernelIdentity current) {
        String[] fields = reply == null ? new String[0] : reply.trim().split("\\s+");
        boolean hasProfile = fields.length == 2 && fields[1].matches("r[1-9][0-9]{0,7}|rom");
        String state = fields.length == 1 || hasProfile ? fields[0] : "";
        if ("STAGED".equals(state) || "INCOMPLETE".equals(state)) {
            offerRestore(activity, "INCOMPLETE".equals(state));
        }else show(activity,status(state));
    }

    private static void confirmBoot(Activity activity) {
        KernelPanel dialog=KernelPanel.message(activity,title(),text("현재 커널의 A 슬롯에 부팅 성공 기록이 없습니다. 기기가 정상 부팅되어 사용 가능한지 확인한 뒤 "
                                + "성공 기록을 남기세요. 커널 설치는 메뉴에서 다시 확인해야 합니다.",
                        "The current A slot has no boot success record. Confirm that the device booted normally "
                                + "and is usable before recording success. Check again from the menu to install a kernel."),
                text("현재 부팅 확인", "Confirm current boot"),()->request(activity,"confirm",null));
        filterObscuredTouches(dialog.positive);
    }

    private static String warning() {
        return text("가능하면 PC에서 업데이트하세요. 먼저 데이터를 백업하고 충분히 충전하세요. "
                        + "설치 중 전원이 끊기거나 재부팅하면 부팅이 안 되어 PC 복구가 필요할 수 있습니다.",
                "Use a PC for the update if possible. Back up your data and charge the device first. "
                        + "Power loss or a restart during installation can prevent startup and require PC recovery.");
    }

    private static void filterObscuredTouches(View view) {
        view.setFilterTouchesWhenObscured(true);
        view.setOnTouchListener((target, event) -> (event.getFlags() &
                (MotionEvent.FLAG_WINDOW_IS_OBSCURED | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) != 0);
    }

    private static Locale locale(Activity owner) {
        return owner.getResources().getConfiguration().getLocales().get(0);
    }

    private static String unknownTitle(Activity owner) {
        return KernelDisplayOnly.unknownTitle(locale(owner));
    }

    private static String continueLabel(Activity owner) {
        return QaLocale.text(locale(owner),"이 작업에 동의하고 계속","Agree and continue",
            "同意して続行","同意并继续","同意並繼續","Đồng ý và tiếp tục","Согласиться и продолжить");
    }

    private static String unknownWarning(Activity owner,UnknownOperation operation) {
        Locale l=locale(owner);
        String risk=QaLocale.text(l,
            "현재 커널은 지원 목록에서 확인되지 않았습니다. 호환성이 보장되지 않으며 설치 후 태블릿이 부팅되지 않을 수 있습니다.",
            "The current kernel could not be identified in the supported catalog. Compatibility is uncertain and the tablet may fail to boot after installation.",
            "現在のカーネルを対応一覧で確認できません。互換性は不明で、インストール後にタブレットが起動しなくなる可能性があります。",
            "当前内核未在支持列表中得到确认。兼容性未知，安装后平板电脑可能无法启动。",
            "目前的核心未在支援清單中獲得確認。相容性未知，安裝後平板電腦可能無法啟動。",
            "Không xác định được nhân hiện tại trong danh mục hỗ trợ. Khả năng tương thích chưa rõ và máy tính bảng có thể không khởi động sau khi cài đặt.",
            "Текущее ядро не удалось определить по списку поддерживаемых. Совместимость неизвестна, и после установки планшет может не загрузиться.");
        String scope;
        if(operation==UnknownOperation.ROM_DOWNLOAD){
            scope=QaLocale.text(l,"이번 ROM 다운로드를 계속할까요?","Continue with this ROM download?",
                "今回のROMのダウンロードを続けますか？","继续本次 ROM 下载？","繼續本次 ROM 下載？",
                "Tiếp tục tải bản ROM này?","Продолжить эту загрузку ROM?");
        }else if(operation==UnknownOperation.ROM_INSTALL){
            scope=QaLocale.text(l,"이번 ROM 설치와 재부팅을 계속할까요?","Continue with this ROM installation and restart?",
                "今回のROMのインストールと再起動を続けますか？","继续本次 ROM 安装并重启？","繼續本次 ROM 安裝並重新啟動？",
                "Tiếp tục cài ROM này và khởi động lại?","Продолжить установку этой ROM и перезагрузку?");
        }else{
            scope=QaLocale.text(l,"이번 커널 교체를 계속할까요?","Continue with this kernel replacement?",
                "今回のカーネルの交換を続けますか？","继续本次内核更换？","繼續本次核心更換？",
                "Tiếp tục thay thế nhân lần này?","Продолжить замену этого ядра?");
        }
        return risk+"\n\n"+scope;
    }

    private static void reviewInstall(Activity activity,File file,KernelIdentity current,KernelBundle.Profile route) {
        KernelBundle.Image target=current.index.images.get(route.catalogTarget);
        if(target==null){
            deleteStaged(file);
            return;
        }
        Runnable next="test".equals(target.status)
            ?()->reviewTestInstall(activity,file,current,route,target)
            :()->confirmInstall(activity,file,current,route);
        if(current.kind!=KernelIdentity.Kind.UNKNOWN){
            next.run();
            return;
        }
        reviewRisk(activity,file,current,unknownTitle(activity),unknownWarning(activity,UnknownOperation.KERNEL_REPLACEMENT),next);
    }

    private static void reviewTestInstall(Activity activity,File file,KernelIdentity current,
            KernelBundle.Profile route,KernelBundle.Image target){
        Locale l=locale(activity);
        reviewRisk(activity,file,current,display(current,route)+" · "+KernelDiagnostics.badge(l,target),
            KernelDiagnostics.testWarning(l),()->confirmInstall(activity,file,current,route));
    }

    private static void reviewRisk(Activity activity,File file,KernelIdentity current,String heading,String message,Runnable next){
        if(!active(activity)||!activity.getWindow().getDecorView().isAttachedToWindow()){
            deleteStaged(file);
            return;
        }
        try{
            KernelPanel.consent(activity,current,heading,message,continueLabel(activity),next,()->deleteStaged(file));
        }catch(android.view.WindowManager.BadTokenException unavailable){
            deleteStaged(file);
        }
    }

    private static String arm64Warning(Activity owner,KernelBundle.Profile route) {
        if(route==null||!"arm64".equals(route.kind))return "";
        return "\n\n"+QaLocale.text(locale(owner),
            "현재 시스템에서 이 커널은 64비트 앱만 지원하며 32비트 앱은 실행되지 않습니다.",
            "On the current system, this kernel supports only 64-bit apps, and 32-bit apps will not run.",
            "現在のシステムでは、このカーネルは64ビットアプリのみに対応し、32ビットアプリは動作しません。",
            "在当前系统中，此内核仅支持 64 位应用，32 位应用将无法运行。",
            "在目前系統中，此核心僅支援 64 位元應用程式，32 位元應用程式將無法執行。",
            "Trên hệ thống hiện tại, nhân này chỉ hỗ trợ ứng dụng 64-bit và ứng dụng 32-bit sẽ không chạy được.",
            "В текущей системе это ядро поддерживает только 64-битные приложения, а 32-битные приложения не будут запускаться.");
    }

    private static String downgradeWarning(Activity owner,KernelIdentity current,KernelBundle.Profile route) {
        KernelBundle.Image target=current.index.images.get(route.catalogTarget);
        if(target==null||!target.variant.equals(current.image.variant)||target.build>=current.image.build)return "";
        String warning=QaLocale.text(locale(owner),
            "이전 빌드로 되돌리면 최신 수정 사항이 사라집니다.","Downgrading removes fixes from the newer build.",
            "古いビルドに戻すと、新しいビルドの修正が失われます。","降级会失去较新版本中的修复。",
            "降級會失去較新版本中的修正。","Hạ cấp sẽ loại bỏ các bản sửa lỗi trong bản dựng mới hơn.",
            "Откат удалит исправления из более новой сборки.");
        String sourceLabel=display(current.image);
        String targetLabel=display(target);
        return "\n\n"+warning+(sourceLabel.equals(targetLabel)?"":" ("+sourceLabel+" → "+targetLabel+")");
    }

    static void finishR14(Activity a){
        if(!R14KernelJob.visible(a))return;
        R14KernelJob.dismiss(a);
        if("sent".equals(R14KernelJob.phase(a))){
            run(a,text("부팅과 설치 상태 확인 중…","Checking boot and install status…"),verifyAgain(),
                ()->R14KernelJob.confirmBoot(a),state->{
                    if("DONE".equals(state))show(a,text("새 커널 부팅을 확인했습니다.","New kernel boot verified."));
                    else if("ABI".equals(state))show(a,status(state));
                    else if(pending(a))checkPending(a);
                    else show(a,status(state));
                },ignored->{});
            return;
        }
        if(pending(a)){checkPending(a);return;}
        final String[] reason={"BASE"};
        run(a,text("커널 서명과 기기 상태 확인 중…","Verifying kernel signature and device status…"),status("ASSET"),
            ()->{
                try{return R14KernelJob.prepare(a);}
                catch(Exception e){reason[0]=e.getMessage()==null?"IO":e.getMessage();return null;}
            },prepared->{
                if(prepared==null){show(a,status(reason[0]));return;}
                R14KernelPlan p=prepared.plan;
                KernelIdentity current=new KernelIdentity(p.index,p.index.images.get(p.route.source),false,"READY "+p.route.name);
                confirmInstall(a,prepared.file,current,p.route,p);
            },prepared->{if(prepared!=null)prepared.discard();});
    }
    static boolean availableForR14(){return !BUSY.get();}

    private static void confirmInstall(Activity activity, File file,KernelIdentity current,KernelBundle.Profile route) {
        confirmInstall(activity,file,current,route,null);
    }
    private static void confirmInstall(Activity activity, File file,KernelIdentity current,KernelBundle.Profile route,R14KernelPlan r14) {
        EditText confirmation = new EditText(activity);
        confirmation.setSingleLine(true);
        String code=String.valueOf(1000+new java.security.SecureRandom().nextInt(9000));
        confirmation.setInputType(InputType.TYPE_CLASS_NUMBER);
        confirmation.setFocusable(true);
        confirmation.setFocusableInTouchMode(true);
        String intro="";
        if(r14!=null){
            Locale l=locale(activity);
            String sourceLabel=display(current.image,l);
            String targetLabel=display(current,route);
            String transition=sourceLabel.equals(targetLabel)?targetLabel:(sourceLabel+" → "+targetLabel);
            intro=transition+"\n"+QaLocale.text(l,
                "권장 커널로 교체합니다. 현재 루팅 상태는 유지됩니다. 닫으면 설치하지 않습니다. 설치 후 직접 재부팅하세요.",
                "Replace with the recommended kernel. Current root status is preserved. Close to cancel. Restart after installation.",
                "推奨カーネルに交換します。現在の root 状態は維持されます。閉じるとキャンセルされます。インストール後に手動で再起動してください。",
                "将更换为推荐内核。当前 root 状态保持不变。关闭可取消。安装后请手动重启。",
                "將更換為建議核心。目前的 root 狀態維持不變。關閉即可取消。安裝後請手動重新啟動。",
                "Thay bằng nhân được khuyến nghị. Trạng thái root hiện tại vẫn giữ nguyên. Đóng để hủy. Hãy tự khởi động lại sau khi cài đặt.",
                "Будет установлено рекомендуемое ядро. Текущий статус root сохранится. Закройте окно для отмены. После установки перезагрузите устройство вручную.")+"\n\n";
        }
        KernelPanel panel=KernelPanel.confirmation(activity,current,title(),display(current,route),intro+warning()
                        +arm64Warning(activity,route)
                        +downgradeWarning(activity,current,route)
                        +(current.wakeSupported&&!KernelIdentity.supportsWake(current.index.images.get(route.catalogTarget))?"\n\n"+QaLocale.text(Locale.getDefault(),
                        "교체 후에는 음성 호출을 사용할 수 없습니다.","Voice wake will stop working.",
                        "音声起動は停止します。","语音唤醒将停止工作。","語音喚醒將停止運作。",
                        "Tính năng đánh thức bằng giọng nói sẽ ngừng hoạt động.","Голосовая активация перестанет работать."):"")
                        ,QaLocale.text(Locale.getDefault(),"동의하면 확인 번호를 입력하세요.","Enter the code to agree.",
                        "同意する場合は番号を入力してください。","如同意，请输入确认码。","若同意，請輸入確認碼。","Nhập mã để đồng ý.","Введите код для подтверждения."),code,confirmation,
                text("동의하고 설치", "Agree and install"));
        Dialog dialog=panel.dlg;
        boolean[] submitted = {false};
        View decor = activity.getWindow().getDecorView();
        View.OnAttachStateChangeListener detach = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                if (dialog.isShowing()) dialog.dismiss();
                if (!submitted[0]) deleteStaged(file);
            }
        };
        panel.onClose=() -> {
            decor.removeOnAttachStateChangeListener(detach);
            if (!submitted[0]) deleteStaged(file);
        };
        if (!active(activity) || !decor.isAttachedToWindow()) {
            deleteStaged(file);
            return;
        }
        decor.addOnAttachStateChangeListener(detach);
        panel.show();
        Runnable showIme = () -> {
            confirmation.requestFocus();
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(confirmation, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        };
        confirmation.setOnClickListener(v -> showIme.run());
        confirmation.postDelayed(showIme, 120);
        TextView install = panel.positive;
        install.setEnabled(false);
        filterObscuredTouches(install);
        confirmation.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable value) {
                install.setEnabled(code.contentEquals(value));install.setAlpha(install.isEnabled()?1f:.45f);
            }
        });
        install.setOnClickListener(view -> {
            if (!active(activity) || submitted[0] || !dialog.isShowing() || !code.contentEquals(confirmation.getText())) return;
            if (pending(activity)) {
                dialog.dismiss();
                checkPending(activity);
                return;
            }
            submitted[0] = true;
            dialog.dismiss();
            request(activity, "apply", file,current,route,r14);
        });
    }

    private static void offerRestore(Activity activity, boolean incomplete) {
        String message = incomplete
                ? text("작업 완료를 확인하지 못했습니다. 재부팅하지 마세요. 저장된 원본으로 복원할 수 있습니다.",
                        "The operation did not complete. Do not restart. You can restore the saved original.")
                : QaLocale.text(Locale.getDefault(),"기록과 검증이 끝났습니다. 적용하려면 재부팅하세요. 재부팅 전에는 이전 커널로 복원할 수 있습니다.",
                    "Written and verified. Restart to apply, or restore the previous kernel before restarting.",
                    "書き込みと検証が完了しました。再起動で適用します。再起動前なら復元できます。",
                    "写入和验证已完成。重启后生效，重启前可还原。","寫入與驗證完成。重新啟動後生效，重新啟動前可還原。",
                    "Đã ghi và xác minh. Khởi động lại để áp dụng hoặc khôi phục trước khi khởi động lại.",
                    "Запись и проверка завершены. Перезагрузите устройство или восстановите прежнее ядро до перезагрузки.");
        String restore=QaLocale.text(Locale.getDefault(),"이전 커널로 되돌리기","Revert to previous kernel",
            "以前のカーネルに戻す","恢复上一个内核","還原先前的核心","Khôi phục nhân trước","Вернуть предыдущее ядро");
        if(incomplete){
            KernelPanel dialog=KernelPanel.message(activity,title(),message,restore,()->confirmRestore(activity));
            filterObscuredTouches(dialog.positive);
            return;
        }
        KernelPanel panel=KernelPanel.staged(activity,title(),message,restore,
            ()->confirmRestore(activity),()->rebootStaged(activity));
        filterObscuredTouches(panel.positive);
        filterObscuredTouches(panel.restore);
    }
    private static void rebootStaged(Activity a){
        if(!pending(a)){show(a,verifyAgain());return;}
        run(a,text("커널 상태 확인 중…","Checking kernel status…"),verifyAgain(),
            ()->KernelIdentity.inspect(a,false,true),id->{
                if(!pending(a)||id.image==null||!("STAGED "+id.image.name).equals(id.state)){
                    show(a,verifyAgain());return;
                }
                if(!BUSY.compareAndSet(false,true)){show(a,verifyAgain());return;}
                try{
                    PowerManager power=a.getSystemService(PowerManager.class);
                    if(power!=null){power.reboot(null);return;}
                }catch(RuntimeException denied){}finally{BUSY.set(false);}
                show(a,QaLocale.text(Locale.getDefault(),"전원 메뉴에서 태블릿을 다시 시작하세요.",
                    "Restart the tablet from the power menu.","電源メニューからタブレットを再起動してください。",
                    "请从电源菜单重启平板电脑。","請從電源選單重新啟動平板電腦。","Hãy khởi động lại máy tính bảng từ menu nguồn.",
                    "Перезагрузите планшет через меню питания."));
            },ignored->{});
    }

    private static void confirmRestore(Activity activity) {
        KernelPanel dialog=KernelPanel.message(activity,title(),
                QaLocale.text(Locale.getDefault(),"방금 기록한 커널을 취소하고 이전 커널로 되돌릴까요? 완료될 때까지 재부팅하지 마세요.",
                    "Cancel the new kernel and restore the previous one? Do not restart until this finishes.",
                    "新しいカーネルを取り消して以前のカーネルに戻しますか？完了まで再起動しないでください。",
                    "取消新内核并恢复上一个内核？完成前请勿重启。","取消新核心並還原先前的核心？完成前請勿重新啟動。",
                    "Hủy nhân mới và khôi phục nhân trước? Không khởi động lại cho đến khi hoàn tất.",
                    "Отменить установку нового ядра и вернуть предыдущее? Дождитесь завершения без перезагрузки."),
                text("복원", "Restore"),()->request(activity,"restore",null));
        dialog.dlg.setCanceledOnTouchOutside(true);
        filterObscuredTouches(dialog.positive);
    }

    private static String status(String state) {
        switch (state) {
            case "ABI":return text("32비트 앱 지원을 확인하지 못했습니다. 커널 상태를 확인하세요.",
                    "32-bit app support could not be verified. Check kernel status.");
            case "LIVE_VERIFIED": return text("현재 커널은 검증됐습니다. 이전 작업의 복원 기록을 확인할 수 없어 설치와 재부팅은 보류됩니다.",
                    "Current kernel verified. Installation and restart are on hold because the previous recovery record could not be verified.");
            case "READY": return text("커널 상태를 확인했습니다. 설치와 재부팅 보류가 해제되었습니다.",
                    "Kernel status verified. Installation and restart are no longer on hold.");
            case "CONFIRMED": return text("현재 부팅 성공을 기록했습니다.","Current boot success was recorded.");
            case "NO_OBSERVATION": case "INVALID_REPLY": return text("커널 서비스에서 현재 부팅 정보를 확인하지 못했습니다.",
                    "The kernel service could not verify the current boot information.")+"\n\n"+verifyAgain();
            case "PRIVATE": case "PERMISSION": return text("커널 서비스가 작업 기록에 접근할 수 없습니다.",
                    "The kernel service cannot access the operation record.")+"\n\n"+verifyAgain();
            case "SOURCE": case "LAYOUT": return text("현재 부팅 이미지 또는 파티션 구성이 작업 기록과 일치하지 않습니다.",
                    "The boot image or partition layout does not match the operation record.")+"\n\n"+verifyAgain();
            case "READ": case "IO": return text("커널 서비스에서 작업 정보를 읽거나 저장하지 못했습니다.",
                    "The kernel service could not read or save operation data.")+"\n\n"+verifyAgain();
            case "UNCONFIRMED": return text("현재 A 슬롯의 부팅 성공 기록을 확인하지 못했습니다.",
                    "Boot success could not be confirmed for the current A slot.") + "\n\n" + verifyAgain();
            case "CURRENT": return title();
            case "RESTORED": return text("저장된 원래 커널을 복원했습니다.", "The saved original kernel was restored.");
            case "BACKUP": case "JOURNAL": case "STOP_RESCUE": return text("복원 상태를 검증하지 못했습니다. 재부팅하지 마세요. 전원을 유지하고 PC 복구를 준비하세요.",
                    "Restore could not be verified. Do not restart. Keep the device powered on and prepare PC recovery.");
            case "SLOT": return text("현재 부팅 슬롯의 안전 조건을 확인할 수 없습니다.",
                    "The current boot slot could not be confirmed safe for the update.");
            case "BOOT": return text("지원되는 부팅 상태를 확인할 수 없습니다.",
                    "A supported boot state could not be confirmed.");
            case "BUSY": return text("커널 서비스가 다른 작업을 처리하고 있습니다.",
                    "The kernel service is handling another operation.") + "\n\n" + verifyAgain();
            case "WAIT": return text("재부팅 후 처음 잠금을 해제한 시점부터 2분이 지나면 다시 확인하세요.",
                    "Try again two minutes after the first unlock following a restart.");
            case "BASE": return text("현재 부팅 이미지와 검증 정보를 대조하지 못했습니다.",
                    "The current boot image could not be matched to its verification data.");
            case "BATTERY": return QaLocale.text(Locale.getDefault(),
                "커널을 바꾸려면 배터리가 35% 이상이거나, 15% 이상에서 충전 중이어야 합니다.",
                "Changing the kernel needs a battery level of at least 35%, or at least 15% while charging.",
                "カーネルの変更には、35% 以上の電池残量、または充電中で 15% 以上が必要です。",
                "更换内核需要电量至少为 35%，或在充电时至少为 15%。",
                "更換核心需要電量至少為 35%，或在充電時至少為 15%。",
                "Để đổi nhân, pin phải còn ít nhất 35%, hoặc ít nhất 15% khi đang sạc.",
                "Для смены ядра нужен заряд не менее 35% или не менее 15% при зарядке.");
            case "SPACE": return text("설치와 복원에 필요한 저장 공간이 부족합니다.",
                    "There is not enough storage for installation and recovery.");
            case "MODEL": return text("이 기종은 지원하지 않습니다.", "This device model is unsupported.");
            case "NO_SERVICE": return text("이 ROM에서 커널 업데이트 서비스를 찾을 수 없습니다.",
                    "The kernel update service is unavailable on this ROM.");
            case "AUTH": return text("커널 서비스에서 요청 인증을 거부했습니다.",
                    "The kernel service rejected the request authorization.");
            case "REVISION": case "ASSET": return text("검증된 커널 패키지를 확인할 수 없습니다.",
                    "A verified kernel package could not be confirmed.");
            default: return text("커널 서비스의 결과를 확인하지 못했습니다.",
                    "The kernel service result could not be confirmed.") + "\n\n" + verifyAgain();
        }
    }
}
