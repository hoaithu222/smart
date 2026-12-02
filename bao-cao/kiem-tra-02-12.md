# Biên bản kiểm tra ngày 02/12/2026

> Kiểm toàn bộ thư mục `D:\sbc\smart`: đọc lại yêu cầu của cô, notes 01–07, `th/`, `thuc-hanh/`, mã applet và phần mềm; chạy lại các bộ kiểm thử; đối chiếu notes với mã. Không sửa mã.

## 1. Đã chạy gì, kết quả

| Lệnh | Cách chạy hôm nay | Kết quả |
|---|---|---|
| `SimTest` (= phần 1 của `code\run-test.cmd`) | biên dịch vào thư mục tạm, không đụng `code\build` | **49/49** "TẤT CẢ 49 KỊCH BẢN ĐỀU ĐÚNG (CSDL: SQLite)" |
| `DeepTest` (= `code\run-deep-test.cmd`) | như trên | **167 đúng / 0 sai**, 11 điểm yếu đã biết (F-03, F-04, F-06, F-07 ×4, F-08, F-09, FUZZ 6F00 = F-07) |
| `DeepTest2` (= `code\run-deep-test2.cmd`) | như trên | **31 đúng / 0 sai**; 4 200 thao tác, **0 lệch** mô hình, 1 302 biên nhận kiểm chữ ký, 53 lần chặn `69 83`, 157 lần mở PIN; 5 điểm yếu đã biết (F-11, F-12, F-13, F-14, SIM-02) |
| Kịch bản Lần 1 [kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu) | công cụ kiểm tạm, thẻ giả lập | **38/38** |
| Biên dịch applet kiểu JCIDE (`javac -source 1.5 -encoding windows-1252`, JDK 8) | thư mục tạm | ra `StudentCard.class`, **46 cảnh báo** `unmappable character` (chú thích có dấu) |
| Dịch vụ `MSSQL$SQLEXPRESS`, `SCardSvr` | `sc query` | đều RUNNING |
| `C:\JavaCardKit` | đọc thư mục | JCKit Classic, `JCIDE.exe` 2.0.1.70 build 2016-03-20; `JDK` → Temurin 8, `JCDK` → `jc222_kit` (liên kết thư mục); không có PyApduTool |
| `C:\workspace` | | **không có** |
| Git `D:\sbc\smart` | `git status` | sạch, commit cuối 30/11 08:21 |

Chưa chạy lại hôm nay: `UiShots` (sẽ ghi đè 14 ảnh trong `code\test\anh-giao-dien`), `run-test-sqlserver.cmd` (tạo/xóa database thật), `thuc-hanh\kiem-tra.cmd`.

## 2. Kết luận chính

1. **Mã đủ cho cả 3 đợt**; kiểm thử trên giả lập không có lỗi.
2. **Applet đề tài `StudentCard` chưa từng chạy trên JCIDE.** Mọi nhật ký trong `th/th1`, `th2`, `th4` trống; `thuc-hanh\jcide.cmd tao` chỉ tạo 18 dự án bài thực hành, không có `StudentCard`.
3. Đợt chạy JCIDE ngày 29/11 (129/129) là **bài thực hành**, trên máy có JCKit 7.3.0.0 (máy này là bản Classic).
4. Phần mềm vẫn `card.mode=jcardsim` trong `app.local.properties`.
5. Phân công chưa chốt; trong git mọi commit đứng tên Thu.

## 3. Chỗ notes cũ lỗi thời hoặc lệch mã

| File | Chỗ | Đang ghi | Thực tế | Đề xuất |
|---|---|---|---|---|
| [README.md](../README.md) | "Đã có (08/11)" | "Chưa chạy trên JCIDE và SQL Server thật" | SQL Server thật đã chạy (22–23/11); bài thực hành đã chạy JCIDE (29/11); applet đề tài thì chưa | Sửa thành "SQL Server thật: đạt; JCIDE: bài thực hành đạt, applet đề tài chưa" |
| [README.md](../README.md) | Bảng tiến độ | Mọi mốc ☐ | Mã Lần 1 xong, chưa có kết quả JCIDE | Cập nhật sau khi chạy JCIDE |
| [th/th8](../th/th8-ket-noi-phan-mem-csdl.md) | dòng trạng thái | "Việc còn lại: chạy với JCIDE + SQL Server thật" | SQL Server thật xong | Bỏ "SQL Server" |
| `th/th1`, `th2`, `th4` | "Việc cần làm" | mọi ô ☐ | Mã cuối đã có các lệnh đó; chỉ phần JCIDE chưa | Đánh dấu phần mã, giữ ☐ phần JCIDE |
| [01 mục 5](../01-de-tai.md#5-đối-chiếu-thang-điểm-5-điểm-phần-project) | "Sửa 1 byte biên nhận → phần mềm báo chữ ký sai" | như một bước demo | Phần mềm **không có nút** này; chỉ SimTest có | Ghi "bằng bộ test" hoặc thêm nút |
| [04 mục 2.5](../04-moi-truong-cau-hinh.md#25-chạy-thẻ-ảo), [07 mục 5.7](../07-cai-dat-chay-that.md#57-thử-bằng-pyapdutool) | Ví dụ Debug Shell | `/send B0100000` (không Le) | Bài thực hành trên JCIDE đều gửi kèm Le | Viết `/send B010000000` |
| [05 câu 70](../05-on-tap-van-dap.md#n-câu-hỏi-khó-rút-ra-từ-kiểm-thử-chuyên-sâu-nói-thẳng-điểm-yếu-kèm-hướng-sửa), [03 mục 5.6](../03-thiet-ke.md#56-giới-hạn-nói-thẳng-khi-bị-hỏi) | Thời gian dò PIN offline | ~0,2 giây | Lần chạy hôm nay in ~40 ms (phụ thuộc máy) | Ghi "dưới 1 giây trên PC" |
| `code\test\src\SimTest.java` dòng 149 | Kiểm "EEPROM không chứa mã SV rõ" | tìm chuỗi `"CT7C"` | Mã SV trong test là `CT070254`; chuỗi `CT7C` không bao giờ xuất hiện nên vế này luôn đúng | Đổi thành `"CT070254"` (phần họ tên và ảnh vẫn kiểm đúng) |
| `LoggingChannel` | Che PIN trong Nhật ký APDU | lệnh `20,21,22,23,30,51,52` | Lệnh `24` (PUK quản trị + PIN quản trị mới) **không che** | Thêm `0x24`; hiện chưa có màn hình gọi lệnh này |

## 4. Rủi ro mới tìm hôm nay

| Mã | Rủi ro | Ảnh hưởng | Cách xử lý |
|---|---|---|---|
| R-01 | Chú thích tiếng Việt có dấu trong `StudentCard.java` → 46 cảnh báo khi JCIDE biên dịch bằng `windows-1252`; chú thích hiện vỡ trong trình soạn thảo JCIDE | Không chặn build; xấu khi cô nhìn Output / mã | Bản chú thích không dấu riêng cho JCIDE |
| R-02 | `writeObj` lấy độ dài từ **một** lần `setIncomingAndReceive()` và không so với Lc. Nếu bộ đệm APDU của thẻ < 245 byte, khối 240 byte bị nhận thiếu: khối giữa → lần ghi sau báo `6B 00`; **khối cuối** (nếu phần nhận được vẫn bội 16) → lưu thiếu mà không báo lỗi | Ảnh hỏng; thông tin chữ < 240 byte không bị | Thử ảnh trên JCIDE (lan-2 mục 6). Sửa: so `len` với `buf[OFFSET_LC] & 0xFF`, sai thì `67 00`, hoặc nhận bằng vòng `receiveBytes` |
| R-03 | Phần mềm bắt xác thực RSA (cần CSDL) trước khi cho nhập PIN | Demo Lần 1 vẫn cần SQL Server/SQLite và khóa đã lưu | Đã ghi ở lan-1 mục 3.3 |
| R-04 | Bộ JCIDE máy này (Classic 2016) khác 7.3.0.0 của cô | Menu, đường dẫn khác; chưa ai Run thẻ ảo bản này | Ưu tiên máy có JCKit 7.3.0.0 |
| R-05 | `ALG_RSA_CRT`, `TYPE_AES_TRANSIENT_DESELECT` chưa thử trên JCIDE (bài 6 dùng `ALG_RSA`, `TYPE_AES`) | Có `try/catch` lùi, nhưng chưa biết nhánh nào chạy | lan-2 mục 6 |
| SIM-03 | jCardSim 2.2.2 dùng **chung một môi trường thẻ** cho mọi `SimCardChannel` trong cùng tiến trình Java: tạo thẻ thứ hai thì thẻ thứ nhất bị ghi đè | Kiểm thử "hai thẻ" trên giả lập cho kết quả sai | Mỗi thẻ một tiến trình, hoặc dùng khóa RSA của JDK làm "thẻ giả" ([dang-ky-xac-thuc mục 5](thuc-hanh/dang-ky-xac-thuc.md#5-thực-nghiệm-chạy-02122026)) |

Điểm yếu đã biết từ trước (F-03, F-04, F-06–F-09, F-11–F-14, SIM-01, SIM-02): xem [03 mục 5.6](../03-thiet-ke.md#56-giới-hạn-nói-thẳng-khi-bị-hỏi); hôm nay chạy lại vẫn đúng như mô tả.

## 5. Việc nên làm (theo thứ tự)

1. Chạy `StudentCard` trên JCIDE 7.3 + [kịch bản Lần 1](kich-ban/lan1-jcide.apdu) → ghi mục 6.
2. `card.mode=pcsc`, demo [lan-1 mục 5](lan-1.md#5-kịch-bản-demo-trên-phần-mềm), chụp lại ảnh.
3. Chốt phân công.
4. Quyết định có sửa R-01, R-02, vế `CT7C` của SimTest, che lệnh `24` hay không (mỗi sửa nhỏ, chạy lại 3 bộ test).
5. Sửa các dòng lỗi thời ở mục 3.

## 6. Nhật ký chạy trên JCIDE

| Ngày | Máy / bản JCIDE | Việc | Kết quả | Ghi chú |
|---|---|---|---|---|
| | | Build `StudentCard` | | số cảnh báo, dòng "conversion completed…" |
| | | Run với tham số `38 37 36 35 34 33 32 31` | | |
| | | `lan1-jcide.apdu` | / 38 | |
| | | Phần mềm `pcsc`: phát hành, đọc, đổi PIN, khóa PIN, PUK | | |
| | | Phát hành có ảnh ~5 KB, đọc lại | | kiểm R-02 |
| | | Thời gian sinh RSA / ký | | |
| | | Rút thẻ (Shift+F5 rồi Run lại?) → phiên PIN mất | | SIM-02 |
