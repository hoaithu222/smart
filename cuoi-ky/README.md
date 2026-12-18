# Bộ tài liệu ôn cuối kỳ: Thẻ sinh viên Smart Card (Nhóm 1 · L02)

> Soạn ngày **18/12/2026**, sau buổi học 16/12 của cô Cao Thanh Vinh. Nhóm: Vũ Thị Hoài Thu (CT070254), Phạm Như Ngọc (CT070333), Nguyễn Thị Phương Thảo (CT070351).
> Mọi **tên file, tên test, số liệu** trong bộ này đã được đối chiếu với code trong [../code/](../code/README.md). Nếu thấy chỗ nào lệch với code thì **tin code**, rồi báo lại để sửa tài liệu.
> Mật khẩu trong tài liệu chỉ là **hằng số demo** (admin/`admin@123`, thungan/`thungan@123`, gv/`gv@123`, PIN quản trị `87654321`, PUK quản trị `876543210987`, PIN mặc định `111111`). Khóa thật như `escrow.key` không bao giờ được ghi vào đây.

## 1. Mục đích và cách đọc

Cô yêu cầu cuối kỳ: **báo cáo 15–20 phút, không slide, chỉ demo phần mềm**, rồi **vấn đáp** (~45 câu), và có thể **bảo sửa code ngay tại chỗ**. Trước đó còn một buổi **quiz ~40 câu / 30 phút** trên wifi trường. Vì vậy mỗi người phải hiểu cả hệ thống, không chỉ phần mình làm.

Bộ này gồm **8 thư mục** (hình 1). Mỗi thư mục giải thích một nhóm tính năng bằng lời dễ hiểu, kèm hình, và chỉ thẳng vào file code.

![Hình 1. Bản đồ 8 thư mục](hinh/h01-ban-do-8-thu-muc.svg)

**Chọn cách đọc theo thời gian còn lại:**

| Bạn có | Đọc theo thứ tự | Kết quả mong đợi |
|---|---|---|
| **30 phút** | README này (mục 2, 4, 5, 8) + ba hình, rồi lướt [07-demo-va-van-dap/README.md](07-demo-va-van-dap/README.md) | Biết cô yêu cầu gì, cái gì đã làm, cái gì chưa, mình sẽ bị hỏi kiểu gì |
| **2 giờ** | README này (15 phút) → [03-khoa-ma-hoa-kdf/README.md](03-khoa-ma-hoa-kdf/README.md) (60 phút) → [04-pin-vong-doi/README.md](04-pin-vong-doi/README.md) (45 phút) | Vẽ được chuỗi khóa PIN → KEK → DEK → dữ liệu và vòng đời PIN. Đây là chỗ cô hay hỏi sâu nhất |
| **1 ngày** | README này → 01 → 02 → 03 → 04 → 05 → 06 → 07 → 08 (tổng khoảng 8 giờ, đã gồm nghỉ giải lao tự thêm) | Đủ để demo, trả lời và sửa code |

Gợi ý: đọc xong mỗi thư mục, **gập tài liệu lại và tự nói to** điều vừa học trong 1 phút. Nói không trôi nghĩa là chưa nhớ.

## 2. Lịch và kế hoạch ôn từng ngày

### 2.1. Các mốc

| Ngày | Thứ | Sự kiện | Ghi chú |
|---|---|---|---|
| **18/12/2026** | Sáu | Hôm nay: nhận bộ tài liệu này | Việc đầu tiên: sao lưu `escrow.key` (mục 5.2) |
| **23/12/2026** | Tư | **Báo cáo giữa kỳ** (là điều kiện) | Demo + trả lời ngắn |
| **28/12 hoặc 30/12** | Hai / Tư | **Quiz** ~40 câu / 30 phút, trên wifi trường | Cô chọn một trong hai ngày. Hỏi lại cô cho chắc |
| **02/01/2027** | Bảy | **Hạn nộp bản mềm** (2 ngày trước buổi cuối kỳ) | Theo [../bao-cao/README.md](../bao-cao/README.md): Project + Word + Video demo + Phân công + Điểm dự kiến, nén lại. **Thiếu một mục hoặc nộp muộn thì không được báo cáo, phải thi lại.** Nên xác nhận lại ngày với cô |
| **04/01/2027** | Hai | **Báo cáo cuối kỳ** | 15–20 phút, không slide, demo + vấn đáp ~45 câu. Điểm: Word 0,5 + thuyết trình 0,5 + Project 5 + trả lời câu hỏi 4 |

![Hình 2. Đường thời gian](hinh/h02-duong-thoi-gian-18-12-den-04-01.svg)

### 2.2. Kế hoạch từng ngày (chỉ là gợi ý, dời theo lịch thật của nhóm)

Viết tắt trong bảng: **JC** = chạy thử JCIDE thật; **D** = tập demo bấm giờ; **N** = nhóm câu trong [07-demo-va-van-dap/van-dap-45-cau.md](07-demo-va-van-dap/van-dap-45-cau.md); **Quiz** = câu số mấy trong [07-demo-va-van-dap/quiz-on-tap.md](07-demo-va-van-dap/quiz-on-tap.md); **B** = bài sửa code mẫu trong [08-huong-dan-sua-code/README.md](08-huong-dan-sua-code/README.md).

| Ngày | Thứ | Việc chính |
|---|---|---|
| 18/12 | Sáu | Đọc README này + 3 hình. Chạy `code\run-feature-test.cmd`. **Sao lưu `escrow.key`** |
| 19/12 | Bảy | Đọc 03 và 04. **Vẽ tay** chuỗi khóa và vòng đời PIN. Quiz câu 1–10 |
| 20/12 | CN | Đọc 01, 02, 05, 06. **JC1**: chạy applet mới trên JCIDE thật lần đầu (mục 5.2, mục 8) |
| 21/12 | Hai | **D1** tập demo bấm giờ, lần 1. Vấn đáp N1–2 |
| 22/12 | Ba | **D2** tập demo lần 2, tập cả **kế hoạch B** (thẻ lỗi thì chuyển sang thẻ giả lập). N3–4. Chạy lại mọi bộ test (mục 6). Đi qua checklist mục 8 |
| **23/12** | **Tư** | **GIỮA KỲ** |
| 24/12 | Năm | Rút kinh nghiệm giữa kỳ. Quiz câu 1–20 |
| 25/12 | Sáu | Sửa code bài B1–3. Vấn đáp N5 |
| 26/12 | Bảy | Quiz câu 21–40. Làm bảng tóm tắt 1 trang. Đọc lướt [../kien-thuc/README.md](../kien-thuc/README.md) |
| 27/12 | CN | Làm thử quiz 30 phút bấm giờ. Sửa code bài B4–6 |
| 28/12 | Hai | **QUIZ** nếu cô chọn 28/12. Nếu không: ôn nhẹ, ngủ sớm |
| 29/12 | Ba | Làm lại quiz bấm giờ. Luyện **chéo** 45 câu (đổi người hỏi nhau) |
| 30/12 | Tư | **QUIZ** nếu cô chọn 30/12. Nếu không: soạn Word, quay video, bảng phân công |
| 31/12 | Năm | **JC2**: chạy JCIDE thật lần 2. Chốt bản nộp |
| 01/01 | Sáu | **D3** tập demo lần 3. Nộp bản mềm sớm một ngày để dư thời gian |
| 02/01 | Bảy | **Hạn nộp bản mềm.** Luyện chéo lần 2. Một người đóng vai cô, ra đề sửa code bất ngờ |
| 03/01 | CN | **D4** tổng duyệt. Kiểm tra máy, cáp, đầu đọc, thẻ dự phòng. Ngủ sớm |
| **04/01** | **Hai** | **CUỐI KỲ** |

Nếu bài sửa code trong 08 ít hơn 6 bài thì dồn các ngày B lại, đừng bỏ ngày luyện.

## 3. Mục lục 8 thư mục

| # | Thư mục | Học gì | Bao lâu |
|---|---|---|---|
| 01 | [01-phan-quyen/README.md](01-phan-quyen/README.md) | Ai được làm gì. Ma trận 4 vai trò × 16 chức năng × 11 màn hình. Vì sao admin chỉ ở desktop | 30 phút |
| 02 | [02-du-lieu-the-va-csdl/README.md](02-du-lieu-the-va-csdl/README.md) | Cái gì nằm trên thẻ, cái gì chỉ nằm trong CSDL (kiểu thẻ CCCD). Số thẻ `KMA-…`. Cột DB mới và tự nâng cấp | 45 phút |
| 03 | [03-khoa-ma-hoa-kdf/README.md](03-khoa-ma-hoa-kdf/README.md) | DEK, KEK, PBKDF2, ba bản bọc DEK, escrow. **Phần khó nhất, đọc kỹ** | 60 phút |
| 04 | [04-pin-vong-doi/README.md](04-pin-vong-doi/README.md) | Vòng đời PIN: mặc định → `6986` → đổi PIN → sai 3 lần → PUK → khóa → khôi phục | 45 phút |
| 05 | [05-phat-hanh-xac-thuc/README.md](05-phat-hanh-xac-thuc/README.md) | Phát hành thẻ từng bước, cấp hàng loạt, xác thực RSA challenge–response | 45 phút |
| 06 | [06-validate-anh/README.md](06-validate-anh/README.md) | Kiểm dữ liệu hồ sơ (ngày sinh, SĐT, email, CCCD) và kiểm ảnh trước khi ghi xuống thẻ | 30 phút |
| 07 | [07-demo-va-van-dap/README.md](07-demo-va-van-dap/README.md) | Kịch bản demo ([kich-ban-demo.md](07-demo-va-van-dap/kich-ban-demo.md)), 45 câu vấn đáp ([van-dap-45-cau.md](07-demo-va-van-dap/van-dap-45-cau.md)), quiz 40 câu ([quiz-on-tap.md](07-demo-va-van-dap/quiz-on-tap.md)) | 2 giờ |
| 08 | [08-huong-dan-sua-code/README.md](08-huong-dan-sua-code/README.md) | Cách sửa code nhanh khi cô yêu cầu: tìm đúng file, sửa, biên dịch, chạy test | 1,5 giờ |

Tài liệu sẵn có ngoài bộ này, vẫn dùng được: [../kien-thuc/README.md](../kien-thuc/README.md) (kiến thức nền, 10 hình), [../03-thiet-ke.md](../03-thiet-ke.md) (thiết kế), [../05-on-tap-van-dap.md](../05-on-tap-van-dap.md) (ôn tập vấn đáp bản cũ), [../07-cai-dat-chay-that.md](../07-cai-dat-chay-that.md) (cài và chạy JCIDE), [../06-ap-dung-kinh-nghiem-phan-cong.md](../06-ap-dung-kinh-nghiem-phan-cong.md) (đề xuất phân công).

## 4. Bảng truy vết: yêu cầu của cô → trạng thái → code → test → tài liệu

Bốn nhãn trạng thái: **Đã làm**, **Đã làm + đã test**, **Một phần**, **Chưa**. Tên test là tên **mục** trong file test (chạy lên sẽ thấy đúng dòng chữ này).

![Hình 3. Ma trận truy vết](hinh/h03-truy-vet-yeu-cau.svg)

| # | Yêu cầu của cô | Trạng thái | File code chính (trong `code\`) | Test chứng minh | Tài liệu |
|---|---|---|---|---|---|
| R1 | Phân quyền rõ; **admin phải ở web/desktop**, không chấp nhận admin chỉ ở app điện thoại | Đã làm + đã test (phần mềm là Swing chạy desktop; chưa có app điện thoại) | `host\src\sinhvien\host\Permissions.java` (`allowed(role, f, platform)`), `ui\MainView.java` (`pagesFor`), `ui\SecurityPage.java` (`permissionCard`) | `FeatureTest`: "Ma trận phân quyền" (11). `BatchLockTest`: vai không phải admin không thấy Phát hành / Cấp hàng loạt. `UiShots`: "Chế độ sinh viên chỉ có 4 màn" | [01](01-phan-quyen/README.md) |
| R2 | **Validate** dữ liệu khi tạo thông tin và gửi ảnh xuống thẻ | Đã làm + đã test | `host\ProfileValidator.java`, `host\PhotoCheck.java` (`loadChecked`, `verifyCardJpeg`), `host\CardIssuer.java` (`validate`), `ui\StudentForm.java`, `ui\IssueCardPage.java` | `FeatureTest`: "Kiểm dữ liệu hồ sơ…" (25) và "Kiểm tra ảnh trước khi gửi xuống thẻ" (9). `BatchLockTest`: "Thêm sinh viên (chưa cấp thẻ)" | [06](06-validate-anh/README.md) |
| R3 | **PIN mặc định + bắt đổi PIN lần đầu** | Đã làm + đã test | `applet\src\sinhvien\StudentCard.java` (`initCard`, `SW_PIN_MUST_CHANGE`, `changePin`), `host\PinPolicy.java`, `ui\FirstPinDialog.java`, `ui\Page.java` (`withPin`, `forceFirstPinChange`) | `FeatureTest`: "PIN mặc định, bắt đổi PIN ở lần dùng đầu" (23) và "Chính sách PIN mới (phần mềm)" (13). `BatchLockTest`: kiểm `6986` + đổi PIN lần đầu | [04](04-pin-vong-doi/README.md) |
| R4 | Xử lý ảnh; lưu dữ liệu vào thẻ **và** DB giống CCCD | Đã làm + đã test | `host\ProfileTlv.java` (`DB_ONLY_TAGS`), `host\CardRepository.java` (`upsertStudent`, `saveIssuedCard`), `host\db\schema-sqlite.sql`, `schema-sqlserver.sql`, `host\DatabaseBootstrap.java` (`upgradeSqlite`), `host\SchoolKey.java` (`encryptPhoto`) | `FeatureTest`: "Trường chỉ lưu CSDL (CCCD, thường trú) và ảnh mã hóa trong CSDL" (11). `SimTest`: EEPROM không chứa dữ liệu rõ. `LedgerTest`: nâng cấp CSDL cũ | [02](02-du-lieu-the-va-csdl/README.md) |
| R5 | **Ảnh mã hóa**; DEK sinh ngẫu nhiên, bọc bằng khóa từ PIN; đổi PIN thì bọc lại; quên PIN vẫn giải mã được (**escrow**) | Đã làm + đã test | `StudentCard.java` (`initCard`, `wrapDekInto`, `unwrapDek`, `rewrapDekWithNewPin`, `resetPinEscrow`), `host\SchoolKey.java` (`escrowKey`), `ui\PinPage.java` (`escrowReset`), `host\CardClient.java` (`resetPinEscrow`) | `FeatureTest`: "Quên cả PIN lẫn PUK: admin cấp lại PIN bằng khóa khôi phục (escrow)" (13) và "Khóa trường (escrow.key)" (6). `DeepTest`: mục 4 (đối chiếu mật mã bằng JDK độc lập) | [03](03-khoa-ma-hoa-kdf/README.md), [04](04-pin-vong-doi/README.md) |
| R6 | **KDF**: PBKDF2 có salt và số vòng, giải thích lựa chọn | Đã làm + đã test | `StudentCard.java` (`deriveDk`, `hmac`, `KDF_ITER_DEFAULT`, `KDF_ITER_MAX`), `host\AppConfig.java` (`simKdfIter`), `host\SimCardChannel.java` | `FeatureTest`: "KDF (PBKDF2) và khóa PIN sau 3 lần nhập sai" (9). `DeepTest`: mục 4. `DeepTest2`: mục 2 (dò PIN offline) | [03](03-khoa-ma-hoa-kdf/README.md) |
| R7 | Mã thẻ theo quy tắc **đơn vị – ngày cấp – số thứ tự** | Đã làm + đã test | `host\CardNumber.java`, `host\CardRepository.java` (`nextCardNo`), `StudentCard.java` (`CARD_NO_*`), chỉ mục `uq_the_so_the` | `FeatureTest`: "Số thẻ có quy tắc: đơn vị - ngày cấp - số thứ tự" (6) | [02](02-du-lieu-the-va-csdl/README.md), [05](05-phat-hanh-xac-thuc/README.md) |
| R8 | **Xác thực RSA** challenge–response; **demo nhiều thẻ** | Đã làm + đã test (trên jCardSim; chưa thử trên JCIDE thật) | `StudentCard.java` (`authCard`), `host\CardClient.java` (`authenticate`, `signChallenge`), `host\CardCrypto.java` (`verify`, `authMessage`), `ui\BatchIssuePage.java`, `host\IssueQueue.java` | `SimTest`: "Xác thực thẻ bằng RSA (challenge-response)". `DeepTest`: mục 5. `BatchLockTest`: "Cấp thẻ hàng loạt trên thẻ giả lập", "Hàng đợi cấp thẻ" | [05](05-phat-hanh-xac-thuc/README.md), [07](07-demo-va-van-dap/README.md) |
| R9 | **Sai PIN 3 lần là khóa** | Đã làm + đã test | `StudentCard.java` (`PIN_TRY_LIMIT`, `PUK_TRY_LIMIT`, `throwWrongSecret`, `checkSecret`), `ui\PinPage.java` | `FeatureTest`: "KDF (PBKDF2) và khóa PIN sau 3 lần nhập sai" (63C2 → 63C1 → 6983, PIN đúng vẫn bị 6983, PUK mở). `DeepTest`: mục 2 | [04](04-pin-vong-doi/README.md) |
| R10 | Báo cáo không slide 15–20', demo, vấn đáp ~45 câu, quiz 40 câu | Một phần: tài liệu đã có, **chưa tập bấm giờ** | (không phải code) | Chưa có: cần tập D1–D4 ở mục 2.2 | [07](07-demo-va-van-dap/README.md) |
| + | **Demo nhiều trường hợp** | Một phần: phần mềm đủ, chưa tập | `ui\BatchIssuePage.java`, `host\IssueQueue.java` | `BatchLockTest`: "Lỗi giữa chừng", "Cảnh báo thẻ khóa / không hợp lệ" | [07](07-demo-va-van-dap/README.md) |
| + | **Thống nhất chức năng trong nhóm** | **Chưa** (cần họp, mục 8) | (không phải code) | Chưa có | [../06-ap-dung-kinh-nghiem-phan-cong.md](../06-ap-dung-kinh-nghiem-phan-cong.md) (mới là đề xuất) |
| + | **Thống kê bảng điểm** (nếu có) | Một phần: chỉ có màn "Thống kê" giao dịch nạp/chi (tổng nạp, chi, biểu đồ 7 ngày, chi theo dịch vụ). Đề tài này không quản lý điểm học tập, và nhóm **chưa rõ ý cô** | `ui\StatsPage.java`, `host\CardRepository.java` (thống kê) | `UiShots` chụp màn hình, không kiểm số liệu | Cần hỏi lại cô |
| JC | **Chạy trên JCIDE / thẻ thật** (applet 18/12) | **Chưa** (CAP và verifier đạt) | `applet\build-cap.cmd` | CAP Java Card 2.2.2: 0 lỗi 0 cảnh báo, verifier 0 lỗi, 9324 byte | [../07-cai-dat-chay-that.md](../07-cai-dat-chay-that.md) |

## 5. Cái gì đã đổi so với trước 18/12

### 5.1. Bảng thay đổi

| Hạng mục | Trước 18/12 | Từ 18/12 |
|---|---|---|
| Khóa từ PIN | SHA-256 một lần | **PBKDF2-HMAC-SHA256** chạy trên thẻ, salt = salt thẻ (16 byte) ‖ byte vai trò, mặc định 1000 vòng (tối đa 10000, tham số cài đặt thứ 3) |
| Khôi phục khi quên PIN và PUK | Không có | **Escrow**: bản bọc DEK thứ 3 (`dekByEsc`), lệnh `RESET_PIN_ESCROW` (INS `0x25`), khóa trường `escrow.key` |
| PIN ban đầu | Sinh viên tự đặt lúc phát hành | PIN mặc định hoặc ngẫu nhiên (`app.pin.initial`), thẻ trả **`6986`** cho tới khi đổi PIN (`INIT_CARD P1=01`) |
| Số thẻ | Chỉ có mã sinh viên | **`KMA-yyyyMMdd-NNNNNN`**, lưu trên thẻ và trong bảng `the` (duy nhất) |
| Kiểm dữ liệu | Kiểm cơ bản trong từng form (`ui\Validators.java`) | `ProfileValidator` + `PhotoCheck`, báo **mọi lỗi một lượt**, dùng ở mọi đường vào |
| Ảnh trong CSDL | Lưu nguyên byte, không mã hóa (cột `anh`) | Mã hóa **AES-GCM** (đầu `SBC1`), khóa dẫn xuất từ `escrow.key` |
| Phân quyền | Chưa có bảng quyền chung (không có `Permissions.java`) | `Permissions.java` là **nguồn duy nhất**, hiện ma trận ở màn "Bảo mật thẻ" |
| Cột CSDL mới | Không có | `sinh_vien`: `so_cccd`, `dia_chi_thuong_tru`. `the`: `so_the`, `escrow_nonce`, `kdf_iter`, `che_do_pin`, `nguoi_phat_hanh`, `ngay_kich_hoat`, `van_tay_khoa`. **Tự nâng cấp** CSDL cũ khi khởi động (SQL Server dùng `COL_LENGTH`, SQLite dùng `upgradeSqlite`) |
| Nhật ký APDU | Che PIN | Che thêm INS `24` và `25` |
| Bộ test | `SimTest`, `DeepTest` (167), `DeepTest2` (31), `LedgerTest`, `UiShots`, `BatchLockTest` | Thêm **`FeatureTest`** (126). `DeepTest` lên 170, `DeepTest2` lên 32 |

### 5.2. CẢNH BÁO (đọc kỹ)

| Cảnh báo | Vì sao | Làm gì |
|---|---|---|
| **`escrow.key` phải sao lưu** | Mất file này là mất cả khả năng cấp lại PIN bằng escrow **lẫn** khả năng giải mã ảnh đã mã hóa trong CSDL. File nằm **cạnh file cấu hình** (`app.properties` hoặc `app.local.properties`) và đã `.gitignore` (`**/escrow.key`) | Chép sang ít nhất 2 nơi **ngoài git** (USB, kho riêng của nhóm). Dòng trong file có dạng `SBC-SCHOOL-KEY-V1 <64 hex>`. Đổi khóa khi CSDL đã có ảnh mã hóa sẽ báo "Không giải mã được ảnh" |
| **Thẻ cũ (SHA-256, trước 18/12) không dùng được với applet mới** | Cách dẫn xuất khóa đã đổi sang PBKDF2 và thêm bản bọc escrow | **Cài lại applet** rồi **phát hành lại thẻ**. Thẻ giữ số vòng KDF suốt đời, muốn đổi số vòng cũng phải cài lại applet |
| **Applet mới chưa chạy trên JCIDE hoặc thẻ thật ở máy này** | Mới chạy trên jCardSim + bộ chuyển đổi và verifier. Bản applet **cũ** đã chạy JCIDE 7.3.0.0 ngày 02/12 (xem [../bao-cao/README.md](../bao-cao/README.md)) | Chạy **JC1** (20/12) và **JC2** (31/12). Kịch bản APDU cũ `bao-cao\kich-ban\lan1-jcide.apdu` viết cho applet cũ, chưa kiểm lại với bản 18/12 |
| **Chính sách PIN yếu chỉ ở phần mềm** (điểm yếu F-12) | Thẻ không tự chặn PIN dễ đoán hoặc PIN trùng PUK; `PinPolicy` ở phía máy tính chặn | Nếu cô hỏi: nói thẳng đây là giới hạn đã biết, nêu hướng khắc phục (đưa luật xuống applet) |
| Các điểm yếu khác đã biết | `DeepTest` ghi 11 điểm yếu, `DeepTest2` ghi 5 (như F-11 dò PIN offline, F-13 CBC không MAC) | Chủ động nêu, đừng đợi bị hỏi. Chi tiết ở [03-khoa-ma-hoa-kdf/README.md](03-khoa-ma-hoa-kdf/README.md) |

## 6. Cách chạy mọi bộ test và kết quả 18/12

Mở cửa sổ lệnh tại thư mục `code\`. Cần JDK 8 trở lên trong PATH và đã chạy `host\tai-thu-vien.cmd` một lần.

| Bộ test | Lệnh | Kiểm gì | Kết quả 18/12 |
|---|---|---|---|
| `FeatureTest` | `run-feature-test.cmd` | Mọi tính năng mới theo yêu cầu cô (10 mục: KDF + khóa 3 lần sai, PIN mặc định + `6986`, escrow, số thẻ, kiểm dữ liệu, ảnh, trường chỉ-CSDL, `escrow.key`, chính sách PIN, ma trận quyền) | **126/126** trên SQLite; 127 kiểm tra trên SQL Server thật |
| `DeepTest` | `run-deep-test.cmd` | Kiểm sâu mật mã: đối chiếu PBKDF2/AES/RSA với JDK độc lập, thử tấn công | **170 đúng, 0 sai, 11 điểm yếu đã biết** |
| `DeepTest2` | `run-deep-test2.cmd` | Dò PIN offline, các tình huống biên | **32 đúng, 0 sai, 5 điểm yếu** |
| `BatchLockTest` | `run-batch-test.cmd` | Cấp hàng loạt, file CSV, hàng đợi cấp thẻ, cảnh báo thẻ khóa | **97/97** |
| `SimTest` + `UiShots` | `run-test.cmd` | Kịch bản applet + thư viện + CSDL, và chạy đủ luồng giao diện (chụp ảnh màn hình) | **49/49** (SQLite), **8/8** giao diện |
| `SimTest` trên SQL Server | `run-test-sqlserver.cmd` | Như trên nhưng CSDL SQL Server thật (database riêng `the_sinh_vien_test`, tự tạo và xóa) | **52/52** |
| `LedgerTest` | `run-ledger-test.cmd` (thêm `sqlserver` để chạy SQL Server thật, database `the_so_gd_test`) | Sổ giao dịch theo từng thẻ, nâng cấp CSDL cũ | **18/18** |
| CAP Java Card | `applet\build-cap.cmd` (cần JDK 8 + Java Card Dev Kit 2.2.2) | Applet qua bộ chuyển đổi và off-card verifier của Oracle | **0 lỗi, 0 cảnh báo**, 9324 byte |

Lưu ý khi chạy:

- `run-test.cmd`, `run-deep-test.cmd`, `run-deep-test2.cmd` đều **xóa và tạo lại `code\build`**, nên **không chạy song song**. `run-feature-test.cmd`, `run-batch-test.cmd`, `run-ledger-test.cmd` biên dịch vào thư mục tạm, không đụng `code\build`.
- `run-feature-test.cmd` chỉ chạy SQLite. Bản SQL Server của `FeatureTest` phải gọi tay `java -Dtest.config=<file .properties> …` với tên database kết thúc bằng `_test`.
- Mọi bài test SQL Server chỉ dùng database có đuôi `_test`, **không đụng** `the_sinh_vien`.
- Số liệu `SimTest` (SQLite và SQL Server), `LedgerTest`, `UiShots`, CAP ghi nhận trong ngày 18/12. Trước 22/12 hãy **tự chạy lại** và ghi số mới, đừng chỉ dựa vào bảng này.

## 7. Ghi chú TravelPass → Thẻ sinh viên

Bản tóm tắt buổi học 16/12 nhắc tới một đề tài tên **"TravelPass"** (DEK, KEK, Escrow, `PinGuard.java`). Đó **không phải** project của nhóm. Mọi yêu cầu trong đó đã được đổi sang Thẻ sinh viên như sau. Đây là chỗ **duy nhất** trong bộ tài liệu nhắc tên TravelPass.

| Trong bản tóm tắt (TravelPass) | Tương ứng trong project này |
|---|---|
| `PinGuard.java` | Phần PIN trong `StudentCard.java`: `OwnerPIN` + PBKDF2 + đếm sai + SW `6986` |
| DEK (khóa dữ liệu) | DEK AES-128 sinh ngẫu nhiên **trên thẻ** lúc `INIT_CARD` |
| KEK (khóa bọc) | Khóa dẫn xuất bằng PBKDF2 từ PIN, từ PUK, từ khóa khôi phục. Ba KEK bọc ba bản `dekByPin`, `dekByPuk`, `dekByEsc` |
| Escrow | Khóa khôi phục (RK) từng thẻ, dẫn xuất từ `escrow.key` của trường; lệnh `RESET_PIN_ESCROW` |
| "Travel" (hồ sơ chuyến đi) | Hồ sơ **thẻ sinh viên** (INFO, CONTACT, PHOTO) |

## 8. Việc nhóm cần thống nhất trước 23/12

Cột "Người nhận" để trống: nhóm họp rồi tự điền.

| # | Việc | Hạn đề xuất | Người nhận |
|---|---|---|---|
| 1 | Chia **ai demo phần nào** (R1–R10 chia 3 người). Ai cũng vẫn phải nắm cả hệ thống | 20/12 | |
| 2 | **Cài JCIDE thật** và chạy applet 18/12 (JC1); ghi nhật ký vào [../04-moi-truong-cau-hinh.md](../04-moi-truong-cau-hinh.md) | 20/12 | |
| 3 | Chạy thử trên **thẻ ảo JCIDE** (kịch bản APDU cũ có thể cần cập nhật, mục 5.2) | 22/12 | |
| 4 | Chốt **PIN mặc định**: dùng `default` (`111111`) hay `random` (`app.pin.initial`) khi demo. Nói đúng điều mình chọn khi cô hỏi | 20/12 | |
| 5 | **Sao lưu `escrow.key`** vào 2 nơi ngoài git, và nhớ máy demo đang dùng khóa nào | 18/12 | |
| 6 | Quyết định có **ghi phiếu bàn giao PIN/PUK** (CSV) khi demo cấp hàng loạt không. File này chứa PIN/PUK, **không đưa lên git hay gửi qua chat** | 22/12 | |
| 7 | Hỏi cô: **ngày quiz** (28 hay 30/12), **ngày nộp bản mềm**, và "thống kê bảng điểm" nghĩa là gì | 20/12 | |
| 8 | Họp **thống nhất chức năng** của nhóm, chốt bảng phân công (xem [../06-ap-dung-kinh-nghiem-phan-cong.md](../06-ap-dung-kinh-nghiem-phan-cong.md)) | 22/12 | |
| 9 | Chuẩn bị **kế hoạch B**: thẻ lỗi hoặc đầu đọc lỗi thì chuyển sang thẻ giả lập, máy dự phòng, bản chạy sẵn | 22/12 | |
| 10 | Phân việc **Word, video demo, điểm dự kiến** cho bản nộp | 30/12 | |

## 9. Tự kiểm tra

Trả lời miệng, rồi mở đáp án.

1. Đổi PIN có phải mã hóa lại ảnh trên thẻ không? Vì sao?
2. Thẻ trả `6986` nghĩa là gì, và làm gì để hết?
3. Quên cả PIN lẫn PUK thì admin làm gì? Dữ liệu cũ còn giải mã được không?
4. Mất `escrow.key` thì mất những gì?
5. Vì sao chọn PBKDF2 mà không phải Argon2?
6. Vì sao admin không dùng được trên app điện thoại?

<details>
<summary>Đáp án</summary>

1. **Không.** DEK là khóa ngẫu nhiên mã hóa dữ liệu; PIN chỉ dùng để *bọc* DEK. Đổi PIN là mở DEK bằng PIN cũ rồi bọc lại bằng PIN mới (`rewrapDekWithNewPin`), dữ liệu không đụng tới.
2. PIN ban đầu **chưa được đổi** (`pinMustChange`). Mọi chức năng thường bị chặn tới khi `CHANGE_PIN` (PIN mới phải khác PIN ban đầu) hoặc `UNBLOCK_PIN`.
3. Admin xác thực rồi dùng khóa khôi phục (escrow, `RESET_PIN_ESCROW`) đặt PIN mới. **Còn giải mã được**, vì DEK vẫn giữ nguyên, chỉ bản bọc `dekByEsc` được mở và bọc lại.
4. Mất khả năng cấp lại PIN bằng escrow, và **không giải mã được ảnh đã mã hóa trong CSDL** (khóa ảnh cũng dẫn xuất từ file này).
5. Argon2 cần nhiều RAM; thẻ Java Card chỉ có vài trăm byte RAM và chỉ có SHA-256 sẵn. PBKDF2 chỉ cần SHA-256 (HMAC tự cài), nên chạy được trên thẻ. Đổi lại số vòng thấp (1000), phải nói thẳng đây là thỏa hiệp.
6. Cô yêu cầu admin ở web/desktop. Phần mềm là ứng dụng Swing chỉ chạy trên máy tính (không có bản điện thoại). `Permissions.allowed(role, f, platform)` từ chối vai ADMIN khi `Platform.MOBILE` là quy tắc dự phòng, có test; giao diện Swing không cần gọi nó. Thanh bên, màn Bảo mật thẻ, test và tài liệu cùng đọc một nguồn `Permissions`.

</details>

## 10. Bẫy hay gặp

| Bẫy | Cách xử lý |
|---|---|
| Nói "đã chạy trên thẻ thật" | **Sai.** Applet 18/12 mới chạy jCardSim + CAP/verifier. Chỉ bản cũ từng chạy JCIDE (02/12) |
| Nói "PBKDF2 là an toàn tuyệt đối" | 1000 vòng là **yếu** so với khuyến nghị hiện nay (hàng trăm nghìn vòng). Thẻ chậm nên phải hạ; dò PIN offline vẫn khả thi nếu lấy được dữ liệu thẻ (DeepTest2 mục 2) |
| Số test lệch giữa máy | FeatureTest: 126 (SQLite), 127 (SQL Server). Đừng nói số cứng mà không nói CSDL nào |
| Cấp hàng loạt trên giả lập: tìm nút "Thẻ trắng mới" | Không có nút này. Bấm **"Đã rút thẻ – tiếp tục"** để có thẻ trắng mới (`BatchIssuePage`) |
| Điền mẫu ở màn phát hành | `fillSample()` chọn **ngẫu nhiên** 1 trong 3 sinh viên mẫu và không điền PIN quản trị. Tập trước, đừng để bất ngờ giữa buổi |
| Chạy hai bộ test dùng `code\build` cùng lúc | Chúng xóa thư mục của nhau. Chạy lần lượt |
| Để `escrow.key`, phiếu PIN/PUK, `app.local.properties` lên git | Đều chứa bí mật. Kiểm `.gitignore` trước khi nộp |
| Quên hạn nộp bản mềm (2 ngày trước cuối kỳ) | Thiếu hoặc muộn thì **không được báo cáo**. Đặt nhắc ngày 01/01 |
| Nhầm TravelPass với đề tài này | Xem mục 7 |
