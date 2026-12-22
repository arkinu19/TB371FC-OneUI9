package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.widget.Toast;
import java.util.Locale;

/** Require the screen-lock secret itself when relaxing the matching policy. */
final class FaceCredential {
    private FaceCredential(){}
    static void confirm(Activity a,Runnable apply){
        if(a.isFinishing() || a.isDestroyed())return;
        Locale l=a.getResources().getConfiguration().getLocales().get(0);
        String title=QaLocale.text(l,"얼굴 인식 기준 낮추기","Lower face match threshold","顔認証の基準を下げる",
            "降低人脸匹配阈值","降低臉部比對門檻","Giảm ngưỡng nhận diện khuôn mặt","Снизить порог распознавания лица");
        String unavailable=QaLocale.text(l,"화면 잠금을 확인할 수 없어 기준을 변경하지 않았습니다.",
            "Screen lock verification unavailable. Threshold unchanged.","画面ロックを確認できないため、変更しませんでした。",
            "无法验证屏幕锁定，未更改阈值。","無法驗證螢幕鎖定，未變更門檻。","Không xác minh được khóa màn hình. Ngưỡng không đổi.",
            "Не удалось проверить блокировку экрана. Порог не изменён.");
        final int method=BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        try{
            if(a.getSystemService(BiometricManager.class).canAuthenticate(method)!=BiometricManager.BIOMETRIC_SUCCESS){
                Toast.makeText(a,unavailable,Toast.LENGTH_LONG).show();
                return;
            }
            new BiometricPrompt.Builder(a).setTitle(title).setAllowedAuthenticators(method).build()
                .authenticate(new CancellationSignal(),a.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                        if(!a.isFinishing() && !a.isDestroyed()
                           && result.getAuthenticationType()==BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL)
                            apply.run();
                    }
                    @Override public void onAuthenticationError(int error,CharSequence message){
                        if(!a.isFinishing() && !a.isDestroyed() && message!=null)
                            Toast.makeText(a,message,Toast.LENGTH_SHORT).show();
                    }
                });
        }catch(RuntimeException e){Toast.makeText(a,unavailable,Toast.LENGTH_LONG).show();}
    }
}
