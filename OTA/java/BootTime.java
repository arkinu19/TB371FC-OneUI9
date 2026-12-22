package com.idm.fotaagent.enabler.ui.userinit;

import java.util.Locale;

final class BootTime {
    static String label(long elapsed, Locale lang, boolean showReady) {
        long seconds=(Math.max(0L,120000L-elapsed)+999L)/1000L;
        if(seconds==0)return showReady?QaLocale.text(lang,"잠금 해제 후 대기 시간이 끝났습니다.","The wait after unlocking is over.",
            "ロック解除後の待ち時間が終了しました。","解锁后的等待时间已结束。","解鎖後的等待時間已結束。",
            "Đã hết thời gian chờ sau khi mở khóa.","Ожидание после разблокировки завершено."):"";
        String title=QaLocale.text(lang,"커널 변경 대기 시간","Time until kernel changes are available",
            "カーネル変更まで","距可更换内核还有","距離可變更核心還有",
            "Thời gian chờ để đổi nhân","До возможности сменить ядро");
        return title+"  "+String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
    }
}
