package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.Context;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** One UI 7 style desktop for the DeX mode of the tablet itself. The launcher applies every change at once. */
final class ClassicDexPanel {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    private final Activity a;
    private final DeviceSettingsPage page;
    private final TextView summary;
    private final Switch toggle;
    private final SeekBar[] bars=new SeekBar[3];
    private final TextView[] names=new TextView[3];
    private LinearLayout sizes;
    private TextView remove;
    private ClassicDexChoice choice;
    private boolean ready, rendering, tracking;

    ClassicDexPanel(Activity a,DeviceSettingsPage page,TextView summary,Switch toggle){
        this.a=a;this.page=page;this.summary=summary;this.toggle=toggle;
        choice=stored();
        toggle.setContentDescription(title(a));
        toggle.setEnabled(false);
        toggle.setOnCheckedChangeListener((b,on)->{if(!rendering)save(choice.turn(on));});
    }
    private static String t(Context c,String ko,String en,String ja,String hans,String hant,String vi,String ru){
        return QaLocale.text(c.getResources().getConfiguration().getLocales().get(0),ko,en,ja,hans,hant,vi,ru);
    }
    static String title(Context c){
        return t(c,"클래식 DeX 사용","Use classic DeX","クラシック DeX を使用","使用经典 DeX","使用經典 DeX",
            "Dùng DeX cổ điển","Классический DeX");
    }
    static String hint(Context c){
        return t(c,"OneUI7 스타일의 태블릿 DeX 모드로 변경합니다.",
            "Changes the tablet's DeX mode to the One UI 7 style.",
            "タブレットの DeX モードを One UI 7 スタイルに変更します。",
            "将平板电脑的 DeX 模式改为 One UI 7 风格。",
            "將平板電腦的 DeX 模式改為 One UI 7 風格。",
            "Đổi chế độ DeX của máy tính bảng sang kiểu One UI 7.",
            "Режим DeX на планшете в стиле One UI 7.");
    }
    private String label(int which){
        if(which==ClassicDexChoice.BAR)return t(a,"작업표시줄 크기","Taskbar size","タスクバーのサイズ","任务栏大小","工作列大小",
            "Kích thước thanh tác vụ","Размер панели задач");
        if(which==ClassicDexChoice.ICON)return t(a,"앱 아이콘 크기","App icon size","アプリアイコンのサイズ","应用图标大小","應用程式圖示大小",
            "Kích thước biểu tượng ứng dụng","Размер значков приложений");
        return t(a,"글씨 크기","Text size","文字サイズ","文字大小","文字大小","Cỡ chữ","Размер текста");
    }
    private ClassicDexChoice stored(){
        return ClassicDexChoice.read(Settings.System.getString(a.getContentResolver(),ClassicDexChoice.KEY));
    }
    private void save(ClassicDexChoice next){
        String value=next.text();
        boolean ok=value.equals(choice.text());
        if(!ok)try{
            ok=Settings.System.putString(a.getContentResolver(),ClassicDexChoice.KEY,value)&&value.equals(stored().text());
        }catch(RuntimeException refused){ok=false;}
        if(ok)choice=next;
        else{
            choice=stored();
            Toast.makeText(a,t(a,"저장하지 못했습니다. 다시 시도하세요.","Couldn't save. Try again.","保存できませんでした。もう一度お試しください。",
                "保存失败，请重试。","儲存失敗，請再試一次。","Không lưu được. Hãy thử lại.","Не удалось сохранить. Повторите попытку."),
                Toast.LENGTH_SHORT).show();
        }
        render();
    }
    void toggleFromRow(){
        if(remove.getVisibility()==View.VISIBLE)removeUpdate();
        else if(toggle.isEnabled())toggle.toggle();
    }

    private int dp(int n){return OtaSurface.dp(a,n);}
    void addSizes(LinearLayout group){
        boolean night=OtaSurface.night(a);
        remove=new TextView(a);
        remove.setText(HomeUpdate.action(a)+"  ›");remove.setTextSize(15);remove.setTextColor(OtaSurface.accent(night));
        remove.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        remove.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);remove.setMinHeight(dp(48));
        remove.setPadding(dp(72),0,dp(19),dp(8));remove.setFocusable(true);
        remove.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName(android.widget.Button.class.getName());
            }
        });
        remove.setOnClickListener(v->removeUpdate());remove.setVisibility(View.GONE);
        group.addView(remove,-1,-2);
        sizes=new LinearLayout(a);sizes.setOrientation(LinearLayout.VERTICAL);
        sizes.setPadding(dp(72),0,dp(19),dp(12));
        for(int i=0;i<bars.length;i++){
            int which=i;
            TextView name=names[i]=new TextView(a);
            name.setTextSize(14);name.setTextColor(OtaSurface.ink(night));name.setGravity(Gravity.START);
            name.setPadding(0,dp(6),0,0);
            // The slider itself says the same thing.
            name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            sizes.addView(name,-1,-2);
            SeekBar bar=bars[i]=new SeekBar(a);
            bar.setMax(ClassicDexChoice.steps(which));bar.setKeyProgressIncrement(1);
            bar.setContentDescription(label(which));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar s,int step,boolean user){
                    show(which,ClassicDexChoice.percent(which,step));
                    if(user&&!tracking)commit(which);
                }
                public void onStartTrackingTouch(SeekBar s){tracking=true;}
                public void onStopTrackingTouch(SeekBar s){tracking=false;commit(which);}
            });
            sizes.addView(bar,-1,dp(44));
        }
        group.addView(sizes,-1,-2);
        render();
    }
    private void commit(int which){
        int percent=ClassicDexChoice.percent(which,bars[which].getProgress());
        if(!rendering&&ready&&choice.on)save(choice.resize(which,percent));
    }
    private void show(int which,int percent){
        names[which].setText(label(which)+"   "+percent+"%");
        bars[which].setStateDescription(percent+"%");
    }
    private void render(){
        rendering=true;
        toggle.setEnabled(ready);toggle.setChecked(ready&&choice.on);
        boolean usable=ready&&choice.on;
        for(int i=0;i<bars.length;i++){
            bars[i].setEnabled(usable);
            bars[i].setProgress(ClassicDexChoice.step(i,choice.size(i)));
            show(i,ClassicDexChoice.percent(i,bars[i].getProgress()));
        }
        sizes.setAlpha(usable?1f:.45f);
        rendering=false;
    }
    /** The matching launcher is mounted by the updater one restart after the update. */
    void query(){inspect(home->{});}
    /** The system uninstaller closed. */
    void returned(){inspect(home->home.finished(a));}

    private void inspect(java.util.function.Consumer<HomeUpdate> next){
        IO.execute(()->{
            HomeUpdate home=HomeUpdate.read(a);
            a.runOnUiThread(()->{
                if(!page.isOpen()||!summary.isAttachedToWindow())return;
                ready=home.state==HomeUpdate.State.READY;
                boolean updated=home.state==HomeUpdate.State.UPDATED;
                summary.setText(updated?HomeUpdate.hint(a):ready?hint(a):t(a,
                    "아직 준비되지 않았습니다. 재부팅한 뒤에도 이 안내가 보이면 이 기기에서는 사용할 수 없습니다.",
                    "Not ready yet. If this still appears after a restart, it isn't available on this device.",
                    "まだ準備ができていません。再起動後もこの案内が表示される場合、この端末では使用できません。",
                    "尚未就绪。如果重启后仍显示此提示，则此设备无法使用。",
                    "尚未就緒。如果重新啟動後仍顯示此提示，則此裝置無法使用。",
                    "Chưa sẵn sàng. Nếu vẫn thấy thông báo này sau khi khởi động lại, thiết bị này không dùng được.",
                    "Ещё не готово. Если это сообщение останется после перезагрузки, функция недоступна на этом устройстве."));
                toggle.setVisibility(updated?View.GONE:View.VISIBLE);
                sizes.setVisibility(updated?View.GONE:View.VISIBLE);
                remove.setVisibility(updated?View.VISIBLE:View.GONE);
                render();
                next.accept(home);
            });
        });
    }
    // Checked again after the warning, in case the store replaced the app meanwhile.
    private void removeUpdate(){
        inspect(before->{
            if(before.state!=HomeUpdate.State.UPDATED)return;
            before.confirm(a,()->inspect(now->{
                if(before.same(now))HomeUpdate.open(a);
                else HomeUpdate.blocked(a);
            }));
        });
    }
}
