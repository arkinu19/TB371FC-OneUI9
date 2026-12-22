package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.content.*;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Only user-selected switches use the 120 Hz bridge. Android owns idle and thermal policy. */
final class PanelRate implements DisplayManager.DisplayListener {
    private static final String LOW="min_refresh_rate", HIGH="peak_refresh_rate";
    private static final AtomicBoolean busy=new AtomicBoolean();
    private final Activity a;
    private final DisplayManager dm;
    private final ContentResolver cr;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TextView summary;
    private final int col;
    private static final String[][] L={
        {"화면 주사율","Refresh rate","画面のリフレッシュレート","屏幕刷新率","螢幕更新率","Tần số quét","Частота обновления"},
        {"자동","Automatic","自動","自动","自動","Tự động","Авто"},
        {"최대","Up to","最大","最高","最高","Tối đa","До"},
        {"고정","Fixed","固定","固定","固定","Cố định","Фикс."},
        {"고급 · 고정 모드","Advanced · Fixed rate","詳細設定 · 固定","高级 · 固定","進階 · 固定","Nâng cao · Cố định","Дополнительно · Фикс."},
        {"현재","Current","現在","当前","目前","Hiện tại","Сейчас"},
        {"사용자 설정","Custom","カスタム","自定义","自訂","Tùy chỉnh","Другая"},
        {"설정을 적용하지 못했습니다.","Could not apply setting.","変更できませんでした。","未能应用设置","無法套用設定","Không thể áp dụng","Не удалось применить"},
        {"시스템 설정 변경을 허용한 뒤 다시 선택하세요.","Allow system settings changes, then select again.","設定の変更を許可して再度選択してください。","允许修改系统设置后重试","允許修改系統設定後重試","Cho phép thay đổi cài đặt rồi thử lại","Разрешите изменение настроек и повторите"},
        {"복구 실패 · 주사율을 확인하세요.","Restore failed. Check refresh rate.","復元失敗。設定を確認してください。","恢复失败，请检查刷新率","還原失敗，請檢查更新率","Lỗi khôi phục, hãy kiểm tra","Проверьте частоту. Восстановление не удалось"},
        {"고정 모드는 전력 소모가 늘 수 있습니다.","Fixed rates may use more power.","固定時は消費電力が増える場合があります。","固定模式可能增加耗电量","固定模式可能增加耗電量","Chế độ cố định có thể tốn pin hơn","Расход энергии может возрасти"}
    };
    PanelRate(Activity host){
        a=host; cr=a.getContentResolver();dm=a.getSystemService(DisplayManager.class);
        col=QaLocale.column(a.getResources().getConfiguration().getLocales().get(0))-1;
    }
    private String t(int i){return L[i][col];}
    String title(){return t(0);}
    void refresh(){update();}
    private Display display(){return dm.getDisplay(Display.DEFAULT_DISPLAY);}
    private int current(){Display d=display();return d==null?0:Math.round(d.getMode().getRefreshRate());}
    private boolean supports(int rate){
        Display d=display();
        if(d==null||a.getDisplay()==null||a.getDisplay().getDisplayId()!=0)return false;
        Display.Mode active=d.getMode();
        for(Display.Mode m:d.getSupportedModes())
            if(m.getPhysicalWidth()==active.getPhysicalWidth()&&m.getPhysicalHeight()==active.getPhysicalHeight()
              &&Math.abs(m.getRefreshRate()-rate)<0.2)return true;
        return false;
    }
    private String read(String key){return Settings.System.getString(cr,key);}
    private static int number(String s){
        try{return s==null?0:Math.round(Float.parseFloat(s));}catch(NumberFormatException e){return -1;}
    }
    private int mode(){
        int l=number(read(LOW)),h=number(read(HIGH));
        if(l==0&&h==0)return 0;
        if(h==120||h==144){
            if(l==0)return h;
            if(l==h)return -h;
        }
        return 1;
    }
    private String label(int v){
        if(v==0)return t(1);
        if(v==1)return t(6);
        return t(v<0?3:2)+" "+Math.abs(v)+" Hz";
    }
    String status(){return label(mode())+"  ·  "+t(5)+" "+current()+" Hz";}
    void bind(TextView tv){
        summary=tv;
        tv.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){dm.registerDisplayListener(PanelRate.this,ui);update();}
            public void onViewDetachedFromWindow(View v){dm.unregisterDisplayListener(PanelRate.this);}
        });
    }
    private void update(){if(summary!=null&&summary.isAttachedToWindow()&&!busy.get())summary.setText(status());}
    public void onDisplayChanged(int id){if(id==0)update();}
    public void onDisplayAdded(int id){}
    public void onDisplayRemoved(int id){}
    void show(DeviceSettingsPage page,View row,boolean advanced){
        if(busy.get())return;
        update();
        LinearLayout list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*a.getResources().getDisplayMetrics().density);
        list.setPadding(pad,0,pad,pad/2);
        if(advanced){TextView hint=new TextView(a);hint.setText(t(10));list.addView(hint);}
        int selected=mode();
        for(int choice:advanced?new int[]{-120,-144}:new int[]{0,120,144}){
            RadioButton b=new RadioButton(a);b.setText(label(choice));b.setChecked(selected==choice);
            b.setMinHeight(pad*5/2);b.setEnabled(choice==0||supports(120)&&supports(Math.abs(choice)));
            b.setOnClickListener(v->{page.closeMenu();apply(choice,false,page::refreshRateSwitch);});list.addView(b,-1,-2);
        }
        if(!advanced){
            Button more=new Button(a,null,android.R.attr.borderlessButtonStyle);
            more.setText(t(4)+"  ›");more.setAllCaps(false);more.setOnClickListener(v->{show(page,row,true);});
            list.addView(more,-1,-2);
        }
        page.showMenu(row,list,advanced?t(4):title(),360);
    }
    private void write(String key,String value){
        if(java.util.Objects.equals(read(key),value))return;
        if(!Settings.System.putString(cr,key,value)||!java.util.Objects.equals(read(key),value))
            throw new IllegalStateException(key);
    }
    private void waitFor(int hz){
        for(int i=0;i<30;i++){
            if(current()==hz){SystemClock.sleep(100);if(current()==hz)return;}
            SystemClock.sleep(60);
        }
        throw new IllegalStateException("mode");
    }
    private void pair(String low,String high){
        if(number(low)>number(read(HIGH))){write(HIGH,high);write(LOW,low);}
        else {write(LOW,low);write(HIGH,high);}
    }
    private void change(int choice){
        int hz=Math.abs(choice);
        if(hz>0&&(!supports(120)||!supports(hz)))throw new IllegalStateException();
        if(hz==144||current()==144||number(read(HIGH))==144){
            write(HIGH,"120.0");write(LOW,"120.0");waitFor(120);
        }
        if(hz==0){write(HIGH,null);write(LOW,null);}
        else{
            String value=hz+".0";
            write(HIGH,value);write(LOW,value);waitFor(hz);
            if(choice>0)write(LOW,null);
        }
        if(mode()!=choice)throw new IllegalStateException("readback");
    }
    boolean adaptive144(){return mode()==144;}
    void watch(View v,Runnable refresh){
        android.database.ContentObserver obs=new android.database.ContentObserver(ui){
            @Override public void onChange(boolean self){if(!busy.get())refresh.run();}
        };
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View view){
                cr.registerContentObserver(Settings.System.getUriFor(LOW),false,obs);
                cr.registerContentObserver(Settings.System.getUriFor(HIGH),false,obs);
                refresh.run();
            }
            public void onViewDetachedFromWindow(View view){cr.unregisterContentObserver(obs);}
        });
    }
    boolean canToggle144(){return !busy.get() && (adaptive144() || (supports(120)&&supports(144)));}
    void toggle144(boolean turnOn,Runnable refreshed){
        if(turnOn==adaptive144()){refreshed.run();return;}
        apply(turnOn?144:0,true,refreshed);
    }
    private void apply(int choice,boolean shortcut,Runnable refreshed){
        if(!Settings.System.canWrite(a)){
            refreshed.run();
            Toast.makeText(a,t(8),Toast.LENGTH_LONG).show();
            try{a.startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,Uri.parse("package:"+a.getPackageName())));}
            catch(ActivityNotFoundException|SecurityException missing){Toast.makeText(a,t(7),Toast.LENGTH_LONG).show();}
            return;
        }
        if(!busy.compareAndSet(false,true)){refreshed.run();return;}
        if(summary!=null)summary.setText("…");
        new Thread(()->{
            int error=0;
            try{
                String low=read(LOW),high=read(HIGH);
                SharedPreferences previous=a.getSharedPreferences("ui_frame_rate",Context.MODE_PRIVATE);
                try{
                    if(shortcut && choice==0){
                        if(!adaptive144())throw new IllegalStateException("mode changed");
                        if(previous.getBoolean("saved",false)){
                            String l=previous.getString("low",null),h=previous.getString("high",null);
                            int saved=previous.getInt("mode",0);
                            if(saved!=1)change(saved);
                            else change(0);
                            pair(l,h);
                            if(!java.util.Objects.equals(read(LOW),l)||!java.util.Objects.equals(read(HIGH),h))
                                throw new IllegalStateException("restore");
                        }else change(0);
                        previous.edit().clear().apply();
                    }else{
                        int before=mode();
                        change(choice);
                        if(shortcut)previous.edit().clear().putBoolean("saved",true)
                            .putInt("mode",before).putString("low",low).putString("high",high).apply();
                        else previous.edit().clear().apply();
                    }
                }
                catch(RuntimeException failure){
                    error=7;
                    try{pair(low,high);}catch(RuntimeException lost){error=9;}
                }
            }catch(RuntimeException denied){error=7;}
            finally{
                busy.set(false);
                final int message=error;
                ui.post(()->{update();if(!a.isDestroyed()){refreshed.run();if(message!=0)Toast.makeText(a,t(message),Toast.LENGTH_LONG).show();}});
            }
        },"DisplayRate").start();
    }
}
