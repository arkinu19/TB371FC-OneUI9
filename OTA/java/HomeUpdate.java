package com.idm.fotaagent.enabler.ui.userinit;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.UserManager;
import java.io.File;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * A separately updated One UI Home hides the launcher of this ROM. Only the system uninstaller removes that update,
 * after its own confirmation. The built-in version is older, so Android also clears the home screen data.
 */
final class HomeUpdate {
    static final int REQUEST=0x4b56;
    static final String HOME="com.sec.android.app.launcher";
    static final String BUILT_IN="/system/priv-app/TouchWizHome_2017/TouchWizHome_2017.apk";
    private static final String ASSET="assets/tb084/files"+BUILT_IN;
    enum State { READY, RESTART, UPDATED }

    final State state;
    final String path;
    final long changed;
    private HomeUpdate(State state,String path,long changed){this.state=state;this.path=path;this.changed=changed;}

    /** prepared: the built-in file is the launcher packed in this app, so removing the update is enough. */
    static State judge(String path,boolean system,boolean updated,boolean prepared){
        if(path==null||!system||!prepared)return State.RESTART;
        if(!updated)return BUILT_IN.equals(path)?State.READY:State.RESTART;
        return path.startsWith("/data/app/")&&path.endsWith("/base.apk")&&!path.contains("/../")?State.UPDATED:State.RESTART;
    }
    /** Call off the main thread. */
    static HomeUpdate read(Context c){
        try(ZipFile own=new ZipFile(c.getApplicationInfo().sourceDir)){
            PackageInfo p=c.getPackageManager().getPackageInfo(HOME,0);
            ApplicationInfo app=p.applicationInfo;
            ZipEntry packed=own.getEntry(ASSET);
            return new HomeUpdate(judge(app.sourceDir,(app.flags&ApplicationInfo.FLAG_SYSTEM)!=0,
                (app.flags&ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0,
                packed!=null&&packed.getSize()>0&&new File(BUILT_IN).length()==packed.getSize()),app.sourceDir,p.lastUpdateTime);
        }catch(Exception unavailable){return new HomeUpdate(State.RESTART,null,0);}
    }
    /** Nothing was replaced while the warning was open. */
    boolean same(HomeUpdate now){
        return state==State.UPDATED&&now.state==State.UPDATED&&path.equals(now.path)&&changed==now.changed;
    }
    private static boolean allowed(Activity a){
        UserManager users=a.getSystemService(UserManager.class);
        return !a.isFinishing()&&!a.isDestroyed()&&users!=null&&users.isSystemUser()&&users.isUserUnlocked()
            &&!users.hasUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS)
            &&!users.hasUserRestriction(UserManager.DISALLOW_APPS_CONTROL)
            &&a.checkSelfPermission(Manifest.permission.REQUEST_DELETE_PACKAGES)==PackageManager.PERMISSION_GRANTED;
    }
    private static String t(Context c,String ko,String en,String ja,String hans,String hant,String vi,String ru){
        return QaLocale.text(c.getResources().getConfiguration().getLocales().get(0),ko,en,ja,hans,hant,vi,ru);
    }
    static String action(Context c){
        return t(c,"One UI 홈 업데이트 제거","Uninstall One UI Home updates","One UI ホームの更新を削除","卸载 One UI 主屏幕更新",
            "解除安裝 One UI 主畫面更新","Gỡ bản cập nhật One UI Home","Удалить обновления One UI Home");
    }
    static String hint(Context c){
        return t(c,"One UI 홈이 따로 업데이트되어 사용할 수 없습니다. 아래에서 업데이트를 제거하세요.",
            "Not available because One UI Home was updated separately. Uninstall its updates below.",
            "One UI ホームが個別に更新されているため使用できません。下のボタンで更新を削除してください。",
            "One UI 主屏幕已单独更新，因此无法使用。请在下方卸载其更新。",
            "One UI 主畫面已單獨更新，因此無法使用。請在下方解除安裝其更新。",
            "Không dùng được vì One UI Home đã được cập nhật riêng. Hãy gỡ bản cập nhật ở bên dưới.",
            "Недоступно: One UI Home обновлён отдельно. Удалите его обновления ниже.");
    }
    private static AlertDialog.Builder dialog(Activity a){return OtaSurface.dialog(a).setTitle(action(a));}
    private static void notice(Activity a,String message){
        if(!a.isFinishing()&&!a.isDestroyed())dialog(a).setMessage(message).setPositiveButton(android.R.string.ok,null).show();
    }
    static void blocked(Activity a){
        notice(a,t(a,"지금은 제거할 수 없습니다. 기기 정책과 사용자 제한을 확인한 뒤 다시 시도하세요.",
            "Can't uninstall now. Check the device policy and user restrictions, then try again.",
            "現在は削除できません。端末のポリシーとユーザー制限を確認してから、もう一度お試しください。",
            "目前无法卸载。请检查设备策略和用户限制后重试。","目前無法解除安裝。請檢查裝置政策與使用者限制後再試一次。",
            "Hiện không gỡ được. Hãy kiểm tra chính sách thiết bị và hạn chế người dùng rồi thử lại.",
            "Сейчас удалить нельзя. Проверьте политику устройства и ограничения пользователя и повторите попытку."));
    }
    void confirm(Activity a,Runnable review){
        if(state!=State.UPDATED||!allowed(a)){blocked(a);return;}
        AlertDialog d=dialog(a).setMessage(t(a,
            "One UI 홈의 업데이트를 제거하고 내장 버전으로 되돌립니다.\n\n"
                +"홈 화면의 앱 배치, 폴더, 위젯과 홈 화면 설정이 모두 초기화되며 되돌릴 수 없습니다. 보안 폴더 등 다른 사용자도 함께 초기화될 수 있습니다.\n\n"
                +"다음 시스템 화면에 One UI 홈의 업데이트를 제거하거나 기본 버전으로 바꾼다고 표시될 때만 확인하세요. 그 밖의 내용이면 취소하세요.",
            "This removes the One UI Home updates and goes back to the built-in version.\n\n"
                +"Your home screen layout, folders, widgets and home screen settings will be erased. This can't be undone. Other users, such as Secure Folder, may be reset too.\n\n"
                +"Only confirm if the next system prompt says to uninstall updates or restore the factory version of One UI Home. Otherwise cancel.",
            "One UI ホームの更新を削除し、内蔵バージョンに戻します。\n\n"
                +"ホーム画面の配置、フォルダー、ウィジェット、ホーム画面の設定がすべて初期化され、元に戻せません。セキュリティフォルダーなど他のユーザーも初期化されることがあります。\n\n"
                +"次のシステム画面に One UI ホームの更新の削除、または出荷時バージョンへの変更と表示された場合のみ確認してください。それ以外はキャンセルしてください。",
            "这将卸载 One UI 主屏幕的更新并恢复为内置版本。\n\n"
                +"主屏幕布局、文件夹、小组件和主屏幕设置将全部清除，且无法撤销。安全文件夹等其他用户也可能被重置。\n\n"
                +"仅当接下来的系统提示为卸载 One UI 主屏幕更新或恢复出厂版本时才确认，否则请取消。",
            "這會解除安裝 One UI 主畫面的更新並還原為內建版本。\n\n"
                +"主畫面配置、資料夾、小工具和主畫面設定將全部清除，且無法復原。安全資料夾等其他使用者也可能被重設。\n\n"
                +"僅在接下來的系統提示為解除安裝 One UI 主畫面更新或還原原廠版本時才確認，否則請取消。",
            "Thao tác này gỡ các bản cập nhật One UI Home và quay về phiên bản có sẵn.\n\n"
                +"Bố cục màn hình chính, thư mục, tiện ích và cài đặt màn hình chính sẽ bị xóa và không thể hoàn tác. Người dùng khác như Thư mục bảo mật cũng có thể bị đặt lại.\n\n"
                +"Chỉ xác nhận nếu màn hình hệ thống tiếp theo ghi gỡ cập nhật hoặc khôi phục bản gốc của One UI Home. Nếu không, hãy hủy.",
            "Обновления One UI Home будут удалены, вернётся встроенная версия.\n\n"
                +"Расположение значков, папки, виджеты и настройки главного экрана будут стёрты без возможности восстановления. У других пользователей, например в защищённой папке, данные тоже могут сброситься.\n\n"
                +"Подтверждайте, только если следующий системный запрос предлагает удалить обновления или вернуть заводскую версию One UI Home. Иначе отмените."))
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(t(a,"동의하고 계속","Agree and continue","同意して続行","同意并继续","同意並繼續","Đồng ý và tiếp tục","Согласиться и продолжить"),
                (x,button)->review.run()).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }
    @SuppressWarnings("deprecation") // Same fixed system confirmation as PhotoAssist.
    static void open(Activity a){
        try{
            if(!allowed(a)){blocked(a);return;}
            a.startActivityForResult(new Intent(Intent.ACTION_UNINSTALL_PACKAGE,Uri.fromParts("package",HOME,null))
                .setClassName("com.google.android.packageinstaller","com.android.packageinstaller.UninstallerActivity")
                .putExtra(Intent.EXTRA_RETURN_RESULT,true),REQUEST);
        }catch(RuntimeException unavailable){blocked(a);}
    }
    /** After the system prompt closed. Never opens a confirmation again. */
    void finished(Activity a){
        if(a.isFinishing()||a.isDestroyed())return;
        if(state==State.UPDATED){
            notice(a,t(a,"업데이트가 제거되지 않았습니다. 바뀐 것은 없습니다.","The updates weren't removed. Nothing changed.",
                "更新は削除されませんでした。変更はありません。","更新未被卸载，没有任何更改。","更新未被解除安裝，沒有任何變更。",
                "Bản cập nhật chưa được gỡ. Không có gì thay đổi.","Обновления не удалены. Ничего не изменилось."));
            return;
        }
        String done=state==State.READY
            ?t(a,"업데이트를 제거했습니다. 이제 클래식 DeX를 켤 수 있습니다.","Updates removed. You can turn on classic DeX now.",
                "更新を削除しました。クラシック DeX をオンにできます。","已卸载更新，现在可以开启经典 DeX。","已解除安裝更新，現在可以開啟經典 DeX。",
                "Đã gỡ bản cập nhật. Giờ bạn có thể bật DeX cổ điển.","Обновления удалены. Теперь можно включить классический DeX.")
            :t(a,"상태를 확인하지 못했습니다. 재부팅한 뒤 다시 확인하세요.","Couldn't confirm the result. Restart and check again.",
                "結果を確認できませんでした。再起動してからもう一度確認してください。","无法确认结果，请重启后再次检查。","無法確認結果，請重新啟動後再次檢查。",
                "Không xác nhận được kết quả. Hãy khởi động lại rồi kiểm tra lại.","Не удалось подтвердить результат. Перезагрузите планшет и проверьте снова.");
        if(state!=State.READY){notice(a,done);return;}
        dialog(a).setMessage(done+"\n\n"+t(a,
            "Galaxy Store가 One UI 홈을 다시 업데이트하면 클래식 DeX를 쓸 수 없습니다. 상세 화면의 더보기에서 자동 업데이트를 해제하세요.",
            "Classic DeX stops working if Galaxy Store updates One UI Home again. On its app page, open More and uncheck Auto update.",
            "Galaxy Store が One UI ホームを再び更新すると、クラシック DeX は使えなくなります。詳細画面のその他から自動更新をオフにしてください。",
            "如果 Galaxy Store 再次更新 One UI 主屏幕，经典 DeX 将无法使用。请在详情页的“更多”中取消自动更新。",
            "如果 Galaxy Store 再次更新 One UI 主畫面，經典 DeX 將無法使用。請在詳細頁面的「更多」中取消自動更新。",
            "Nếu Galaxy Store cập nhật lại One UI Home, DeX cổ điển sẽ không dùng được. Trong trang ứng dụng, mở Thêm và tắt Tự động cập nhật.",
            "Если Galaxy Store снова обновит One UI Home, классический DeX перестанет работать. На странице приложения откройте «Ещё» и отключите автообновление."))
            .setNegativeButton(android.R.string.ok,null)
            .setPositiveButton(QaLocale.get(a.getResources().getConfiguration().getLocales().get(0),"photo_open"),(x,button)->{
                try{
                    a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("samsungapps://ProductDetail/"+HOME))
                        .setPackage("com.sec.android.app.samsungapps"));
                }catch(RuntimeException unavailable){blockedStore(a);}
            }).show();
    }
    private static void blockedStore(Activity a){
        notice(a,t(a,"Galaxy Store에서 One UI 홈을 직접 검색하세요.","Search Galaxy Store for One UI Home.","Galaxy Store で One UI ホームを検索してください。",
            "请在 Galaxy Store 中搜索 One UI 主屏幕。","請在 Galaxy Store 中搜尋 One UI 主畫面。","Hãy tìm One UI Home trong Galaxy Store.","Найдите One UI Home в Galaxy Store."));
    }
}
