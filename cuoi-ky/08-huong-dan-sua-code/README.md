# 08 · Hướng dẫn sửa code: "Cô bảo sửa thì sửa ở đâu?"

> Dành cho nhóm 1 (L02) khi báo cáo cuối kỳ **04/01/2027**. Mọi tên file, tên hàm, tên hằng và con số trong tài liệu đã đối chiếu với code ở `D:\sbc\smart\code` (bản 18/12/2026). **Sáu bài sửa mẫu đã chạy thật trên một bản sao** của thư mục `code` (không đụng code gốc); kết quả test ghi bên dưới là kết quả thật, kể cả những chỗ đỏ.
>
> Số dòng (ví dụ "dòng 74") chỉ để định hướng, code sẽ lệch vài dòng sau khi sửa: **hãy tìm bằng tên** (`Ctrl+F` / `findstr /s /n "PIN_TRY_LIMIT" code\*.java`).

## Cô yêu cầu gì? → mình làm gì

Buổi bảo vệ nào cũng có một khoảnh khắc: cô nhìn màn hình, rồi nói *"em đổi giúp cô chỗ này xem"*. Cả nhóm thường biết **mình đã làm** chức năng đó, nhưng quên **nó nằm ở file nào**, và sợ sửa xong thì cái khác đỏ theo. Tài liệu này sinh ra để khoảnh khắc đó không còn đáng sợ. Cách nghĩ rất đơn giản: *tìm đúng chỗ → sửa một chỗ nhỏ → biên dịch thử → chạy đúng bộ test → đọc dòng SAI*.

| Cô nói | Mình làm | Xem |
|---|---|---|
| "Đổi số lần sai PIN từ 3 lên 5" | Sửa hằng `PIN_TRY_LIMIT` + 6 chỗ chữ trên giao diện; test sẽ đỏ vì còn ghi luật cũ | [Bài 1](#bài-1-đổi-số-lần-sai-pin-từ-3-lên-5) |
| "Thêm luật cho số điện thoại" | Sửa `ProfileValidator.normalizePhone` + 1 dòng test | [Bài 2](#bài-2-thêm-luật-số-điện-thoại) |
| "Số thẻ đổi thành đơn vị-năm-số thứ tự" | Sửa `CardNumber` (một file), chỗ gọi tự theo | [Bài 3](#bài-3-đổi-định-dạng-số-thẻ) |
| "Giảm số vòng PBKDF2 xuống 500" | Sửa `KDF_ITER_DEFAULT` hoặc chỉ cần đổi `card.sim.kdfIter` | [Bài 4](#bài-4-đổi-số-vòng-pbkdf2-còn-500) |
| "Thêm vai trò Bảo vệ, chỉ được điểm danh" | Sửa `Permissions` + 2 file schema + 3 chỗ giao diện | [Bài 5](#bài-5-thêm-vai-trò-bao_ve) |
| "Thêm trường Dân tộc lên thẻ" | Đi qua 12 chỗ, quên `ProfileValidator` thì trường biến mất im lặng | [Bài 6](#bài-6-thêm-trường-dân-tộc-lên-thẻ) |
| "Thêm một lệnh mới cho thẻ" | Sáu nơi phải đụng (Hình 5) | [mục 23 của bảng tra](#bang-tra-cuu) |
| "Cái này nằm ở file nào?" | Hình 4 (bản đồ nhiệt) rồi bảng tra cứu | bên dưới |

Đọc kèm: phần "đứng ở đâu" ở [cuoi-ky/README.md](../README.md); phần "nói gì khi bị hỏi" ở [07 · Demo và vấn đáp](../07-demo-va-van-dap/README.md) và [45 câu vấn đáp](../07-demo-va-van-dap/van-dap-45-cau.md). Hiểu *vì sao* một con số như vậy thì đọc thư mục chuyên đề: [01 phân quyền](../01-phan-quyen/README.md) · [02 dữ liệu thẻ và CSDL](../02-du-lieu-the-va-csdl/README.md) · [03 khóa, mã hóa, KDF](../03-khoa-ma-hoa-kdf/README.md) · [04 PIN và vòng đời](../04-pin-vong-doi/README.md) · [05 phát hành, xác thực](../05-phat-hanh-xac-thuc/README.md) · [06 kiểm dữ liệu, ảnh](../06-validate-anh/README.md).

## Bản đồ ba lớp

Hình dung project là tòa nhà ba tầng. Tầng dưới cùng là **thẻ** (applet), giữ bí mật và tự từ chối khi sai. Tầng giữa là **thư viện máy tính**, nơi có luật nghiệp vụ và nơi duy nhất nói chuyện với thẻ bằng APDU. Tầng trên là **giao diện Swing**, chỉ hiện chữ và nhận ô nhập. Cô đòi đổi *luật* thì vào tầng giữa, đổi *chữ/bố cục* thì tầng trên, đổi *hằng số của thẻ* thì tầng dưới (và nhớ rằng thẻ đã phát hành không tự đổi theo).

![Hình 1. Ba lớp của project](hinh/h01-kien-truc-3-lop.svg)

| Lớp | Thư mục (trong `code\`) | File chính | Sửa xong thì |
|---|---|---|---|
| 1 · Applet | `applet\src\sinhvien\StudentCard.java` (1 file) | hằng số đầu file, `process()`, 18 lệnh INS, PBKDF2/AES/RSA | `applet\build-cap.cmd` rồi **cài lại applet**; thẻ cũ giữ hằng số cũ |
| 2 · Thư viện máy tính | `host\src\sinhvien\host\` | `CardClient`, `CardIssuer`, `CardRepository`, `ProfileTlv`, `ProfileValidator`, `PhotoCheck`, `PinPolicy`, `CardNumber`, `Permissions`, `AppConfig` | biên dịch lại là đủ |
| 3 · Giao diện | `host\src\sinhvien\ui\` | `MainView`, `Page`, `IssueCardPage`, `BatchIssuePage`, `MyInfoPage`, `PinPage`, `SecurityPage` | biên dịch lại là đủ |
| Dữ liệu | `host\src\sinhvien\host\db\` | `schema-sqlite.sql`, `schema-sqlserver.sql` | `DatabaseBootstrap` tự nâng cấp CSDL cũ (nếu đã viết phần nâng cấp) |
| Cấu hình | `host\app.properties` | đọc qua `AppConfig` | chạy lại phần mềm; không cần build |
| Kiểm thử | `test\src\` + `run-*.cmd` ở thư mục `code\` | `SimTest`, `FeatureTest`, `DeepTest`, `DeepTest2`, `LedgerTest`, `sinhvien\ui\BatchLockTest`, `sinhvien\ui\UiShots` | chính là "đặc tả" bằng số cứng (xem Bài 1) |

Quy ước viết tắt trong các bảng dưới: `host\` = `code\host\src\sinhvien\host\`, `ui\` = `code\host\src\sinhvien\ui\`, `test\` = `code\test\src\`, `StudentCard.java` = `code\applet\src\sinhvien\StudentCard.java`.

Hình 4 cho thấy **loại thông tin nào nằm ở file nào**. Muốn đổi loại thông tin nào, đi dọc cột đó và mở file có `●●●` trước. Chú ý dòng cuối: test luôn "nóng" ở hầu hết cột, vì test ghi sẵn luật cũ bằng số cứng.

![Hình 4. Bản đồ nhiệt: file nào chứa loại thông tin nào](hinh/h04-ban-do-nhiet-file-nao-chua-gi.svg)

<a id="bang-tra-cuu"></a>

## Bảng tra cứu: tôi muốn … → sửa ở đâu → kiểm bằng gì

Cách đọc: cột 3 là chỗ sửa **chính** (tên hằng/hàm in nghiêng bằng dấu huyền để bạn `Ctrl+F`), phần "còn phải xem" là những chỗ chữ/hằng ghi cứng hay quên. Cột 4 là bộ test nên chạy (tên script trong Hình 2) và mục test sẽ phản ứng. Các dòng đánh dấu **(B)** có bài sửa mẫu ở phần sau.

| # | Tôi muốn… | Sửa ở đâu | Kiểm bằng gì |
|---|---|---|---|
| 1 | Đổi số lần sai **PIN sinh viên** (3) **(B1)** | `StudentCard.java`: `PIN_TRY_LIMIT`. Còn phải xem chữ ghi cứng: `ui\Page.java` (`left = … ? 3 :`), `ui\PinPage.java` (`Dots(3)`, `"/ 3"`, "Sai 3 lần"), `ui\CardNotice.java`, `ui\DashboardPage.java`, `ui\SecurityPage.java` | `run-test`, `run-feature-test`, `run-deep-test(2)`, `run-batch-test`; ~28 dòng đỏ vì test ghi cứng 3. Phải build CAP + cài lại applet |
| 2 | Đổi số lần sai **PUK sinh viên** (5) | `StudentCard.java`: `PUK_TRY_LIMIT`; chữ: `ui\PinPage.java` (`Dots(5)`, `"/ 5"`), `ui\DashboardPage.java`, `ui\CardNotice.java` ("quá 5 lần") | `DeepTest` §2 (dãy 63C4…6983, mảng `pexp`), `SimTest` "PUK sai -> 63C4" |
| 3 | Đổi số lần sai **PIN quản trị** (5) | `StudentCard.java`: `ADMIN_TRY_LIMIT` | `DeepTest` §1 (mảng `exp` = 63C4,63C3,63C2,63C1,6983), `SimTest` "PIN quản trị sai -> 63C4" |
| 4 | Đổi **độ dài PIN / PUK** sinh viên (6 / 8 chữ số) | `host\app.properties`: `app.pin.length`, `app.puk.length` (đọc bởi `AppConfig.pinLength()`, `pukLength()`); đổi luôn `app.pin.default` cho đúng độ dài; thẻ chỉ nhận 4–16. Gợi ý "6 chữ số"/"8 chữ số" ghi cứng ở `ui\IssueCardPage.java` | `run-feature-test` §"Chính sách PIN mới" (test truyền cứng độ dài 6, nên không đỏ); tự phát hành thử một thẻ |
| 5 | Đổi **biên độ PIN/PUK mà thẻ chấp nhận** (4–16; PUK quản trị ≥ 12) | `StudentCard.java`: `SECRET_MIN`, `SECRET_MAX`, `ADMIN_PUK_MIN` (kiểm trong hàm tạo `StudentCard(...)` và các lệnh PIN) | `DeepTest` §1–§2: "PIN quản trị 3 ký tự → từ chối", "…17 ký tự", "Phát hành PIN 3 ký tự -> 6A80"; cài lại applet |
| 6 | Đổi **PIN mặc định** (111111) | `host\app.properties`: `app.pin.default` (đúng `app.pin.length` chữ số). Mặc định dự phòng: `AppConfig.defaultPin()`. PIN này bị cấm đặt lại: `PinPolicy.problem` | `FeatureTest` §"PIN mặc định, bắt đổi PIN ở lần dùng đầu"; nếu đổi mặc định trong `AppConfig` thì dòng "Cấu hình mặc định…" đỏ |
| 7 | Đổi **chế độ PIN ban đầu** (default / random / own) | `app.properties`: `app.pin.initial` → `AppConfig.pinInitialMode()` → `PinPolicy.modeOf`, `PinPolicy.initialPin` | `FeatureTest` §"PIN mặc định…" và §"Chính sách PIN mới" ("PIN ngẫu nhiên: 6 chữ số") |
| 8 | Đổi **luật PIN mới** (không dãy số, không ngày sinh…) | `host\PinPolicy.java`: `problem(...)`, danh sách `COMMON` | `FeatureTest` §"Chính sách PIN mới (phần mềm)" (khoảng 13 dòng) |
| 9 | Đổi **số vòng PBKDF2** **(B4)** | `StudentCard.java`: `KDF_ITER_DEFAULT` (trần `KDF_ITER_MAX` = 10000). Không đụng code: `card.sim.kdfIter` trong `app.properties`, hoặc tham số cài đặt thứ 3 trong JCIDE. Chữ: `ui\PinPage.java` (`? 1000 :`), `ui\SecurityPage.java` ("~1000 vòng") | `FeatureTest` (3 dòng nhắc 1000), `DeepTest` §4 "Số vòng PBKDF2 trên thẻ = …" |
| 10 | Đổi **định dạng số thẻ** **(B3)** | `host\CardNumber.java`: `FORMAT`, `DAY`, `format`, `dayPrefix`, `isValid`, `dateOf`. `CardRepository.nextCardNo` gọi `dayPrefix` nên tự theo. Thẻ chứa tối đa `CARD_NO_MAX` = 24 ký tự | `FeatureTest` §"Số thẻ có quy tắc…" |
| 11 | Đổi **mã đơn vị** cấp thẻ (KMA) | `app.properties`: `app.card.unit` (2–6 ký tự A–Z/0–9, đọc bởi `AppConfig.cardUnit()`); mặc định `CardNumber.DEFAULT_UNIT` | `FeatureTest` dòng "Cấu hình mặc định: … đơn vị KMA" |
| 12 | Đổi **hạn thẻ tối đa** (10 năm) | `host\ProfileValidator.java`: `MAX_CARD_YEARS`, `expiryProblem` | `FeatureTest` §"Kiểm dữ liệu hồ sơ" (dòng hạn thẻ) |
| 13 | Đổi **tuổi tối thiểu / tối đa** (14 / 80) | `ProfileValidator.MIN_AGE`, `MAX_AGE`, `birthProblem` | `FeatureTest` §"Kiểm dữ liệu hồ sơ" (ngày sinh) |
| 14 | Thêm / sửa **luật số điện thoại** **(B2)** | `ProfileValidator`: `MOBILE`, `LANDLINE`, `normalizePhone` và câu báo lỗi trong `validate` | `FeatureTest` §"Kiểm dữ liệu hồ sơ" (các dòng SĐT) |
| 15 | Đổi **luật email** | `ProfileValidator`: `EMAIL`, `isEmail` | `FeatureTest` §"Kiểm dữ liệu hồ sơ" |
| 16 | Đổi **luật CCCD** | `ProfileValidator`: `CCCD`, `cccdProblem` (đối chiếu giới tính + năm sinh). Trường chỉ ở CSDL: `ProfileTlv.CCCD`, cột `so_cccd` | `FeatureTest` §"Kiểm dữ liệu…" và §"Trường chỉ lưu CSDL" |
| 17 | Đổi luật **mã SV / họ tên / lớp / độ dài chữ** | `ProfileValidator`: regex `[A-Za-z0-9]{1,16}` trong `validate`, `NAME`, `CLASS_`, hàm `text(...)` (Khoa 100, Khóa học 30). Mã SV 16 = `CARD_ID_MAX` = cột `ma_sv VARCHAR(16)` | `FeatureTest` §"Kiểm dữ liệu…"; `DeepTest` "Phát hành mã SV 17 ký tự -> 6A80" |
| 18 | Đổi **cỡ / dung lượng ảnh** | `app.properties`: `app.photo.width/height/maxBytes` (dùng ở `ui\ImageUtil.java`); chặn thô: `host\PhotoCheck`: `MIN_WIDTH`, `MIN_HEIGHT`, `MAX_FILE_BYTES`, `MAX_PIXELS`; trần của thẻ: `PHOTO_MAX` + `CardIssuer.PHOTO_CAPACITY` | `FeatureTest` §"Kiểm tra ảnh trước khi gửi xuống thẻ"; `DeepTest` "Ghi ảnh 7680 byte -> 6700" |
| 19 | Đổi **dung lượng ô INFO / CONTACT / PHOTO** | **Ba chỗ phải khớp:** `StudentCard.java` (`INFO_MAX`, `CONTACT_MAX`, `PHOTO_MAX`), `host\CardIssuer.java` (`INFO_CAPACITY`, `CONTACT_CAPACITY`, `PHOTO_CAPACITY`), `ui\MyInfoPage.java` (số **240** ghi cứng trong `Validators.fits`). Giữ bội số của `CHUNK` = 240 | `DeepTest` §3 "Ghi INFO 480 byte -> 6700"; `FeatureTest`; cài lại applet |
| 20 | Đổi **trần số dư** (30000 nghìn) | `StudentCard.java`: `MAX_BALANCE`; `ui\CashierPage.java` ghi cứng `30000` ở nhánh thanh toán | `SimTest` "Nạp vượt trần 30 triệu -> 6A84"; `DeepTest` §5 |
| 21 | Đổi **mức nạp tối đa mỗi lần** (5000) | `app.properties`: `app.topup.max` → `AppConfig.maxTopUpThousand()` → `ui\CashierPage.java` | không có test: chạy tay màn Thu ngân |
| 22 | Đổi **số dòng nhật ký** trên thẻ (10) | `StudentCard.java`: `LOG_SIZE`, `LOG_REC`; đọc ở `CardClient.log()` | `DeepTest` §5 ("…nhật ký") |
| 23 | **Thêm lệnh APDU** mới | 6 nơi, xem Hình 5: hằng `INS_*` + hàm xử lý + `case` trong `process()`; hàm Java trong `CardClient`; `describe` nếu có SW mới; `LoggingChannel.mask` nếu mang bí mật; `DeepTest.KNOWN` (+ `needActive`); kịch bản `SimTest` | `DeepTest` "240 mã INS không dùng đều trả 6D00", `SimTest`; `build-cap.cmd` |
| 24 | Thêm **mã SW** mới / đổi câu báo lỗi của thẻ | Applet: hằng `SW_*` + `ISOException.throwIt`; máy tính: `CardClient.describe(sw)`; muốn xử lý riêng: `ui\CardNotice.java` | `SimTest` `expectSw(...)`; `DeepTest` |
| 25 | Đổi **thông báo tiếng Việt** | `findstr /s /n "đoạn chữ" code\host\src\*.java`. Nơi chứa: `CardClient.describe`, `ProfileValidator` (lớp `Issue`), `PinPolicy.problem`, `PhotoCheck`, `ui\Validators`, `ui\CardNotice`, `ui\Dialogs` | chạy bộ test của nơi đó; **grep chữ trong `test\src` trước khi đổi** vì vài test so chữ |
| 26 | Thêm **cột CSDL** **(B6)** | `schema-sqlite.sql` + `schema-sqlserver.sql` (CREATE **và** khối `IF COL_LENGTH(…) IS NULL ALTER`), `DatabaseBootstrap.upgradeSqlite` (mảng `add`), `CardRepository` | `run-test`, `run-ledger-test`, `run-test-sqlserver`. **Không test nào bắt quên `upgradeSqlite`** (xem Bài 6) |
| 27 | Thêm **trường hồ sơ lên thẻ** (Dân tộc) **(B6)** | `ProfileTlv` (tag mới) → `CardIssuer.INFO_TAGS` → `ProfileValidator` → `CardRepository` → schema → 3 trang giao diện | `FeatureTest` §"Trường chỉ lưu CSDL" + dòng test mới của bạn |
| 28 | Thêm **trường chỉ lưu CSDL** (như CCCD) | `ProfileTlv.DB_ONLY_TAGS`, `CardRepository.upsertStudent` (`dbCols`, `dbTags`: dùng `COALESCE` để giữ giá trị cũ), `findStudent` | `FeatureTest` §"Trường chỉ lưu CSDL" |
| 29 | Thêm **cột vào file xuất** Excel/CSV | `host\Exports.java`: `STUDENT_HEADER` và `PROFILE_COLUMNS` (hai mảng đi cặp, sai độ dài là lệch cột) | `run-batch-test` §"Xuất file thông tin" |
| 30 | Thêm **vai trò đăng nhập** **(B5)** | `host\Permissions.java`: `Role`, `functions()`, `screens()`, `matrix()`; `ui\MainView.roleName`; `ui\SecurityPage.permissionCard`; INSERT tài khoản ở 2 file schema | `FeatureTest` §"Ma trận phân quyền"; `DeepTest` §8 (đăng nhập) |
| 31 | Cho vai trò **làm thêm chức năng** | `Permissions`: các tập `ADMIN_FUNCTIONS`, `CASHIER_FUNCTIONS`, `LECTURER_FUNCTIONS`, `STUDENT_FUNCTIONS` (và `Function` nếu chức năng mới) | `FeatureTest` §"Ma trận phân quyền" |
| 32 | **Thêm / ẩn màn hình** | `Permissions.Screen` + `screens(role)` + `ui\MainView.create(Screen, ctx)` (+ một lớp `Page` mới) | `FeatureTest` "Số màn hình: quản trị 11, thu ngân 3, giảng viên 2, sinh viên 4"; `BatchLockTest` |
| 33 | Đổi **tài khoản mẫu / mật khẩu** | 2 file schema (`nguoi_dung`): băm = SHA-256(`salt` + mật khẩu). `INSERT OR IGNORE` / `IF NOT EXISTS` **không sửa dòng đã có** → CSDL cũ phải `UPDATE`. Chữ gợi ý: `ui\LoginDialog.java` | `DeepTest` "Đăng nhập admin / admin@123 đúng"; `SimTest` (nhánh SQL Server) "3 tài khoản mẫu đăng nhập được" |
| 34 | Đổi **PIN / PUK quản trị** của thẻ giả lập | `app.properties`: `card.sim.adminPin`, `card.sim.adminPuk`; trên JCIDE: "Application Specific Parameters" | tự phát hành thử (mỗi test dùng hằng riêng nên không phụ thuộc) |
| 35 | Đổi **AID** applet | `applet\build-cap.cmd` (`-applet 0x4B:…` và AID gói), `app.properties` `card.aid` (+ mặc định `AppConfig.appletAid()`), `CardClient.APPLET_AID`, Instance AID trong JCIDE | `SimTest` dòng so `cfg.appletAid()` với `APPLET_AID` |
| 36 | Đổi **chế độ thẻ / CSDL** | `app.properties`: `card.mode` (`pcsc` hay `jcardsim`), `db.url` (SQL Server hay SQLite) | chạy thử; giải thích từng khóa ở [04-moi-truong-cau-hinh.md](../../04-moi-truong-cau-hinh.md) |
| 37 | Đổi **phòng điểm danh mặc định** | `app.properties`: `app.checkin.room` → `AppConfig.defaultRoom()` → `ui\AttendancePage.java`; danh sách phòng là bảng `phong` (seed trong 2 file schema) | chạy tay màn Điểm danh |
| 38 | Đổi **chữ, bố cục, ô nhập** trên giao diện | `ui\*Page.java`, `ui\StudentForm.java` | `run-test` (UiShots chạy đủ luồng và chụp 14 ảnh vào `test\anh-giao-dien\`) |
| 39 | Đổi **sáng/tối, cỡ chữ** | `app.properties`: `ui.theme`, `ui.font`, `ui.fontSize` | nhìn bằng mắt |
| 40 | Đổi chỗ để **khóa trường** (`escrow.key`) | `app.properties`: `app.escrow.keyFile` → `AppConfig.schoolKeyFile()`; `host\SchoolKey.java` | `FeatureTest` §"Khóa trường (escrow.key)" |

Ba điều rút ra từ bảng:

1. **Hằng số "nền" của thẻ nằm ở nhiều nơi phải khớp**: applet (con số thật), `CardIssuer` (kiểm trước khi gửi), giao diện (chữ), và test (đặc tả cứng). Đổi một nơi mà quên nơi kia là lỗi kinh điển.
2. **`app.properties` là chỗ an toàn nhất**: không cần build CAP, không đụng code. Dòng 4, 6, 7, 9, 11, 18, 21, 34, 36, 37, 39 đều có thể xong bằng cách sửa file này. Hãy hỏi trước: "cô muốn đổi *cho cả phần mềm* hay *cho thẻ đã phát hành*?".
3. **Thứ gì đã nằm trong thẻ thì thẻ cũ không đổi theo** (số lần sai, số vòng, dung lượng, bố cục dữ liệu). Khi demo, lấy thẻ trắng mới (hoặc cài lại applet) rồi mới phát hành.

### Thêm lệnh APDU mới (dòng 23, chi tiết)

Đã thử thật với lệnh `0x61 GET_VERSION` (trả `01 00`, không cần PIN) trên bản sao. Chỉ **thêm** vào applet (không có `@Override`, không `int`), `CardClient` và vài dòng test:

```diff
# StudentCard.java
+    static final byte INS_GET_VERSION  = (byte) 0x61;
+        case INS_GET_VERSION:  getVersion(apdu);  return;     // trong process()
+    private void getVersion(APDU apdu) {
+        byte[] buf = apdu.getBuffer();
+        buf[0] = (byte) 1;  buf[1] = (byte) 0;
+        apdu.setOutgoingAndSend((short) 0, (short) 2);
+    }
# CardClient.java
+    public int[] version() throws CardException, CardSwException {
+        byte[] r = send(0x61, 0, 0, null, true);
+        return new int[] {r[0] & 0xFF, r[1] & 0xFF};
+    }
```

Kết quả thật: **chưa sửa test** thì đúng **một** dòng đỏ ở `DeepTest`: `SAI 240 mã INS không dùng đều trả 6D00 (lệch: 61->9000)`, vì `0x61` chưa có trong mảng `KNOWN`. Thêm `0x61` vào `KNOWN` và một dòng `check(…)` vào `SimTest` thì cả 7 bộ xanh (SimTest thành 50 kịch bản). `build-cap.cmd` cũng qua: "conversion completed with 0 errors and 0 warnings" và "Verification completed with 0 warnings and 0 errors". Lệnh khóa thẻ (`LOCKED`) tự chặn lệnh mới vì `process()` chặn theo danh sách cho phép, nên không phải thêm gì.

![Hình 5. Thêm một lệnh APDU mới: sáu nơi phải đụng tới](hinh/h05-them-lenh-apdu-sau-noi.svg)

## Quy trình sửa an toàn

![Hình 3. Vòng lặp sửa an toàn](hinh/h03-vong-lap-sua-bien-dich-test.svg)

**1. Chụp hiện trạng trước khi sửa.** Chạy `run-feature-test.cmd` một lần cho chắc đang xanh (vài giây), rồi chép cả thư mục `code` ra chỗ khác (hoặc `git commit` nếu nhóm dùng git). Bản gốc trên máy mình lúc viết: SimTest 49, FeatureTest 126, DeepTest 170 đúng / 0 sai / 11 "điểm yếu", DeepTest2 32 / 0 / 5, LedgerTest 18, BatchLockTest 95, UiShots 8: tất cả xanh.

**2. Biên dịch thử (khoảng 3 giây, không chạy gì, không ghi vào `code\`).** Mở cmd ở thư mục `code`:

```bat
set OUT=%TEMP%\thu-nhanh
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%"
javac -nowarn -encoding UTF-8 -cp "host\lib\*" -d "%OUT%" applet\src\sinhvien\StudentCard.java host\src\sinhvien\host\*.java host\src\sinhvien\ui\*.java
```

Lỗi hiện dạng `host\src\...\ProfileValidator.java:104: error: …`: mở đúng file:dòng đó. Muốn biên dịch luôn test thì thêm `test\src\FeatureTest.java` (hoặc test bạn cần) vào cuối lệnh.

**3. Sửa X → chạy test Y.** Hình 2 là bản tóm tắt; mọi script nằm ở thư mục `code\` và chạy được mà không cần JCIDE hay SQL Server (trừ cột 6):

![Hình 2. Sửa chỗ nào thì chạy bộ kiểm thử nào](hinh/h02-sua-gi-chay-test-nao.svg)

| Script | Chạy gì | Số kiểm tra | Ghi chú |
|---|---|---|---|
| `run-feature-test.cmd` | `FeatureTest` (compile vào thư mục tạm, **không** có `ui\`) | 126 | nhanh nhất, nên chạy đầu tiên; sửa file trong `ui\` thì không biên dịch tới |
| `run-test.cmd` | `SimTest` + `UiShots` | 49 + 8 | **xóa và tạo lại `code\build`**; UiShots chụp ảnh vào `test\anh-giao-dien\` |
| `run-deep-test.cmd`, `run-deep-test2.cmd` | `DeepTest`, `DeepTest2` | 170 + 32 | cũng xóa và tạo lại `code\build`; "điểm yếu" ≠ lỗi (xem mục 4) |
| `run-ledger-test.cmd [sqlserver]` | `LedgerTest` (sổ giao dịch, nâng cấp CSDL cũ) | 18 | `sqlserver` dùng DB `the_so_gd_test` |
| `run-batch-test.cmd` | `BatchLockTest` (cấp hàng loạt, CSV, khóa thẻ, xuất file) | 97 | compile cả `ui\`, vào thư mục tạm |
| `run-test-sqlserver.cmd` | `SimTest` trên SQL Server thật | 49 | xem mục 5 |
| `applet\build-cap.cmd` | build CAP + bộ kiểm bytecode | n/a | xem mục 6 |

**4. Đọc kết quả test.** Mỗi dòng bắt đầu bằng `OK` hoặc `SAI`. Cuối cùng là một dòng tổng: `TẤT CẢ 126 KIỂM TRA … ĐỀU ĐÚNG` hay `CÓ n KIỂM TRA SAI / 126`. Ba điều cần nhớ:

- **`SimTest` dừng ngay ở dòng `SAI` đầu tiên** (ném `AssertionError`), nên một lần chạy chỉ cho biết một lỗi. `FeatureTest`, `DeepTest`, `DeepTest2`, `BatchLockTest` thì chạy hết rồi đếm. Vì thế khi `SimTest` đỏ, sửa dòng đó rồi chạy lại; các dòng sau chưa hề được chạy.
- `DeepTest` in `Kiểm tra SAI: 0   Điểm yếu phát hiện: 11`: **"điểm yếu" là những hạn chế thiết kế đã biết** (nhóm cố ý ghi nhận), không phải lỗi. Chỉ số `SAI` mới đỏ thật.
- Muốn thấy riêng các dòng đỏ: `run-feature-test.cmd | findstr /b "SAI"`. Đọc tên dòng: nếu nó chứa con số cũ ("PIN còn 3 lần", "mặc định 1000") thì đó là **test còn ghi luật cũ**, sửa dòng test cho khớp luật mới (Hình 3, bước 5). Nếu nó chứa hành vi (ví dụ "PIN đúng nhưng đã khóa -> 6983") mà bạn không định đổi thì **code mới của bạn sai**.

**5. SQL Server thật.** `run-test-sqlserver.cmd` chạy lại `SimTest` với SQL Server: đọc `host\app.local.properties` (nơi giữ mật khẩu `sa`, không đưa lên git, **không in ra màn hình khi báo cáo**), nếu không có thì dùng `host\app.properties`; dùng DB riêng `the_sinh_vien_test` tự tạo và tự xóa; `SimTest` từ chối chạy nếu tên DB không kết thúc `_test`. Cần đúng nó khi bạn sửa schema (`schema-sqlserver.sql`), vì SQLite và SQL Server khác cú pháp. *(Đã chạy 18/12/2026 trên SQL Server 2022 Express của máy soạn: `SimTest` 52/52; `FeatureTest` 127/127 khi thêm `-Dtest.config=<file .properties>`.)*

**6. Build CAP (khi sửa applet).** `applet\build-cap.cmd` cần JDK 8 và bộ Java Card 2.2.2 ở `C:\JavaCardKit\JDK`, `C:\JavaCardKit\JCDK` (đổi bằng biến `JAVA8_HOME`, `JC222_HOME`). Nó biên dịch `-source 1.5 -target 1.5`, chạy Converter, rồi Off-card Verifier; file ra ở `applet\build\cap\sinhvien\javacard\sinhvien.cap`. Cả hai bước phải báo `0 errors` (đã chạy thật trên bản sao Bài 4 và lệnh 0x61: đều qua; bốn dòng `warning: [options] … obsolete` là bình thường).

**7. Luật của applet.** Thẻ chỉ có `byte`/`short` (không `int`), không `@Override`, mọi mảng `new` ở **hàm tạo** (EEPROM không có bộ dọn rác), phép toán trên `short` phải ép `(short)`. Hai lỗi thật mình đã tạo ra để xem:

- Bỏ `(short)` ở `short end = bOffset + blen;` → `javac` báo `incompatible types: possible lossy conversion from int to short` (JDK 8: `possible loss of precision`). **Lệnh javac nhanh ở bước 2 bắt được lỗi này.**
- Khai một biến `int` → `javac` vẫn qua, nhưng **Converter của `build-cap.cmd`** báo `error: line 813: sinhvien.StudentCard: unsupported int type constant.` Vì vậy sửa applet thì **luôn chạy `build-cap.cmd`**, đừng chỉ dựa vào javac.

**8. Thẻ cũ và CSDL cũ.** Applet đã cài giữ hằng số cũ: sau khi build CAP phải cài lại (JCIDE: Stop rồi Run lại; hoặc lấy thẻ trắng). Thẻ giả lập jCardSim thì mỗi lần mở phần mềm là thẻ trắng mới cài từ code hiện tại. Với CSDL: SQLite tự thêm cột thiếu qua `DatabaseBootstrap.upgradeSqlite`, SQL Server tự chạy các khối `IF COL_LENGTH(…) IS NULL ALTER` ở cuối `schema-sqlserver.sql` mỗi lần mở; nhưng **chỉ những cột bạn đã viết vào đó**. Dòng tài khoản mẫu thì không nâng cấp được (xem dòng 33).

## Sáu bài sửa mẫu

Mỗi bài làm trên bản sao mới của `code`, rồi chạy cả 7 bộ test như trên (mỗi bộ vài giây; máy mình dùng OpenJDK 23, project yêu cầu JDK 8+). Diff chỉ ghi những dòng đổi thật.

### Bài 1: đổi số lần sai PIN từ 3 lên 5

*Cô nói:* "PIN sai 5 lần mới khóa." **Phải cài lại applet** (hằng nằm trên thẻ).

```diff
# StudentCard.java
-    static final byte PIN_TRY_LIMIT   = (byte) 3;
+    static final byte PIN_TRY_LIMIT   = (byte) 5;
```

Rồi 6 chỗ chữ trên giao diện ghi cứng số 3 (nếu bỏ qua thì màn hình nói dối): `ui\Page.java` (`status() == null ? 3 :` → 5), `ui\PinPage.java` (`new Dots(3)` → 5; `st.pinTries + " / 3"` → `" / 5"`; câu "Sai 3 lần → khóa PIN"), `ui\CardNotice.java` ("Nhập sai PIN 3 lần liên tiếp."), `ui\DashboardPage.java` (`" / 3 lần"`), `ui\SecurityPage.java` ("sai 3 lần khóa PIN").

**Kết quả chạy thật** (chưa sửa test): code biên dịch ngay; `LedgerTest` và `UiShots` vẫn xanh; nhưng
- `SimTest` dừng ở dòng 96: `SAI Sau INIT: ACTIVE, mã SV = CT070254, PIN còn 3 lần` (thẻ thật sự báo 5);
- `FeatureTest` 9 dòng đỏ (khóa sau 3 lần sai; mở bằng PUK "lượt PIN về 3"; phần escrow "PIN bị khóa (còn 0 lượt)", "PIN hết khóa (3 lượt)"…);
- `DeepTest` 11 đỏ (dãy "Dò PIN lần 1 -> 63C2 (thực tế 63C4)", "…lần 2", "…lần 3", "PIN sai ở PAY, TOPUP, VERIFY dùng chung bộ đếm"…);
- `DeepTest2` 7 đỏ (một dòng "PAY sai PIN…" và 6 hạt ngẫu nhiên của mô hình, vì mô hình tự cài giới hạn 3 ở khoảng dòng 450);
- `BatchLockTest` 1 đỏ ("Sai PIN 3 lần -> PIN_BLOCKED…", vòng `i < 3`).

**Bài học.** Đoạn production chỉ là **1 hằng số + 6 dòng chữ**, nhưng ~30–35 dòng test (rải ở 5 file) ghi cứng "3 lần", vì **test chính là đặc tả**. Cách nói khi bị hỏi: "Test đỏ là đúng, nó chứng minh thẻ thật sự đếm tới 5; luật cũ nằm trong test". Mình **cố ý không sửa hết test** ở bài này; đây là bài duy nhất mà cái giá thật nằm ở phía test. Nếu cô muốn xanh, sửa theo danh sách trên. Với `SimTest` (dòng 96–97, 110–113, 237, 255, 263–266, 274): các mã `63C2`, `63C1` thành `63C4`, `63C3`; riêng dãy khóa PIN ở dòng 263–266 phải gửi 5 lần sai: `63C4, 63C3, 63C2, 63C1, 6983`.

### Bài 2: thêm luật số điện thoại

*Cô nói:* "Chỉ nhận số di động, và chặn số giả kiểu `0911111111`."

```diff
# host\ProfileValidator.java
-        if (MOBILE.matcher(s).matches() || LANDLINE.matcher(s).matches()) {
+        if (MOBILE.matcher(s).matches() && !allSameTail(s)) {
...
+    /** true nếu 7 chữ số cuối đều giống nhau (0900000000, 0911111111): số giả thường gặp. */
+    static boolean allSameTail(String s) {
+        String tail = s.substring(s.length() - 7);
+        return tail.replace(String.valueOf(tail.charAt(0)), "").isEmpty();
+    }
```
Và sửa câu báo lỗi SĐT trong `validate` cho đúng luật mới (nên làm: người dùng thấy câu này đầu tiên).

**Kết quả chạy thật** (trước khi đụng test): đúng **một** dòng đỏ trong cả 7 bộ: `FeatureTest: SAI SĐT cố định 02437654321 được chấp nhận`. Đây là kiểu đỏ *lành*: test ghi đúng luật cũ. Sửa test:

```diff
# test\FeatureTest.java (§"Kiểm dữ liệu hồ sơ")
-        check("SĐT cố định 02437654321 được chấp nhận", !v(m).has(ProfileTlv.SDT));
+        check("SĐT cố định 02437654321 bị từ chối (chỉ nhận di động)", v(m).has(ProfileTlv.SDT));
+        m.put(ProfileTlv.SDT, "0911111111");
+        check("SĐT 7 số cuối giống nhau (0911111111) bị từ chối", v(m).has(ProfileTlv.SDT));
+        m.put(ProfileTlv.SDT, "0912345678");
+        check("SĐT di động bình thường 0912345678 vẫn được chấp nhận", !v(m).has(ProfileTlv.SDT));
```
→ `FeatureTest` **128/128**, cả bảy bộ xanh. Số mẫu trong dữ liệu (0382329310, 0900000001, 0900000002) không bị ảnh hưởng. `LANDLINE` giờ không dùng nữa nhưng để lại cũng không sao.

**Bài học:** luật dữ liệu ở **một hàm**, tác động nhỏ, chỉ `FeatureTest` đỏ. Luôn **thêm test cho luật mới** (2 dòng) để lúc cô hỏi "chứng minh đi" có sẵn.

### Bài 3: đổi định dạng số thẻ

*Cô nói:* "Số thẻ gọn hơn: `<đơn vị>-<yy>-<số thứ tự 5 chữ số>`, ví dụ `KMA-26-00007`."

```diff
# host\CardNumber.java  (chỉ file này)
-    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
-    private static final Pattern FORMAT = Pattern.compile("^([A-Z0-9]{2,6})-(\\d{8})-(\\d{6})$");
+    private static final DateTimeFormatter YEAR = DateTimeFormatter.ofPattern("yy");
+    private static final Pattern FORMAT = Pattern.compile("^([A-Z0-9]{2,6})-(\\d{2})-(\\d{5})$");
-        if (seq < 1 || seq > 999999) { … }
+        if (seq < 1 || seq > 99999) { … }
-        return unit + "-" + DAY.format(date) + "-" + String.format("%06d", seq);   // format()
+        return unit + "-" + YEAR.format(date) + "-" + String.format("%05d", seq);
-        return unit + "-" + DAY.format(date) + "-";                               // dayPrefix()
+        return unit + "-" + YEAR.format(date) + "-";
-        … LocalDate.parse(m.group(2), DAY) …; return !"000000".equals(m.group(3)); // isValid()
+        return !"00000".equals(m.group(3));
-    public static LocalDate dateOf(String s)            // đổi thành yearOf(): 2000 + yy
```

`CardRepository.nextCardNo` **không phải sửa**: nó gọi `dayPrefix`, nên bộ đếm tự chạy theo **năm** (chạy lại từ 00001 mỗi năm).

**Kết quả chạy thật.** Tín hiệu đỏ đầu tiên là **lỗi biên dịch**: `FeatureTest.java:329 cannot find symbol dateOf` (mình đổi tên hàm công khai nên test không biên dịch nổi). Sửa test dùng `yearOf` và các ví dụ "KMA-20261218-000007" thành "KMA-26-00007" (hơn chục dòng test, hầu hết là chuỗi mẫu), chạy lại: còn một dòng đỏ ở `FeatureTest` là `Số thẻ thứ hai trong ngày có số thứ tự 000002` (một chuỗi cứng nằm xa chỗ kia). Sửa `000002` → `00002`: **cả bảy bộ xanh** (126/126).

**Bài học.** (1) Đổi *tên hàm công khai* làm test hỏng từ lúc biên dịch: đó cũng là cách `javac` chỉ ra mọi nơi dùng. (2) Chuỗi mẫu cứng trong test rải rác: dùng `findstr /s /n "000002" test\src\*.java` để tìm hết. (3) Quên cập nhật: chú thích trong `app.properties` ("`<đơn vị>-<yyyyMMdd>-<số thứ tự 6 chữ số>`") và chú thích `CARD_NO_MAX` ở applet vẫn nói định dạng cũ; số thẻ cũ trong CSDL không còn `isValid`, nhưng `nextCardNo` chỉ xét theo tiền tố nên vẫn chạy.

### Bài 4: đổi số vòng PBKDF2 còn 500

*Cô nói:* "Giảm số vòng KDF cho thẻ phản hồi nhanh hơn." Có **hai đường**:

- **Không đụng code (nhanh nhất khi demo):** `host\app.properties` → `card.sim.kdfIter=500`. Giá trị này là *tham số cài đặt thứ 3* của applet (ASCII, sau PIN và PUK quản trị, cách nhau byte `00`); trên JCIDE thêm `00 35 30 30` vào "Application Specific Parameters".
- **Đổi mặc định trong code:**

```diff
# StudentCard.java  (KHÔNG đụng guard `if (iter > 1000)` trong hàm tạo: đó là chống tràn short, không phải mặc định)
-    static final short KDF_ITER_DEFAULT = (short) 1000;
+    static final short KDF_ITER_DEFAULT = (short) 500;
# ui\PinPage.java:  (… == null ? 1000 : …)  →  500          # chữ mô tả
# ui\SecurityPage.java:  "~1000 vòng"  →  "~500 vòng"
```

**Kết quả chạy thật** (đường thứ hai): 4 dòng đỏ: `FeatureTest` 3 (`Thẻ mới: GET_STATUS báo số vòng PBKDF2 mặc định 1000`, `Thẻ lưu số thẻ, cờ 'chưa đổi PIN', cờ escrow, số vòng KDF`, `CSDL ghi số thẻ, nonce escrow, số vòng…`) và `DeepTest` 1 (`Số vòng PBKDF2 trên thẻ = 500 (mặc định 1000)…`). Sửa 3 vế `kdfIter == 1000` thành `500` trong `FeatureTest` và vế `iter == 1000` trong `DeepTest` §4: **xanh cả bảy bộ**. `build-cap.cmd` qua (0 lỗi).

**Bài học.** `DeepTest` §4 tự tính PBKDF2 bằng JDK với `iter` đọc từ thẻ và so với giá trị trên thẻ: dòng `OwnerPIN(PIN) = SHA-256('P' ‖ PBKDF2(PIN, salt‖'N', 500))` vẫn xanh. Đây là **bằng chứng độc lập** rằng thẻ thật sự dùng 500 vòng, đáng nói khi bị hỏi "sao em biết nó đổi thật?". Thẻ đã phát hành giữ 1000 (số vòng nằm trên thẻ).

### Bài 5: thêm vai trò BAO_VE

*Cô nói:* "Thêm vai trò Bảo vệ: chỉ được điểm danh, không nạp/trả tiền." Đi theo thứ tự: `Permissions` → màn hình → tài khoản mẫu.

```diff
# host\Permissions.java
         GIANG_VIEN("Giảng viên"),
+        BAO_VE("Bảo vệ"),
+    private static final Set<Function> GUARD_FUNCTIONS = EnumSet.of(Function.CHECK_IN, Function.SECURITY_DEMO);
+        case BAO_VE: return Collections.unmodifiableSet(GUARD_FUNCTIONS);                          // trong functions()
+        case BAO_VE: return Collections.unmodifiableList(Arrays.asList(Screen.ATTENDANCE, Screen.SECURITY));  // trong screens()
-                allowed(Role.GIANG_VIEN, f) ? "✔" : "—", allowed(Role.SINH_VIEN, f) ? "✔" : "—", f.cardSecret});
+                allowed(Role.GIANG_VIEN, f) ? "✔" : "—", allowed(Role.BAO_VE, f) ? "✔" : "—", allowed(Role.SINH_VIEN, f) ? "✔" : "—", f.cardSecret});  // matrix(): 6 → 7 cột
# ui\MainView.java        roleName(): thêm  if ("BAO_VE".equals(role)) return "Bảo vệ";
# ui\SecurityPage.java    head thêm "Bảo vệ"; mảng roles thêm Role.BAO_VE; Ui.widths(t, 330, 80, 80, 90, 80, 90, 230)
# ui\LoginDialog.java     dòng "Tài khoản mẫu" thêm  · baove / baove@123
# schema-sqlite.sql      INSERT OR IGNORE INTO nguoi_dung VALUES ('baove', '<băm>', 'a1b2c3d4e5f60718a1b2c3d4e5f60718', 'BAO_VE', 'Cổng trường');
# schema-sqlserver.sql   IF NOT EXISTS (… ten_dang_nhap = N'baove') INSERT INTO dbo.nguoi_dung VALUES (N'baove', …)
```

Băm mật khẩu = SHA-256(`salt` + mật khẩu), tính bằng PowerShell (đã đối chiếu: ra đúng `c3ddc531…8bac`; cùng cách ra đúng băm của `admin`):

```powershell
$b=[Text.Encoding]::UTF8.GetBytes('a1b2c3d4e5f60718a1b2c3d4e5f60718'+'baove@123'); -join ([Security.Cryptography.SHA256]::Create().ComputeHash($b) | % { $_.ToString('x2') })
```

`nguoi_dung.vai_tro` là `VARCHAR(12)` nên `BAO_VE` vừa. Không cần sửa `MainView.create`: Bảo vệ dùng lại hai màn đã có (`ATTENDANCE`, `SECURITY`).

**Kết quả chạy thật:** **0 dòng đỏ** ở cả 7 bộ ngay lần đầu (test không lặp qua mọi vai trò). Vì vậy phải **tự thêm test**: `FeatureTest` thêm 2 dòng (Bảo vệ chỉ có `CHECK_IN` + `SECURITY_DEMO`, 2 màn hình, không `TOPUP`/`ISSUE_CARD`, `Role.of("BAO_VE")` nhận ra; và `matrix()` có 7 cột) → **128/128**; `DeepTest` thêm 1 dòng đăng nhập `baove / baove@123` (đúng, sai mật khẩu bị từ chối) → 171. Trước khi thêm vai trò, `Role.of("BAO_VE")` trả `SINH_VIEN`: chủ ý "không bao giờ nâng quyền" (một dòng test sẵn có).

**Bài học:** xanh ngay **không có nghĩa là đúng**: test cũ không biết gì về vai trò mới. Bài này cũng nhắc: tài khoản mẫu chỉ vào CSDL **mới**; CSDL cũ phải chạy `INSERT` tay.

### Bài 6: thêm trường "Dân tộc" lên thẻ

*Cô nói:* "Trường Dân tộc: nhập ở form, ghi lên thẻ, lưu CSDL, hiện ở màn Thông tin thẻ." Applet **không phải sửa** (thẻ chỉ mã hóa khối TLV mờ; ô INFO 480 byte còn chỗ). Mười hai điểm chạm:

| # | File | Sửa |
|---|---|---|
| 1 | `host\ProfileTlv.java` | `public static final int DAN_TOC = 0x09;` (tag INFO còn trống, sau `HAN_THE = 0x08`) |
| 2 | `host\CardIssuer.java` | thêm `ProfileTlv.DAN_TOC` vào `INFO_TAGS` (**quyết định trường này lên thẻ**) |
| 3 | `host\ProfileValidator.java` | `text(r, raw, ProfileTlv.DAN_TOC, "Dân tộc", 30);` cạnh dòng "Khóa học" |
| 4 | `host\CardRepository.java` | `upsertStudent`: thêm `"dan_toc"` vào `cols`, `ProfileTlv.DAN_TOC` vào `tags`, **đếm lại dấu `?` ở INSERT: 14 → 15**; `findStudent`: thêm `dan_toc` cuối câu SELECT **và** `ProfileTlv.DAN_TOC` cuối mảng `tags` (hai danh sách theo vị trí) |
| 5 | `db\schema-sqlite.sql` | `dan_toc VARCHAR(30),` trong `CREATE TABLE sinh_vien` |
| 6 | `db\schema-sqlserver.sql` | `dan_toc NVARCHAR(30) NULL,` trong CREATE **và** khối `IF COL_LENGTH(N'dbo.sinh_vien', N'dan_toc') IS NULL ALTER TABLE …` |
| 7 | `host\DatabaseBootstrap.java` | mảng `add` của `upgradeSqlite`: `{"sinh_vien", "dan_toc", "VARCHAR(30)"}` |
| 8 | `ui\IssueCardPage.java` | ô `danToc`, `.add("Dân tộc", danToc)` vào form, `fillSample`, `loadFromDb`, `infoFields()` |
| 9 | `ui\StudentForm.java` | ô `danToc`, `.add(…)`, `fields()` |
| 10 | `ui\MyInfoPage.java` | `info = new JTextField[9]`, thêm vào `infoTags`, `infoNames`, mảng `order` |
| 11 | (tuỳ chọn) `host\Exports.java` | `STUDENT_HEADER` + `PROFILE_COLUMNS` (nhớ `BatchLockTest` đếm cột) |
| 12 | `test\` | thêm test (bên dưới) |

**Kết quả chạy thật:** cả bảy bộ **xanh ngay** (không dòng nào đỏ), UiShots chụp thấy ô "Dân tộc" ở form phát hành. Thêm 3 dòng `FeatureTest` (validator giữ `Tày`, dài hơn 30 ký tự bị báo lỗi; ghi/đọc `dan_toc` qua CSDL; hồ sơ ghi thẻ có `Tày` thuộc INFO chứ không phải CONTACT) → **129/129**.

Hai bẫy mình **cố ý gây ra** để xem:
- **Quên bước 3 (`ProfileValidator`):** chỉ 3 dòng test mới đỏ; mọi test cũ vẫn xanh. Lý do: `ProfileValidator` chỉ cho qua các trường có trong `r.values`, nên Dân tộc **biến mất im lặng** trước khi tới thẻ/CSDL. Không có test mới thì không ai biết.
- **Quên bước 7 (`upgradeSqlite`):** **cả bảy bộ vẫn xanh**. Nhưng mở một CSDL SQLite cũ (tạo bằng bản trước) rồi ghi hồ sơ thì nổ ngay: `SQLITE_ERROR … (no such column: dan_toc)`. Với bước 7 đúng thì mở CSDL cũ tự thêm cột và ghi/đọc `dan_toc` bình thường (đã thử bằng một lớp thử nhỏ). **Hãy kiểm tay bằng một file `.db` cũ** vì không bộ test nào làm giùm.

## Không nên sửa lúc báo cáo

Những chỗ dưới đây trông như "một con số" nhưng thật ra là **một khớp cơ khí**: sửa một nơi, hỏng im lặng ở nơi khác, và không có thông báo dễ hiểu. Nếu cô đòi, hãy **nói rõ rủi ro rồi làm trên bản sao** với `DeepTest` §4 (đối chiếu mật mã bằng cài đặt độc lập) bên cạnh.

| Đừng đụng | Vì sao | Nếu cô vẫn đòi |
|---|---|---|
| Bố cục bộ đệm `tmp` (`OFF_IN` 0, `OFF_H1` 48, `OFF_H2`/`OFF_DK` 80, `OFF_K` 112, `OFF_IV` 128, `OFF_S` 144, `TMP_LEN` 240) | Các vùng xếp sát nhau, vừa đủ kích thước một kết quả băm/khóa; dịch một offset thì hàm này đè lên dữ liệu hàm kia, ra giá trị sai chứ không báo lỗi | Chỉ nói giải thích; có sửa thì `DeepTest` §4 sẽ đỏ vì không còn khớp với cài đặt độc lập của JDK |
| Bố cục bộ đệm `kdf` (`KD_IPAD` 0, `KD_OPAD` 64, `KD_U` 128, `KD_T` 160, `KD_IN` 192, `KD_MID` 224, `KD_LEN` 256) | Đây là chỗ tính HMAC/PBKDF2 trên chip, các vùng 64/32 byte chồng khít | như trên |
| Thứ tự ghi trong `initCard` (`state = STATE_ACTIVE` **ghi sau cùng**) | Rút thẻ giữa chừng thì thẻ vẫn `BLANK`, làm lại được; đưa lên trước thì thẻ "ACTIVE nửa vời" | `DeepTest` §2 "Sau 4 lần phát hành lỗi thẻ vẫn BLANK, không có mã SV dở dang" |
| Chữ ký thông điệp: `CardCrypto.receiptMessage` ↔ `signReceipt` (applet), `CardCrypto.authMessage` ↔ `authCard` (tiền tố `AUTH_TAG` 'A') | Hai bên phải khớp **từng byte**; lệch thì `CardRepository.recordReceipt` trả `BAD_SIGNATURE`, xác thực thẻ báo thẻ giả | Sửa cả hai nơi cùng lúc, chạy `SimTest` + `DeepTest` §5 |
| Mã miền `DOM_*` / vai trò `ROLE_*` (`'P'`, `'K'`, `'E'`, `'N'`, `'U'`, `'A'`, `'B'`) | "Tách miền" để cùng một chuỗi PIN cho DK khác nhau theo vai trò; đổi thì PIN của thẻ đã phát hành không mở được nữa | Chỉ trên thẻ trắng mới |
| Mã INS và SW hiện có | `CardClient` gõ cứng hex (`send(0x33, …)`); đổi mã thì cả phần mềm và test gọi sai lệnh | Thêm lệnh mới thay vì đổi lệnh cũ |

Một thói quen khác: **đừng sửa trực tiếp trên máy dùng để demo** trong 24 giờ trước buổi báo cáo. Sửa trên bản sao, xanh cả 7 bộ rồi mới chép sang.

## Đọc code từ đâu (60 phút)

Nếu chỉ có một tiếng để "nhìn quen" code, đọc theo thứ tự này (từ ngoài vào trong, mỗi file chỉ đọc phần được nêu):

| # | File | Đọc phần | Phút |
|---|---|---|---|
| 1 | `host\app.properties` + `host\AppConfig.java` | toàn bộ khóa và mặc định; biết cái gì đổi được không cần build | 5 |
| 2 | `StudentCard.java` | hằng số đầu file (dòng 32–142), `process()` + `switch`, rồi **một** hàm hoàn chỉnh: `verifyPin` (hoặc `getBalance`) | 15 |
| 3 | `host\CardClient.java` | `send(...)`, vài hàm một dòng (`setLocked`, `balance`), `describe(sw)` | 5 |
| 4 | `host\CardIssuer.java` | `validate`, `issue`: trình tự phát hành thẻ | 8 |
| 5 | `host\ProfileTlv.java` + `host\ProfileValidator.java` | các tag; `validate`, `normalizePhone`, `text` | 6 |
| 6 | `host\CardRepository.java` + `db\schema-sqlite.sql` | `upsertStudent`, `findStudent`, `login`, `nextCardNo`; các bảng `sinh_vien`, `the`, `giao_dich`, `nguoi_dung` | 6 |
| 7 | `host\Permissions.java` | trọn file (ngắn): vai trò, chức năng, màn hình | 4 |
| 8 | `ui\MainView.java` + `ui\Page.java` | `pagesFor`, `create(Screen, ctx)`; `withPin`, `forceFirstPinChange` | 5 |
| 9 | `test\FeatureTest.java` | `check`, `section`, 2 mục bất kỳ: cách test "ghi luật" | 4 |
| 10 | `test\DeepTest.java` | mảng `KNOWN`, `section(...)` ở cuối file (danh sách 9 mục) | 2 |

Đọc xong sẽ trả lời được: "dữ liệu từ ô nhập đến chip đi qua những file nào?" (UI → `CardIssuer` → `ProfileTlv.encode` → `CardClient.writeObject` → `writeObj` trên thẻ). Đó cũng là cái khung của [05 · phát hành, xác thực](../05-phat-hanh-xac-thuc/README.md).

## Bẫy khi demo / khi bị hỏi

| Bẫy | Sự thật trong code | Nên làm |
|---|---|---|
| Nút **"Thẻ trắng mới"** | **Không có** nút này. Ở chế độ cấp hàng loạt là "Đã rút thẻ – tiếp tục" (`BatchIssuePage.removeCard` → `CardSession.newBlankSimCard`); ở cấp hàng loạt khi thẻ giả lập không trắng còn có hộp thoại "Thay bằng thẻ trắng mới?"; ở trang Phát hành đơn lẻ, muốn thẻ trắng mới phải mở lại phần mềm | Đừng hứa nút này khi demo |
| `ui\LoginDialog.java` mô tả "PIN băm SHA-256" | Chữ đã cũ: PIN thật dùng PBKDF2-HMAC-SHA256 trên thẻ; chỉ **mật khẩu đăng nhập phần mềm** là SHA-256(salt + mật khẩu) | Nói đúng khi bị hỏi; có thể sửa chữ này |
| Chữ "13 lệnh", "240 mã INS" trong `DeepTest` | Chữ gõ cứng, không tự đổi theo `KNOWN` (số tính thật lệch vài đơn vị sau khi thêm lệnh) | Đừng dùng nó làm bằng chứng số lệnh |
| "Điền dữ liệu mẫu" ở trang Phát hành | Chọn ngẫu nhiên 1 trong 3 sinh viên mẫu và **không điền PIN quản trị** | Gõ PIN quản trị (`87654321` ở chế độ giả lập) trước khi bấm Phát hành |
| `run-test.cmd`, `run-deep-test.cmd`, `run-deep-test2.cmd` | Xóa và tạo lại `code\build` | Đừng để file riêng trong `code\build` |
| `SimTest` đỏ một dòng | Nó dừng ở dòng đầu tiên; còn nhiều dòng đỏ phía sau mà bạn chưa thấy | Sửa rồi chạy lại cho đến khi qua hết |
| File nguồn dùng xuống dòng kiểu Windows (CRLF) | Công cụ dòng lệnh như `sed -i` có thể làm mất CRLF và dồn cả file thành một diff khổng lồ | Sửa bằng NetBeans/VS Code, so sánh bằng công cụ so sánh của IDE |
| Quên `ProfileValidator` khi thêm trường | Trường biến mất im lặng, test cũ vẫn xanh (Bài 6) | Luôn thêm một dòng test cho trường mới |
| Quên `upgradeSqlite` khi thêm cột | Mọi test xanh, CSDL cũ nổ `no such column` (Bài 6) | Mở thử một file `.db` cũ |
| `INSERT OR IGNORE` ở tài khoản mẫu | Không ghi đè dòng đã có | Dùng `UPDATE` trên CSDL cũ (dòng 33) |

## Tự kiểm tra

1. **Cô bảo đổi PIN từ 3 lần sai lên 5; bạn sửa gì và test nào đỏ, vì sao?** Sửa `PIN_TRY_LIMIT` và 6 chỗ chữ trong `ui\`; `SimTest`, `FeatureTest`, `DeepTest`, `DeepTest2`, `BatchLockTest` đỏ vì chúng ghi sẵn "3 lần" (63C2, 63C1, 6983); đỏ này **chứng minh** thẻ đã đếm tới 5. Phải cài lại applet.
2. **Sửa `ProfileValidator` thì chạy bộ nào trước?** `run-feature-test.cmd` (nhanh nhất, chứa các §"Kiểm dữ liệu hồ sơ", §"Kiểm tra ảnh…"); rồi `run-batch-test.cmd` (cấp hàng loạt dùng validator), rồi cả 7 bộ.
3. **Thêm lệnh APDU `0x61` mà quên mảng `KNOWN` của `DeepTest` thì thấy gì?** Đúng một dòng đỏ: `240 mã INS không dùng đều trả 6D00 (lệch: 61->9000)`. Còn quên `case` trong `process()` thì thẻ trả `6D00`.
4. **Thêm cột `dan_toc` vào CSDL nhưng quên `upgradeSqlite`: test có đỏ không?** Không. Phải mở một CSDL cũ mới thấy `no such column: dan_toc`. Đây là chỗ test không che.
5. **Vì sao không đổi offset `OFF_H1` trong bộ đệm `tmp`?** Các vùng đệm xếp sát nhau cho hàm băm/KDF; lệch một offset là dữ liệu của hàm này đè lên hàm kia, ra giá trị sai im lặng; chỉ `DeepTest` §4 (đối chiếu với PBKDF2 của JDK) mới bắt được.
6. **Đổi số vòng PBKDF2 còn 500: nói cách nào chứng minh thẻ thật sự dùng 500?** `DeepTest` §4 tính PBKDF2 bằng JDK với `iter` đọc từ thẻ (500) và so với `OwnerPIN` trên thẻ: khớp, đồng thời `GET_STATUS` báo `kdfIter` 500.

## Liên kết

[Về cuoi-ky/README.md](../README.md) · [07 · Demo và vấn đáp](../07-demo-va-van-dap/README.md) · [45 câu vấn đáp](../07-demo-va-van-dap/van-dap-45-cau.md) · [01](../01-phan-quyen/README.md) · [02](../02-du-lieu-the-va-csdl/README.md) · [03](../03-khoa-ma-hoa-kdf/README.md) · [04](../04-pin-vong-doi/README.md) · [05](../05-phat-hanh-xac-thuc/README.md) · [06](../06-validate-anh/README.md).
Tài liệu gốc của nhóm (không sửa): [thiết kế](../../03-thiet-ke.md) · [môi trường và cấu hình](../../04-moi-truong-cau-hinh.md) · [ôn tập vấn đáp](../../05-on-tap-van-dap.md) · [cài đặt chạy thật](../../07-cai-dat-chay-that.md) · [thư mục kiến thức](../../kien-thuc/README.md).
