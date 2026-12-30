# Hướng dẫn chạy: Thẻ sinh viên sử dụng Smart Card

Nhóm 1 – L02: Vũ Thị Hoài Thu (CT070254), Phạm Như Ngọc (CT070333), Nguyễn Thị Phương Thảo (CT070351).

## 1. Trong thư mục có gì

| Thư mục, tệp | Nội dung |
|---|---|
| `applet/src/sinhvien/StudentCard.java` | Mã nguồn applet Java Card 2.2.2 |
| `applet/cap/sinhvien.cap` | Applet đã chuyển đổi, qua Off-Card Verifier |
| `host/` | Phần mềm máy tính (Java Swing), mở được bằng NetBeans |
| `host/src/sinhvien/host/db/` | Lệnh tạo bảng cho SQL Server và SQLite |
| `test/src/`, `run-*.cmd` | Các bộ kiểm thử |

## 2. Chạy nhanh, không cần JCIDE và SQL Server

Cần JDK 8 trở lên trong PATH.

1. Trong thư mục `host`, chép `app.properties` thành `app.local.properties`.
2. Mở `app.local.properties`, sửa hai dòng:
   - `card.mode=jcardsim`
   - `db.url=jdbc:sqlite:the_sinh_vien.db` (thêm dấu `#` vào đầu dòng `db.url` cũ)
3. Chạy `host\chay-phan-mem.cmd`.

## 3. Chạy với JCIDE và SQL Server

1. Trong JCIDE, tạo project có Package AID `4B 4D 41 53 56 01`, Applet AID `4B 4D 41 53 56 01 01`, chép `StudentCard.java` vào rồi Build.
2. Nhập tham số cài đặt: `38 37 36 35 34 33 32 31 00 38 37 36 35 34 33 32 31 30 39 38 37`, rồi bấm Run. Phần trước byte `00` là PIN quản trị, phần sau là PUK quản trị.
3. Bật PC/SC trong phần tùy chọn của JCIDE để phần mềm thấy thẻ ảo như một đầu đọc.
4. Trong SQL Server, bật TCP/IP cổng 1433 và đăng nhập bằng tài khoản SQL.
5. Chép `host\app.properties` thành `host\app.local.properties`, giữ `card.mode=pcsc`, điền `db.user` và `db.password` của máy.
6. Chạy `host\chay-phan-mem.cmd`. Phần mềm tự tạo cơ sở dữ liệu ở lần đầu.

## 4. Tài khoản dùng thử

| Vai trò | Tài khoản | Mật khẩu |
|---|---|---|
| Quản trị | `admin` | `admin@123` |
| Thu ngân | `thungan` | `thungan@123` |
| Giảng viên | `gv` | `gv@123` |

PIN quản trị thẻ `87654321`, PIN mặc định của thẻ mới `111111`. Lần dùng đầu, phần mềm bắt đổi PIN này.

## 5. Chạy kiểm thử

`run-test.cmd`, `run-feature-test.cmd`, `run-ledger-test.cmd`, `run-batch-test.cmd`, `run-deep-test.cmd`, `run-deep-test2.cmd` đều dùng thẻ giả lập và SQLite, không cần cài thêm gì.
