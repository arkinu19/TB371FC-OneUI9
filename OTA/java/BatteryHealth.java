package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.os.BatteryManager;

/** What the battery still holds against its design capacity, from the same system value Samsung's own page uses. */
final class BatteryHealth{
    private static final int SEM_BSOH=107;
    private BatteryHealth(){}
    private static String t(Activity a,String... text){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),text[0],text[1],text[2],text[3],text[4],text[5],text[6]);
    }
    /** 1..100, or -1 when the tablet gives no value. */
    static int percent(Activity a){
        try{
            long[] value=(long[])BatteryManager.class.getMethod("semGetValuesAsLong",int.class).invoke(a.getSystemService(BatteryManager.class),SEM_BSOH);
            if(value!=null&&value.length>0&&value[0]>0&&value[0]<=100)return (int)value[0];
        }catch(Exception|LinkageError ignored){}
        return -1;
    }
    static String title(Activity a){return t(a,"배터리 성능 상태","Battery health","バッテリーの状態","电池健康度","電池健康度","Tình trạng pin","Состояние батареи");}
    static String hint(Activity a){return t(a,
        "처음 설계된 용량을 100%로 볼 때 지금 완전히 충전할 수 있는 양입니다. 태블릿의 배터리 측정 칩이 추정한 값이며, 충전과 사용에 따라 조금씩 바뀔 수 있습니다.",
        "How much the battery can hold now, compared with its design capacity. The tablet's battery gauge estimates this value, and it can change slightly as you charge and use the tablet.",
        "設計容量を100%としたときの、現在の満充電容量です。タブレットのバッテリー測定チップによる推定値で、充電や使用により少し変わることがあります。",
        "以设计容量为 100%，表示电池现在能充入的电量。此数值由平板电脑的电量计芯片估算，会随充电和使用略有变化。",
        "以設計容量為 100%，表示電池目前能充入的電量。此數值由平板電腦的電量計晶片估算，會隨充電和使用略有變化。",
        "Lượng pin có thể sạc đầy hiện nay so với dung lượng thiết kế. Giá trị này do chip đo pin của máy ước tính và có thể thay đổi đôi chút khi sạc và sử dụng.",
        "Сколько заряда батарея вмещает сейчас по сравнению с расчётной ёмкостью. Значение оценивает контроллер батареи планшета; оно может немного меняться при зарядке и использовании.");}
}
