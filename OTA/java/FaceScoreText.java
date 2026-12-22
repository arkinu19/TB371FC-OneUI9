package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;

enum FaceScoreText {
    TITLE("얼굴 인식","Face recognition","顔認証","面部识别","臉部辨識","Nhận diện khuôn mặt","Распознавание лица"),
    SECTION("보안","Security","セキュリティ","安全","安全性","Bảo mật","Безопасность"),
    NOTE("연속한 두 번의 비교가 모두 기준을 넘어야 인증됩니다. 시도마다 가장 높은 연속 비교에서 둘 중 낮은 점수를 표시합니다. 성공률만으로 타인 오인식 여부를 알 수 없습니다.",
         "Two comparisons in a row must reach the threshold. Each attempt shows the lower score of its best pair. The success rate cannot identify false accepts.",
         "連続する2回の比較が両方とも基準を満たすと認証されます。各試行で最も高い組の低い方のスコアを表示します。成功率だけでは他人の誤認証は判定できません。",
         "连续两次比对均达到阈值才会通过。每次显示最佳一组中较低的分数。仅凭成功率无法判断是否误认他人。","連續兩次比對均達到門檻才會通過。每次顯示最佳一組中較低的分數。僅憑成功率無法判斷是否誤認他人。",
         "Hai lần so sánh liên tiếp đều phải đạt ngưỡng. Mỗi lần thử hiển thị điểm thấp hơn của cặp tốt nhất. Tỷ lệ thành công không cho biết có nhận nhầm người khác hay không.",
         "Два сравнения подряд должны достичь порога. Для каждой попытки показан меньший балл лучшей пары. Доля успехов не выявляет ложные допуски."),
    HINT("인증 기준 조절 및 최근 인증 기록","Threshold and recent attempts","認証基準と最近の履歴","认证阈值和最近记录","驗證門檻與近期紀錄","Ngưỡng xác thực và lịch sử gần đây","Порог и история проверок"),
    LIMIT("인증 기준","Threshold","認証基準","认证阈值","驗證門檻","Ngưỡng xác thực","Порог"),
    CURRENT("현재 기준","Current threshold","現在の基準","当前阈值","目前門檻","Ngưỡng hiện tại","Текущий порог"),
    WARNING("기준을 낮추면 다른 사람의 얼굴로도 잠금이 해제될 위험이 커집니다.","A lower threshold increases the risk of someone else unlocking your device with their face.","基準を下げると、他人の顔でロックが解除される危険性が高まります。","降低阈值会增加他人通过面部识别解锁设备的风险。","降低門檻會增加他人透過臉部辨識解鎖裝置的風險。","Giảm ngưỡng làm tăng nguy cơ người khác mở khóa thiết bị bằng khuôn mặt của họ.","При снижении порога возрастает риск того, что другой человек разблокирует устройство своим лицом."),
    LOWER("기준 낮추기","Lower threshold","基準を下げる","降低阈值","降低門檻","Giảm ngưỡng","Снизить порог"),
    RESET("기본값 복원","Restore default","初期値に戻す","恢复默认值","還原預設值","Khôi phục mặc định","По умолчанию"),
    APPLY("적용","Apply","適用","应用","套用","Áp dụng","Применить"),
    REFRESH("새로고침","Refresh","更新","刷新","重新整理","Làm mới","Обновить"),
    CLEAR("기록 삭제","Clear history","履歴を削除","删除记录","刪除紀錄","Xóa lịch sử","Очистить историю"),
    QUESTION("모든 얼굴 인증 기록을 삭제할까요? 등록한 얼굴과 학습 표본은 유지됩니다.","Clear all attempts? Enrolled faces and learned samples will be kept.","認証履歴をすべて削除しますか？登録した顔と学習用のサンプルは保持されます。","删除所有面部认证记录？将保留已录入的面部和学习样本。","要刪除所有臉部驗證紀錄嗎？已登錄的臉部和學習樣本將會保留。","Xóa tất cả lịch sử xác thực? Dữ liệu khuôn mặt đã đăng ký và mẫu đã học sẽ được giữ lại.","Очистить историю проверок? Зарегистрированные лица и образцы для обучения сохранятся."),
    HISTORY("최근 인증 기록 · 최대 100건","Recent attempts · up to 100","最近の認証履歴・最大100件","最近认证记录 · 最多100条","最近驗證紀錄 · 最多100筆","Lịch sử gần đây · tối đa 100 lần","История · до 100 проверок"),
    NONE("기록이 없습니다.","No attempts yet.","履歴はありません。","暂无记录","尚無紀錄","Chưa có lịch sử.","История пуста."),
    STATS("비교가 완료된 시도","Completed comparisons","比較が完了した試行","已完成比对的尝试","已完成比對的嘗試","Lần so sánh hoàn tất","Завершённые сравнения"),
    PASS("성공","Success","成功","成功","成功","Thành công","Успех"),
    FAIL("실패","Failed","失敗","失败","失敗","Thất bại","Отказ"),
    NO_SCORE("비교 불가","No comparison","比較不可","无法比对","無法比對","Không thể so sánh","Нет сравнения"),
    RAW("원본","Original","元のスコア","原始分数","原始分數","Điểm gốc","Исходный балл"),
    FINAL("최종","Final","最終スコア","最终分数","最終分數","Điểm cuối","Итог"),
    WAIT("확인 중…","Checking…","確認中…","正在检查…","檢查中…","Đang kiểm tra…","Проверка…"),
    ERROR("요청을 완료하지 못했습니다. 새로고침해 주세요.","Request failed. Refresh to check again.","処理できませんでした。更新してください。","请求失败，请刷新。","要求失敗，請重新整理。","Yêu cầu thất bại. Hãy làm mới.","Не удалось выполнить запрос. Обновите данные."),
    NO_FACE("얼굴 미검출","No face detected","顔を検出できません","未检测到面部","未偵測到臉部","Không phát hiện khuôn mặt","Лицо не обнаружено"),
    QUALITY("화질 부족","Low image quality","画質不足","图像质量不足","影像品質不足","Ảnh chất lượng thấp","Низкое качество снимка"),
    CAMERA("카메라 오류","Camera error","カメラエラー","相机错误","相機錯誤","Lỗi camera","Ошибка камеры"),
    CANCEL("취소됨","Cancelled","キャンセル","已取消","已取消","Đã hủy","Отменено"),
    CHANGED("등록 정보 변경","Enrollment changed","登録情報の変更","录入信息已更改","登錄資訊已變更","Thông tin đăng ký đã đổi","Регистрация изменена"),
    STORAGE("저장소 오류","Storage error","ストレージエラー","存储错误","儲存錯誤","Lỗi bộ nhớ","Ошибка хранилища"),
    EMPTY("등록된 얼굴 없음","No enrolled face","顔の登録なし","未录入面部","未登錄臉部","Chưa đăng ký khuôn mặt","Лицо не зарегистрировано"),
    CALLBACK("결과 전달 오류","Result delivery failed","結果の送信エラー","结果传递失败","傳送結果失敗","Không gửi được kết quả","Ошибка передачи результата"),
    TIMEOUT("시간 초과","Timed out","タイムアウト","超时","逾時","Hết thời gian","Время истекло"),
    OTHER("인증 오류","Authentication error","認証エラー","认证错误","驗證錯誤","Lỗi xác thực","Ошибка проверки");

    private final String[] labels;
    FaceScoreText(String ko,String en,String ja,String hans,String hant,String vi,String ru){
        labels=new String[]{ko,en,ja,hans,hant,vi,ru};
    }
    String get(Context c){
        return labels[QaLocale.column(c.getResources().getConfiguration().getLocales().get(0))-1];
    }
}
