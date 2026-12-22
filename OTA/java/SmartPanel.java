package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.Executor;

final class SmartPanel {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    // Service command names are omitted from the public source.
    private static final String READ="",CHANGE="",REPLY="";
    private final Activity a;
    private final DeviceSettingsPage page;
    private final TextView summary;
    private final int pad;
    private final int col;
    private int generation;
    private String state;
    private static final String[][] TEXT={
        {"화면 공유 프레임레이트","Mirroring frame rate","ミラーリングのフレームレート","投屏帧率","投影幀率","Tốc độ khung hình","Частота кадров"},
        {"연결 대기시간","Connection timeout","接続の待ち時間","连接等待时间","連線等待時間","Thời gian chờ","Время ожидания"},
        {"다음 연결부터 적용됩니다.","Applies to your next connection.","次の接続から適用します。","下次连接时生效","下次連線時生效","Áp dụng khi kết nối lại","При следующем подключении"},
        {"저장하지 못했습니다. 다시 확인하세요.","Save failed. Check again.","保存できませんでした。","未能保存","未能儲存","Không thể lưu","Не удалось сохранить"},
        {"자동","Auto","自動","自动","自動","Tự động","Авто"},
        {"초"," s"," 秒"," 秒"," 秒"," giây"," с"}
    };
    SmartPanel(Activity a,DeviceSettingsPage page,TextView summary){
        this.a=a; this.page=page; this.summary=summary;
        pad=Math.round(a.getResources().getDisplayMetrics().density*16);
        col=QaLocale.column(SmartViewWaitUi.locale(a))-1;
    }
    String t(int i){return TEXT[i][col];}
    static String request(String op)throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    void query(View row,String change){
        int g=++generation;
        String old=state;
        if(change!=null)page.closeMenu();
        summary.setText(SmartViewWaitUi.status(a));
        IO.execute(()->{
            String result=null;
            boolean ok=false;
            try{
                if(change!=null){
                    String ack=request(CHANGE);
                    result=request(READ);
                    ok=result.equals(ack)&&result.equals(REPLY+change);
                }else{result=request(READ);ok=true;}
            }catch(Exception e){try{result=request(READ);}catch(Exception ignored){}}
            String value=result;
            boolean confirmed=ok;
            a.runOnUiThread(()->{
                if(g!=generation||!page.isOpen()||!summary.isAttachedToWindow())return;
                state=value;
                if(value==null){summary.setText(SmartViewWaitUi.label(a,-1));return;}
                String[] parts=value.split(" ");
                int wait=Integer.parseInt(parts[2]);
                summary.setText(parts[1]+" fps  ·  "+(wait==0?t(4)+" (6 / 9"+t(5)+")":wait+t(5)));
                if(change!=null)Toast.makeText(a,t(confirmed?2:3),Toast.LENGTH_SHORT).show();
                else if(row!=null)show(row,Integer.parseInt(parts[1]),wait);
            });
        });
    }
    private TextView label(String s,boolean bold){
        TextView tv=new TextView(a);tv.setTextSize(bold?15:13);tv.setText(s);
        if(bold)tv.setTypeface(null,1);
        tv.setPadding(0,pad/2,0,pad/2);return tv;
    }
    private void show(View row,int fps,int seconds){
        LinearLayout box=new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);box.setPadding(pad,pad, pad,pad);
        box.addView(label(t(0),true));
        RadioGroup rg=new RadioGroup(a);
        for(int n:new int[]{30,60}){
            RadioButton b=new RadioButton(a);b.setText(n+" fps");b.setMinHeight(pad*3);
            b.setId(View.generateViewId());rg.addView(b);b.setChecked(n==fps);
        }
        box.addView(rg);
        box.addView(label(t(1),true));
        String[] labels=new String[26];labels[0]=t(4)+" (6 / 9"+t(5)+")";
        for(int i=1;i<labels.length;i++)labels[i]=(i+5)+t(5);
        final int[] selection={seconds>=6&&seconds<=30?seconds-5:0};
        Button wait=new Button(a,null,android.R.attr.borderlessButtonStyle);
        wait.setAllCaps(false);wait.setText(labels[selection[0]]+"  ▾");
        wait.setOnClickListener(v->OtaPicker.show(a,v,t(1),labels,selection[0],i->{
            selection[0]=i;wait.setText(labels[i]+"  ▾");
        }));
        box.addView(wait,-1,-2);
        box.addView(label(t(2),false));
        Button save=new Button(a,null,android.R.attr.borderlessButtonStyle);
        save.setText(android.R.string.ok);save.setOnClickListener(v->{
            int sec=selection[0];
            int selected=rg.getCheckedRadioButtonId()==rg.getChildAt(0).getId()?30:60;
            save.setEnabled(false);
            query(null,selected+" "+(sec==0?0:sec+5));
        });
        box.addView(save,-1,-2);
        page.showMenu(row,box,"Smart View",360);
    }
}
