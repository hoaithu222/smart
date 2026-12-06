# Mở phần mềm Thẻ sinh viên chỉ bằng chuột và ô Search

Video làm theo từng bước (khoảng 3 phút): [video/huong-dan-mo-phan-mem.mp4](video/huong-dan-mo-phan-mem.mp4).

## Hai lối tắt đã tạo trong menu Start

| Gõ vào ô Search | Bấm vào kết quả | Mở cái gì |
|---|---|---|
| `the sinh` | **The Sinh Vien 1 - JCIDE the ao** | JCIDE với dự án `TheSinhVien` |
| `the sinh` | **The Sinh Vien 2 - Phan mem** | Phần mềm máy tính (không hiện cửa sổ lệnh) |

Muốn khỏi phải tìm: bấm chuột phải vào kết quả → **Pin to Start** hoặc **Pin to taskbar**.

SQL Server tự chạy cùng Windows, không phải mở.

## Thứ tự mở

1. Mở **The Sinh Vien 1**, chờ JCIDE tải xong (khoảng một phút). Chỉ bấm mở một lần.
2. Menu **Tool → IDE Options** → đánh dấu **Enable PCSC Interface** → **OK**. Ô này bị bỏ trống mỗi lần mở lại JCIDE.
3. Menu **Build → Build All Projects**, chờ dòng `Task done`.
4. Bấm nút **tam giác xanh** (Run). Cửa sổ `solution:TheSinhVien` hiện ra: thu nhỏ, không bấm X. Hộp hỏi xem hướng dẫn: **Cancel**.
5. Chờ dòng xanh `You can send apdu with PC/SC interface now` ở Debug Shell.
6. Mở **The Sinh Vien 2**, đăng nhập `admin` / `admin@123` (tài khoản mẫu).
7. Bấm **Kết nối thẻ**. Thẻ mới phải hiện **Thẻ trắng – chưa phát hành**.

## Tắt và chạy lại

- Trong phần mềm bấm **Rút thẻ** trước khi dừng thẻ.
- Trong JCIDE bấm nút **vuông đỏ** để dừng thẻ ảo. Bấm Run lại sẽ ra **thẻ trắng mới**: dữ liệu trên thẻ cũ mất, dữ liệu trong SQL Server vẫn còn.

## Không chạy được

| Thấy gì | Làm gì |
|---|---|
| Bấm Kết nối thẻ báo lỗi | Xem Debug Shell có dòng xanh chưa. Chưa có: vuông đỏ → tick PCSC → Run lại |
| Phần mềm vẫn hiện thẻ cũ | **Rút thẻ** rồi **Kết nối thẻ** |
| Phần mềm báo lỗi CSDL | Search `services` → dòng **SQL Server (SQLEXPRESS)** phải là *Running* |
| Bấm phím tắt (F7, Ctrl+F8) không ăn | Dùng menu và nút bằng chuột như trên |

**Khi mã nguồn phần mềm đổi:** lối tắt số 2 chạy bản đã biên dịch sẵn. Đóng phần mềm rồi bấm đúp `code\host\chay-phan-mem.cmd` một lần để biên dịch lại.
