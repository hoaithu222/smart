# Bài nộp cuối kỳ: Thẻ sinh viên sử dụng Smart Card (Nhóm 1 – L02)

Soạn ngày 30/12/2026. Hạn gửi bản mềm: **chậm nhất 02/01/2027** (trước buổi báo cáo 2 ngày).

## Có gì trong thư mục

| Tệp | Dùng để |
|---|---|
| `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.docx` | Quyển báo cáo, 38 trang (cô cho tối đa 40), 2 chương, bảng phân công ở trang cuối |
| `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.pdf` | Bản PDF của quyển trên |
| `HUONG-DAN-CHAY.md` | Hướng dẫn chạy, được chép vào thư mục project trong gói nộp |
| `cap/sinhvien.cap` | Applet dựng ngày 30/12/2026, Off-Card Verifier 0 lỗi |
| `tao-goi-nop.ps1` | Gom Word, PDF, video và project sạch thành một tệp zip |

Theo ghi chép buổi học 16/12 (`cuoi-ky/README.md`), cô yêu cầu báo cáo 15–20 phút, không slide, chỉ demo phần mềm, nên thư mục không có tệp trình chiếu.

## Nhóm cần làm trước khi nộp

- [ ] **Điền trang Phân công công việc** (các ô tô vàng): xác nhận phần việc từng người, phần trăm đóng góp, điểm dự kiến. Phần việc đang ghi lấy từ bản đề xuất trong `06-ap-dung-kinh-nghiem-phan-cong.md`, nhóm chưa chốt.
- [ ] **Chạy phiên bản hiện tại trên JCIDE.** Bản đã chạy trên JCIDE là bản 02/12, chưa có PBKDF2, bắt đổi PIN và khóa khôi phục. Chạy xong thì sửa đoạn mở đầu mục 2.5, dòng cuối mục 2.9.2 và phần Hướng phát triển.
- [ ] **Quay lại video demo**, đặt tên `video-demo.mp4` trong thư mục này. Video cũ ở `bao-cao/video/` quay trước 18/12 nên không có màn đổi PIN lần đầu và cấp lại PIN.
- [ ] Mở Word, nhấn Ctrl+A rồi F9 để cập nhật mục lục, lưu, xuất lại PDF cùng tên.
- [ ] Đọc lại cả quyển. Cô hỏi bất kỳ ai về bất kỳ mục nào.

## Dựng tệp nộp

```powershell
powershell -ExecutionPolicy Bypass -File tao-goi-nop.ps1
```

Còn thiếu mục nào thì lệnh báo và dừng. Thêm `-Thu` để dựng thử. Kết quả nằm trong `goi-nop/`, thư mục này và `video-demo.mp4` không đưa lên git.

Gói chỉ lấy các tệp mã nguồn mà git đang theo dõi, nên không có mật khẩu SQL (`app.local.properties`), khóa trường (`escrow.key`) và tệp CSDL.

## Đối chiếu yêu cầu của cô

| Yêu cầu | Trạng thái |
|---|---|
| Quyển báo cáo tối đa 40 trang, tập trung thiết kế và thực nghiệm | Đạt, 38 trang |
| Cuối báo cáo có phân công, phần trăm đóng góp, điểm dự kiến | Có bảng, **chờ nhóm điền** |
| Project | Có, script tự gom |
| Video demo | **Chờ quay lại** |
| Tên tệp `L02_Nhóm 1_…`, nén một tệp | Script tự đặt |
