[한국어](../README.md) · [English](README.en.md) · [日本語](README.ja.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · **[Tiếng Việt](README.vi.md)** · [Русский](README.ru.md)

![One UI 9.0 · Android 17 dành cho TB371FC](../assets/banner.svg)

# One UI 9.0 · Lenovo Xiaoxin Pad Pro 12.7 (2023)

Đây là bản ROM Android 17 không chính thức **chỉ dành cho TB371FC**, được chuyển thể từ One UI 9.0 trên Galaxy Tab S9+ (SM-X810). Lenovo và Samsung không phát hành bản firmware này.

**[TB371FC Flash cho Windows](https://github.com/arkinu19/TB371FC-Flash/releases/latest)** · [Hướng dẫn sử dụng TB371FC Flash v1.1.0](https://github.com/arkinu19/TB371FC-Flash/blob/main/docs/README.vi.md) · [OTA mới nhất](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/latest) · [Hướng dẫn sử dụng OTA](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/docs/README.vi.md) · [Toàn bộ nhật ký thay đổi](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases)

> [!WARNING]
> **Kiểm tra mã model và sao lưu dữ liệu sang một thiết bị khác trước khi cài đặt.** Dù có cùng kích thước màn hình, chỉ cài đặt trên TB371FC. Cài đặt đầy đủ và khôi phục ZUI sẽ xóa dữ liệu trong bộ nhớ trong. Dữ liệu cũng có thể bị xóa khi thay đổi trạng thái khóa của bộ nạp khởi động.

## Tôi cần tệp nào?

| Trạng thái hiện tại | Cách thực hiện đề xuất |
| --- | --- |
| Cài lần đầu từ ZUI gốc hoặc cài mới | Chọn [Cài đặt đầy đủ R10 qua EDL](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r10) trong TB371FC Flash cho Windows. Gói này đi kèm nhân gốc đã tối ưu **OneUI9-Optimized**. Cài đặt đầy đủ sẽ xóa dữ liệu trong bộ nhớ trong. OTA chỉ dùng để cập nhật ROM đã cài. |
| Đang dùng ROM này từ R7 trở lên | Trên máy tính bảng, mở **Cài đặt → Cập nhật phần mềm** và cài [gói OTA tích lũy R10 · v27](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v27) từ kho phát hành chính thức. Bạn có thể cài trực tiếp mà không cần qua từng phiên bản trung gian. |
| Đang dùng R5 hoặc R6 | Áp dụng bản vá R7 phù hợp với bản đang cài rồi mới cập nhật qua OTA. **Bản cập nhật delta từ R5 lên R7 chỉ dành cho R5 EDL Relock**. Nếu GitHub không có bản vá đó, hãy dùng tệp ZIP tương ứng trên máy tính. |
| Khôi phục hệ điều hành gốc của Lenovo | Chọn [Khôi phục đầy đủ ZUI 16.0.474](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474). Thao tác này sẽ xóa dữ liệu trong bộ nhớ trong. |

## R9.3 và các bản cập nhật trước đó

| Phiên bản | Thay đổi chính |
| --- | --- |
| [R9.3 · v26](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v26) | Cải thiện khả năng tương thích khi kết nối Smart View. Có thể dùng 1080p ở 60 fps trên màn hình tương thích hoặc chọn 30 fps trong menu của ứng dụng cập nhật. Do thiếu hỗ trợ HDCP, không thể phát video được bảo vệ bằng DRM khi phản chiếu màn hình không dây. |
| [R9.2 · v25](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v25) | Trong cuộc trò chuyện báo lỗi, bạn có thể xem các mục chẩn đoán được yêu cầu và cho phép hoặc từ chối gửi. |
| [R9.1 · v24](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v24) | Giữ cài đặt zRAM sau khi khởi động lại và sửa lỗi truyền tệp, ảnh khi tắt gỡ lỗi USB. |
| [R9 · v23](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v23) | Khôi phục hiển thị mức sử dụng pin, hỗ trợ dùng đồng thời Dolby Atmos và bộ cân bằng âm thanh Samsung, cải thiện nhận diện khuôn mặt và hỗ trợ dùng nút bút làm tẩy trong Samsung Notes (đã kiểm tra trên BTP-131). |

<details>
<summary>Những thay đổi chính từ R5 đến R8.2</summary>

- **R5–R6** · Công cụ cài đặt dựa trên ZUI 16.0.474, tích hợp OTA vào ứng dụng Cài đặt, cải thiện nhận diện khuôn mặt và khả năng duy trì ghép nối Bluetooth
- **R7–R7.6** · Hỗ trợ thẻ SD định dạng exFAT, bàn di chuột ảo DeX, bàn di chuột trên bàn phím chính hãng và phím Alt phải để chuyển giữa tiếng Hàn và tiếng Anh. Bổ sung chẩn đoán bút và cải thiện thu âm khi quay video bằng camera
- **[R8](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v20)–[R8.1](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v21)** · Hỗ trợ 7 ngôn ngữ và ghép nối lại Smart View. Sửa âm thanh HDMI trong DeX và vị trí chạm của Khoanh tròn để tìm kiếm khi xoay ngang màn hình
- **[R8.2](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v22)** · Hỗ trợ [so sánh trạng thái bản vá](https://github.com/arkinu19/TB371FC-OneUI9-OTA/tree/main/patch-catalogs) và ghi nhật ký chẩn đoán thiết bị trong tối đa 3 phút

</details>

## Báo lỗi

Vào **Cài đặt → Cập nhật phần mềm → Báo lỗi** và ghi rõ phiên bản đã cài, các bước tái hiện lỗi và mã model của thiết bị đã kết nối. Nếu gặp lỗi 403 khi trả lời một yêu cầu hỗ trợ hiện có, hãy tạo yêu cầu mới và ghi kèm mã của yêu cầu trước đó. Không đăng tệp chẩn đoán hoặc thông tin cá nhân lên diễn đàn công khai.

[Mã nguồn công cụ flash](https://github.com/arkinu19/TB371FC-Flash) · [Cách thêm firmware vào danh sách](../flasher/README.md)
