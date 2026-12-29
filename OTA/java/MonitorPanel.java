package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Resolution and refresh rate of a connected monitor. The root service undoes a mode nobody confirmed. */
final class MonitorPanel implements DisplayManager.DisplayListener {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    private static final int SECONDS=15;
    private final Activity a;
    private final DeviceSettingsPage page;
    private final TextView summary;
    private final DisplayManager manager;
    private final Handler main=new Handler(Looper.getMainLooper());
    private PopupWindow picker;
    private AlertDialog question;
    private boolean busy;

    MonitorPanel(Activity a,DeviceSettingsPage page,TextView summary){
        this.a=a;this.page=page;this.summary=summary;
        manager=a.getSystemService(DisplayManager.class);
        summary.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){manager.registerDisplayListener(MonitorPanel.this,main);refresh();}
            @Override public void onViewDetachedFromWindow(View v){manager.unregisterDisplayListener(MonitorPanel.this);}
        });
        refresh();
    }
    private static String t(Activity a,String... text){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),text[0],text[1],text[2],text[3],text[4],text[5],text[6]);
    }
    static String title(Activity a){
        return t(a,"외부 모니터 해상도·주사율","External monitor mode","外部モニターの解像度・リフレッシュレート","外接显示器分辨率和刷新率","外接螢幕解析度與更新率","Độ phân giải, tần số quét màn hình ngoài","Разрешение и частота внешнего монитора");
    }
    static String label(int width,int height,float rate){
        int whole=Math.round(rate);
        String hz=Math.abs(rate-whole)<.02f?Integer.toString(whole):String.format(Locale.US,"%.2f",rate);
        return Math.max(width,height)+"×"+Math.min(width,height)+" · "+hz+"Hz";
    }
    private static String label(Display.Mode m){return label(m.getPhysicalWidth(),m.getPhysicalHeight(),m.getRefreshRate());}
    private List<Display> monitors(){
        List<Display> found=new ArrayList<>();
        for(Display d:manager.getDisplays())if(d.getDisplayId()!=Display.DEFAULT_DISPLAY&&d.isValid())found.add(d);
        return found;
    }
    void refresh(){
        StringBuilder text=new StringBuilder();
        for(Display d:monitors())text.append(text.length()==0?"":"\n").append(d.getName()).append(" · ").append(label(d.getMode()));
        summary.setText(text.length()>0?text:t(a,"모니터를 연결하면 설정할 수 있습니다.","Connect a monitor to use this setting.","モニターを接続すると設定できます。","连接显示器后即可设置。","連接螢幕後即可設定。","Kết nối màn hình để dùng cài đặt này.","Подключите монитор, чтобы изменить настройку."));
    }
    @Override public void onDisplayAdded(int id){refresh();}
    @Override public void onDisplayRemoved(int id){refresh();}
    @Override public void onDisplayChanged(int id){refresh();}
    void dismiss(){
        if(picker!=null){picker.dismiss();picker=null;}
        if(question!=null)question.dismiss();
    }
    void open(){
        if(busy)return;
        List<Display> found=monitors();
        if(found.isEmpty()){Toast.makeText(a,summary.getText(),Toast.LENGTH_SHORT).show();return;}
        if(found.size()==1){choose(found.get(0));return;}
        String[] names=new String[found.size()];
        for(int i=0;i<names.length;i++)names[i]=found.get(i).getName()+" · "+label(found.get(i).getMode());
        if(picker!=null)picker.dismiss();
        picker=OtaPicker.choices(a,summary,title(a),null,names,-1,i->choose(found.get(i)));
    }
    private void choose(Display d){
        if(!d.isValid()){refresh();return;}
        Display.Mode[] all=d.getSupportedModes().clone();
        Arrays.sort(all,(x,y)->{
            long area=(long)y.getPhysicalWidth()*y.getPhysicalHeight()-(long)x.getPhysicalWidth()*x.getPhysicalHeight();
            return area!=0?Long.signum(area):Float.compare(y.getRefreshRate(),x.getRefreshRate());
        });
        List<Display.Mode> modes=new ArrayList<>();List<String> names=new ArrayList<>();
        names.add(t(a,"자동 (모니터 기본값)","Automatic (monitor default)","自動（モニターの既定値）","自动（显示器默认值）","自動（螢幕預設值）","Tự động (mặc định của màn hình)","Автоматически (по умолчанию)"));
        String now=label(d.getMode());int selected=0;
        for(Display.Mode m:all){
            String name=label(m);if(names.contains(name))continue;
            names.add(name);modes.add(m);if(name.equals(now))selected=names.size()-1;
        }
        final int current=selected;
        if(picker!=null)picker.dismiss();
        picker=OtaPicker.choices(a,summary,d.getName(),t(a,
            "모니터가 지원하는 값만 표시합니다. 변경한 뒤 15초 안에 유지를 누르지 않으면 이전 값으로 돌아갑니다.",
            "Only modes this monitor reports are listed. A change is undone unless you keep it within 15 seconds.",
            "モニターが対応する値のみ表示します。15秒以内に維持を選ばないと元に戻ります。",
            "仅显示显示器支持的模式。更改后 15 秒内未选择保留，将恢复原设置。",
            "僅顯示螢幕支援的模式。變更後 15 秒內未選擇保留，將還原設定。",
            "Chỉ hiển thị chế độ màn hình hỗ trợ. Thay đổi sẽ được hoàn tác nếu bạn không giữ lại trong 15 giây.",
            "Показаны только режимы монитора. Изменение отменяется, если не подтвердить его за 15 секунд."),
            names.toArray(new String[0]),selected,i->{
                if(i==0)send("auto "+d.getDisplayId(),null);
                else if(i!=current){
                    Display.Mode m=modes.get(i-1);
                    send("try "+d.getDisplayId()+" "+m.getPhysicalWidth()+" "+m.getPhysicalHeight()+" "+m.getRefreshRate(),()->confirm(d.getDisplayId(),label(m)));
                }
            });
    }
    private void send(String command,Runnable next){
        busy=true;
        IO.execute(()->{
            boolean done=false;
            try{done="MONITOR OK".equals(DexPanel.exchange("monitor-v1 "+command));}catch(Exception ignored){}
            final boolean ok=done;
            main.post(()->{
                busy=false;
                if(a.isFinishing()||a.isDestroyed())return;
                refresh();
                if(ok&&next!=null)next.run();
                if(!ok)Toast.makeText(a,t(a,"모니터 설정을 바꾸지 못했습니다.","Could not change the monitor mode.","モニターの設定を変更できませんでした。","无法更改显示器设置。","無法變更螢幕設定。","Không thể thay đổi chế độ màn hình.","Не удалось изменить режим монитора."),Toast.LENGTH_LONG).show();
            });
        });
    }
    private String left(String mode,int s){
        return mode+"\n\n"+t(a,s+"초 뒤 이전 값으로 돌아갑니다.","Going back in "+s+" seconds.",s+"秒後に元に戻ります。",s+" 秒后恢复原设置。",s+" 秒後還原設定。","Hoàn tác sau "+s+" giây.","Возврат через "+s+" с.");
    }
    private void confirm(int id,String mode){
        if(!page.isOpen()){send("undo "+id,null);return;}
        boolean[] keep={false};int[] seconds={SECONDS};
        AlertDialog d=OtaSurface.dialog(a).setTitle(t(a,"이 화면을 유지할까요?","Keep this display mode?","この表示を維持しますか？","保留此显示模式？","保留此顯示模式？","Giữ chế độ này?","Сохранить этот режим?"))
            .setMessage(left(mode,SECONDS))
            .setPositiveButton(t(a,"유지","Keep","維持","保留","保留","Giữ","Сохранить"),(x,w)->keep[0]=true)
            .setNegativeButton(t(a,"되돌리기","Undo","元に戻す","恢复","還原","Hoàn tác","Отменить"),null).create();
        question=d;
        Runnable tick=new Runnable(){@Override public void run(){
            if(!d.isShowing())return;
            if(--seconds[0]<=0){d.dismiss();return;}
            d.setMessage(left(mode,seconds[0]));main.postDelayed(this,1000);
        }};
        d.setOnDismissListener(x->{main.removeCallbacks(tick);question=null;send((keep[0]?"keep ":"undo ")+id,null);});
        d.show();main.postDelayed(tick,1000);
    }
}
