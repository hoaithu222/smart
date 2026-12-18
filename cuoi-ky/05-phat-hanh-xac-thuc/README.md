# 05 – Phát hành thẻ và xác thực thẻ thật

> Tính năng này trả lời các yêu cầu **R4**, **R7**, **R8** của cô (ghi chú tay và buổi học 16/12/2026), và đặc biệt câu cô hỏi trên lớp: *"Khi khởi tạo thẻ thì cái gì giữ lại, cái gì gửi đi? Khi ký thì cơ chế thế nào? Kiểm tra cái gì?"*
> Đọc xong thư mục này bạn phải: (1) kể được 11 bước phát hành một thẻ và lệnh APDU của từng bước, (2) chỉ ra thứ nào **ở lại trong thẻ**, thứ nào **đi ra máy**, thứ nào **đi xuống thẻ**, (3) giải thích `KMA-yyyyMMdd-NNNNNN` và vì sao số thẻ khác mã sinh viên, (4) vẽ được cơ chế challenge–response của `AUTH_CARD`, (5) nói được chuyện gì xảy ra khi rút thẻ giữa chừng, (6) sửa được code khi cô bắt đổi RSA, đổi định dạng số thẻ, thêm trường vào chữ ký.

Mục lục: [0. Tóm tắt](#0-tóm-tắt-1-phút) · [1. Cô yêu cầu gì](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. 11 bước](#2-toàn-cảnh-11-bước-phát-hành-một-thẻ) · [3. Giữ lại / gửi đi](#3-câu-hỏi-của-cô-cái-gì-giữ-lại-cái-gì-gửi-đi) · [4. Số thẻ](#4-số-thẻ-kma-yyyymmdd-nnnnnn-r7) · [5. RSA trên thẻ](#5-cặp-khóa-rsa-sinh-trong-thẻ) · [6. Challenge–response](#6-xác-thực-thẻ-thật-challengeresponse-r8) · [7. Cắm thẻ vào](#7-cắm-thẻ-vào-phần-mềm-phân-loại-tình-trạng) · [8. Biên nhận ký](#8-biên-nhận-có-chữ-ký-và-bộ-đếm-tóm-tắt) · [9. Nhiều thẻ](#9-cấp-nhiều-thẻ-r8-demo-nhiều-thẻ) · [10. Lỗi giữa chừng](#10-lỗi-giữa-chừng-và-tính-nguyên-tử) · [11. Chạy thật](#11-chạy-thật-vết-apdu-của-một-lần-phát-hành) · [12. Cô bắt sửa](#12-cô-bắt-sửa-code-ngay-tại-chỗ) · [13. Demo](#13-kịch-bản-demo-5-phút) · [14. Cô hỏi](#14-câu-hỏi-cô-hay-hỏi--trả-lời-mẫu) · [15. Tự kiểm tra](#15-tự-kiểm-tra) · [16. Bẫy](#16-bẫy-khi-demo--khi-bị-hỏi) · [17. Bản đồ code](#17-bản-đồ-code-và-cách-chạy-test)

---

## 0. Tóm tắt 1 phút

- Phát hành một thẻ = **11 bước**: kiểm hồ sơ → xem thẻ có trắng không → nhập PIN quản trị → (lưu hồ sơ) → xin số thẻ và khóa khôi phục → `INIT_CARD` → lấy khóa công khai → mở phiên → ghi hồ sơ/ảnh đã mã hóa → **ghi sổ CSDL** → `AUTH_CARD` kiểm lại bằng chữ ký RSA.
- **Khóa RSA bí mật sinh ra trong thẻ và không bao giờ rời thẻ** (thẻ không có lệnh nào đọc nó ra). Chỉ **khóa công khai** (n, e) đi ra, nằm trong bảng `the` của CSDL, kèm vân tay SHA-256.
- Xác thực thẻ thật: phần mềm gửi **16 byte ngẫu nhiên mới** (challenge); thẻ ký `'A' ‖ độ dài mã ‖ mã SV ‖ challenge`; phần mềm kiểm chữ ký bằng khóa công khai **lấy từ CSDL, không lấy từ thẻ đang cắm**.
- **Số thẻ** `KMA-20261218-000001` = đơn vị – ngày cấp – số thứ tự trong ngày; khác mã sinh viên `CT070254`; CSDL có chỉ mục **UNIQUE** nên không thể trùng.
- Thứ tự an toàn: `state = ACTIVE` ghi **cuối cùng** trên thẻ, CSDL ghi **cuối cùng** ở phía máy. Hỏng giữa chừng thì phần mềm biết thẻ có bị "đụng" hay không (`cardTouched`) và bắt bỏ thẻ dở.
- Nhiều thẻ: màn **Cấp hàng loạt** dùng một hàng đợi (`IssueQueue`): mỗi sinh viên một thẻ trắng, mỗi thẻ **một cặp khóa RSA, một số thẻ, một khóa khôi phục riêng**.

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu | Mình làm | Ở đâu |
|---|---|---|
| **R4**: lưu dữ liệu vào thẻ **và** vào DB giống CCCD (thẻ giữ thông tin chung, DB giữ thêm thông tin khác + **public key** + metadata) | Thẻ giữ INFO/CONTACT/ảnh (mã hóa). DB giữ thêm CCCD, thường trú, **n và e (hex)**, vân tay SHA-256 của n, số thẻ, nonce khóa khôi phục, số vòng KDF, chế độ PIN, người phát hành, trạng thái thẻ | `CardRepository.saveIssuedCard`, bảng `the` |
| **R7**: mã thẻ theo quy tắc **đơn vị – ngày cấp – số thứ tự** | `KMA-yyyyMMdd-NNNNNN`, thẻ lưu thật, CSDL `UNIQUE` | `CardNumber.java`, `CardRepository.nextCardNo` |
| **R8**: xác thực RSA challenge–response; demo **nhiều thẻ** | `AUTH_CARD` + `CardClient.authenticate`; màn **Cấp hàng loạt**, ở giả lập phần mềm tự lấy thẻ trắng mới giữa hai sinh viên | `CardClient`, `CardCrypto`, `BatchIssuePage`, `IssueQueue` |
| Câu hỏi trên lớp: **giữ lại / gửi đi / ký / kiểm tra** | Mục 3 (bảng giữ lại/gửi đi), mục 6 (cơ chế ký), mục 7 (kiểm tra khi cắm thẻ) | Hình 2, 4, 5 |
| (Kiểm chứng được) | `BatchLockTest`: **97/97** đạt (chạy lại 18/12/2026). `FeatureTest`: **126/126** đạt (xem lưu ý chạy test ở mục 17) | `code/test/src/` |

---

## 2. Toàn cảnh 11 bước phát hành một thẻ

**Kể bằng chuyện đời thường.** Giống làm thẻ căn cước: cán bộ nhập hồ sơ vào máy, chip **tự đẻ ra con dấu riêng** của nó (khóa RSA), cán bộ chỉ chép lại **mẫu dấu** (khóa công khai) vào sổ của cơ quan. Con dấu thật nằm lại trong chip. Sau này ai nghi ngờ tấm thẻ thì đem ra "đóng thử một dấu lên tờ giấy lạ" rồi so với mẫu dấu trong sổ.

![Hình 1. Toàn cảnh phát hành: 11 bước, 5 làn](hinh/h01-toan-canh-phat-hanh.svg)

Bảng lệnh APDU của từng bước (CLA luôn `B0`; dữ liệu mẫu là sinh viên `CT070254`, PIN `111111`, PIN quản trị `87654321`):

| # | Việc | Lệnh | P1 P2 | Dữ liệu gửi đi (Lc) | Thẻ / máy kiểm gì |
|---|---|---|---|---|---|
| 1 | Nhập hồ sơ, chọn ảnh | (không có APDU) | | | `ProfileValidator`, `PhotoCheck`, `CardIssuer.validate`: báo **mọi** lỗi một lượt |
| 2 | Xem thẻ có trắng không | `GET_STATUS` **10** | 00 00 | không có | `state` phải bằng 0 (BLANK), khác thì dừng, chưa ghi gì |
| 3 | Nhập PIN quản trị | `VERIFY_ADMIN` **20** | 00 00 | PIN quản trị, ví dụ `87654321` (Lc = 8) | Sai: thẻ trả `63Cx`; thẻ cho sai **5 lần** |
| 4 | Lưu hồ sơ (chỉ màn "Phát hành" lẻ) | SQL `upsertStudent` | | hồ sơ + CCCD + ảnh (AES-GCM) | Cấp hàng loạt **không** ghi đè `sinh_vien` |
| 5 | Xin số thẻ + khóa khôi phục | SQL đọc `MAX(so_the)`, `SchoolKey` | | | Số thẻ mới chỉ là **đề xuất**; RK = HMAC(K_trường, `"ESC1\|"+số thẻ+"\|"+nonce`) cắt 16 byte |
| 6 | Khởi tạo thẻ | `INIT_CARD` **30** | **01** 00 | `[Lid][mã SV][Lpin][PIN][Lpuk][PUK]` + `[Lno][số thẻ]` + `[16][RK]` (Lc = 62 ở ví dụ) | Thẻ phải BLANK, đã `VERIFY_ADMIN`; kiểm hết dữ liệu **rồi mới ghi**; sinh DEK, bọc DEK, sinh RSA; `state = ACTIVE` **ghi cuối** |
| 7 | Lấy khóa công khai | `GET_PUBKEY` **31** | 00 00 | không có | Trả `[Lmod 2 byte][n][Lexp 2 byte][e]` |
| 8 | Mở phiên | `VERIFY_PIN` **21** | 00 00 | PIN ban đầu (Lc = 6) | Cổng "chưa đổi PIN" (`6986`) mở vì đã `VERIFY_ADMIN` |
| 9 | Ghi hồ sơ + ảnh | `WRITE_OBJ` **40** (nhiều lần) | P1 = đối tượng (01 INFO, 02 CONTACT, 03 PHOTO), P2 = số khối | bản rõ đã đệm, bội 16, mỗi khối ≤ 240 byte | Thẻ mã hóa AES-128-CBC bằng DEK rồi mới cất vào EEPROM |
| 10 | **Ghi sổ CSDL** | SQL `saveIssuedCard` | | n, e, số thẻ, nonce, kdf_iter, chế độ PIN, người phát hành | Một **giao dịch SQL**: thẻ cũ → REVOKED, thêm dòng ACTIVE mới |
| 11 | Kiểm lại bằng chữ ký | `AUTH_CARD` **32** | 00 00 | challenge 16 byte (Lc = 16) | Thẻ trả chữ ký 128 byte; máy kiểm bằng (n, e) |

Hai điểm dễ nhầm (đã đối chiếu với code):

1. **Hai đường phát hành, hai thứ tự khác nhau ở cuối.** Đường **hàng loạt** (`CardIssuer.issue`) làm `AUTH_CARD` (bước 11) **trước** khi ghi sổ (bước 10), dùng khóa vừa đọc từ thẻ. Đường **màn "Phát hành" lẻ** (`IssueCardPage.issueOnCard`) ghi hồ sơ `sinh_vien` **trước khi đụng thẻ**, ghi sổ xong mới `AUTH_CARD`, và lúc đó khóa lấy **lại từ CSDL** (`ctx.session.refresh()`). Cả hai đều kết thúc bằng "Thẻ thật"; hình 1 vẽ thứ tự của đường hàng loạt.
2. `GET_PUBKEY` thực ra được gửi **hai lần** trong `CardIssuer.issue`: một lần nằm trong `CardClient.initCard()` (để kiểm tra), một lần ở `publicKeyParts()`. Không sai, chỉ thừa một lệnh.

---

## 3. Câu hỏi của cô: cái gì giữ lại, cái gì gửi đi?

![Hình 2. Giữ lại và gửi đi](hinh/h02-giu-lai-gui-di.svg)

Mỗi thứ ở bốn nơi: **thẻ**, **RAM của phần mềm**, **CSDL**, **khóa trường** (`escrow.key`). Bảng này là câu trả lời đầy đủ:

| Thứ | Sinh ở đâu | Cất lâu dài ở đâu | Có rời khỏi thẻ không? | Đi đâu |
|---|---|---|---|---|
| **Khóa RSA bí mật** | Trong thẻ (`rsaPair.genKeyPair()` ở `INIT_CARD`) | EEPROM của thẻ | **Không bao giờ**: không có lệnh đọc | Không đi đâu. Chỉ dùng để ký |
| **Khóa RSA công khai** (n, e) | Cùng cặp, trong thẻ | Thẻ giữ, **bản chép ở CSDL** (`the.rsa_modulus`, `the.rsa_exponent`) | Có, qua `GET_PUBKEY` | Thẻ → máy → CSDL, kèm vân tay `van_tay_khoa` |
| **DEK** (16 byte) | Trong thẻ (`rng`) ở `INIT_CARD` | Chỉ dạng **đã bọc**: `dekByPin`, `dekByPuk`, `dekByEsc` | Không | Xóa khỏi RAM thẻ cuối lệnh |
| **salt_thẻ** (16 byte) | Trong thẻ, lúc **cài applet** (không phải lúc cấp) | EEPROM thẻ | Không (không có lệnh trả salt) | Dùng trong PBKDF2 |
| **PIN** | Phần mềm (`111111` mặc định hoặc ngẫu nhiên) | **Không lưu ở đâu**: thẻ chỉ giữ giá trị đối chiếu + `dekByPin` | Đi **xuống** thẻ một lần | Máy → thẻ (`INIT_CARD`); hàng loạt thì in ở phiếu bàn giao |
| **PUK** | Phần mềm (số ngẫu nhiên, chữ số đầu khác 0) | Như PIN | Đi xuống thẻ một lần | Máy → thẻ; in ở phiếu bàn giao |
| **Khóa khôi phục RK** (16 byte) | Phần mềm tính từ K_trường + số thẻ + nonce | **Không lưu**; thẻ chỉ giữ `dekByEsc` và `H('E'‖RK)` | Đi xuống thẻ một lần | Máy → thẻ. CSDL chỉ lưu **nonce** (không bí mật) để tính lại |
| **K_trường** | Tạo một lần | File `escrow.key` | Không bao giờ ra khỏi máy trường | Không gửi đi |
| **Số thẻ** | Phần mềm đề xuất (`nextCardNo`) | Thẻ (`GET_STATUS` đọc được) **và** `the.so_the` | Đi xuống thẻ, thẻ trả lại khi `GET_STATUS` | Máy → thẻ, máy → CSDL |
| **Mã sinh viên** | Nhập vào | Thẻ (`cardId`) và `sinh_vien.ma_sv` | Hai chiều | |
| **INFO, CONTACT, ảnh** | Nhập vào | Thẻ (mã hóa AES-CBC); CSDL (ảnh AES-GCM) | Xuống thẻ; đọc ra cần PIN | |
| **CCCD, địa chỉ thường trú** | Nhập vào | **Chỉ CSDL** (`so_cccd`, `dia_chi_thuong_tru`) | Không bao giờ xuống thẻ | |
| **challenge** | Phần mềm, mỗi lần xác thực | Không lưu | Đi xuống thẻ | |
| **Chữ ký σ** | Thẻ | Không lưu (biên nhận thì lưu vào `giao_dich`) | Đi ra | Thẻ → máy, kiểm xong bỏ |

Cách nhớ: **bí mật sinh ở đâu thì ở lại đó** (khóa bí mật RSA, DEK, salt ở lại thẻ; K_trường ở lại máy trường). Thứ **chung** để hai bên đối chiếu thì được chép ra (khóa công khai, số thẻ, mã SV). PIN/PUK/RK là bí mật do máy sinh nên chỉ **đi xuống một chiều**, thẻ biến chúng thành giá trị băm hoặc khóa bọc rồi bỏ bản gốc.

> Nhật ký APDU (`log.apdu=true`) **che** dữ liệu của lệnh 20, 21, 22, 23, 24, 25, 30, 51, 52 (`LoggingChannel.mask`), nên PIN, PUK, RK không lọt vào log.

Chi tiết DEK, KEK, PBKDF2 và escrow: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md). Vì sao CCCD chỉ nằm trong CSDL: [../02-du-lieu-the-va-csdl/README.md](../02-du-lieu-the-va-csdl/README.md).

---

## 4. Số thẻ `KMA-yyyyMMdd-NNNNNN` (R7)

![Hình 3. Giải phẫu số thẻ](hinh/h03-giai-phau-so-the.svg)

**Ví dụ:** `KMA-20261218-000001` là thẻ thứ 1 phát hành ngày 18/12/2026 của đơn vị KMA.

| Phần | Ví dụ | Ý nghĩa | Quy tắc trong code |
|---|---|---|---|
| Đơn vị | `KMA` | Nơi phát hành | 2–6 ký tự `A-Z0-9` (cấu hình `app.card.unit`, tự viết hoa) |
| Ngày cấp | `20261218` | Năm tháng ngày | Phải là ngày có thật (`CardNumber.isValid` còn parse ngày) |
| Số thứ tự | `000001` | Thứ tự **trong ngày** | 6 chữ số, từ `000001` đến `999999`; `000000` bị loại |

Biểu thức kiểm: `^([A-Z0-9]{2,6})-(\d{8})-(\d{6})$` (`CardNumber.FORMAT`). Bốn hàm cần nhớ: `format()` (ghép, ném `IllegalArgumentException` nếu đơn vị/số sai), `isValid()`, `dayPrefix()` (ra `KMA-20261218-`), và `unitOf/dateOf/seqOf` (tách ngược).

### 4.1. Số thẻ khác mã sinh viên ở chỗ nào

| | Mã sinh viên | Số thẻ |
|---|---|---|
| Ví dụ | `CT070254` | `KMA-20261218-000001` |
| Là của | **Con người** (không đổi suốt khóa học) | **Tấm thẻ vật lý** (đổi mỗi lần cấp thẻ mới) |
| Khi cấp lại thẻ | **Giữ nguyên** | **Mới**: số kế tiếp trong ngày; số cũ nằm lại ở dòng REVOKED |
| Duy nhất ở | `sinh_vien.ma_sv` | `the.so_the` (chỉ mục `UNIQUE uq_the_so_the`) |

Nhờ vậy sổ giao dịch nói được "thẻ **nào**" chứ không chỉ "người nào": một sinh viên có thể có nhiều dòng thẻ (một ACTIVE, các thẻ cũ REVOKED) mà số thẻ không bao giờ trùng.

### 4.2. Số thẻ được cấp thế nào, và vì sao đánh số theo ngày

`CardRepository.nextCardNo(unit, ngày)` chạy `SELECT MAX(so_the) FROM the WHERE so_the LIKE 'KMA-20261218-%'`, lấy 6 số cuối cộng 1. Ba điểm hay bị hỏi:

- **Vì sao theo ngày?** Số thứ tự ngắn (6 chữ số), tự có ý nghĩa "thẻ thứ mấy trong ngày", và dễ tra sổ theo ngày phát hành. Hết ngày thì quay về `000001`.
- **Đếm cả thẻ REVOKED:** `MAX` chạy trên mọi dòng, nên số của thẻ đã thu hồi **không bao giờ được dùng lại**. (Tìm lớn nhất bằng so sánh chữ cái vẫn đúng vì số thứ tự đệm số 0 đủ 6 chữ.)
- **Chỉ là đề xuất.** Chỗ chặn trùng **thật sự** là chỉ mục UNIQUE lúc ghi sổ. Test `FeatureTest.cardNumber()` kiểm cả hai: sang ngày khác số thứ tự về `000001`, và ghi trùng số thẻ thì CSDL từ chối.

### 4.3. Giới hạn đã biết (nói thẳng, cô thích nghe)

| Giới hạn | Hệ quả | Hướng cải thiện |
|---|---|---|
| Xin số **trước** khi ghi thẻ, chưa giữ chỗ | Hai máy cấp thẻ cùng lúc trên **một CSDL** có thể cùng đề xuất `-000005`; máy ghi sổ sau bị UNIQUE từ chối, báo `Problem.DATABASE`, **thẻ đã mang số đó** nên phải bỏ | Chèn dòng "giữ chỗ" trước, hoặc bảng đếm có khóa |
| Tối đa 999 999 thẻ/ngày | `format()` ném lỗi | Nới số chữ số (sửa cả applet, xem mục 12) |
| Applet giới hạn số thẻ 4–24 byte (`CARD_NO_MAX = 24`) | Định dạng hiện tại dài **19** ký tự, còn dư chỗ | Đổi định dạng dài hơn 24 thì sửa applet và cài lại CAP |
| Nhiều thẻ trong ngày | Bình thường: `-000001`, `-000002`… | |

### 4.4. Cấp lại thẻ (mã SV giữ nguyên, số thẻ mới)

Chạy thật: sinh viên `CT070254` có thẻ `-000001`; sinh viên khác nhận `-000002`; cấp lại cho `CT070254` ra **`-000003` (ACTIVE)** còn `-000001` thành **REVOKED**. Phần mềm yêu cầu quản trị **đồng ý cấp lại** rõ ràng (`reissueApproved`), không thì `Problem.NEEDS_REISSUE`.

---

## 5. Cặp khóa RSA sinh trong thẻ

| Chuyện | Thực tế trong code |
|---|---|
| Độ dài | **RSA-1024** (`KeyBuilder.LENGTH_RSA_1024`), dạng CRT, nếu thẻ không hỗ trợ CRT thì rơi về `KeyPair.ALG_RSA` |
| Sinh ở đâu, lúc nào | `rsaPair.genKeyPair()` trong `initCard`, **chạy trên chip** |
| Có lệnh đọc khóa bí mật không? | **Không**. Bảng lệnh chỉ có `GET_PUBKEY` (31) trả khóa công khai |
| Khóa công khai trả về | `[Lmod 2 byte][n][Lexp 2 byte][e]`; `e = 01 00 01` (65537) |
| CSDL lưu | `rsa_modulus` (hex, cột `VARCHAR(600)`), `rsa_exponent` (hex), `van_tay_khoa` |
| Vân tay | SHA-256 của n (bỏ byte `00` đứng đầu nếu có), viết hex thường. Dùng để so nhanh, không bí mật |
| Mỗi thẻ một cặp riêng | Có: hai thẻ cấp liền nhau có vân tay khác nhau (`130df55f677d48f8…` và `60733f741aa3924a…` trong lần chạy thử) |

Một chi tiết do **bộ giả lập**: jCardSim trả modulus 129 byte (có `00` đứng đầu), chip thật trả 128 byte. `keyFingerprint` bỏ byte `00` đầu nên cùng một khóa luôn ra cùng vân tay, và chữ ký vẫn dài 128 byte.

Vì sao **1024 bit**? Là mức mà applet Java Card 2.2.2 của nhóm dùng (`SHA-1` + `PKCS#1`); ghép với giới hạn khung APDU 256 byte (xem mục 12.1, đã thử 2048 bit và gặp lỗi). Với đồ án học tập chấp nhận được; **thực tế** nên dùng ≥ 2048 bit, đó là hướng nâng cấp nên nói chủ động.

---

## 6. Xác thực thẻ thật: challenge–response (R8)

![Hình 4. Challenge–response 6 bước](hinh/h04-challenge-response.svg)

**Kể bằng chuyện đời thường.** Muốn biết một người có thật là chủ con dấu không, bạn **đưa một tờ giấy mới tinh** và bảo "đóng dấu lên đây". Kẻ giả mạo có tờ giấy cũ đã đóng dấu cũng vô ích, vì tờ giấy hôm nay khác. Bạn so dấu với **mẫu dấu trong sổ của bạn**, không tin cái mẫu dấu mà chính người đó đưa.

| Bước | Ai làm | Việc | Code |
|---|---|---|---|
| 1 | Thẻ → máy | `GET_STATUS` cho biết **mã SV tự xưng** (chưa tin) | `CardClient.status` |
| 2 | Máy → CSDL | Lấy khóa công khai của dòng **ACTIVE** của mã SV đó | `CardRepository.activePublicKey` |
| 3 | Máy | Sinh **challenge 16 byte ngẫu nhiên**, mới mỗi lần | `CardClient.authenticate` |
| 4 | Máy → thẻ | `AUTH_CARD` (`B0 32 00 00 10 <challenge>`) | `StudentCard.authCard` |
| 5 | Thẻ | Ký bằng khóa **bí mật**: σ = `SHA1withRSA('A' ‖ Lid ‖ mã SV ‖ challenge)`, trả 128 byte | applet |
| 6 | Máy | Dựng lại **đúng thông điệp đó** bằng mã SV lấy từ CSDL, `verify((n, e), thông điệp, σ)` | `CardCrypto.verify` |

Thông điệp ký (ví dụ 26 byte): `41 | 08 | 43 54 30 37 30 32 35 34 | <16 byte challenge>`, tức `'A'`, độ dài mã (8), chữ `CT070254`, challenge. `CardCrypto.authMessage` (máy) và `authCard` (thẻ) phải dựng **giống nhau từng byte**, lệch một byte là chữ ký sai.

### 6.1. Vì sao an toàn

| Mối đe dọa | Vì sao hết tác dụng |
|---|---|
| **Phát lại** (ghi lại chữ ký cũ rồi gửi lại) | Challenge **mới mỗi lần**, chữ ký cũ không khớp challenge mới |
| **Thẻ giả** (chép hồ sơ, tự làm thẻ) | Không có khóa bí mật nên không ký ra σ khớp (n, e) trong CSDL |
| **Thẻ giả tự đưa "khóa công khai" của nó** | Máy **không tin** khóa trên thẻ đang cắm, chỉ tin khóa trong CSDL |
| **Lấy chữ ký xác thực rồi nộp như biên nhận** | Thông điệp xác thực mở đầu bằng `0x41`, biên nhận mở đầu bằng loại `0x01/0x02/0x03` nên **tách miền**; thêm nữa `recordReceipt` loại `BAD_TYPE` (đã sửa lỗi F-10) |

### 6.2. Những câu hỏi chi tiết

- **Vì sao 16 byte?** Đủ ngẫu nhiên để không đoán/trùng, đủ ngắn cho khung APDU. Thẻ chấp nhận challenge **8–64 byte** (ngoài khoảng đó trả `6700`). *Lưu ý nhỏ:* `CardClient.authenticate` luôn dùng **16 byte cố định**; khóa cấu hình `card.challenge.bytes` chỉ ảnh hưởng màn **Bảo mật thẻ** (`SecurityPage`), không ảnh hưởng đường xác thực thật.
- **Vì sao `SHA1withRSA` + PKCS#1?** Đó là thuật toán applet có sẵn trên Java Card 2.2.2 (`Signature.ALG_RSA_SHA_PKCS1`). SHA-1 không còn lý tưởng; thay bằng SHA-256 là hướng nâng cấp (mục 12.2).
- **Khóa lấy từ CSDL hay từ thẻ?** **Từ CSDL.** Khóa thẻ đang cắm chỉ dùng ở bước phát hành (vừa sinh xong). Xác thực về sau luôn tin CSDL.
- **Chậm không?** Trên **bộ giả lập jCardSim** (PC, **không phải chip thật**): `AUTH_CARD` lần đầu ≈ 4,9 ms, trung bình ≈ 0,33 ms trên 20 lần; `INIT_CARD` (gồm sinh RSA) ≈ 49,6 ms trong một lần đo. **Chưa đo trên thẻ thật** nên đừng khẳng định con số cho chip.

---

## 7. Cắm thẻ vào: phần mềm phân loại tình trạng

Mỗi lần cắm thẻ, `CardSession.refresh()` chạy chuỗi **chặn tuần tự** (hình 5): chọn applet → `GET_STATUS` → tìm khóa trong CSDL → `AUTH_CARD`. Kết quả do `CardCheck.classify` quyết định; câu chữ cảnh báo do `CardNotice` sinh.

![Hình 5. Cây quyết định tình trạng khi cắm thẻ](hinh/h05-tinh-trang-khi-cam-the.svg)

| Tình trạng (`CardCheck.State`) | Khi nào | Báo gì (tiêu đề) | Màu | Hành động đúng |
|---|---|---|---|---|
| **BLANK** | `state = 0` | Không cảnh báo | xám | Chờ phát hành |
| **OK** | ACTIVE, ký đúng, còn lượt PIN | Không cảnh báo | xanh | Dùng bình thường |
| **LOCKED_ON_CARD** | Thẻ trả `6400` ở SELECT, hoặc `state = 2` | THẺ BỊ KHÓA | đỏ | Quản trị: Sinh viên & thẻ → **Mở khóa thẻ đang cắm** (cần PIN quản trị); không thì cấp thẻ mới |
| **LOCKED_IN_DB** | Khóa khớp dòng `LOCKED` trong CSDL | THẺ BỊ KHÓA – ĐÃ BÁO MẤT | đỏ | Tìm lại được: **Mở khóa trong CSDL**; mất thật: cấp thẻ mới |
| **REVOKED** | Khóa khớp dòng `REVOKED` | THẺ ĐÃ BỊ THU HỒI | đỏ | Dùng thẻ mới, nộp lại thẻ cũ |
| **NOT_GENUINE** | Mã SV **có** dòng trong CSDL nhưng khóa trên thẻ **không khớp dòng nào** | THẺ KHÔNG HỢP LỆ | đỏ | Không giao dịch. Thẻ giả hoặc thẻ cấp dở: cài lại applet rồi cấp lại |
| **NOT_REGISTERED** | CSDL **không có dòng nào** của mã SV | THẺ CHƯA ĐĂNG KÝ | đỏ | Thẻ phát hành ngoài hệ thống, hoặc cấp thẻ bị dừng giữa chừng |
| **PIN_BLOCKED** | Ký đúng nhưng `pinTries == 0` | MÃ PIN BỊ KHÓA | **vàng** | Mở màn Mã PIN, nhập **PUK** (còn n lần); quên PUK thì phòng Đào tạo |

Điểm tinh tế cần nhớ: **bước "so khóa" (`matchByKey`) vẫn chạy khi chữ ký ACTIVE không khớp**. Nó so (n, e) của thẻ với **mọi dòng** của mã SV rồi `AUTH_CARD` lại bằng khóa dòng đó. Nhờ vậy phần mềm phân biệt được "thẻ cũ đã thu hồi" với "thẻ giả": thẻ cũ vẫn ký đúng bằng khóa **của dòng REVOKED**; thẻ giả không khớp dòng nào. Mọi tình trạng đỏ đều dải **ĐỎ dưới header** và **chặn** đọc thông tin, nạp tiền, thanh toán, điểm danh.

---

## 8. Biên nhận có chữ ký và bộ đếm (tóm tắt)

Cùng khóa RSA này còn ký **biên nhận** cho `TOPUP` (nạp), `PAY` (trả), `CHECK_IN` (điểm danh). Thông điệp: `[loại][Lid][mã SV][giá trị 2][số dư 2][bộ đếm 2][thời gian 4][nonce 8]`; thẻ trả `[số dư 2][bộ đếm 2][σ]`. Phần mềm ghi vào `giao_dich` qua `CardRepository.recordReceipt`:

| Kết quả (`RecordResult`) | Khi nào |
|---|---|
| `UNKNOWN_CARD` | Mã SV không có dòng thẻ ACTIVE |
| `BAD_TYPE` | Loại không thuộc `{1, 2, 3}` (chặn việc dùng chữ ký xác thực làm biên nhận) |
| `BAD_SIGNATURE` | Chữ ký không khớp khóa của thẻ ACTIVE (ví dụ ký bằng khóa thẻ đã thu hồi) |
| `REPLAY` | Bộ đếm ≤ `bo_dem_cuoi` **của đúng dòng thẻ đó** (bộ đếm là của từng thẻ, thẻ mới chạy lại từ 0) |
| `OK` | Ghi `giao_dich` + cập nhật `bo_dem_cuoi` trong cùng một giao dịch |

Hai điểm yếu đã thừa nhận (có trong `DeepTest`): **F-08** biên nhận thật nhưng đến muộn bị coi là REPLAY; **F-09** bộ đếm 16 bit quay vòng ở 65535. Các ca này được kiểm trong `SimTest`, `LedgerTest`, `DeepTest`.

---

## 9. Cấp nhiều thẻ (R8: demo nhiều thẻ)

![Hình 6. Cấp hàng loạt](hinh/h06-cap-hang-loat.svg)

**Ý tưởng:** đầu đọc mỗi lúc chỉ có **một thẻ**, và chỉ **thẻ trắng** mới cấp được. Vì vậy mỗi sinh viên đi qua vòng: *chờ thẻ trắng → đang cấp → chờ rút thẻ → người kế*. Lớp `IssueQueue` **chỉ giữ trạng thái** (không gửi APDU, không có giao diện) nên kiểm thử được hết mọi nhánh.

### 9.1. Luồng từng bước (màn "Cấp hàng loạt")

1. Chọn sinh viên (nút **Chọn chưa có thẻ** tích sẵn những người chưa có thẻ). Hồ sơ sai định dạng bị **loại ngay** (`markInvalid`), không tốn thẻ trắng.
2. Chọn cách nhận PIN/PUK: hiện trên màn hình, hoặc **ghi phiếu bàn giao ra file CSV**. Phiếu có các cột Mã sinh viên, Họ và tên, Lớp, PIN ban đầu, Mã PUK, Thời gian cấp, Số thẻ, Bắt đổi PIN lần đầu, và dòng cảnh báo "TÀI LIỆU MẬT…".
3. Nhập PIN quản trị **một lần**; phần mềm giữ trong RAM cho tới hết hàng đợi (`adminPin = null` khi xong).
4. Cắm thẻ trắng, bấm cấp. `BatchIssuePage.work()` nạp hồ sơ, kiểm lại, **ngắt rồi kết nối lại** đầu đọc, chọn PIN (chế độ "tự đặt" bị đổi thành **ngẫu nhiên** vì không có sinh viên đứng cạnh), sinh PUK ngẫu nhiên (`CardIssuer.randomCode`, chữ số đầu khác 0 để Excel không làm rụng số), rồi gọi `CardIssuer.issue`.
5. Thành công: ghi phiếu bàn giao, ngắt/kết nối lại và kiểm `isGenuine` ("Thẻ thật"). Trạng thái chuyển **chờ rút thẻ**.
6. Bấm **"Đã rút thẻ – tiếp tục"** (`removeCard`): thẻ thật thì `disconnect()`; **giả lập** thì tự tạo thẻ trắng mới (`newBlankSimCard`). Sang người kế.

### 9.2. Bảng tình huống

| Tình huống | Code xử lý | Kết quả |
|---|---|---|
| Thẻ cắm vào **không trắng** | `Problem.NOT_BLANK` → `queue.notStarted` | Không tốn người; giả lập thì hỏi "Thay bằng thẻ trắng mới?" |
| **Sai PIN quản trị** | `Problem.ADMIN_PIN` → `adminPin = null`, `notStarted` | **Không tự thử lại**, bắt nhập lại (thẻ cho sai 5 lần, thử nhiều là khóa) |
| Sinh viên **đang có thẻ**, chưa chọn cấp lại | `NEEDS_REISSUE` → `skippedNoConsent` | `SKIPPED` "Đang có thẻ, không chọn cấp lại", **không** thử lại tự động |
| Hồ sơ mất / dữ liệu sai | `rejected` | `FAILED`, sang người kế, thẻ trắng giữ nguyên |
| Thẻ **ghi dở** | `failed(note, true)` | Bắt **rút thẻ**, rồi thử lại **cùng người** với thẻ trắng khác |
| Hủy | `cancel()` | Thẻ đã cấp giữ nguyên; đang cấp dở thì chờ lệnh hiện tại xong |
| Cùng mã SV lặp trong danh sách | Constructor `IssueQueue` | Mỗi mã chỉ vào hàng đợi **một lần** (so không phân biệt hoa thường) |

### 9.3. Mỗi thẻ có bí mật riêng

| Thứ | Có dùng chung giữa các thẻ không? |
|---|---|
| Cặp khóa RSA | **Không**: sinh mới trong từng thẻ |
| salt_thẻ, DEK | **Không**: salt sinh khi cài applet, DEK sinh mỗi lần `INIT_CARD` |
| Số thẻ | **Không**: `-000001`, `-000002`… |
| RK | **Không**: nonce mới mỗi thẻ nên RK mới |
| PIN, PUK | Không: mỗi người một cặp (in ở phiếu bàn giao) |
| K_trường | **Có**, một khóa trường cho cả trường (từ đó mới tính được RK từng thẻ) |

**Test chứng minh** (`BatchLockTest`): `queueRules` (máy trạng thái, mọi nhánh), `batchIssue` (cấp nhiều thẻ; sai PIN quản trị **không ăn thẻ**), `lockStates` (thẻ A mà CSDL gắn nhầm khóa thẻ B thì **NOT_GENUINE**; xóa dòng cũ thì ra NOT_GENUINE hoặc NOT_REGISTERED tùy còn dòng nào của mã SV).

---

## 10. Lỗi giữa chừng và tính nguyên tử

![Hình 7. Tính nguyên tử khi lỗi giữa chừng](hinh/h07-nguyen-tu-khi-loi.svg)

**Nguyên tắc:** cái gì không hoàn tác được thì làm **sau cùng**; và luôn biết thẻ đã bị đụng hay chưa.

| Phía | Việc làm cuối | Vì sao |
|---|---|---|
| **Thẻ** | `state = STATE_ACTIVE` là dòng **cuối cùng** của `initCard`; kiểm hết dữ liệu **trước** khi ghi | Rút thẻ giữa lệnh thì thẻ vẫn BLANK, làm lại được (đây là chủ ý thiết kế, chưa tự rút thẻ thật để thử) |
| **CSDL** | `saveIssuedCard` là bước **cuối** của `CardIssuer.issue`, trong một giao dịch SQL | Lỗi thì ROLLBACK: dòng mới không có, **thẻ cũ không bị REVOKED oan** |

`cardTouched` (trong `IssueException`) nói cho giao diện biết có phải bỏ thẻ không:

- Lỗi ở bước **1–2** (không trắng, sai PIN quản trị, mất kết nối): `cardTouched = false`.
- Lỗi lúc **ghi thẻ** không phải `IssueException`: `cardTouched = !stillBlank(card)`: đọc lại thấy còn trắng thì `false`; **không đọc được thì coi như đã bị ghi** (an toàn hơn là đoán).
- `AUTH_CARD` không khớp, hoặc lỗi CSDL ở bước ghi sổ: `cardTouched = true`.

Thẻ ghi dở khi cắm lại bị phần mềm gọi tên đúng: **NOT_GENUINE** (mã SV đã có dòng cũ trong CSDL) hoặc **NOT_REGISTERED** (chưa có dòng nào), và với người khác nó là **NOT_BLANK**, không dùng lại được. Test `BatchLockTest.failuresPartWay` giả lập rút thẻ ở lệnh `WRITE_OBJ` (INS `0x40`) và gài trigger làm hỏng lúc ghi sổ để kiểm đúng hai nhánh này.

---

## 11. Chạy thật: vết APDU của một lần phát hành

Lần chạy thật (đo trên **jCardSim**, không phải thẻ thật), đường hàng loạt, sinh viên `CT070254`, ảnh mẫu JPEG 2 442 byte:

| Thứ tự | Lệnh | Dữ liệu xuống | Trả về |
|---|---|---|---|
| 1 | `10` GET_STATUS | không | 14 byte (thẻ trắng) |
| 2 | `20` VERIFY_ADMIN | 8 byte | `9000` |
| 3 | `30` INIT_CARD P1=01 | 62 byte = 9 (mã SV) + 7 (PIN) + 9 (PUK) + 20 (số thẻ) + 17 (RK) | `9000` |
| 4 | `31` GET_PUBKEY (×2) | không | 136 byte trên giả lập (2 + 129 + 2 + 3) |
| 5 | `21` VERIFY_PIN | 6 byte | `9000` |
| 6 | `40` WRITE_OBJ P1=01 | 112 byte (INFO 111 → đệm 112) | `9000` |
| 7 | `40` P1=02 | 80 byte (CONTACT 70 → đệm 80) | `9000` |
| 8 | `40` P1=03, P2=00..0A | 10 khối 240 byte + 1 khối 48 byte (ảnh 2 442 → đệm 2 448 = 11 khối) | `9000` |
| 9 | `32` AUTH_CARD | 16 byte challenge | **128 byte** chữ ký |
| 10 | `10` GET_STATUS | không | 41 byte (đã có mã SV, số thẻ, `kdfIter`) |

Số thẻ ra: `KMA-20261218-000001`. Sinh viên kế tiếp: `-000002` với vân tay khóa khác hẳn. Chữ ký của thẻ 2 **không** kiểm đúng bằng khóa thẻ 1 (đúng như mong đợi), kiểm đúng bằng khóa của chính nó.

---

## 12. Cô bắt sửa code ngay tại chỗ

Quy trình chung: **sửa → chạy lại test liên quan → nếu đổi applet thì build lại CAP** (`applet\build-cap.cmd`).

### 12.1. Đổi RSA 1024 → 2048 bit

| Việc | File / chỗ | Ghi chú |
|---|---|---|
| Đổi độ dài khóa | `StudentCard.java`: hai chỗ `KeyBuilder.LENGTH_RSA_1024` (cả `ALG_RSA_CRT` và nhánh dự phòng `ALG_RSA`, quanh dòng 297 và 299) | Chip phải hỗ trợ 2048 |
| `GET_PUBKEY` | `getPubKey` | Trả `2 + 257 + 2 + 3 = 264` byte, **vượt khung 256 byte** |
| Biên nhận | `signReceipt` | Trả `4 + 256 = 260` byte, cũng vượt (tính toán, chưa chạy thử) |
| Cột CSDL | `giao_dich.chu_ky VARCHAR(512)` | Chữ ký 256 byte = **đúng 512 ký tự hex**, vừa khít; `the.rsa_modulus VARCHAR(600)` còn dư (512–514 hex) |
| Máy | `CardClient.publicKeyParts` (đọc theo hai độ dài trong phản hồi nên tự co giãn) | Kiểm lại các test có so độ dài chữ ký 128 byte, nếu có |

**Thí nghiệm đã chạy (trên jCardSim, ở thư mục tạm, không sửa code của nhóm):** đổi hai hằng số sang 2048 thì `INIT_CARD` **thành công**, nhưng **`GET_PUBKEY` trả `SW = 0001`** vì phản hồi 264 byte vượt bộ đệm APDU. Muốn chạy thật phải cho `GET_PUBKEY` trả khóa **theo hai lần** (ví dụ P1 = 00 trả n, P1 = 01 trả e) hoặc dùng APDU mở rộng. Phát sinh nữa: sinh khóa 2048 trên chip thật **chậm hơn rất nhiều**, nhóm **chưa đo**. Test cần chạy lại: `SimTest`, `FeatureTest`, `BatchLockTest`, `LedgerTest`.

### 12.2. Đổi thuật toán ký (SHA-1 → SHA-256)

Chỗ đổi: applet `rsaSig = Signature.getInstance(Signature.ALG_RSA_SHA_PKCS1, false)` (dòng ~294) và máy `CardCrypto.verify` (`"SHA1withRSA"` → `"SHA256withRSA"`). Rủi ro cần nói: API Java Card 2.2.2 mà nhóm dùng chỉ chắc có **SHA-1** cho kiểu `RSA_SHA_PKCS1`; thuật toán ký với SHA-256 thường chỉ có ở **Java Card 3.x** hoặc chip cụ thể, **nhóm chưa thử**, cần xem tài liệu chip. Mọi thẻ đã phát hành ký bằng SHA-1 nên **không** xác thực được với bản mới, phải cấp lại.

### 12.3. Đổi định dạng số thẻ

| Muốn | Sửa |
|---|---|
| Đổi đơn vị `KMA` | `app.card.unit` trong `host/app.properties` (2–6 ký tự `A-Z0-9`); không cần sửa code |
| Số thứ tự 7 chữ số | `CardNumber.FORMAT` (`\d{6}` → `\d{7}`), `format()` (giới hạn 999999), `CardRepository.nextCardNo` (độ dài số), test `FeatureTest.cardNumber()` |
| Đổi cấu trúc (ví dụ thêm mã cơ sở) | Như trên + chắc chắn **dưới 24 ký tự**, không thì sửa `CARD_NO_MAX` trong applet **và** cột `so_the VARCHAR(24)`, rồi build lại CAP |
| Bỏ phần ngày | `nextCardNo` phải đếm theo tiền tố khác (`dayPrefix`) |

### 12.4. Thêm một trường vào dữ liệu ký xác thực

Ví dụ thêm **số thẻ** vào thông điệp. Sửa **hai phía phải khớp từng byte**: applet `authCard` (ghép thêm số thẻ vào `tmp` sau mã SV) và máy `CardCrypto.authMessage`. Kiểm tra: kích thước vùng `tmp`/`OFF_S` còn đủ; challenge tối đa 64 byte. Thẻ **đã phát hành** ký theo thông điệp cũ nên cần cấp lại (hoặc thêm số phiên bản vào thông điệp). Test chạy lại: `SimTest`, `DeepTest`, `BatchLockTest`.

### 12.5. Thêm một bước vào quy trình phát hành

1. Quyết định bước **đụng thẻ** hay chỉ phần mềm. Đụng thẻ: đặt **trong khối `try` ghi thẻ** của `CardIssuer.issue` (trước `authenticate`) để `cardTouched` được tính đúng. Chỉ phần mềm: đặt **trước** thẻ (ví dụ kiểm tra điều kiện) hoặc **sau** `saveIssuedCard` (nếu không thể gây lỗi thẻ).
2. Phải thêm ở **cả hai đường**: `CardIssuer.issue` (hàng loạt) **và** `IssueCardPage.issueOnCard` (màn lẻ).
3. Thêm một ca lỗi vào `BatchLockTest.failuresPartWay` (gài lỗi ở bước mới), kiểm `cardTouched` và trạng thái CSDL.

---

## 13. Kịch bản demo 5 phút

| Phút | Làm gì | Nói gì |
|---|---|---|
| 0:00 | Đăng nhập `admin`, mở **Phát hành thẻ**, chọn sinh viên `CT070254` | "Admin chỉ ở desktop. Thẻ trắng, state = 0" |
| 0:45 | Bấm phát hành, nhập PIN quản trị `87654321` | "Cô thấy thẻ sinh cặp khóa RSA trong chip, khóa bí mật không có lệnh nào đọc ra" |
| 1:30 | Màn **Bảo mật thẻ**: chỉ **Số thẻ** `KMA-…-000001` và **Vân tay khóa**; bấm **Đọc khóa công khai** | "Số thẻ ≠ mã sinh viên. CSDL giữ khóa công khai, không giữ khóa bí mật" |
| 2:15 | Cùng màn, bấm **Xác thực thẻ (challenge–response)** | "Challenge mới mỗi lần, thẻ ký, máy kiểm bằng khóa **lấy từ CSDL**" |
| 3:00 | Mở **Cấp hàng loạt**, chọn 3 sinh viên, bấm cấp, rồi **Đã rút thẻ – tiếp tục** (giả lập tự đổi thẻ trắng) | "Mỗi thẻ một khóa, một số thẻ riêng (`-000002`, `-000003`)" |
| 4:00 | Đưa vào hàng đợi một sinh viên **đã có thẻ** mà không tích cấp lại | "Phần mềm không cho cấp chồng: bỏ qua với lý do 'Đang có thẻ, không chọn cấp lại'; muốn cấp thì phải đồng ý, thẻ cũ thành REVOKED" |
| 4:30 | (Tùy chọn) nói về thẻ giả và chiếu kết quả `BatchLockTest.lockStates` | "Khóa trên thẻ không khớp CSDL thì báo THẺ KHÔNG HỢP LỆ, chặn mọi màn hình" |

**Kế hoạch B:** thẻ thật lỗi thì chuyển sang thẻ giả lập (`card.mode=jcardsim`) và nói rõ là đang dùng bộ giả lập.

---

## 14. Câu hỏi cô hay hỏi → trả lời mẫu

| Câu hỏi | Trả lời ngắn |
|---|---|
| Khi khởi tạo thẻ, cái gì giữ lại, cái gì gửi đi? | **Giữ trong thẻ:** khóa RSA bí mật, DEK đã bọc, salt. **Đi ra:** khóa công khai (n, e) vào CSDL. **Đi xuống một chiều:** PIN, PUK, RK, số thẻ, mã SV, hồ sơ. K_trường không rời máy trường. (Bảng ở mục 3) |
| Khi ký thì cơ chế thế nào? | Máy gửi 16 byte ngẫu nhiên; thẻ ký `'A' ‖ Lid ‖ mã SV ‖ challenge` bằng `SHA1withRSA`; máy kiểm bằng khóa công khai trong CSDL (mục 6) |
| Kiểm tra cái gì? | Lúc cấp: thẻ trắng, PIN quản trị, thẻ ký đúng bằng khóa vừa sinh. Lúc cắm: trạng thái thẻ, khóa khớp dòng nào, còn lượt PIN (mục 7) |
| Số thẻ trùng thì sao? | CSDL từ chối nhờ `UNIQUE uq_the_so_the`; số chỉ là đề xuất. Giới hạn: hai máy cùng ghi một CSDL (mục 4.3) |
| Vì sao khóa lấy từ CSDL mà không từ thẻ? | Thẻ giả cũng đưa ra "khóa công khai" của nó; chỉ CSDL là nơi đáng tin |
| Rút thẻ giữa chừng? | `state = ACTIVE` ghi cuối nên có thể vẫn trắng; nếu qua INIT_CARD rồi thì `cardTouched`, bắt bỏ thẻ dở (mục 10) |
| Vì sao không tự thử lại PIN quản trị? | Thẻ chỉ cho sai 5 lần; tự thử lại nhiều lần có thể làm khóa thẻ |
| Vì sao RSA-1024? | Giới hạn Java Card 2.2.2 + khung APDU 256 byte; đã thử 2048 và gặp `GET_PUBKEY` quá dài (mục 12.1). Thực tế nên ≥ 2048 |
| Cấp lại thẻ thì mã SV có đổi không? | Không. Số thẻ đổi, thẻ cũ REVOKED, cần quản trị đồng ý cấp lại |

---

## 15. Tự kiểm tra

1. **Kể lại 11 bước phát hành.** *Đáp:* kiểm hồ sơ; GET_STATUS (phải trắng); VERIFY_ADMIN; lưu hồ sơ; xin số thẻ + RK; INIT_CARD; GET_PUBKEY; VERIFY_PIN; WRITE_OBJ ×N; ghi sổ CSDL; AUTH_CARD.
2. **Khóa nào ở lại thẻ, khóa nào ra ngoài?** *Đáp:* RSA bí mật, DEK, salt ở lại thẻ; khóa công khai ra CSDL; K_trường ở máy trường; PIN/PUK/RK chỉ đi xuống thẻ một chiều.
3. **Vì sao challenge phải mới mỗi lần?** *Đáp:* chống phát lại: chữ ký cũ không khớp challenge mới.
4. **Cắm thẻ có khóa lạ, mã SV có dòng trong CSDL thì báo gì?** *Đáp:* NOT_GENUINE ("THẺ KHÔNG HỢP LỆ"). Không có dòng nào: NOT_REGISTERED.
5. **Thẻ ghi dở (đã qua INIT_CARD) khi lỗi: `cardTouched` bằng gì, CSDL ra sao?** *Đáp:* `true` (nếu đọc lại không thấy trắng); CSDL không đổi, thẻ cũ vẫn ACTIVE; bắt bỏ thẻ dở.
6. **Số thẻ cấp lần hai cho cùng sinh viên là bao nhiêu?** *Đáp:* số kế tiếp trong ngày (ví dụ `-000003`); mã SV giữ nguyên, dòng `-000001` thành REVOKED.

---

## 16. Bẫy khi demo / khi bị hỏi

| Bẫy | Cách tránh |
|---|---|
| Nói "thẻ lưu khóa công khai **và** CSDL lưu khóa bí mật" | Ngược lại: **bí mật ở thẻ**, CSDL chỉ giữ **công khai** |
| Nói "khóa lấy từ thẻ rồi kiểm" | Phải là khóa **từ CSDL**; khóa trên thẻ chỉ tin ở lúc vừa phát hành |
| Nói "PIN lưu trong CSDL" | Không lưu ở đâu cả; thẻ chỉ giữ giá trị đối chiếu và DEK đã bọc |
| Nhầm **số thẻ** với **mã sinh viên** | Số thẻ của **thẻ**, đổi khi cấp lại; mã SV của **người** |
| Nói "salt sinh lúc phát hành" | salt_thẻ sinh lúc **cài applet**; DEK mới sinh lúc `INIT_CARD` |
| Nói thời gian ký "vài mili giây trên thẻ thật" | Chỉ có số **giả lập**; chưa đo chip thật |
| Bấm phát hành khi thẻ đã ACTIVE | Phần mềm chặn `NOT_BLANK`; giả lập thì dùng **"Đã rút thẻ – tiếp tục"** (cấp hàng loạt) hoặc đóng rồi mở lại phần mềm (không có nút "Thẻ trắng mới") |
| Gõ sai PIN quản trị liên tục để thử | Thẻ chỉ cho sai 5 lần (sau đó phải mở bằng PUK quản trị); nhớ `87654321` |
| Nói "cấp hàng loạt cũng ghi đè hồ sơ" | Không: cấp hàng loạt **không** ghi đè `sinh_vien`; chỉ màn lẻ có `upsertStudent` |

---

## 17. Bản đồ code và cách chạy test

| Việc | File (trong `code/`) | Hàm / hằng |
|---|---|---|
| Phát hành hàng loạt | `host/src/sinhvien/host/CardIssuer.java` | `issue`, `validate`, `stillBlank`, `Problem`, `Options.full`, `randomCode`, `hasCard` |
| Phát hành lẻ | `host/src/sinhvien/ui/IssueCardPage.java` | `issueOnCard`, `doIssue` |
| Hàng loạt (giao diện) | `host/src/sinhvien/ui/BatchIssuePage.java` | `work`, `apply`, `removeCard`, phiếu bàn giao |
| Hàng đợi | `host/src/sinhvien/host/IssueQueue.java` | `begin`, `succeeded`, `failed`, `notStarted`, `cardRemoved`, `cancel` |
| Số thẻ | `host/src/sinhvien/host/CardNumber.java`, `CardRepository.nextCardNo` | `FORMAT`, `format`, `isValid`, `dayPrefix` |
| Ghi sổ | `host/src/sinhvien/host/CardRepository.java` | `saveIssuedCard`, `activePublicKey`, `keyFingerprint`, `recordReceipt` |
| Xác thực | `host/src/sinhvien/host/CardClient.java`, `CardCrypto.java` | `authenticate`, `authMessage`, `verify`, `pad` |
| Phân loại tình trạng | `host/src/sinhvien/host/CardCheck.java`, `ui/CardSession.java`, `ui/CardNotice.java` | `classify`, `inspect`, `matchByKey`, `refresh`, `headline`, `todo` |
| Applet | `applet/src/sinhvien/StudentCard.java` | `initCard`, `getPubKey`, `authCard`, `signReceipt`; `AUTH_TAG = 0x41`, `CARD_NO_MAX = 24` |
| Cấu hình | `host/app.properties` | `app.card.unit`, `app.pin.initial`, `app.escrow.keyFile`, `card.mode` |
| Test | `test/src/FeatureTest.java` (`cardNumber`), `test/src/sinhvien/ui/BatchLockTest.java` (`queueRules`, `batchIssue`, `failuresPartWay`, `lockStates`), `LedgerTest`, `DeepTest` | |

**Lưu ý khi chạy test (đã thử 18/12/2026):**

- `code\run-batch-test.cmd`: chạy được, kết quả **97/97** đạt.
- `code\run-feature-test.cmd`: lúc viết tài liệu lệnh `javac` thiếu `SimTest.java` (báo `cannot find symbol: SimTest`); **đã sửa 18/12/2026**, nay chạy ra **126/126**.

Tiếp theo: [../06-validate-anh/README.md](../06-validate-anh/README.md) (kiểm dữ liệu và xử lý ảnh) · [../07-demo-va-van-dap/README.md](../07-demo-va-van-dap/README.md) (demo và vấn đáp). Hình tổng quan RSA nền tảng: [../../kien-thuc/hinh/h07-dang-ky-xac-thuc.svg](../../kien-thuc/hinh/h07-dang-ky-xac-thuc.svg). Thiết kế: [../../03-thiet-ke.md](../../03-thiet-ke.md).
