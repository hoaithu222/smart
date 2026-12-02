# Lần 3 (28/12/2026, dự kiến): phần mềm + CSDL, đủ chức năng, Word, slide, nộp bản mềm

> Soạn 02/12/2026. Đây là buổi **lấy điểm cuối kì**. Thiếu một thứ trong bản mềm, hoặc gửi muộn hơn **2 ngày trước buổi**, là **không được báo cáo, thi lại**.

## 1. Yêu cầu

| Nguồn | Nội dung |
|---|---|
| Mốc Lần 3 | Phần mềm giao tiếp trên máy tính **có CSDL** · Project **đủ chức năng** đã mô tả · Báo cáo **Word** + **PowerPoint** |
| Bản mềm | Project + Word + **video demo** + **phân công (ai làm gì)** + **điểm dự kiến**, nén một file |
| Đặt tên | Trừ project, mọi file: `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card` |
| Word | ≥ 30 trang A4, **chỉ 2 chương**: Chương 1 Phân tích thiết kế (nêu bài toán trước), Chương 2 Cài đặt và thực nghiệm. **Không** viết chương cơ sở lý thuyết |
| Sau buổi | Nộp lại bản mềm đã sửa theo hạn cô báo; quá hạn hủy điểm |

## 2. Đủ chức năng: đối chiếu F1–F11

| Mã | Chức năng | Thẻ | Phần mềm | CSDL | Kiểm thử | JCIDE |
|---|---|---|---|---|---|---|
| F1 | Phát hành thẻ | `20`, `30`, `31`, `40` | Phát hành thẻ | `sinh_vien`, `the` | có | chưa |
| F2 | Xác thực PIN, khóa sau 3 lần | `21` | hộp thoại PIN | — | có | chưa |
| F3 | Đổi PIN (băm + salt) | `22` | Mã PIN | — | có | chưa |
| F4 | Mở khóa PIN bằng PUK | `23` | Mã PIN | — | có | chưa |
| F5 | Xem thông tin + ảnh (thẻ giải mã) | `41` | Thông tin thẻ | — | có | chưa |
| F6 | Cập nhật thông tin (SV: liên lạc; QT: học vụ, ảnh) | `40` | Thông tin thẻ | `sinh_vien` | có | chưa |
| F7 | Xác thực thẻ thật (RSA) | `32` | mọi lần cắm thẻ; Bảo mật thẻ | `the` | có | chưa |
| F8 | Ví: nạp, thanh toán, số dư, lịch sử, biên nhận ký | `50`–`53` | Thu ngân, Ví & lịch sử | `giao_dich`, `the.bo_dem_cuoi` | có | chưa |
| F9 | Điểm danh (thẻ ký, không PIN) | `60` | Điểm danh | `giao_dich` loại CHECKIN, `phong` | có | chưa |
| F10 | Khóa / mở khóa thẻ | `33` | Sinh viên & thẻ | `the.trang_thai`, `ly_do_khoa` | có | chưa |
| F11 | Phần mềm + CSDL: quản lý, thống kê, phân quyền | — | Tổng quan, Sinh viên & thẻ, Thống kê, Đăng nhập | 5 bảng | SimTest + `run-test-sqlserver` 52/52 | — |

### 2.1 Ví (F8): luồng trên thẻ

```text
TOPUP/PAY: kiểm PIN trong lệnh → số tiền 1..30000 (sai: 6A 83)
           nạp: số dư + tiền > 30000 → 6A 84 ; trả: tiền > số dư → 6A 85
           ── mọi kiểm tra xong mới vào giao dịch ──
           beginTransaction → số dư, bộ đếm+1, 1 bản ghi nhật ký vòng 10 ô → commitTransaction
           ký biên nhận, trả [số dư][bộ đếm][chữ ký]
```

- **Kiểm trước, ghi sau**: mọi `throwIt` nằm trước `beginTransaction` ([627–666](../code/applet/src/sinhvien/StudentCard.java#L627)).
- Nhật ký 12 byte: `[loại][00][giá trị(2)][số dư sau(2)][bộ đếm(2)][thời gian(4)]`, `GET_LOG` trả mới nhất trước.
- Số dư thật nằm **trên thẻ**; CSDL chỉ là sổ đối soát có chữ ký.

### 2.2 Đối soát thẻ ↔ CSDL (màn Ví & lịch sử)

Đọc `GET_LOG`, so bộ đếm lớn nhất trên thẻ với `bo_dem_cuoi` trong bảng `the`: bằng nhau → chip "Khớp CSDL"; thẻ lớn hơn → "Thẻ có N giao dịch chưa ghi sổ". Chỉ **phát hiện**, không tự ghi bù vì nhật ký trên thẻ không có chữ ký (F-08).

### 2.3 Điểm danh (F9)

`CHECK_IN 60`: `[mã phòng(2)][thời gian(4)][nonce(8)]`, **không cần PIN** (nhanh tại cửa lớp), thẻ tăng bộ đếm, ghi nhật ký, ký. Phần mềm kiểm chữ ký rồi ghi `giao_dich` loại CHECKIN. Điểm yếu đã biết: ai quẹt cũng ghi được, 10 lần liên tiếp đẩy hết lịch sử nạp/trả khỏi nhật ký thẻ (F-04).

### 2.4 Khóa thẻ (F10)

| Cách | Khi nào | Tác dụng |
|---|---|---|
| Báo mất trong CSDL (`the.trang_thai = LOCKED`) | Sinh viên báo mất, thẻ không có ở đó | Mọi máy từ chối thẻ (chip "Đã báo mất") |
| `SET_LOCK 01` lên thẻ (cần PIN quản trị) | Thẻ đang cắm | SELECT trả `64 00`, chỉ còn lệnh quản trị |
| `SET_LOCK 00` | Mở khóa | PUK về 5 lượt; dữ liệu, số dư, khóa RSA còn nguyên |

## 3. Báo cáo Word ≥ 30 trang

Dàn ý dựa trên [th8 mục 7](../th/th8-ket-noi-phan-mem-csdl.md#7-báo-cáo-bám-yêu-cầu-của-cô). Cột "Lấy từ" là notes đã có, chỉ cần viết lại thành văn.

| Mục | Nội dung | Trang | Lấy từ | Ai viết (đề xuất) |
|---|---|---|---|---|
| Bìa, mục lục, danh mục hình/bảng | | 3 | | Thu |
| **Chương 1 – Phân tích thiết kế** | | | | |
| 1.1 Bài toán | 5 vấn đề, mục tiêu | 2 | [01 mục 1](../01-de-tai.md#1-bài-toán) | cả nhóm |
| 1.2 Tác nhân, chức năng | 4 tác nhân, F1–F11, sơ đồ use case | 3 | [01 mục 2–3](../01-de-tai.md#2-tác-nhân) | cả nhóm |
| 1.3 Kiến trúc tổng thể | thẻ ↔ PC/SC ↔ phần mềm ↔ CSDL | 1 | [03 mục 1](../03-thiet-ke.md#1-kiến-trúc-tổng-thể) | Thu |
| 1.4 Dữ liệu trên thẻ | bền / tạm, dung lượng | 2 | [03 mục 2](../03-thiet-ke.md#2-bộ-nhớ-trên-thẻ) | Ngọc |
| 1.5 Bảng lệnh APDU, status word | | 3 | [03 mục 3](../03-thiet-ke.md#3-bảng-lệnh-apdu) | Ngọc |
| 1.6 Máy trạng thái, các luồng | BLANK/ACTIVE/LOCKED, phiên PIN, luồng phát hành, cắm thẻ, thanh toán | 3 | [03 mục 4, 6](../03-thiet-ke.md#4-máy-trạng-thái), [luong.md](luong.md) | Ngọc |
| 1.7 Thiết kế bảo mật | PIN băm, DEK/KEK, AES, RSA, giao dịch, chống lặp | 4 | [03 mục 5](../03-thiet-ke.md#5-thiết-kế-bảo-mật), [lan-2.md](lan-2.md) | Thảo |
| 1.8 CSDL | 5 bảng, khóa, ràng buộc | 2 | [03 mục 7](../03-thiet-ke.md#7-csdl), schema | Thu |
| 1.9 Thiết kế giao diện | 10 màn, vai trò | 2 | [th8 mục 3](../th/th8-ket-noi-phan-mem-csdl.md#3-các-màn-hình) | Thu |
| **Chương 2 – Cài đặt và thực nghiệm** | | | | |
| 2.1 Môi trường, cấu hình | JCIDE, NetBeans, SQL Server, `app.properties` | 2 | [04](../04-moi-truong-cau-hinh.md), [07](../07-cai-dat-chay-that.md) | Thu |
| 2.2 Cài đặt applet | trích mã từng phần + giải thích | 4 | `th/`, [luong.md](luong.md) | Ngọc, Thảo |
| 2.3 Phần mềm máy tính | kiến trúc, ảnh từng màn (chụp trên JCIDE) | 3 | [th8](../th/th8-ket-noi-phan-mem-csdl.md) | Thu |
| 2.4 Kiểm thử | bảng APDU, kịch bản 38 lệnh, SimTest, DeepTest, kết quả trên JCIDE | 3 | [kiem-tra-02-12.md](kiem-tra-02-12.md) | Thảo |
| 2.5 Đánh giá, hạn chế, hướng phát triển | bảng F-xx | 1 | [03 mục 5.6](../03-thiet-ke.md#56-giới-hạn-nói-thẳng-khi-bị-hỏi) | cả nhóm |
| Tài liệu tham khảo | | 1 | | |
| **Tổng** | | **≈ 39** | | |

Không viết lại lý thuyết Java Card, APDU, AES, RSA dạng giáo trình: cô yêu cầu bỏ chương cơ sở lý thuyết. Khi cần nhắc thì 1–2 câu kèm "nhóm dùng ở…".

## 4. Video demo

Kịch bản 16 bước: [th8 mục 6](../th/th8-ket-noi-phan-mem-csdl.md#6-kịch-bản-demo-quay-video). **Đã quay thử 02/12**: [video/lan3.mp4](video/lan3.mp4) (5 phút) cùng [lan1.mp4](video/lan1.mp4), [lan2.mp4](video/lan2.mp4), [cau-hinh.mp4](video/cau-hinh.mp4) và bản gộp [bao-cao-day-du.mp4](video/bao-cao-day-du.mp4). Khi quay bản nộp lưu ý: **dùng mã SV chưa có giao dịch** cho thẻ mới (phát hành lại cùng mã SV làm nạp/trả không ghi được sổ, [kiem-tra-02-12.md](kiem-tra-02-12.md) R-06); chỗ nào cần SQL Server thì dùng `sqlcmd` nếu không mở được SSMS ([cai-dat-cau-hinh.md](cai-dat-cau-hinh.md)). Yêu cầu khi quay:

- Chạy **JCIDE + SQL Server thật** (`card.mode=pcsc`), không dùng thẻ giả lập trong phần mềm.
- Bật khung Nhật ký APDU để thấy lệnh thật; quay cả SSMS khi `SELECT * FROM the`, `giao_dich`.
- Mỗi bước ghi phụ đề tên tiêu chí chấm (Khởi tạo thẻ, Mã hóa, RSA…).
- Dài 6–10 phút; bước chờ sinh RSA cắt ngắn. Công cụ quay tự động của bài thực hành ở `thuc-hanh\cong-cu\jcide\quay\` (chỉ ghi màn hình, bạn vẫn bấm).

## 5. Nộp bản mềm

| File | Tên | Nội dung | Trạng thái |
|---|---|---|---|
| Project | giữ tên gốc | `code\` (applet + host + test), **không** kèm `build\`, `*.db`, `app.local.properties` (có mật khẩu) | mã xong |
| Word | `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.docx` | mục 3 | chưa |
| Slide | `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.pptx` | 12–15 slide theo dàn Word | chưa |
| Video | `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.mp4` | mục 4 | chưa |
| Phân công | `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card_Phân công.docx` (hoặc gộp trong Word) | ai làm gì, cụ thể từng phần mã + từng mục báo cáo | chưa chốt |
| Điểm dự kiến | gộp trong phân công | mục 5.1 | chưa |
| File nén | `L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card.zip` | tất cả | |

Hạn: **2 ngày trước** buổi báo cáo (buổi 28/12 → gửi chậm nhất **26/12**). Gửi xong kiểm lại file nén giải được, Word mở được, video phát được.

### 5.1 Điểm dự kiến (nhóm tự đánh giá, điền sau khi chạy trên JCIDE)

| Tiêu chí | Tối đa | Dự kiến | Căn cứ |
|---|---|---|---|
| Word | 0,5 | | |
| Thuyết trình | 0,5 | | |
| Giao diện đẹp | 0,5 | | 10 màn, FlatLaf, sáng/tối |
| Khởi tạo thẻ | 0,5 | | F1 |
| Thay đổi thông tin cá nhân | 0,5 | | F6 |
| Mã hóa được thông tin | 1 | | AES DEK/KEK, chứng minh lan-2 mục 3.5 |
| Thay đổi mã PIN, mã hóa mã PIN | 0,5 | | F3, băm có salt |
| Tạo được cặp khóa RSA | 0,5 | | trên thẻ |
| Xác thực được theo chức năng | 0,5 | | F7 + biên nhận |
| Có CSDL | 0,5 | | SQL Server, 5 bảng |
| Có demo chức năng | 0,5 | | video |
| Trả lời câu hỏi | 4 | | |

### 5.2 Mẫu bảng phân công (điền đúng thực tế)

| Thành viên | MSSV | Phần mã | Phần báo cáo | Phần khác | % đóng góp |
|---|---|---|---|---|---|
| Vũ Thị Hoài Thu | CT070254 | | | | |
| Phạm Như Ngọc | CT070333 | | | | |
| Nguyễn Thị Phương Thảo | CT070351 | | | | |

## 6. CSDL: những gì phải trình bày

| Bảng | Khóa / ràng buộc | Dùng cho |
|---|---|---|
| `sinh_vien` | `ma_sv` PK; cột chữ `NVARCHAR`; ảnh `VARBINARY(MAX)` | Hồ sơ gốc, phát hành lại thẻ |
| `the` | `id` PK, `ma_sv` FK; `rsa_modulus`, `rsa_exponent` (hex); `trang_thai` ACTIVE/LOCKED/REVOKED; `bo_dem_cuoi` | Khóa công khai từng lần phát hành, khóa thẻ, chống lặp |
| `giao_dich` | `UNIQUE(ma_sv, bo_dem)`; `chu_ky`, `nonce` lưu hex | Biên nhận đã kiểm chữ ký |
| `nguoi_dung` | mật khẩu `SHA-256(salt + mật khẩu)`, vai trò | Đăng nhập |
| `phong` | mã phòng | Điểm danh |

- `DatabaseBootstrap`: nối `the_sinh_vien`, chưa có (lỗi 4060) thì vào `master` `CREATE DATABASE`; chạy schema (mọi câu "chưa có mới tạo"); tắt `AUTO_CLOSE`.
- `recordReceipt` ghi `giao_dich` + cập nhật `bo_dem_cuoi` trong **một giao dịch CSDL** (rollback khi lỗi).
- Ba tài khoản mẫu dùng chung một salt (`a1b2c3…`); nêu là dữ liệu mẫu, thật thì mỗi tài khoản một salt.

## 7. Câu hỏi Lần 3 và trả lời

★ = gần như chắc chắn bị hỏi. `[05-xx]` = câu cùng ý trong [05](../05-on-tap-van-dap.md).

### A. Phần mềm và CSDL

1. ★ **CSDL lưu gì? Sao không lưu PIN?** Hồ sơ, khóa công khai từng thẻ, biên nhận đã kiểm chữ ký, tài khoản cán bộ, phòng. PIN chỉ thẻ biết.
2. ★ **CSDL đã có thông tin rõ thì mã hóa trên thẻ làm gì?** CSDL ở máy chủ có phân quyền; mã hóa trên thẻ bảo vệ khi **mất thẻ**.
3. **Sửa CSDL để tăng số dư được không?** Số dư thật trên thẻ; CSDL là sổ đối soát, mọi dòng có chữ ký thẻ.
4. **Database chưa có thì sao?** Tự `CREATE DATABASE` + schema. [05-63]
5. **Vì sao `NVARCHAR`?** Unicode, tiếng Việt không thành `?`.
6. **Mật khẩu cán bộ lưu thế nào?** `SHA-256(salt + mật khẩu)`, so bằng `MessageDigest.isEqual`. [05-64]
7. **Ghi biên nhận vào CSDL kiểm những gì?** Có khóa ACTIVE; loại ∈ {1,2,3}; chữ ký đúng; bộ đếm > `bo_dem_cuoi`; ghi + cập nhật bộ đếm trong một giao dịch CSDL.
8. **Phát hành lại thẻ thì CSDL đổi gì?** Dòng `the` cũ → `REVOKED`, thêm dòng mới ACTIVE.
9. **Sao vẫn chạy được SQLite?** SQL chung (không `TOP`/`LIMIT`), SQLite chỉ cho bộ test. [05-62]
10. **Kết nối CSDL bằng `sa` có ổn không?** Chưa tách quyền (hạn chế đã ghi); thật thì tạo tài khoản riêng chỉ có quyền trên `the_sinh_vien`.

### B. Ví, điểm danh, khóa thẻ

11. ★ **Rút thẻ giữa lúc thanh toán?** Giao dịch nguyên tử trên thẻ: số dư + bộ đếm + nhật ký cùng còn hoặc cùng mất. [05-48]
12. **Thẻ trừ tiền xong mà phần mềm chưa nhận biên nhận?** Lần sau màn Ví phát hiện "N giao dịch chưa ghi sổ"; không tự ghi bù được (F-08). [05-48]
13. **Ai được nạp tiền? Thẻ có kiểm thu ngân không?** Thẻ chỉ kiểm PIN chủ thẻ; vai trò thu ngân do phần mềm (F-03). [05-69]
14. **Điểm danh không cần PIN có an toàn không?** Chứng minh có thẻ thật; muốn chặt thì bật PIN cho phòng thi (F-04). [05-51]
15. **Vì sao kiểm số tiền trước `beginTransaction`?** Lỗi giữa giao dịch phải abort; kiểm trước thì giao dịch chỉ chứa phần ghi.
16. **Nếu bỏ giao dịch trong `transfer`?** Rút thẻ có thể trừ tiền mà không có nhật ký / bộ đếm lệch. [05-58]
17. **Nhật ký vòng 10 ô hoạt động thế nào?** `logHead` trỏ ô kế tiếp, quay về 0; `logCount` tối đa 10; đọc ngược từ `logHead`.
18. **Bộ đếm 16 bit hết thì sao?** Quay vòng 65535 → 0, biên nhận sau bị coi REPLAY (F-09); sửa: bộ đếm 32 bit hoặc so có tràn.
19. **Khóa thẻ có mất dữ liệu không?** Không; `SET_LOCK 00` mở lại, PUK về 5 lượt. [05-42]
20. **Thẻ khóa thì cắm vào thấy gì?** SELECT trả `64 00`, chip đỏ "Thẻ bị khóa".

### C. Tổng thể, kiểm thử, quy trình

21. ★ **Nhóm kiểm thử thế nào?** SimTest 49, UiShots 8, DeepTest 167, DeepTest2 31 + 4 200 thao tác so mô hình, `run-test-sqlserver` 52 trên SQL Server thật, kịch bản Lần 1 38 lệnh, kết quả trên JCIDE (điền). [05-74]
22. **Hạn chế lớn nhất?** PIN ngắn nếu đọc được EEPROM (F-11), không MAC (F-13), SHA-1 trong chữ ký, thời gian do máy tính cấp, bộ đếm 16 bit. [05-53]
23. **Hướng phát triển?** PIN thu ngân trên thẻ, MAC dữ liệu, băm PIN lặp, bộ đếm 32 bit, NFC, Java Card 3.x (SHA-256 cho chữ ký).
24. ★ **Bạn làm phần nào? Giải thích dòng này.** Theo bảng phân công đã chốt; ai cũng phải trả lời được câu ★ của lan-1, lan-2.
25. **Vì sao một applet mà không chia nhiều applet?** PIN, khóa AES, ví cùng ngữ cảnh, không mở lỗ qua tường lửa ([th5](../th/th5-chia-se-applet.md)). [05-33]
26. **Thời gian trên biên nhận lấy từ đâu? Tin được không?** Máy tính gửi xuống (thẻ không có đồng hồ); chỉ để ghi sổ, không làm điều kiện bảo mật.
