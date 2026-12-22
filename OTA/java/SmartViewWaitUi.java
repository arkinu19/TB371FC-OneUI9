package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Editable only after actual capability and value return from the system service. */
final class SmartViewWaitUi {
    private SmartViewWaitUi(){}
    static Locale locale(Activity a){return a.getResources().getConfiguration().getLocales().get(0);}
    static String status(Activity a){return QaLocale.text(locale(a),"지원 확인 중…","Checking support…",
       "対応を確認中…","正在确认支持…","正在確認支援…","Đang kiểm tra hỗ trợ…","Проверка поддержки…");}
    static String label(Activity a,int unavailable){return R11OtaAuthority.readUnavailable(a);}
}
