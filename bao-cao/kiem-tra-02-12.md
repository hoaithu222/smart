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
| R-06 | ~~Phát hành lại thẻ cho mã SV đã có giao dịch làm sổ lệch thẻ~~ **ĐÃ SỬA 02/12 tối.** Lỗi: thẻ mới có bộ đếm 0, nhưng `giao_dich` có `UNIQUE (ma_sv, bo_dem)` và đã chứa `(CT070254, 1)` của thẻ cũ, nên nạp 500 trên thẻ mới báo `Violation of UNIQUE KEY constraint 'uq_giao_dich_sv_bo_dem'`: thẻ đã nạp nhưng sổ không ghi | Thẻ và CSDL chênh nhau khi thay thẻ cho cùng mã SV | **Đã sửa**: `giao_dich` có thêm cột `the_id` (dòng `the` đã ký), ràng buộc đổi thành `UNIQUE (the_id, bo_dem)`; `recordReceipt` so bộ đếm với `bo_dem_cuoi` của đúng thẻ; số dư trong danh sách sinh viên và lịch sử trong màn Ví lấy theo thẻ đang dùng. CSDL cũ tự nâng cấp khi mở (SQL Server: `schema-sqlserver.sql`; SQLite: `DatabaseBootstrap`), biên nhận cũ gắn vào thẻ phát hành trước thời điểm ghi. Kiểm thử hồi quy mới [code/test/src/LedgerTest.java](../code/test/src/LedgerTest.java): 18/18 trên SQLite và SQL Server thật (kể cả nâng cấp CSDL cũ); SimTest 49/49, SimTest SQL Server 52/52, DeepTest 167/0, DeepTest2 31/0 vẫn đúng |
| R-07 | JCIDE 7.3.0.0 hiện hộp **"JCIDE Register"** có đếm ngược (còn 27 ngày vào 02/12/2026), nói đăng ký bản *express* miễn phí | Chưa biết hết hạn có khóa Build/Run không. Nhóm chưa đăng ký (việc của người dùng) | Hỏi cô cách đăng ký; kiểm tra lại trước ngày báo cáo; đóng hộp bằng X |
| SIM-03 | jCardSim 2.2.2 dùng **chung một môi trường thẻ** cho mọi `SimCardChannel` trong cùng tiến trình Java: tạo thẻ thứ hai thì thẻ thứ nhất bị ghi đè | Kiểm thử "hai thẻ" trên giả lập cho kết quả sai | Mỗi thẻ một tiến trình, hoặc dùng khóa RSA của JDK làm "thẻ giả" ([dang-ky-xac-thuc mục 5](thuc-hanh/dang-ky-xac-thuc.md#5-thực-nghiệm-chạy-02122026)) |

**Cập nhật tối 02/12 sau khi chạy thật trên JCIDE 7.3.0.0 (mục 6):** R-01 **xong** (dự án đặt encoding UTF-8, 0 cảnh báo). R-02 **không xảy ra** với ảnh 2,3–2,4 KB (chưa thử ảnh sát 7,6 KB). R-04: máy dùng để chạy hôm nay là JCKit **7.3.0.0**, không còn là bản Classic. R-05: `ALG_RSA_CRT` và khóa AES tạm chạy được (phát hành, ký, đọc/ghi đều đúng). R-03 vẫn đúng (phần mềm cần CSDL ngay từ Lần 1). R-06 phát hiện khi chạy thật và **đã sửa cùng ngày**; R-07 là phát hiện mới (chưa xử lý).

Điểm yếu đã biết từ trước (F-03, F-04, F-06–F-09, F-11–F-14, SIM-01, SIM-02): xem [03 mục 5.6](../03-thiet-ke.md#56-giới-hạn-nói-thẳng-khi-bị-hỏi); hôm nay chạy lại vẫn đúng như mô tả.

## 5. Việc nên làm (theo thứ tự)

1. Chạy `StudentCard` trên JCIDE 7.3 + [kịch bản Lần 1](kich-ban/lan1-jcide.apdu) → ghi mục 6.
2. `card.mode=pcsc`, demo [lan-1 mục 5](lan-1.md#5-kịch-bản-demo-trên-phần-mềm), chụp lại ảnh.
3. Chốt phân công.
4. Quyết định có sửa R-01, R-02, vế `CT7C` của SimTest, che lệnh `24` hay không (mỗi sửa nhỏ, chạy lại 3 bộ test).
5. Sửa các dòng lỗi thời ở mục 3.

## 6. Nhật ký chạy trên JCIDE

Chạy ngày 02/12/2026 tối trên JCKit **7.3.0.0** (JCIDE 7.3.0.0), SQL Server 2022 Express thật, phần mềm `card.mode=pcsc`, `T=0`. Dự án tạo bằng [cong-cu/jcide-thesinhvien.ps1](cong-cu/jcide-thesinhvien.ps1). Quay lại trong [video/](video/); cách cài và cấu hình: [cai-dat-cau-hinh.md](cai-dat-cau-hinh.md).

| Ngày | Máy / bản JCIDE | Việc | Kết quả | Ghi chú |
|---|---|---|---|---|
| 02/12 | JCKit 7.3.0.0 | Build `StudentCard` | **0 lỗi, 0 cảnh báo** | `conversion completed with 0 errors and 0 warnings`. Encoding UTF-8 nên hết 46 cảnh báo `unmappable character` (R-01 xong) |
| 02/12 | JCKit 7.3.0.0 | Run với tham số `38 37 36 35 34 33 32 31` | thẻ ảo chạy, thẻ trắng | `B0 10` → `00 03 05 00 00 00 00 00 00 00 00 90 00` đúng như lan-1 mục 3.4 |
| 02/12 | JCKit 7.3.0.0 | `lan1-jcide.apdu` | **38 / 38** | `1 kịch bản: 38 đạt, 0 sai` trên thẻ thật của JCIDE (2 lần: ngoài video và trong [lan1.mp4](video/lan1.mp4)) |
| 02/12 | JCKit 7.3.0.0 | Nối `javax.smartcardio` | `connect("T=0")` được, `connect("T=1")` lỗi, `"*"` ra `T=0` | `card.protocol=T=0` trong `app.properties` đúng; ATR `3B D0 11 00 C0 FF B1 20 9F 1F 07 E8` |
| 02/12 | JCKit 7.3.0.0 | Phần mềm `pcsc`: phát hành, đọc, sửa quê quán, đổi PIN, khóa PIN 3 lần, mở bằng PUK | **đạt cả 13 bước** [lan-1 mục 5](lan-1.md#5-kịch-bản-demo-trên-phần-mềm) | xem [lan1.mp4](video/lan1.mp4); Nhật ký APDU che PIN (`B0 21 … **`) |
| 02/12 | JCKit 7.3.0.0 | Phát hành có ảnh (JPEG 2 417 byte, 11 khối APDU 240 B), đọc lại | **đạt**, ảnh giải mã đúng | R-02 **không xảy ra** trên thẻ ảo JCIDE 7.3 (bộ đệm APDU đủ); đã thử ảnh 2 357 và 2 417 byte, chưa thử gần 7,6 KB |
| 02/12 | JCKit 7.3.0.0 | `ALG_RSA_CRT`, `TYPE_AES_TRANSIENT_DESELECT` (R-05) | chạy được | phát hành thành công, `GET_PUBKEY` trả modulus 128 byte, đọc/ghi AES đúng; chưa tách xem applet đang ở nhánh chính hay nhánh lùi |
| 02/12 | JCKit 7.3.0.0 | Thời gian ký RSA | ~**39–40 ms** (màn Bảo mật thẻ: "Thẻ ký mất 39 ms") | sinh khóa RSA-1024: chưa đo riêng; cả phát hành 7 bước xong trong 12 giây |
| 02/12 | JCKit 7.3.0.0 | Rút thẻ → phiên PIN mất (SIM-02) | **đạt** | `kiem-the-ao.cmd … B041020000` trên thẻ đã phát hành trả `69 82`; trong phần mềm sau Rút thẻ phải nhập PIN lại |
| 02/12 | JCKit 7.3.0.0 | Lần 2: xác thực RSA, challenge khác mỗi lần, biên nhận, thẻ giả, thu hồi khóa | **đạt cả 12 bước** | [lan2.mp4](video/lan2.mp4). Thẻ giả (INIT_CARD ngoài phần mềm, cùng mã SV) → chip đỏ "Không xác thực được"; phát hành lại → khóa cũ `REVOKED`, mới `ACTIVE` |
| 02/12 | JCKit 7.3.0.0 | Lần 3: ví (nạp, trả, "Số dư không đủ" `6A 85`), điểm danh, đối soát CSDL, khóa thẻ `64 00`, mở khóa, thống kê, giao diện tối | **đạt** | [lan3.mp4](video/lan3.mp4). Quay lần đầu phải né R-06 bằng mã SV khác; sau khi sửa, quay lại trên CT070351 **đã có lịch sử** (phát hành lại bằng "Lấy từ CSDL"): bộ đếm thẻ mới 1-3 ghi sổ bình thường |
| 02/12 | — | Sửa R-06 + kiểm thử hồi quy | **đạt** | `run-ledger-test.cmd` 18/18 (SQLite), `run-ledger-test.cmd sqlserver` 18/18 (SQL Server thật, database `the_so_gd_test` tự tạo/xóa); CSDL demo đang dùng được nâng cấp tự động khi mở phần mềm (đã sao lưu trước), biên nhận cũ gắn đúng thẻ |
| 02/12 | JCKit 7.3.0.0 | Lần 2 quay lại sau khi sửa: thẻ mới phát hành lại cho CT070254 nạp 300 | **đạt** | [lan2.mp4](video/lan2.mp4) bước 11b: bộ đếm 1 ghi sổ OK dù thẻ cũ đã có bộ đếm 1, 2 |
| 02/12 | — | `kiem-tra-moi-truong.ps1` | trước Run: 27 đạt, 1 cảnh báo, 0 lỗi; sau Run: **28 đạt, 0 cảnh báo, 0 lỗi** | script đã sửa cho JCKit 7.3.0.0 (đường dẫn `SDK\Tools\…`, nhận thẻ ảo qua tiến trình `jcvm_Default` thay cho cổng), instance có tên + SQL Browser, PyApduTool, NetBeans trong `Program Files`, SSMS 22, `sqlcmd`. Trước khi sửa script báo 6 LỖI giả vì đòi bộ Classic và cổng 1433 |
