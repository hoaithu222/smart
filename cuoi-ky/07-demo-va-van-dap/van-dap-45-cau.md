# 45 câu vấn đáp và 10 bài "cô bắt sửa code ngay"

> Cô nói sẽ hỏi **khoảng 45 câu** và có thể **bảo sửa code ngay tại chỗ**. File này chia 45 câu thành **5 nhóm × 9 câu**, mỗi câu có: câu hỏi, **câu trả lời 20–30 giây** (2–5 câu, đã đối chiếu với code), độ khó (★ dễ, ★★ vừa, ★★★ khó), và **"chứng minh bằng"**: file/hàm, test, hoặc thao tác demo. Sau đó là **10 bài sửa code** có file, dòng cần đổi, test cần chạy.
>
> Mọi số liệu đã grep từ code ngày 18/12/2026. Chỗ nào **chưa chạy thật** (thẻ thật, JCIDE) thì ghi rõ trong câu trả lời, đừng nói quá.

Quay lại: [README 07](README.md) · [Kịch bản demo](kich-ban-demo.md) · [Quiz](quiz-on-tap.md) · Sửa code: [../08-huong-dan-sua-code/README.md](../08-huong-dan-sua-code/README.md) · Bản ôn tập cũ (74+ câu): [../../05-on-tap-van-dap.md](../../05-on-tap-van-dap.md)

![Hình 5. Bản đồ 45 câu theo nhóm và độ khó](hinh/h05-ban-do-45-cau.svg)

## Cách trả lời một câu hỏi (30 giây)

1. **Một câu kết luận** trước ("Dạ, PIN không được lưu, thẻ chỉ lưu giá trị kiểm").
2. **Một lý do** ("vì nếu lưu thì chép EEPROM là có PIN").
3. **Một bằng chứng** ("em chứng minh bằng test `FeatureTest` mục escrow" hoặc "em xin mở màn Bảo mật thẻ").
4. Hỏi tới điểm chưa làm hoặc chưa đo: **nói thẳng** ("phần này nhóm chưa chạy trên thẻ thật, hiện mới chạy trên jCardSim") rồi nói bạn **sẽ làm gì**. Cô quý người biết giới hạn hơn người nói chắc nhưng sai.
5. Không biết: "Em chưa nắm chắc, theo em hiểu là … và em xin kiểm lại trong code ở …". Đừng im lặng và đừng bịa số.

## Nhóm 1. Kiến trúc và phân quyền (câu 1–9)

| Câu | Độ khó | Chủ đề |
|---|---|---|
| 1 | ★ | Hệ thống gồm những phần nào |
| 2 | ★★ | Java Card 2.2.2 và những điều cấm khi viết applet |
| 3 | ★ | APDU, CLA/INS, SW |
| 4 | ★ | Bốn vai trò và ma trận quyền |
| 5 | ★★ | Vì sao admin chỉ ở máy tính |
| 6 | ★★★ | Quyền ở phần mềm hay ở thẻ |
| 7 | ★★ | Một nút bấm đi xuống thẻ thế nào |
| 8 | ★★ | jCardSim, JCIDE, thẻ thật |
| 9 | ★★ | Cấp hàng loạt khi sinh viên vắng mặt |

**Câu 1 (★). Hệ thống gồm những thành phần nào và chúng nói với nhau ra sao?**
*Trả lời:* Ba lớp. (1) **Applet** `StudentCard` chạy trên thẻ, Java Card 2.2.2, AID `4B 4D 41 53 56 01 01`. (2) **Lớp máy tính** `host` (`CardClient`, `CardIssuer`, `CardRepository`, `Permissions`…) nói chuyện với thẻ bằng APDU qua `ApduChannel`: `PcscChannel` cho đầu đọc thật hay thẻ ảo JCIDE, `SimCardChannel` cho jCardSim. (3) **Giao diện Swing** (`ui`) và **CSDL** SQL Server hoặc SQLite. Thẻ không biết gì về CSDL; CSDL chỉ biết khóa công khai, số thẻ và dữ liệu quản lý.
*Chứng minh bằng:* thư mục `code\applet`, `code\host\src\sinhvien\host`, `...\ui`; Hình 1 trong [../08-huong-dan-sua-code/README.md](../08-huong-dan-sua-code/README.md).

**Câu 2 (★★). Vì sao Java Card 2.2.2 và viết applet khác viết Java thường chỗ nào?**
*Trả lời:* Thẻ và bộ giả lập nhóm dùng theo chuẩn 2.2.2. Không có `int` (dùng `short`/`byte` và ép kiểu), không `String`, không `@Override`, và **không cấp phát bộ nhớ lúc chạy**, nên mọi mảng `new` đều nằm trong hàm tạo. Ghi bộ nhớ bền bằng `Util.arrayCopy` (nguyên tử), còn nhiều thay đổi cùng lúc thì bọc trong `JCSystem.beginTransaction()`. Kết quả đóng gói: CAP 9324 byte, 0 lỗi, 0 cảnh báo, verifier 0 lỗi.
*Chứng minh bằng:* `StudentCard.java` (hàm tạo: `tmp`, `salt`, `dekByPin`…; `rewrapDekWithNewPin` dùng giao dịch); `applet\build-cap.cmd`.

**Câu 3 (★). APDU là gì? CLA, INS, SW của hệ thống em?**
*Trả lời:* APDU là gói lệnh thẻ: lệnh gồm CLA INS P1 P2 Lc dữ liệu; thẻ trả dữ liệu cộng hai byte trạng thái SW. CLA của nhóm là `B0`. INS: `10` trạng thái, `20` xác thực quản trị, `21` xác thực PIN, `22` đổi PIN, `23` mở khóa bằng PUK, `25` cấp lại PIN bằng escrow, `30` khởi tạo, `31` lấy khóa công khai, `32` ký challenge, `33` khóa/mở thẻ, `40` ghi, `41` đọc, `50`–`53` ví, `60` điểm danh. SW `9000` là thành công; `63Cx` sai mã còn x lần; `6983` bị khóa; `6986` phải đổi PIN trước.
*Chứng minh bằng:* `StudentCard.java` đầu file (bảng `INS_*`, `SW_*`); khung "Nhật ký APDU" khi demo; bảng "một trang cần thuộc" trong [quiz-on-tap.md](quiz-on-tap.md).

**Câu 4 (★). Có những vai trò nào và mỗi vai trò làm được gì?**
*Trả lời:* Bốn vai trò: **Quản trị** (11 màn hình, đủ 16 chức năng, chỉ trên máy tính), **Thu ngân** (3 màn: Thu ngân, Ví & lịch sử, Bảo mật thẻ; nạp tiền và thanh toán), **Giảng viên** (2 màn: Điểm danh, Bảo mật thẻ), **Sinh viên** (4 màn: Thông tin thẻ, Mã PIN, Ví & lịch sử, Bảo mật thẻ; dùng thẻ + PIN, không có tài khoản). Vai trò lạ hay rỗng bị coi là sinh viên, tức là quyền thấp nhất.
*Chứng minh bằng:* `host\Permissions.java` (`functions`, `screens`, `matrix`); `FeatureTest` mục "Ma trận phân quyền" (11 dòng); màn "Bảo mật thẻ", bảng "Phân quyền: ai được làm gì".

**Câu 5 (★★). Cô yêu cầu admin phải ở web/desktop. Em làm thế nào?**
*Trả lời:* Phần mềm là Swing chạy trên máy tính, và trong `Permissions.allowed(role, function, platform)` vai trò quản trị bị **cấm** trên `Platform.MOBILE`, trong khi các vai trò khác không bị cấm. Lý do thiết kế: quản trị giữ PIN quản trị thẻ và khóa trường `escrow.key`, không nên nằm trên thiết bị dễ mất. Hiện **chưa có app điện thoại**; quy tắc đã sẵn và có test.
*Chứng minh bằng:* `FeatureTest`: "Quản trị KHÔNG được dùng trên ứng dụng điện thoại (yêu cầu của cô)". Xem [../01-phan-quyen/README.md](../01-phan-quyen/README.md).

**Câu 6 (★★★). Phân quyền nằm ở phần mềm hay ở thẻ? Nếu bỏ qua giao diện thì sao?**
*Trả lời:* **Cả hai, nhưng khác nhau.** Phần mềm biết *vai trò* và ẩn màn hình/nút. Thẻ không có khái niệm vai trò; nó chỉ biết ai đã **xác thực bí mật nào**: PIN quản trị (mở các lệnh khởi tạo, ghi dữ liệu học vụ, khóa thẻ, cấp lại PIN bằng escrow, nếu chưa thì `6982`) hoặc PIN sinh viên (đọc/ghi thông tin liên lạc). Gọi thẳng APDU không có bí mật thì thẻ vẫn từ chối. **Điểm yếu thật:** nạp tiền chỉ cần PIN sinh viên (F-03), nên "vai trò thu ngân" ở thẻ chỉ là quy ước của phần mềm.
*Chứng minh bằng:* `StudentCard.java`: `requireAdmin`, `requireSession`, `requireActivated`; `DeepTest` mục 2 và 5; F-03 trong `DeepTest` mục 5.

**Câu 7 (★★). Một nút bấm trên giao diện đi xuống thẻ qua những bước nào?**
*Trả lời:* Trang (`*Page`) → `Task.run` chạy ngoài luồng giao diện → `CardSession.client` (`CardClient`, đóng gói lệnh và giải thích SW bằng `describe`) → `LoggingChannel` (ghi nhật ký, che PIN) → `ApduChannel` (`PcscChannel` hay `SimCardChannel`) → hàm `process()` của applet, `switch` theo INS → kết quả đi ngược lại. Kết quả nằm trong khung "Nhật ký APDU".
*Chứng minh bằng:* demo B10; `CardClient.describe(sw)`; `LoggingChannel.mask`.

**Câu 8 (★★). jCardSim, JCIDE và thẻ thật khác gì? Nhóm đã chạy cái nào?**
*Trả lời:* **jCardSim** giả lập thẻ ngay trong JVM, chạy đúng mã applet (`card.mode=jcardsim`). **JCIDE** có thẻ ảo qua PC/SC (`card.mode=pcsc`, đầu đọc "JAVACOS Virtual"). **Thẻ thật** cũng qua PC/SC. Nhóm đã chạy **applet mới trên jCardSim** (mọi bộ test) và đóng gói CAP đạt verifier; applet **cũ** từng chạy JCIDE ngày 02/12; bản mới trên JCIDE và thẻ thật **chưa chạy**, sẽ làm ở JC1 (20/12) và JC2 (31/12).
*Chứng minh bằng:* `host\AppConfig.java` (`card.mode`); [../README.md](../README.md) mục 4 (dòng JC) và mục 5.2.

**Câu 9 (★★). Cấp thẻ hàng loạt thì sinh viên không có mặt, ai đặt PIN?**
*Trả lời:* Không ai đặt. Thẻ nhận **PIN mặc định** (`app.pin.default`) hoặc ngẫu nhiên, mỗi thẻ có **PUK ngẫu nhiên riêng**, và cờ `pinMustChange` bật: thẻ **từ chối mọi chức năng** (6986) tới khi sinh viên tự đổi PIN. Cấp hàng loạt không có chế độ "sinh viên tự đặt tại quầy"; nếu cấu hình là `own` thì được coi như ngẫu nhiên. PIN/PUK giao bằng màn hình hoặc phiếu bàn giao CSV.
*Chứng minh bằng:* `ui\BatchIssuePage.java` (đoạn chọn `mode`), `BatchLockTest` "Cấp thẻ hàng loạt trên thẻ giả lập"; demo B8.

## Nhóm 2. Mật mã: KDF, DEK/KEK, escrow, AES, RSA (câu 10–18)

| Câu | Độ khó | Chủ đề |
|---|---|---|
| 10 | ★★ | PIN được lưu thế nào |
| 11 | ★★ | Vì sao PBKDF2, vì sao 1000 vòng |
| 12 | ★ | Salt là gì |
| 13 | ★★ | DEK và KEK |
| 14 | ★★ | Đổi PIN xảy ra gì |
| 15 | ★★★ | Escrow và khóa khôi phục |
| 16 | ★★★ | AES-CBC, IV, padding, vì sao ECB cho khóa |
| 17 | ★★ | RSA challenge–response |
| 18 | ★★★ | Biên nhận có chữ ký và chống phát lại |

**Câu 10 (★★). PIN có được lưu trên thẻ không? Lưu thế nào?**
*Trả lời:* **Không lưu PIN.** Từ PIN thẻ tính `DK = PBKDF2-HMAC-SHA256(PIN, salt_thẻ ‖ byte vai trò 'N', kdfIter)`, 32 byte. Từ `DK` tách hai giá trị khác miền: `H('P'‖DK)` là **giá trị đối chiếu** nạp vào `OwnerPIN` (cho bộ đếm sai), và `KEK = H('K'‖DK)[0..16]` để bọc khóa dữ liệu. HMAC viết tay trong applet vì Java Card 2.2.2 không có PBKDF2 sẵn.
*Chứng minh bằng:* `StudentCard.java`: `hmac`, `deriveDk`, `dkToVerifier`, `dkToKek`, `setSecret`, `checkSecret`. `DeepTest` mục 4 đối chiếu bằng JDK độc lập: dòng `OwnerPIN(PIN) = SHA-256('P' ‖ PBKDF2(PIN, salt‖'N', số vòng))`. Xem [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md).

**Câu 11 (★★). Vì sao PBKDF2 mà không SHA-256 một lần? Vì sao 1000 vòng?**
*Trả lời:* SHA-256 một lần quá nhanh: có bản sao EEPROM là thử hết 10⁶ PIN trong tích tắc. PBKDF2 làm hai việc: **salt** riêng mỗi thẻ (không dùng được bảng dò chung) và **số vòng** nhân chi phí mỗi lần thử. Số vòng là tham số cài đặt: mặc định 1000 (`KDF_ITER_DEFAULT`), tối đa 10000 (`KDF_ITER_MAX`) vì thẻ chậm và còn phải trả lời kịp trong thời gian cho phép. Phải nói thật: 1000 là **thấp** so với khuyến nghị cho máy tính (hàng trăm nghìn), nên PIN 6 số (~20 bit) vẫn dò offline được (F-11, câu 38).
*Chứng minh bằng:* `StudentCard.java`: `KDF_ITER_DEFAULT`, `KDF_ITER_MAX`; `card.sim.kdfIter` trong `app.properties`; `DeepTest2` mục 2 (đo thời gian dò offline). So sánh các KDF: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md).

**Câu 12 (★). Salt là gì? Lấy ở đâu? Vì sao có thêm "byte vai trò"?**
*Trả lời:* Salt là 16 byte ngẫu nhiên, sinh một lần **lúc cài applet** (hàm tạo, `rng.generateData`). Salt đưa vào PBKDF2 để hai thẻ cùng PIN vẫn cho khóa khác nhau. Nối thêm một byte vai trò (`'N'` PIN, `'U'` PUK, `'A'` PIN quản trị, `'B'` PUK quản trị) để **bốn bí mật** trên cùng một thẻ cho bốn `DK` khác nhau dù người dùng đặt trùng chuỗi (PIN = PUK).
*Chứng minh bằng:* `StudentCard.java` chú thích dòng 105–107, `ROLE_*`; `DeepTest2` mục 3 "PIN trùng PUK". Giới hạn của jCardSim: bộ ngẫu nhiên có thể lặp (SIM-01), chỉ là của bộ giả lập.

**Câu 13 (★★). DEK và KEK là gì? Sao cần hai khóa?**
*Trả lời:* **DEK** là khóa AES-128 ngẫu nhiên 16 byte sinh **trên thẻ** lúc khởi tạo, dùng mã hóa dữ liệu (thông tin, liên lạc, ảnh). **KEK** là khóa dẫn xuất từ PIN (hoặc PUK, hoặc khóa khôi phục), chỉ để **bọc DEK**: `dekByPin = AES-ECB(KEK_PIN, DEK)`. Có hai tầng để (1) đổi PIN chỉ bọc lại 16 byte, không phải mã lại ảnh vài KB, (2) có **ba bản bọc** cùng mở một DEK: `dekByPin`, `dekByPuk`, `dekByEsc`.
*Chứng minh bằng:* `StudentCard.java`: `wrapDekInto`, `unwrapDek`, `initCard`; `SimTest` "Đổi PIN: dữ liệu cũ vẫn đọc được (chỉ bọc lại DEK)". Hình cây khóa: [../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg](../../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg) (hình nền, vẽ trước khi nâng PBKDF2) và hình trong 03.

**Câu 14 (★★). Khi sinh viên đổi PIN, chính xác điều gì xảy ra trên thẻ?**
*Trả lời:* Thẻ kiểm PIN cũ, mở DEK, rồi chạy PBKDF2 cho PIN mới (ngoài giao dịch vì tốn thời gian) để ra verifier mới và KEK mới, bọc lại DEK. Sau đó trong **một giao dịch** thẻ cùng lúc ghi `dekByPin` mới, `pin.update` (đặt bộ đếm về 3) và đặt cờ `pinMustChange`; hoặc tất cả thành công, hoặc không gì đổi. **Dữ liệu và ảnh không bị đụng vào**, nên đổi PIN nhanh và dữ liệu cũ đọc được ngay.
*Chứng minh bằng:* `StudentCard.java`: `changePin`, `rewrapDekWithNewPin` (có chú thích "TH3"); `FeatureTest`: "DỮ LIỆU CŨ VẪN GIẢI MÃ ĐƯỢC…"; demo B4.

**Câu 15 (★★★). Escrow là gì? Khóa khôi phục RK tính thế nào? Thẻ giữ gì?**
*Trả lời:* Escrow là đường quản trị lấy lại quyền khi sinh viên quên **cả PIN lẫn PUK**. Máy trường giữ khóa trường `K` trong `escrow.key`; với mỗi thẻ tính `RK = HMAC-SHA256(K, "ESC1|" + số thẻ + "|" + nonce)[0..16]`, nonce 8 byte lưu ở CSDL (`escrow_nonce`). **RK không lưu ở đâu cả.** Thẻ chỉ giữ `dekByEsc = AES-ECB(RK, DEK)` và giá trị kiểm `escCheck = H('E'‖RK)`. Cấp lại: admin xác thực, máy gửi RK; thẻ **kiểm `H('E'‖RK)` trước** (sai thì `6984`), mở DEK, bọc lại dưới PIN tạm, đặt `pinMustChange`, bộ đếm PIN về 3. **Đánh đổi:** ai có `escrow.key` và CSDL thì khôi phục được dữ liệu, nên phải cất khóa ngoại tuyến.
*Chứng minh bằng:* `StudentCard.java`: `resetPinEscrow`, `escrowCheckValue`; `host\SchoolKey.java` (`escrowKey`); `FeatureTest` mục escrow (13 dòng, gồm "khóa sai 1 bit → 6984" và "dữ liệu cũ vẫn giải mã được"). Demo B6. Xem [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md).

**Câu 16 (★★★). Dữ liệu mã bằng AES chế độ nào? IV và padding ra sao? Sao bọc khóa lại dùng ECB?**
*Trả lời:* Dữ liệu dùng **AES-128-CBC**. Mỗi lần ghi một đối tượng, thẻ sinh IV ngẫu nhiên 16 byte, và IV của từng khối 240 byte là IV gốc với **byte cuối XOR số thứ tự khối**, nên hai khối khác nhau không dùng chung IV. Chế độ `NOPAD` nên máy tính tự đệm theo **ISO 9797-1 phương pháp 2** (thêm `0x80` rồi các `00`, ít nhất 1 byte). Bọc khóa dùng **ECB** vì chỉ mã **đúng một khối 16 byte ngẫu nhiên** (DEK), nơi ECB không để lộ quy luật. **Điểm yếu:** CBC không có MAC (F-13, câu 40).
*Chứng minh bằng:* `StudentCard.java`: `writeObj`, `makeIv`, `aesCbc`, `aesEcb`; `host\CardCrypto.java` (`pad`); `DeepTest` mục 3 (đối tượng AES, biên khối), mục 4 (đối chiếu JDK độc lập).

**Câu 17 (★★). Xác thực thẻ bằng RSA challenge–response hoạt động ra sao?**
*Trả lời:* Máy gửi một **challenge** ngẫu nhiên 16 byte (INS `32`). Thẻ ký bằng khóa riêng RSA-1024 (SHA1withRSA, PKCS#1) thông điệp `0x41 ‖ độ dài mã thẻ ‖ mã thẻ ‖ challenge`. Máy kiểm chữ ký bằng **khóa công khai lấy từ CSDL**, không phải từ thẻ đang cắm, vì thẻ giả cũng tự trả được khóa của nó. Challenge mới mỗi lần nên chống phát lại; mã thẻ nằm trong thông điệp nên chữ ký gắn với danh tính thẻ. Khóa riêng sinh trên thẻ và không có lệnh nào đọc ra.
*Chứng minh bằng:* `StudentCard.java`: `authCard`; `CardClient.authenticate`; `CardCrypto.authMessage`/`verify`; `SimTest` "Xác thực thẻ bằng RSA (challenge-response)"; `BatchLockTest` "khóa không khớp → NOT_GENUINE"; demo B7. Xem [../05-phat-hanh-xac-thuc/README.md](../05-phat-hanh-xac-thuc/README.md).

**Câu 18 (★★★). Biên nhận nạp tiền/thanh toán có chữ ký để làm gì? Chống phát lại thế nào?**
*Trả lời:* Mỗi giao dịch thẻ ký một biên nhận gồm loại, mã SV, số tiền, số dư, **bộ đếm**, thời gian, nonce. Máy kiểm chữ ký bằng khóa công khai của thẻ (trong CSDL) rồi ghi sổ; bộ đếm phải **lớn hơn** bộ đếm đã ghi (`bo_dem_cuoi`), nếu không là `REPLAY`. **Hạn chế đã biết:** F-08 (biên nhận thật nhưng đến muộn bị coi là REPLAY) và F-09 (bộ đếm 16 bit sẽ tràn).
*Chứng minh bằng:* `host\CardRepository.java` `recordReceipt`; `CashierPage` (chip "Chữ ký RSA hợp lệ · đã ghi sổ", "Biên nhận đã ghi trước đó (phát lại)"); `DeepTest` mục 5 và 8.

## Nhóm 3. PIN, khóa thẻ, quên PIN (câu 19–27)

| Câu | Độ khó | Chủ đề |
|---|---|---|
| 19 | ★ | PIN mặc định và bắt đổi lần đầu |
| 20 | ★★ | Mã 6986 và vì sao kiểm trước PIN |
| 21 | ★ | Sai 3 lần là khóa |
| 22 | ★★ | PUK |
| 23 | ★★ | Các đường khi quên PIN |
| 24 | ★★ | PIN mới không được trùng PIN cũ |
| 25 | ★★ | Chính sách PIN mới |
| 26 | ★★★ | PIN quản trị và PUK quản trị |
| 27 | ★★ | Thẻ bị khóa và báo mất |

**Câu 19 (★). PIN mặc định và "bắt đổi lần đầu" hoạt động thế nào? Vì sao?**
*Trả lời:* Phát hành bằng PIN mặc định (`app.pin.default`, 111111) hoặc ngẫu nhiên; thẻ đặt cờ `pinMustChange`. Tới khi sinh viên đổi PIN, thẻ trả `6986` cho ví, điểm danh, đọc, ghi. Lý do (yêu cầu R3): lúc phát hành, nhất là cấp hàng loạt, sinh viên không đứng đó để đặt mật khẩu. Đổi xong, `ngay_kich_hoat` được ghi vào CSDL.
*Chứng minh bằng:* `FeatureTest` mục "PIN mặc định, bắt đổi PIN ở lần dùng đầu" (23 dòng); `ui\Page.java` `withPin`/`forceFirstPinChange`, `ui\FirstPinDialog`; demo B4. Xem [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md).

**Câu 20 (★★). Mã 6986 nghĩa là gì? Vì sao thẻ kiểm cổng này trước cả PIN?**
*Trả lời:* `6986` là mã riêng của nhóm: **phải đổi PIN ban đầu trước**. Ví và điểm danh gọi `requireActivated()` nên trả 6986 **trước khi** xét PIN, để người dùng biết ngay lý do thay vì "sai PIN". Đọc/ghi dữ liệu gọi `requireSession()`: chưa nhập PIN thì `6982`, nhập đúng PIN tạm rồi mà chưa đổi thì `6986`. Quản trị đã xác thực vẫn ghi được dữ liệu lúc phát hành (ngoại lệ có chủ đích).
*Chứng minh bằng:* `StudentCard.java`: `requireSession`, `requireActivated` (cuối file); `FeatureTest` các dòng "Chưa đổi PIN: … -> 6986" (đọc, ghi, nạp, thanh toán, điểm danh); demo B4 (Thu ngân → Nạp tiền).

**Câu 21 (★). Sai PIN 3 lần thì chuyện gì xảy ra, ở đâu đếm?**
*Trả lời:* Bộ đếm là `OwnerPIN(PIN_TRY_LIMIT = 3)` nằm trong **EEPROM**, nên rút thẻ cắm lại không đặt lại. Lần sai 1: `63C2` (còn 2); lần 2: `63C1`; lần 3: `6983` (bị khóa). Khóa rồi thì nhập **đúng** PIN cũng bị `6983`. Dữ liệu **không bị xóa**: vẫn nằm trong thẻ, được mã hóa; mở lại bằng PUK.
*Chứng minh bằng:* `StudentCard.java`: `PIN_TRY_LIMIT`, `throwWrongSecret`, `checkSecret`; `FeatureTest` mục "KDF (PBKDF2) và khóa PIN sau 3 lần nhập sai"; `DeepTest` mục 2; demo B5.

**Câu 22 (★★). PUK là gì? Được thử mấy lần? Hết lượt thì sao?**
*Trả lời:* PUK là mã mở khóa cấp cho sinh viên (8 chữ số, sinh ngẫu nhiên lúc phát hành). Có bộ đếm riêng **5 lần** (`PUK_TRY_LIMIT`). Đúng PUK thì thẻ đặt PIN mới, đưa bộ đếm PIN về 3, đặt lại bộ đếm PUK và dữ liệu nguyên vẹn, vì PUK cũng giữ một bản bọc DEK (`dekByPuk`). Hết 5 lần sai, thẻ chuyển **LOCKED**: mọi lệnh trả `6400` trừ bốn lệnh quản trị; cần admin mở khóa thẻ.
*Chứng minh bằng:* `StudentCard.java`: `unblockPin` (đoạn `puk.getTriesRemaining() == 0` → `STATE_LOCKED`); `DeepTest` mục 2 (dãy `63C4…6983` của PUK); demo B5.

**Câu 23 (★★). Quên PIN thì có những đường nào lấy lại?**
*Trả lời:* Ba đường theo mức nặng dần. (1) Còn **PUK**: sinh viên tự mở và đặt PIN mới (màn "Mã PIN", "Quên PIN – mở khóa bằng PUK"). (2) Mất cả PUK: **admin cấp lại bằng escrow** ("Cấp lại PIN bằng khóa khôi phục"), thẻ bắt đổi PIN lần đầu lại. (3) Thẻ đã **LOCKED** (hết lượt PUK hoặc báo mất): admin mở khóa thẻ đang cắm rồi dùng escrow. Cả ba **không làm mất dữ liệu** vì DEK giữ nguyên.
*Chứng minh bằng:* [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md) (cây quyết định); `ui\PinPage.java` (`unblock`, `escrowReset`); `StudentsPage` ("Mở khóa thẻ đang cắm").

**Câu 24 (★★). Đổi PIN lần đầu sao không cho dùng lại PIN ban đầu? Chặn ở đâu?**
*Trả lời:* Nếu cho đặt lại đúng PIN ban đầu thì "bắt đổi" vô nghĩa. Có **hai lớp chặn**: phần mềm (`PinPolicy.problem`: "PIN mới phải khác PIN hiện tại", cũng cấm đặt đúng PIN mặc định) và **thẻ**: trong `changePin`, khi còn cờ `pinMustChange` mà PIN mới trùng PIN cũ thì thẻ trả `6A80` (SW_WRONG_DATA) và xóa khóa phiên.
*Chứng minh bằng:* `StudentCard.java`: `changePin`; `FeatureTest`: "CHANGE_PIN … 6A80" trong mục PIN mặc định; demo B4 bước 7.

**Câu 25 (★★). Phần mềm kiểm PIN mới theo những luật nào? Thẻ có kiểm không?**
*Trả lời:* `PinPolicy.problem` kiểm: đúng độ dài và toàn chữ số; khác PIN hiện tại; khác PIN mặc định; không lặp một chữ số (777777); không phải dãy liên tiếp (123456, 654321); không nằm trong danh sách PIN phổ biến (`COMMON`); không trùng ngày/năm sinh của chính chủ (`ddMMyy` hoặc năm). **Thẻ chỉ kiểm độ dài 4–16** nên ai gọi thẳng APDU vẫn đặt được PIN yếu hoặc PIN = PUK: đó là điểm yếu F-12.
*Chứng minh bằng:* `host\PinPolicy.java`; `FeatureTest` mục "Chính sách PIN mới" (13 dòng); `DeepTest2` mục 3.

**Câu 26 (★★★). PIN quản trị và PUK quản trị của thẻ khác PIN/PUK sinh viên thế nào?**
*Trả lời:* PIN quản trị thẻ có 5 lần thử (`ADMIN_TRY_LIMIT`) và **không có giá trị mặc định**: nó được nạp bằng **tham số cài đặt applet** (`PIN QT 00 PUK QT 00 số vòng`); không có tham số thì cài đặt bị từ chối (đã sửa lỗi F-01). **PUK quản trị** dài tối thiểu 12 ký tự (`ADMIN_PUK_MIN`), **không có bộ đếm**, sai thì `6300`; dùng để mở PIN quản trị bị khóa mà **không mất dữ liệu thẻ** (đã sửa F-02). Cài đặt không có PUK quản trị thì PIN quản trị khóa là khóa vĩnh viễn (`6985`).
*Chứng minh bằng:* `StudentCard.java`: hàm tạo, `verifyAdmin`, `unblockAdmin`, `ADMIN_PUK_MIN`; `DeepTest` mục 1 (F-01, F-02).

**Câu 27 (★★). Thẻ "bị khóa" khác "PIN bị khóa" thế nào? Báo mất làm gì?**
*Trả lời:* **PIN bị khóa** (`6983`) chỉ khóa chức năng dùng PIN; thẻ vẫn ACTIVE, PUK mở được. **Thẻ LOCKED** (INS `33`, P1 = 01) chặn **mọi lệnh** trả `6400`, trừ GET_STATUS, VERIFY_ADMIN, UNBLOCK_ADMIN, SET_LOCK. Báo mất có hai nơi: "Báo mất (khóa trong CSDL)" đổi `trang_thai` thành LOCKED trong CSDL, và "Khóa thẻ đang cắm" khóa trên chính thẻ. Phát hành lại thì thẻ cũ chuyển REVOKED **trong cùng giao dịch** với việc ghi thẻ mới.
*Chứng minh bằng:* `StudentCard.java`: `process()` (đoạn `STATE_LOCKED`), `setLock`; `ui\StudentsPage.java`; `CardRepository.saveIssuedCard` (REVOKED); thông báo `CardNotice` "THẺ BỊ KHÓA – ĐÃ BÁO MẤT".

## Nhóm 4. Dữ liệu, ảnh, CSDL, kiểm dữ liệu, số thẻ (câu 28–36)

| Câu | Độ khó | Chủ đề |
|---|---|---|
| 28 | ★ | Cái gì ở thẻ, cái gì ở CSDL |
| 29 | ★★ | Dung lượng thẻ và khối 240 byte |
| 30 | ★★ | TLV và hồ sơ trên thẻ |
| 31 | ★★ | Ảnh đi từ file xuống thẻ |
| 32 | ★★★ | Ảnh mã hóa trong CSDL |
| 33 | ★★ | Kiểm dữ liệu, báo mọi lỗi |
| 34 | ★★ | Số thẻ KMA-… và tính duy nhất |
| 35 | ★★ | Phát hành lỗi giữa chừng |
| 36 | ★ | Các bảng CSDL |

**Câu 28 (★). Dữ liệu nào nằm trên thẻ, dữ liệu nào chỉ nằm ở CSDL? Vì sao?**
*Trả lời:* Giống thẻ căn cước gắn chip: thẻ giữ thông tin chung (INFO: mã SV, họ tên, ngày sinh, giới tính, lớp, khoa ngành, khóa học, hạn thẻ; CONTACT: quê quán, SĐT, email; PHOTO: ảnh), đều **mã hóa bằng DEK**. CSDL giữ thêm **CCCD và địa chỉ thường trú** (chỉ ở CSDL, không lên thẻ), khóa công khai RSA, số thẻ, nonce escrow, số vòng KDF, sổ giao dịch, tài khoản. Lý do: thông tin định danh nhạy cảm không cần mang theo thẻ, và thẻ có dung lượng nhỏ.
*Chứng minh bằng:* `host\ProfileTlv.java` (`DB_ONLY_TAGS` = CCCD 0x21, THUONG_TRU 0x22); `FeatureTest` mục "Trường chỉ lưu CSDL"; demo B9 (Q1). Xem [../02-du-lieu-the-va-csdl/README.md](../02-du-lieu-the-va-csdl/README.md).

**Câu 29 (★★). Thẻ chứa được bao nhiêu byte? Vì sao ghi theo khối 240?**
*Trả lời:* INFO 480 byte, CONTACT 240 byte, PHOTO 7680 byte (đã đệm AES), nhật ký giao dịch 10 dòng × 12 byte. Máy ghi/đọc theo **khối 240 byte** (`CardClient.CHUNK`): lệnh APDU thường chỉ mang tối đa 255 byte dữ liệu, mà AES-CBC cần bội của 16, 240 là bội 16 lớn nhất không vượt 255. Ảnh 7680 byte là 32 khối; đối tượng vượt cỡ bị từ chối `6700`.
*Chứng minh bằng:* `StudentCard.java` (`INFO_MAX`, `CONTACT_MAX`, `PHOTO_MAX`, `LOG_SIZE`, `LOG_REC`, kiểm `len & 0x0F` trong `writeObj`); `DeepTest` mục 3 ("Ghi INFO 480 byte → 6700"). Bài sửa liên quan: [../08-huong-dan-sua-code/README.md#bang-tra-cuu](../08-huong-dan-sua-code/README.md#bang-tra-cuu) dòng 19.

**Câu 30 (★★). Hồ sơ được đóng gói và ghi lên thẻ thế nào?**
*Trả lời:* Hồ sơ là dãy **TLV** (tag – độ dài – giá trị): tag `0x01–0x08` cho INFO, `0x11–0x13` cho CONTACT, `0x21–0x22` chỉ CSDL. Phần mềm `ProfileTlv.encode`, **đệm** ISO 9797-1 M2, chia khối 240 byte, gửi `WRITE_OBJ` (INS `40`) từng khối; thẻ mã AES-CBC và lưu. Đọc ngược lại bằng `READ_OBJ` (INS `41`), ghép khối, bỏ đệm, giải TLV. Ghi INFO cần PIN quản trị; CONTACT sinh viên tự sửa bằng PIN của mình.
*Chứng minh bằng:* `CardClient.writeObject`/`readObject`; `host\ProfileTlv.java`; `StudentCard.writeObj` (đoạn `if (obj != OBJ_CONTACT) requireAdmin()`); [../02-du-lieu-the-va-csdl/README.md](../02-du-lieu-the-va-csdl/README.md).

**Câu 31 (★★). Ảnh đi từ file trên máy xuống thẻ qua những bước nào?**
*Trả lời:* (1) `PhotoCheck.loadChecked`: kiểm **theo nội dung** (byte đầu JPEG/PNG), ≤ 8 MB, ≥ 60×80, ≤ 25 triệu điểm ảnh, giải mã được. (2) `ImageUtil.toCardJpeg`: thu về 120×160 và nén JPEG, hạ chất lượng từ 0,85 xuống tới khi ≤ 7600 byte (`app.photo.maxBytes`). (3) `PhotoCheck.verifyCardJpeg`: đúng JPEG, **kết thúc FF D9**, vừa ô PHOTO. (4) Đệm, chia khối 240, `WRITE_OBJ` đối tượng 3; thẻ mã bằng DEK.
*Chứng minh bằng:* `host\PhotoCheck.java`, `ui\ImageUtil.java`; `FeatureTest` mục "Kiểm tra ảnh trước khi gửi xuống thẻ" (9 dòng); demo B2 (ảnh giả, ảnh bé). Xem [../06-validate-anh/README.md](../06-validate-anh/README.md).

**Câu 32 (★★★). Ảnh trong CSDL có mã hóa không? Bằng khóa gì?**
*Trả lời:* Có. Cột `anh` chứa `"SBC1" ‖ IV(12 byte) ‖ AES-128-GCM(ảnh) kèm thẻ xác thực 16 byte`, nên lớn hơn JPEG gốc **32 byte**. Khóa ảnh = `HMAC-SHA256(khóa trường, "PHOTO1")[0..16]`, tức suy ra từ `escrow.key`, **khác** DEK trên thẻ. GCM có **AAD = mã sinh viên**, nên chép ảnh của người này sang dòng của người khác thì giải mã báo lỗi. Ảnh cũ chưa mã hóa (không có nhãn `SBC1`) vẫn đọc được. Mất `escrow.key` là mất cả ảnh trong CSDL.
*Chứng minh bằng:* `host\SchoolKey.java` (dòng chú thích 117, `photoKey`); `FeatureTest` mục "Trường chỉ lưu CSDL + ảnh mã hóa" (11 dòng); demo B9 (Q3: `53424331` = `SBC1`).

**Câu 33 (★★). Phần mềm kiểm dữ liệu nhập theo những luật nào? Vì sao báo hết một lượt?**
*Trả lời:* `ProfileValidator`: ngày sinh dạng `dd/MM/yyyy` **nghiêm ngặt** (31/02 bị từ chối), tuổi 14–80; hạn thẻ còn hạn, sau ngày sinh, không quá 10 năm; SĐT Việt Nam (di động 10 số đầu 03/05/07/08/09, hoặc cố định `02x`; chấp nhận `+84`, dấu cách, chấm, gạch và chuẩn hóa về `0xxxxxxxxx`); email; CCCD đúng 12 số với mã tỉnh 001–096, số giới tính và năm sinh **khớp** với hồ sơ; họ tên chỉ chữ cái. Báo **mọi lỗi một lượt** vì bắt sửa từng lỗi một làm người dùng bực và dễ bỏ sót; mỗi trường nhận một thông báo cụ thể.
*Chứng minh bằng:* `host\ProfileValidator.java` (`validate`, `birthProblem`, `expiryProblem`, `normalizePhone`, `cccdProblem`); `FeatureTest` mục "Kiểm dữ liệu hồ sơ" (25 dòng); demo B2. Bài sửa: B2 trong 08.

**Câu 34 (★★). Số thẻ KMA-… sinh thế nào? Đảm bảo duy nhất ra sao?**
*Trả lời:* Dạng `<đơn vị>-<yyyyMMdd>-<số thứ tự 6 chữ số>`, ví dụ `KMA-20261218-000001`. Đơn vị lấy từ `app.card.unit`. `CardRepository.nextCardNo` lấy **số lớn nhất đã cấp trong ngày + 1** (chỉ *đề xuất*). **Chặn trùng thật** nằm ở CSDL: chỉ mục UNIQUE `uq_the_so_the`; hai máy cùng lấy một số thì lần ghi thứ hai bị CSDL từ chối. Số thẻ cũng ghi vào thẻ (tối đa `CARD_NO_MAX` = 24 ký tự) và hiện qua GET_STATUS.
*Chứng minh bằng:* `host\CardNumber.java` (`format`, `dayPrefix`, `isValid`); `CardRepository.nextCardNo`; `FeatureTest` mục "Số thẻ có quy tắc…" (6 dòng, gồm "Trùng số thẻ bị CSDL chặn (chỉ mục UNIQUE uq_the_so_the)"); demo B3, B9 (Q4).

**Câu 35 (★★). Nếu phát hành bị lỗi giữa chừng (rút thẻ, mất điện) thì sao?**
*Trả lời:* Trạng thái thẻ `ACTIVE` được ghi **sau cùng** trong `initCard`, nên thẻ ghi dở vẫn ở trạng thái chưa dùng được. Phần mềm báo "thẻ đang cắm đã bị ghi dở: KHÔNG dùng thẻ này", hàng đợi cấp hàng loạt đánh dấu lỗi và cho **làm lại** hoặc **bỏ qua**. Phía CSDL, việc ghi thẻ mới và chuyển thẻ cũ sang REVOKED nằm trong **một giao dịch**, nên không có tình trạng một sinh viên có hai thẻ ACTIVE.
*Chứng minh bằng:* `StudentCard.initCard` (ghi `state` cuối); `CardRepository.saveIssuedCard`; `BatchLockTest` "Lỗi giữa chừng", "Hàng đợi cấp thẻ". Xem [../05-phat-hanh-xac-thuc/README.md](../05-phat-hanh-xac-thuc/README.md).

**Câu 36 (★). CSDL có những bảng nào? Vì sao hỗ trợ cả SQL Server và SQLite?**
*Trả lời:* Năm bảng: `sinh_vien`, `the`, `giao_dich`, `nguoi_dung`, `phong`. Mật khẩu tài khoản lưu dạng băm SHA-256 có muối, không lưu rõ. SQL Server là môi trường thật theo yêu cầu đề tài; SQLite để **chạy thử không cần cài gì** và để chạy bộ test nhanh. Hai file `schema-sqlserver.sql`, `schema-sqlite.sql` cùng cấu trúc; `db.autoCreate=true` tự tạo CSDL. Test chạy được trên cả hai (`SimTest` 49 / 52, `FeatureTest` 126 / 127 dòng).
*Chứng minh bằng:* `host\db\schema-*.sql`, `host\DatabaseBootstrap.java`; [../02-du-lieu-the-va-csdl/README.md](../02-du-lieu-the-va-csdl/README.md) (sơ đồ quan hệ).

## Nhóm 5. Kiểm thử, giới hạn, điểm yếu, nếu làm tiếp (câu 37–45)

| Câu | Độ khó | Chủ đề |
|---|---|---|
| 37 | ★ | Bộ test: bao nhiêu, chạy thế nào |
| 38 | ★★★ | F-11 dò PIN offline |
| 39 | ★★ | F-12 PIN yếu ở thẻ |
| 40 | ★★★ | F-13 CBC không MAC |
| 41 | ★★ | F-03, F-04 nạp tiền và điểm danh |
| 42 | ★★ | Chứng minh dữ liệu thật sự được mã hóa |
| 43 | ★★ | Những gì chưa thử trên thẻ thật |
| 44 | ★★ | RSA-1024 và SHA-1 |
| 45 | ★★ | Nếu làm tiếp |

**Câu 37 (★). Nhóm kiểm thử thế nào? Có bao nhiêu test?**
*Trả lời:* Bảy bộ, kết quả ngày 18/12/2026: `SimTest` 49 (SQLite) / 52 (SQL Server) kiểm kịch bản chính; `FeatureTest` 126 / 127 kiểm các yêu cầu mới của cô; `DeepTest` 170 kiểm, 0 sai, 11 điểm yếu đã biết; `DeepTest2` 32 kiểm, 0 sai, 5 điểm yếu; `LedgerTest` 18 (sổ giao dịch); `BatchLockTest` 95 (cấp hàng loạt, khóa); `UiShots` chụp 14 ảnh giao diện. "Điểm yếu đã biết" là những thứ **test chủ động chứng minh có thật**, không phải test sai.
*Chứng minh bằng:* các file `run-*.cmd` trong `code\` (`run-test.cmd`, `run-feature-test.cmd`, `run-deep-test.cmd`…); nhớ `run-feature-test.cmd` chỉ chạy SQLite, bản SQL Server chạy qua `run-test-sqlserver.cmd` (CSDL `the_sinh_vien_test`).

**Câu 38 (★★★). Điểm yếu F-11 là gì? Em đo được gì?**
*Trả lời:* Kẻ có thể **chạm EEPROM** chép được salt và giá trị kiểm `H('P'‖DK)` rồi **dò PIN ngoại tuyến**. Em đo trên máy tính: mỗi lần thử PBKDF2 mất khoảng **0,27–0,32 ms**, nên 10⁶ PIN 6 chữ số mất khoảng 270–320 giây cho một luồng (PIN 6 số chỉ ~20 bit). PBKDF2 đã **giảm nhẹ** (so với SHA-256 một lần) nhưng chưa loại bỏ. Hướng xử lý: PIN dài hơn, tăng số vòng, và thẻ thật có bộ nhớ chống truy cập. Đây là số đo trên **máy tính**, không phải trên thẻ.
*Chứng minh bằng:* `DeepTest2` mục 2 "Dò PIN/PUK offline từ bản sao EEPROM" (`defect("F-11", …)`).

**Câu 39 (★★). F-12: thẻ cho phép PIN yếu. Vì sao không chặn ở thẻ?**
*Trả lời:* Thẻ chỉ kiểm **độ dài 4–16**; luật như không dãy liên tiếp, không ngày sinh cần dữ liệu ngoài thẻ (ngày sinh) và danh sách lớn, nên đặt ở phần mềm (`PinPolicy`). Hậu quả: ai gọi thẳng APDU vẫn đặt được PIN yếu, kể cả PIN trùng PUK. Hướng sửa: đưa luật tối thiểu (không lặp một chữ số) xuống thẻ, hoặc ép mọi thao tác đổi PIN đi qua một máy trạm tin cậy.
*Chứng minh bằng:* `DeepTest2` mục 3 (F-12); `PinPolicy.problem`; `FeatureTest` mục "Chính sách PIN mới".

**Câu 40 (★★★). F-13: AES-CBC không có MAC thì sao?**
*Trả lời:* CBC bảo đảm **bí mật** nhưng không bảo đảm **toàn vẹn**: kẻ ghi được EEPROM sửa một bit trong bản mã thì thẻ giải mã ra dữ liệu sai **mà không báo lỗi** (chỉ khối đó và khối kế bị hỏng). Mức độ thấp vì cần ghi trực tiếp EEPROM. Hướng sửa: thêm MAC (HMAC hoặc AES-CMAC) cho mỗi đối tượng, hoặc chuyển sang chế độ có xác thực nếu thẻ hỗ trợ (GCM). Phía CSDL thì ảnh đã dùng GCM nên có xác thực.
*Chứng minh bằng:* `DeepTest2` mục 4 "Toàn vẹn dữ liệu mã hóa (sửa bit trong EEPROM)" (F-13).

**Câu 41 (★★). F-03 và F-04 là gì?**
*Trả lời:* **F-03:** nạp tiền (`TOPUP`) chỉ cần **PIN sinh viên**, không có xác thực riêng của thu ngân ở mức thẻ, nên ai biết PIN và có đầu đọc nạp được tới trần 30 triệu. **F-04:** điểm danh (`CHECK_IN`) không cần PIN, nên chỉ cần chạm thẻ. Cả hai là **lựa chọn thiết kế cho đồ án** (thu ngân/giảng viên chỉ là vai trò của phần mềm), mức rủi ro nghiệp vụ nêu rõ trong báo cáo. Hướng sửa: thêm chữ ký hay khóa của quầy, hoặc bắt thu ngân xác thực bằng khóa quầy.
*Chứng minh bằng:* `DeepTest` mục 5 (`defect("F-03", …)`, `defect("F-04", …)`); `ui\CashierPage.java`, `ui\AttendancePage.java`.

**Câu 42 (★★). Làm sao em chứng minh dữ liệu trên thẻ thật sự được mã hóa?**
*Trả lời:* Ba chứng cứ. (1) `SimTest` "Soi bộ nhớ EEPROM của applet": đọc thẳng các mảng bền của applet và **không thấy dữ liệu rõ** (họ tên, ảnh). (2) `DeepTest` mục 4: tính PBKDF2, HMAC, AES bằng **cài đặt độc lập của JDK** rồi so với kết quả của thẻ; khớp thì thẻ thật sự dùng đúng thuật toán đó. (3) Trong CSDL, ảnh bắt đầu bằng `SBC1` và không giải ra JPEG nếu thiếu khóa trường (demo B9).
*Chứng minh bằng:* các test trên; demo B9.

**Câu 43 (★★). Nhóm đã thử trên thẻ thật chưa? Giả lập có giới hạn gì?**
*Trả lời:* **Chưa.** Applet mới mới chạy trên jCardSim; đã đóng gói CAP 9324 byte, 0 lỗi, verifier 0 lỗi; applet cũ từng chạy trên JCIDE 7.3.0.0 ngày 02/12. Giới hạn đã ghi của bộ giả lập: **SIM-01** (bộ ngẫu nhiên có thể sinh lặp salt/DEK) và **SIM-02** (reset nguồn không xóa phiên PIN như thẻ thật). Thời gian đo là của máy tính, không phải của thẻ. Nhóm sẽ chạy JC1 (20/12) và JC2 (31/12).
*Chứng minh bằng:* `DeepTest` mục 4 (SIM-01), `DeepTest2` mục 1 (SIM-02); [../README.md](../README.md) mục 4 (dòng JC) và mục 5.2.

**Câu 44 (★★). Vì sao RSA-1024 và SHA-1? Có an toàn không?**
*Trả lời:* Nhóm dùng `Signature.ALG_RSA_SHA_PKCS1` với khóa 1024 bit vì là cấu hình mà Java Card 2.2.2 và jCardSim hỗ trợ ổn định, và chữ ký chỉ để phân biệt thẻ thật/giả trong **phạm vi nhà trường**. Nói thật: RSA-1024 và SHA-1 **không còn đủ** theo khuyến nghị hiện nay. Hướng nâng cấp: RSA-2048 và SHA-256 nếu thẻ hỗ trợ, hoặc ECDSA. Phần băm khác trong hệ thống đã dùng SHA-256.
*Chứng minh bằng:* `StudentCard.java` dòng tạo `rsaSig` (`ALG_RSA_SHA_PKCS1`) và `KeyBuilder.LENGTH_RSA_1024`.

**Câu 45 (★★). Nếu có thêm thời gian, nhóm làm gì tiếp?**
*Trả lời:* Theo thứ tự ưu tiên: (1) chạy và đo trên **JCIDE rồi thẻ thật**; (2) thêm **MAC** cho dữ liệu trên thẻ (F-13); (3) đưa luật PIN tối thiểu xuống thẻ (F-12) và xác thực quầy thu ngân ở mức thẻ (F-03); (4) nâng RSA lên 2048 và băm lên SHA-256; (5) cân nhắc tăng số vòng KDF theo đo đạc trên thẻ thật; (6) làm app điện thoại cho **sinh viên** (admin vẫn chỉ ở máy tính).
*Chứng minh bằng:* danh sách F-xx ở các câu 38–41; [../README.md](../README.md) mục 5.2 và mục 8.

## Mười bài "cô bắt sửa code ngay"

> Quy trình chung: (1) **nói** bạn định sửa gì và vì sao, (2) sửa **đúng file**, (3) **biên dịch**, (4) chạy bộ test liên quan, (5) **đọc dòng đỏ và giải thích** nó. Test đỏ không phải lúc nào cũng là lỗi: nhiều test ghi cứng luật cũ (ví dụ "3 lần"). Quy trình đầy đủ, 6 bài chạy thật và bảng 40 dòng ở [../08-huong-dan-sua-code/README.md#bang-tra-cuu](../08-huong-dan-sua-code/README.md#bang-tra-cuu). Đường dẫn dưới đây tính từ `code\`.
>
> Chú ý: **đổi hằng của applet thì phải cài lại applet** (build lại CAP / thẻ giả lập mở lại), còn đổi `host\app.properties` thì chạy lại phần mềm là đủ.

![Cách tra bài sửa](../08-huong-dan-sua-code/hinh/h02-sua-gi-chay-test-nao.svg)

**Bài S1. "Sai PIN 5 lần mới khóa."** (08 Bài 1; bảng dòng 1)
*Sửa:* `applet\src\sinhvien\StudentCard.java` dòng 74: `PIN_TRY_LIMIT = (byte) 3` → `(byte) 5`. Rồi sửa **chữ ghi cứng** "3" ở `ui\Page.java` (`status() == null ? 3 :`), `ui\PinPage.java` (`new Dots(3)`, `"/ 3"`, "Sai 3 lần"), `ui\CardNotice.java`, `ui\DashboardPage.java`, `ui\SecurityPage.java`.
*Chạy:* `run-test.cmd`, `run-feature-test.cmd`, `run-deep-test.cmd`, `run-deep-test2.cmd`, `run-batch-test.cmd`.
*Sẽ thấy (đã chạy thật):* code biên dịch ngay, nhưng khoảng **30–35 dòng test đỏ** vì test ghi cứng 3 (`SimTest` dừng ở dòng 96; `FeatureTest` 9; `DeepTest` 11; `DeepTest2` 7; `BatchLockTest` 1).
*Nói với cô:* "Test đỏ là đúng, vì test chính là đặc tả luật cũ. Em sẽ cập nhật test sang 5."

**Bài S2. "Đổi PIN mặc định thành 482913."** (bảng dòng 6)
*Sửa:* `host\app.properties` dòng 50: `app.pin.default=482913` (đúng `app.pin.length` = 6 chữ số). Không cần cài lại applet.
*Chạy:* mở phần mềm, phát hành một thẻ: hộp thoại "Phát hành thành công" phải ghi `PIN ban đầu: 482913`; thử dùng thẻ bằng `482913`, `111111` phải bị từ chối `63Cx`.
*Chú ý:* `FeatureTest` **không đỏ**, vì nó tự dựng cấu hình tạm (không đọc `app.properties`); nó chỉ đỏ nếu bạn sửa **giá trị dự phòng** `AppConfig.defaultPin()`.

**Bài S3. "Thêm luật số điện thoại: chỉ nhận số di động và chặn số giả 0911111111."** (08 Bài 2; bảng dòng 14)
*Sửa:* `host\src\sinhvien\host\ProfileValidator.java`: ở dòng `if (MOBILE.matcher(s).matches() || LANDLINE.matcher(s).matches())` (khoảng dòng 268) đổi thành `MOBILE.matcher(s).matches() && !allSameTail(s)`, thêm hàm `allSameTail` (7 số cuối giống nhau) và sửa câu báo lỗi trong `validate`.
*Chạy:* `run-feature-test.cmd`.
*Sẽ thấy (đã chạy thật):* đúng **1 dòng đỏ**: "SĐT cố định 02437654321 được chấp nhận" (test ghi luật cũ). Sửa test và **thêm 2 dòng** cho luật mới: `FeatureTest` thành 128/128.

**Bài S4. "Đổi định dạng số thẻ thành `KMA-26-00007`."** (08 Bài 3; bảng dòng 10)
*Sửa:* chỉ file `host\src\sinhvien\host\CardNumber.java`: `FORMAT` (`^([A-Z0-9]{2,6})-(\d{2})-(\d{5})$`), đổi `DAY` thành `ofPattern("yy")`, sửa `format`, `dayPrefix`, `isValid`, bỏ/đổi tên `dateOf`. `CardRepository.nextCardNo` tự theo vì nó gọi `dayPrefix`.
*Chạy:* `run-feature-test.cmd`.
*Sẽ thấy (đã chạy thật):* lỗi **biên dịch** ở `FeatureTest` (hàm `dateOf` đã đổi tên), sau đó hơn chục dòng test ghi cứng `KMA-20261218-…` và một chỗ `"000002"`. Tìm bằng `findstr /s /n "000002" test\src\*.java`.
*Nhớ:* chú thích trong `app.properties` và `StudentCard.java` (dòng ~117) vẫn nhắc định dạng cũ, sửa cho khớp.

**Bài S5. "Giảm số vòng PBKDF2 còn 500."** (08 Bài 4; bảng dòng 9)
*Sửa (nhanh nhất, không đụng code):* `host\app.properties` dòng 26: `card.sim.kdfIter=500`. *Hoặc* đổi mặc định: `StudentCard.java` dòng 115 `KDF_ITER_DEFAULT = (short) 500` (+ chữ `1000` ở `ui\PinPage.java`, `ui\SecurityPage.java`).
*Chạy:* `run-feature-test.cmd`, `run-deep-test.cmd`.
*Sẽ thấy (đã chạy thật, đường đổi mặc định):* **4 dòng đỏ**: `FeatureTest` 3 dòng nhắc "1000" và `DeepTest` 1 dòng "Số vòng PBKDF2 trên thẻ = …". Dòng `OwnerPIN(PIN) = SHA-256('P' ‖ PBKDF2(PIN, salt‖'N', 500))` **vẫn xanh**: bằng chứng độc lập rằng thẻ dùng 500 vòng.

**Bài S6. "Ẩn màn 'Ví & lịch sử' khỏi thu ngân."** (bảng dòng 32 và 31)
*Sửa:* `host\src\sinhvien\host\Permissions.java`: (1) `screens(Role.THU_NGAN)` (dòng 129) bỏ `Screen.WALLET`, còn `Arrays.asList(Screen.CASHIER, Screen.SECURITY)`; (2) cho khớp ma trận, bỏ `Function.VIEW_WALLET` khỏi tập `CASHIER_FUNCTIONS` (dòng 89–90).
*Chạy:* `run-feature-test.cmd`.
*Sẽ thấy (em đã chạy thật trên bản sao 18/12):* **đúng 1 dòng đỏ**: "Số màn hình: quản trị 11, thu ngân 3, giảng viên 2, sinh viên 4". Sửa số 3 thành 2 (cả chữ mô tả) là xanh lại. Mở phần mềm đăng nhập `thungan`: thanh bên còn 2 màn.

**Bài S7. "Tuổi tối thiểu của sinh viên là 16."** (bảng dòng 13)
*Sửa:* `host\src\sinhvien\host\ProfileValidator.java` dòng 37: `MIN_AGE = 14` → `16`.
*Chạy:* `run-feature-test.cmd`.
*Sẽ thấy (đã chạy thật):* **không có dòng đỏ**, vì test cũ dùng ngày sinh năm 2020 (6 tuổi). Đó là điểm cần nói: "test xanh nhưng **chưa chứng minh ranh giới 16**". Thêm 2 dòng test cạnh dòng "tuổi < 14": ngày sinh `01/02/2011` (15 tuổi) bị từ chối, `01/02/2010` (đúng 16 tuổi) được chấp nhận. Em đã chạy trên bản sao: `FeatureTest` 128/128. (Hai ngày sinh này luôn đúng ranh giới vì `FeatureTest` cố định ngày "hôm nay" là 18/12/2026, không lấy giờ máy.)

**Bài S8. "Đổi mã đơn vị KMA thành HVKT."** (bảng dòng 11)
*Sửa:* `host\app.properties` dòng 52: `app.card.unit=HVKT` (2–6 ký tự A–Z hoặc 0–9). Không cài lại applet; thẻ nhận số thẻ tối đa 24 ký tự.
*Chạy:* phần mềm phát hành thẻ mới: ô "Số thẻ kế tiếp" và hộp thoại ghi `HVKT-<ngày>-000001`. Thẻ cũ `KMA-…` vẫn dùng được.
*Chú ý:* `FeatureTest` **không đỏ** vì dùng cấu hình tạm có mặc định KMA; chỉ đỏ nếu bạn đổi `CardNumber.DEFAULT_UNIT`.

**Bài S9. "Thêm vai trò BAO_VE chỉ được điểm danh."** (08 Bài 5; bảng dòng 30)
*Sửa:* `host\Permissions.java` (`Role`, thêm tập `functions`, `screens()`, `matrix()`), `ui\MainView.roleName`, `ui\SecurityPage.permissionCard`, và thêm tài khoản mẫu vào **cả hai** file `schema-sqlite.sql`, `schema-sqlserver.sql` (SHA-256 của muối + mật khẩu).
*Chạy:* `run-feature-test.cmd`, `run-deep-test.cmd`.
*Sẽ thấy (đã chạy thật):* **0 dòng đỏ** nếu làm đủ. Bẫy: `INSERT OR IGNORE` không sửa CSDL **đã có sẵn**, nên máy đã chạy phải `INSERT` tài khoản bằng tay.

**Bài S10. "Thêm trường 'Dân tộc' lên thẻ."** (08 Bài 6; bảng dòng 27)
*Sửa (6 nơi, thứ tự):* `ProfileTlv` (tag mới `DAN_TOC = 0x09`) → `CardIssuer.INFO_TAGS` → `ProfileValidator` (dòng `text(r, raw, ProfileTlv.DAN_TOC, "Dân tộc", 30)`) → `CardRepository.upsertStudent`/`findStudent` (đếm lại dấu `?`: 14 → 15) → hai file schema (cột `dan_toc`, và khối `ALTER` / `DatabaseBootstrap.upgradeSqlite`) → ba trang giao diện.
*Chạy:* `run-feature-test.cmd`, `run-batch-test.cmd`.
*Sẽ thấy (đã chạy thật):* 0 dòng đỏ. **Bẫy lớn:** quên `upgradeSqlite` thì CSDL SQLite **cũ** hỏng âm thầm, và **không test nào bắt**. Nhớ kiểm: tổng độ dài INFO còn vừa 480 byte không.

## Cách luyện 45 câu

1. Cả nhóm in danh sách 45 câu; mỗi người **bốc thăm 9 câu** và đọc to không nhìn.
2. Đổi vai: một người hỏi **sai thứ tự**, chen **câu hỏi nối** ("vậy nếu…").
3. Đo giờ: mỗi câu ≤ 30 giây. Dài quá thì cắt, không kể lại.
4. Mỗi tuần có **một người đóng vai cô** ra bài sửa ngoài danh sách (ví dụ "đổi trần nạp mỗi lần còn 2000": `app.topup.max=2000`, dòng 58 của `host\app.properties`).
5. Câu nào bạn trả lời lắp bắp hai lần, mở file ở dòng "chứng minh bằng" và **đọc code đúng chỗ đó**.

## Bẫy khi demo / khi bị hỏi

| Bẫy | Cách xử |
|---|---|
| Nói "PIN băm SHA-256" vì thấy dòng chữ trên màn đăng nhập | Dòng đó là chữ cũ chưa sửa (`ui\LoginDialog.java`). Nói: PBKDF2-HMAC-SHA256 có salt và số vòng |
| Nói "đã chạy trên thẻ thật" | Chưa. Nói đúng: jCardSim và CAP/verifier |
| Nói "thẻ kiểm luật PIN" | Thẻ chỉ kiểm độ dài 4–16 (F-12). Luật nằm ở `PinPolicy` |
| Nói "khóa công khai lấy từ thẻ" khi xác thực | Lấy từ **CSDL**; lấy từ thẻ thì thẻ giả tự khai khóa của nó |
| Nhầm `6983` với `6400` | `6983` = bí mật (PIN/PUK) bị khóa; `6400` = **cả thẻ** bị khóa (LOCKED) |
| Nhầm 3 và 5 | PIN sinh viên **3** (`PIN_TRY_LIMIT`), PUK sinh viên **5**, PIN quản trị **5**, PUK quản trị **không đếm** |
| Nói "đổi PIN thì mã lại ảnh" | Không: chỉ bọc lại DEK (16 byte) |
| Nói "RK nằm trong thẻ" | Sai: thẻ chỉ giữ `H('E'‖RK)` và `dekByEsc`; RK tính lại từ `escrow.key` |
| Bị bảo sửa code lúc đồng hồ chạy | Nói bước sửa **trước**, sửa nhỏ nhất, chạy `run-feature-test.cmd` (chạy vài giây), không đụng applet nếu tránh được (phải cài lại) |
| Sửa xong test đỏ và hoảng | Test ghi cứng luật cũ là chuyện thường: đọc **tên dòng đỏ**, giải thích, rồi sửa test |

## Tự kiểm tra

1. Nêu ba bản bọc DEK trên thẻ và mỗi bản mở bằng gì. *(`dekByPin` bằng KEK từ PIN, `dekByPuk` bằng KEK từ PUK, `dekByEsc` bằng RK 16 byte từ máy trường.)*
2. Vì sao thẻ kiểm `H('E'‖RK)` **trước** khi mở DEK? *(Khóa sai mà vẫn giải mã ra DEK rác; ghi đè `dekByPin` bằng rác là mất dữ liệu vĩnh viễn. Thẻ trả `6984` và không đổi gì.)*
3. PBKDF2 trong hệ thống: salt gồm những gì, số vòng mặc định và trần? *(`salt_thẻ` 16 byte ‖ 1 byte vai trò; 1000 vòng, trần 10000.)*
4. Đổi hằng số nào để PIN khóa sau 5 lần, và vì sao nhiều test đỏ? *(`PIN_TRY_LIMIT` dòng 74; test ghi cứng "3" nên là đặc tả luật cũ.)*
5. Khác nhau giữa `6983`, `6400`, `6986`, `6982`. *(Bí mật bị khóa; cả thẻ LOCKED; phải đổi PIN lần đầu; chưa xác thực.)*
6. Vì sao ảnh trong CSDL lớn hơn JPEG gốc 32 byte? *(Nhãn `SBC1` 4 + IV GCM 12 + thẻ xác thực 16.)*
