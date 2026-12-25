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
| Đang dùng ROM này | Xem mục **Cách cập nhật lên R13 và hướng dẫn EDL** bên dưới. |
| Khôi phục hệ điều hành gốc của Lenovo | Chọn [Khôi phục đầy đủ ZUI 16.0.474](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/zui-edl-16.0.474). Thao tác này sẽ xóa dữ liệu trong bộ nhớ trong. |

## Cách cập nhật lên R13 và hướng dẫn EDL

[R13 OTA v36](https://github.com/arkinu19/TB371FC-OneUI9-OTA/releases/tag/v36) · [Ghi chú phát hành đầy đủ](https://github.com/arkinu19/TB371FC-OneUI9-OTA/blob/main/release-notes/R13/vi.md)

- **Từ R12.2 không cần PC.** Hãy cài trực tiếp trong Cập nhật phần mềm → Kiểm tra cập nhật.
- **Từ R12.1 trở xuống, hãy dùng PC và làm theo các bước sau.** Vùng dữ liệu người dùng không bị ghi.
  1. Chạy [Flash](https://github.com/arkinu19/TB371FC-Flash/releases/latest) bản mới nhất trên PC Windows.
  2. Chọn mục phù hợp với EDL đã cài gần nhất.
     - R9.3, R10, R10 Flash, R11.1, R11.3, R12, R12.2: [cập nhật EDL R13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13) trong mục Cập nhật qua EDL. Kernel hiện tại được giữ nguyên.
     - R4.3, R5, R7: [ép cập nhật R13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-force-r13-k64). Cần Flash 2.0.1 trở lên. Kernel được thay bằng v7 không root (#64) và root bị gỡ.
  3. Sau khi máy khởi động, mở Cập nhật phần mềm, chọn **tải lại phiên bản mới nhất** và cài R13 OTA một lần. Tính năng Remaster của Thư viện, giới hạn sạc và gõ để bật màn hình cần bước này.
  4. Sau khi khởi động lại, chờ thông báo đã sẵn sàng, khởi động lại thêm một lần rồi xem Cài đặt thiết bị → Kiểm tra bản vá.
- **Nếu muốn cài mới hoàn toàn,** hãy dùng [bản cài đầy đủ R13](https://github.com/arkinu19/TB371FC-OneUI9/releases/tag/oneui9-edl-r13-full). Toàn bộ dữ liệu sẽ bị xóa.
- **Hãy sao lưu dữ liệu quan trọng trước.** Các gói EDL đã qua kiểm tra trên PC nhưng chưa được cài thử trên máy thật.
- **Sau khi cài R13 EDL, không thể dùng ứng dụng để quay lại R12.2 hoặc cũ hơn.** Nếu cài R13 bằng ứng dụng thì vẫn quay lại được.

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
