# Báo cáo đề tài: tổng quan các đợt (Lần 1 → Lần 3 + nộp bản mềm)

> Soạn 02/12/2026 sau khi đọc lại toàn bộ mã (`StudentCard.java` 861 dòng, `CardClient`, `CardSession`, các màn hình) và **chạy lại** các bộ kiểm thử. Yêu cầu của cô lấy nguyên văn từ [yeu-cau-de-tai-2026.md](../smart/docs/yeu-cau-de-tai-2026.md).
> Thư mục này **không thay** các file 01–07; nó gom lại theo từng đợt báo cáo: cần chuẩn bị gì, cấu hình gì, trình bày gì, bị hỏi gì.

## 0. Đọc theo thứ tự

| File | Nội dung | Ai đọc |
|---|---|---|
| [README.md](README.md) (file này) | Lịch, yêu cầu nguyên văn, thang điểm, hiện trạng từng đợt, việc còn lại | Cả nhóm |
| [lan-1.md](lan-1.md) | **Lần 1**: cấu hình JCIDE + phần mềm, kịch bản trình bày, kịch bản demo, phân tích từng chức năng theo mã, rủi ro, **câu hỏi + trả lời** | Cả nhóm, nhất là người phụ trách applet phần nền |
| [lan-2.md](lan-2.md) | **Lần 2**: AES (DEK/KEK), RSA (sinh khóa, xác thực thẻ, chữ ký biên nhận), cách chứng minh, câu hỏi | Người phụ trách applet bảo mật |
| [lan-3.md](lan-3.md) | **Lần 3 + nộp bản mềm**: phần mềm + CSDL, đủ chức năng, Word ≥ 30 trang, slide, video, phân công, điểm dự kiến, câu hỏi | Cả nhóm |
| [luong.md](luong.md) | **Luồng chi tiết**: đường đi một APDU, máy trạng thái, phiên PIN, từng luồng nghiệp vụ tới mức byte và dòng mã | Ai cũng phải hiểu (vấn đáp hỏi bất kỳ ai) |
| [kiem-tra-02-12.md](kiem-tra-02-12.md) | Biên bản kiểm tra ngày 02/12: đã chạy gì, kết quả, chỗ notes cũ lỗi thời, rủi ro mới tìm | Người giữ notes |
| [kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu) | 38 lệnh APDU của Lần 1 kèm kết quả mong đợi, chạy được bằng công cụ `thuc-hanh` trên JCIDE | Người demo |
| [thuc-hanh/](thuc-hanh/README.md) | **TH1 → TH6 áp vào đề tài**: cốt lõi từng bài, các loại khái niệm, quy tắc chọn (bền/tạm, giao dịch, AID, tường lửa, băm/mã hóa), dòng mã đề tài, câu hỏi nhiều tầng | Cả nhóm (vấn đáp) |

Câu hỏi lý thuyết chung (thẻ thông minh, JCRE, API, bền/tạm, giao dịch, install, chia sẻ, mật mã) vẫn ở [05-on-tap-van-dap.md](../05-on-tap-van-dap.md) mục A–I. Các file `lan-*.md` chỉ thêm câu hỏi **gắn với từng đợt** và trỏ về 05 khi trùng.

## 1. Lịch và yêu cầu nguyên văn

| Đợt | Ngày | Yêu cầu tối thiểu (nguyên văn của cô) |
|---|---|---|
| **Lần 1** | **30/11/2026** | Lên được giao diện cho phần mềm trên máy tính · Lên được ý tưởng chung cho bài toán, mô tả rõ ràng, chi tiết các chức năng · Tạo mã PIN, thay đổi, kiểm tra mã PIN, có cơ chế giới hạn số lần nhập sai · Triển khai lưu thông tin lên thẻ |
| **Lần 2** | **14/12/2026** | Triển khai lưu thông tin và mã hóa thông tin trên thẻ bằng mật mã khóa bí mật AES · Xác thực thẻ bằng mật mã khóa công khai RSA |
| **Lần 3** (lấy điểm cuối kì) | **28/12/2026** (dự kiến) | Xây dựng được phần mềm giao tiếp trên máy tính, có CSDL · Hoàn thành Project với đầy đủ chức năng đã được mô tả trong bài toán · Báo cáo bản Word, bản PP để thuyết trình |
| **Nộp bản mềm** | **2 ngày trước** buổi báo cáo cuối kì | Project + Word + Video demo + Phân công (ai làm gì) + Điểm dự kiến, gửi file nén. Thiếu một mục hoặc gửi muộn → **không được báo cáo, thi lại** |
| **Nộp lại sau khi sửa** | Cô thông báo sau | Toàn bộ bản mềm đã chỉnh sửa. Quá hạn → **hủy điểm, thi lại** |

> Hôm nay là 02/12: mốc Lần 1 (30/11) đã qua. Nếu nhóm **đã** báo cáo Lần 1 thì dùng [lan-1.md](lan-1.md) để ôn lại câu hỏi và sửa theo góp ý; nếu buổi bị **dời** thì làm đúng mục 3 và 4 của [lan-1.md](lan-1.md). Ghi kết quả buổi báo cáo vào mục 6 dưới đây.

Yêu cầu chung của đề (ví dụ thẻ bệnh nhân, nhóm áp sang thẻ sinh viên): PIN đổi được + giới hạn sai; lưu thông tin cá nhân (có ảnh); mã hóa **AES với khóa tạo từ PIN**, đổi được thông tin; nạp tiền / thanh toán, **mỗi lần phải xác thực PIN và dùng RSA hoặc ECC**; phần mềm trên máy tính để demo.

## 2. Thang điểm và hiện trạng

Tổng 10 điểm = Word 0,5 + thuyết trình 0,5 + Project 5 + **trả lời câu hỏi 4** (trả lời kém là trượt, không xét các mục khác).

| Tiêu chí (điểm) | Đợt chấm | Đáp ứng bằng | Mã | Kiểm thử | Trên JCIDE |
|---|---|---|---|---|---|
| Giao diện đẹp (0,5) | 1, 3 | Swing + FlatLaf, 10 màn hình, sáng/tối, Nhật ký APDU | `code/host/src/sinhvien/ui/` | UiShots 8/8 (23/11) | Chưa |
| Khởi tạo thẻ (0,5) | 1 | Tham số `install` (PIN quản trị) + `INIT_CARD 30` | `StudentCard` dòng 138–238, 447–493 | SimTest 49/49 + kịch bản Lần 1 38/38 (02/12) | Chưa |
| Thay đổi thông tin cá nhân (0,5) | 1–3 | `WRITE_OBJ 40` (CONTACT: sinh viên; INFO/ảnh: quản trị) | dòng 553–583 | có | Chưa |
| Mã hóa được thông tin (1) | 2 | AES-128-CBC trên thẻ, DEK bọc bằng KEK(PIN) | dòng 466–474, 578–582, 784–804 | SimTest soi EEPROM; DeepTest đối chiếu AES bằng JDK | Chưa |
| Thay đổi mã PIN, mã hóa mã PIN (0,5) | 1–2 | `CHANGE_PIN 22`; PIN lưu `SHA-256('P'‖salt‖PIN)` | dòng 387–441, 749–773 | có | Chưa |
| Tạo được cặp khóa RSA (0,5) | 2 | `rsaPair.genKeyPair()` trên thẻ, 1024 bit | dòng 212–216, 480 | có | Chưa |
| Xác thực được theo chức năng (0,5) | 2–3 | `AUTH_CARD 32` + chữ ký biên nhận nạp/trả/điểm danh | dòng 514–527, 627–685, 731–746 | DeepTest2: 1 302 biên nhận kiểm chữ ký | Chưa |
| Có CSDL (0,5) | 3 | SQL Server 2022 Express, 5 bảng, tự tạo | `schema-sqlserver.sql`, `DatabaseBootstrap` | `run-test-sqlserver.cmd` 52/52 (23/11) | — |
| Có demo chức năng (0,5) | 3 | Kịch bản 16 bước [th8 mục 6](../th/th8-ket-noi-phan-mem-csdl.md#6-kịch-bản-demo-quay-video) | — | — | Chưa quay video |

Kết luận: **mã đã đủ cho cả ba đợt**, nhưng **chưa có bước nào của applet đề tài chạy trên JCIDE**. Thứ thiếu lớn nhất là chứng minh trên môi trường của cô, video, Word, slide, và chốt phân công.

## 3. Hiện trạng chung (kiểm 02/12/2026)

| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| `SimTest` (49 kịch bản applet + phần mềm + CSDL SQLite) | **49/49** | chạy lại hôm nay |
| `DeepTest` (fuzz 4 400 APDU, đối chiếu AES/SHA-256 bằng JDK) | **167 đúng / 0 sai**, 11 điểm yếu đã biết | chạy lại hôm nay |
| `DeepTest2` (4 200 thao tác ngẫu nhiên so với mô hình viết riêng) | **31 đúng / 0 sai, 0 lệch**, 5 điểm yếu đã biết | chạy lại hôm nay |
| Kịch bản Lần 1 ([kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu)) | **38/38** trên thẻ giả lập | viết mới hôm nay |
| `run-test-sqlserver.cmd` trên SQL Server thật | 52/52 | ngày 23/11, chưa chạy lại |
| Bài thực hành TH1–TH7 + Kết nối trên **JCIDE 7.3.0.0** | 129/129 lệnh, mật mã 27/27 | ngày 29/11, **trên máy khác**, không phải applet đề tài |
| Applet đề tài `StudentCard` trên JCIDE | **chưa từng chạy** | việc số 1 |
| Phần mềm nối JCIDE (`card.mode=pcsc`) | **chưa** | `app.local.properties` vẫn `jcardsim` |
| Máy này: JCIDE | bộ JCKit Classic (`JCIDE.exe` 2.0.1.70, năm 2016), không có PyApduTool, không có `C:\workspace` | khác bản 7.3.0.0 của cô |
| Máy này: SQL Server `SQLEXPRESS`, dịch vụ Smart Card | đang chạy | |

## 4. Việc còn lại theo đợt

Cột "Đề xuất làm" theo phân công **chưa chốt** ở [06 mục 3](../06-ap-dung-kinh-nghiem-phan-cong.md#3-phân-công-đề-xuất-nhóm-chốt-lại); nhóm sửa lại cho đúng thực tế.

| # | Việc | Đợt | Đề xuất làm | Hướng dẫn |
|---|---|---|---|---|
| 1 | Tạo project `TheSinhVien` trong JCIDE, build 0 lỗi, Run với tham số cài đặt | 1 | Ngọc | [lan-1 mục 3.1](lan-1.md#31-jcide-applet-đề-tài) |
| 2 | Chạy [kich-ban/lan1-jcide.apdu](kich-ban/lan1-jcide.apdu) trên JCIDE, ghi kết quả | 1 | Ngọc | [lan-1 mục 3.4](lan-1.md#34-kiểm-nhanh-sau-khi-cấu-hình) |
| 3 | `card.mode=pcsc`, chạy phần mềm nối JCIDE từ đầu đến cuối | 1 | Thu | [lan-1 mục 3.2](lan-1.md#32-phần-mềm-máy-tính) |
| 4 | Chụp lại ảnh màn hình chạy với JCIDE (ảnh hiện có là giả lập) | 1, 3 | Thu | |
| 5 | Chốt phân công, điền "Người phụ trách" trong `th/`, mỗi người tự giải thích được phần của mình | 1 | Cả nhóm | [lan-1 mục 2.3](lan-1.md#23-phân-công-thực-tế-cần-chốt) |
| 6 | Kiểm thuật toán SHA-256, AES khóa tạm, RSA-CRT của applet trên JCIDE | 2 | Thảo | [lan-2 mục 6](lan-2.md#6-việc-phải-làm-trước-buổi-lần-2) |
| 7 | Ghi/đọc ảnh nhiều khối trên JCIDE (kiểm bộ đệm APDU với khối 240 byte) | 2 | Thảo | [lan-2 mục 6](lan-2.md#6-việc-phải-làm-trước-buổi-lần-2) |
| 8 | Quay video demo 16 bước | 3 | Thu | [lan-3 mục 4](lan-3.md#4-video-demo) |
| 9 | Word ≥ 30 trang (2 chương), slide | 3 | Cả nhóm | [lan-3 mục 3](lan-3.md#3-báo-cáo-word--30-trang) |
| 10 | Bảng phân công + điểm dự kiến, đặt tên file, nén, gửi **trước 2 ngày** | 3 | Cả nhóm | [lan-3 mục 5](lan-3.md#5-nộp-bản-mềm) |

## 5. Quy tắc đặt tên (áp cho Word, slide, phân công, file nén; project giữ tên gốc)

```text
L02_Nhóm 1_Thẻ sinh viên sử dụng Smart Card
```

Ví dụ của cô: `L01_Nhóm 1_ Thẻ gửi xe`.

## 6. Nhật ký các buổi báo cáo

| Buổi | Ngày | Ai trình bày | Cô hỏi gì | Góp ý phải sửa | Đã sửa |
|---|---|---|---|---|---|
| Lần 1 | | | | | |
| Lần 2 | | | | | |
| Lần 3 | | | | | |
