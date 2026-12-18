# 03 – Khóa nào bảo vệ khóa nào: DEK, KEK, PBKDF2, escrow

> Tính năng này trả lời các yêu cầu **R5** và **R6** của cô (ghi chú tay và buổi học 16/12/2026). **R5:** ảnh phải mã hóa; khóa chính (DEK) sinh ngẫu nhiên và được bảo vệ bằng khóa dẫn xuất từ PIN; đổi PIN thì bọc lại khóa; quên PIN hoặc admin cấp lại PIN mà vẫn giải mã được dữ liệu cũ (escrow). **R6:** thay SHA-256 đơn bằng KDF có salt và số vòng (PBKDF2 hoặc Argon2) và **giải thích lựa chọn**. Đây là chỗ cô sẽ hỏi **sâu nhất** vì nó nằm ngay giữa môn An toàn bảo mật hệ thống nhúng.
> Đọc xong thư mục này bạn phải: (1) vẽ được cây khóa PIN → DK → KEK → DEK → dữ liệu mà không nhìn tài liệu, (2) giải thích vì sao **không** dùng PIN làm khóa AES và vì sao chọn **PBKDF2**, (3) đọc được hàm `deriveDk` từng dòng, (4) nói được đổi PIN thì thẻ làm gì và vì sao dữ liệu không mất, (5) kể được escrow (khóa khôi phục) là gì và rủi ro của nó, (6) sửa được số vòng PBKDF2, độ dài khóa, và biết hậu quả với thẻ đã phát hành.

Mục lục: [0. Tóm tắt](#0-tóm-tắt-1-phút) · [1. Yêu cầu](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. Két sắt](#2-câu-chuyện-chiếc-két-sắt) · [3. Vì sao không dùng PIN làm khóa](#3-vì-sao-không-dùng-thẳng-pin-làm-khóa-aes) · [4. Cây khóa](#4-cây-khóa-đầy-đủ) · [5. Vì sao PBKDF2](#5-vì-sao-pbkdf2-và-không-phải-sha-256-đơn-hay-argon2) · [6. PBKDF2 từng bước](#6-pbkdf2-từng-bước-hàm-derivedk) · [7. DK ra hai giá trị](#7-từ-dk-ra-hai-giá-trị-giá-trị-đối-chiếu-và-kek) · [8. CBC, IV, đệm](#8-mã-hóa-dữ-liệu-aes-cbc-iv-và-đệm-m2) · [9. Đổi PIN](#9-đổi-pin--bọc-lại-khóa) · [10. Khóa trường](#10-khóa-trường-escrow-và-ảnh-trong-csdl) · [11. Khóa sống ở đâu](#11-khóa-sống-ở-đâu-và-bị-xóa-khi-nào) · [12. Đối chiếu độc lập](#12-đối-chiếu-độc-lập-bằng-jdk) · [13. Tấn công](#13-tấn-công-và-giới-hạn-nói-thật-với-cô) · [14. Cô bắt sửa](#14-cô-bắt-sửa-code-ngay-tại-chỗ) · [15. Cô hỏi](#15-nếu-cô-hỏi) · [16. Tự kiểm tra](#16-tự-kiểm-tra) · [17. Bẫy](#17-bẫy-khi-demo--khi-bị-hỏi) · [18. Bản đồ code](#18-bản-đồ-code-và-cách-chạy-test)

---

## 0. Tóm tắt 1 phút

- Dữ liệu trên thẻ (INFO, CONTACT, ảnh) được mã hóa bằng **một khóa ngẫu nhiên 16 byte tên DEK** do **chính thẻ** sinh lúc `INIT_CARD`. DEK không bao giờ rời thẻ và không phải là PIN.
- DEK được **cất trong ba "hộp"** ở EEPROM: `dekByPin` (khóa mở hộp từ PIN), `dekByPuk` (từ PUK), `dekByEsc` (từ khóa khôi phục của trường). Mỗi hộp chỉ là DEK bọc bằng AES-128-ECB.
- Khóa mở hộp **không phải PIN**: PIN đi qua **PBKDF2-HMAC-SHA256** (salt thẻ ‖ byte vai trò, mặc định **1000 vòng**) ra **DK** 32 byte; từ DK lấy hai thứ khác nhau bằng cách băm kèm chữ cái tách miền: `'P'` cho giá trị đối chiếu PIN, `'K'` cho **KEK**.
- **Đổi PIN = bọc lại một hộp** (`dekByPin`) + thay giá trị đối chiếu. DEK giữ nguyên, nên **không phải mã hóa lại một byte dữ liệu nào** (chỉ ~49 byte EEPROM thay đổi, trong một giao dịch nguyên tử).
- Quên PIN: mở bằng **PUK** (hộp thứ hai). Quên cả PUK: **admin** dùng **khóa khôi phục** RK tính từ `escrow.key` + số thẻ + nonce (hộp thứ ba). Cả hai cách đều **giữ nguyên DEK** nên dữ liệu cũ còn giải mã được.
- Thẻ Java Card 2.2.2 **không có sẵn HMAC/PBKDF2**: nhóm tự cài `hmac()` và `deriveDk()` từ `MessageDigest` SHA-256. Cài độc lập bằng JDK cho **cùng kết quả** (DeepTest mục 4 và hình 3).
- **Điểm yếu nói thật:** PIN 6 số chỉ có ~20 bit, ai chép được EEPROM vẫn dò được (F-11). PBKDF2 chỉ làm chậm ~1000 lần, không xóa được điểm yếu. Dữ liệu AES-CBC không có MAC (F-13). Escrow là "cửa hậu có kiểm soát".

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu | Mình làm | Ở đâu |
|---|---|---|
| **R5**: khóa chính ngẫu nhiên, được bảo vệ bằng khóa dẫn xuất từ PIN | DEK ngẫu nhiên do thẻ sinh (`rng.generateData`); KEK = `H('K' ‖ DK)[0..16]`, DK = PBKDF2(PIN) | `StudentCard.initCard`, `deriveDk`, `dkToKek`, `wrapDekInto` |
| **R5**: đổi PIN thì bọc lại khóa, không mã hóa lại dữ liệu | `CHANGE_PIN` mở DEK bằng PIN cũ, bọc lại bằng PIN mới trong **một giao dịch** | `changePin`, `rewrapDekWithNewPin` |
| **R5**: quên PIN vẫn giải mã được | Hộp thứ hai: `dekByPuk`, lệnh `UNBLOCK_PIN` | `unblockPin` |
| **R5**: admin cấp lại PIN vẫn giải mã được (escrow) | Hộp thứ ba: `dekByEsc` bọc bằng RK; admin gửi RK + PIN tạm bằng `RESET_PIN_ESCROW` | `resetPinEscrow`, `SchoolKey.escrowKey` |
| **R6**: thay SHA-256 đơn bằng KDF có salt và số vòng, giải thích lựa chọn | PBKDF2-HMAC-SHA256, số vòng đặt lúc cài applet (1–10000, mặc định 1000) | hình 4; mục 5 |
| **R5**: ảnh phải mã hóa (ảnh trên thẻ và ảnh trong CSDL) | Ảnh trên thẻ: AES-128-CBC dưới DEK (cùng INFO, CONTACT). Ảnh trong CSDL: AES-128-GCM, khóa từ `escrow.key` | `StudentCard.writeObj` (ảnh trên thẻ), `SchoolKey.encryptPhoto` (ảnh trong CSDL) |
| (Kiểm chứng được) | `FeatureTest` **126/126**, `DeepTest` **170 đúng / 0 sai**, `DeepTest2` **32 đúng / 0 sai** (chạy lại 18/12/2026) | `code/test/src/` |

---

## 2. Câu chuyện chiếc két sắt

Hãy tưởng tượng cả hồ sơ sinh viên (họ tên, ngày sinh, ảnh) nằm trong **một chiếc két sắt**. Két chỉ có **một chìa duy nhất**, ta gọi là **chìa chính (DEK)**. Chìa này được tạo ngay khi làm thẻ, bằng cách thảy xúc xắc 128 lần, không ai chọn được.

Nhưng không ai nhớ nổi một chuỗi 128 bit. Vì vậy chìa chính **không nằm trong túi sinh viên**. Nó được cất trong **ba chiếc hộp khóa số**, mỗi hộp mở bằng một mã riêng:

| Trong chuyện | Trong thẻ | Mở bằng gì | Ai giữ mã |
|---|---|---|---|
| Két sắt | INFO, CONTACT, PHOTO (AES-128-CBC) | chìa chính | không ai nhớ |
| Chìa chính | **DEK** (16 byte ngẫu nhiên) | | |
| Hộp số hằng ngày | `dekByPin` | **PIN** (6 số) | sinh viên |
| Hộp dự phòng | `dekByPuk` | **PUK** (8 số, in trên phiếu) | sinh viên, cất kỹ |
| Hộp niêm phong ở phòng bảo mật của trường | `dekByEsc` | **RK** (khóa khôi phục) | máy trường tính lại được, thẻ **không** giữ RK |

![Hình 1. Két sắt, chìa chính và các hộp đựng chìa](hinh/h01-ket-sat-chia-khoa.svg)

Hai điều rút ra từ hình 1:

- **Đổi mã hộp không phải đúc lại chìa.** Sinh viên đổi PIN = thay mã hộp số và cất lại **cùng một chìa chính** vào đó. Két và đồ trong két không đụng tới (mục 9).
- **Mỗi hộp là một cách vào độc lập.** Hộp PIN bị khóa (sai 3 lần) thì hộp PUK vẫn mở. Hộp PUK mất thì còn hộp niêm phong. Nhưng chìa chính chỉ có **một**: kẻ nào lấy được chìa là mở được két, bất kể hộp nào.

---

## 3. Vì sao không dùng thẳng PIN làm khóa AES?

Cô thường hỏi câu này. Có **hai lý do độc lập**:

| Lý do | Giải thích | Số cụ thể |
|---|---|---|
| **1. Không gian PIN quá nhỏ** | Nếu khóa AES = một hàm đơn giản của PIN thì kẻ đọc được EEPROM chỉ cần thử mọi PIN, không cần quan tâm AES-128 mạnh cỡ nào | PIN 6 chữ số = 10⁶ khả năng ≈ **2²⁰** (khoảng 20 bit). PUK 8 số ≈ 2²⁶,⁶. Khóa AES-128 có 2¹²⁸ |
| **2. Đổi PIN sẽ buộc mã hóa lại toàn bộ dữ liệu** | Nếu dữ liệu mã bằng khóa từ PIN, PIN mới = khóa mới = đọc hết, giải mã hết, mã lại hết, ghi lại EEPROM | Tối đa **35 khối 240 byte** (INFO 2 + CONTACT 1 + PHOTO 32), mỗi khối một APDU ghi. Giữa chừng rút thẻ là hỏng dữ liệu |

Thiết kế hai tầng giải quyết cả hai: **dữ liệu** dùng khóa ngẫu nhiên DEK (không đoán được, không đổi), còn **PIN chỉ bảo vệ DEK** (đổi PIN chỉ bọc lại 16 byte). Vì PIN vẫn yếu, ta thêm **PBKDF2** để mỗi lần đoán tốn nhiều công hơn (mục 5).

Kể cả khi ta nói "PIN yếu" thì kẻ tấn công vẫn **phải có EEPROM của thẻ** mới dò offline được. Dò qua đầu đọc thì thẻ chặn sau 3 lần sai (xem [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md)).

---

## 4. Cây khóa đầy đủ

Hình 2 vẽ theo chiều **mở khóa** (từ cái sinh viên nhớ đi xuống dữ liệu). Chiều bọc khóa (lúc phát hành, đổi PIN) là chiều ngược lại.

![Hình 2. Cây khóa đầy đủ](hinh/h02-cay-khoa-day-du.svg)

> Hình cũ `kien-thuc/hinh/h04-cay-khoa-dek-kek.svg` vẽ **bản trước 18/12** (chỉ băm SHA-256 một lần, chưa có PBKDF2, chưa có escrow). Hình 2 ở đây **thay thế** nó. Khi bị hỏi hãy dùng hình 2, hình cũ chỉ để hiểu ý tưởng ban đầu: [../../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg](../../kien-thuc/hinh/h04-cay-khoa-dek-kek.svg).

**Bảng "khóa nào nằm đâu, sống bao lâu"** (đối chiếu với `StudentCard.java`):

| Giá trị | Dài | Nằm ở | Ai sinh ra | Sống bao lâu | Xóa / ghi đè khi |
|---|---|---|---|---|---|
| PIN, PUK (chữ số) | 6 / 8 | đầu sinh viên, phiếu bàn giao | phần mềm (`CardIssuer.randomCode`) hoặc sinh viên tự đặt | | **Không lưu ở đâu cả** |
| `salt` | 16 B | EEPROM | thẻ, lúc **cài applet** | suốt đời thẻ | không bao giờ đổi |
| `kdfIter` | 2 B | EEPROM | tham số cài đặt thứ 3 | suốt đời thẻ | không đổi (mục 14) |
| **DK** | 32 B | RAM `tmp[OFF_DK]` | PBKDF2 | một lệnh APDU | `wipeDk()` ngay sau khi lấy KEK / giá trị đối chiếu |
| Giá trị đối chiếu `H('P'‖DK)` | 32 B | EEPROM, trong `OwnerPIN` | băm | đến khi đổi PIN | `pin.update(...)` ghi đè |
| **KEK** | 16 B | RAM, khóa AES tạm `kek` | `H('K'‖DK)[0..16]` | một lệnh | `kek.clearKey()` ngay sau khi bọc / mở |
| `dekByPin`, `dekByPuk`, `dekByEsc` | 16 B mỗi hộp | EEPROM | `AES-ECB(KEK, DEK)` | đến khi đổi | ghi đè |
| `escCheck` = `H('E'‖RK)` | 32 B | EEPROM | băm | suốt đời thẻ | không đổi |
| **DEK** | 16 B | EEPROM: **không có**; RAM: khóa `dek` | RNG thẻ, lúc `INIT_CARD` | **một phiên** | `deselect()`, `dek.clearKey()` |
| `objIv[obj*16]` (IV gốc) | 16 B / đối tượng | EEPROM | RNG thẻ, **mỗi lần ghi khối 0** | đến lần ghi lại | ghi đè |
| Bản mã INFO / CONTACT / PHOTO | 480 / 240 / 7680 B | EEPROM | AES-128-CBC | | ghi đè |
| `K_trường` (khóa trường) | 32 B | file `escrow.key` ở **máy trường** | `SchoolKey.loadOrCreate` | suốt đời hệ thống | chỉ sao lưu, không đổi được nếu còn thẻ escrow |
| **RK** | 16 B | **không lưu**, tính lại khi cần | `HMAC(K, "ESC1\|"‖số thẻ‖"\|"‖nonce)[0..16]` | một lần cấp lại PIN | biến cục bộ |
| `escrow_nonce` | 8 B (16 hex) | CSDL, cột `the.escrow_nonce` | `SchoolKey.newNonce` | | không bí mật |

Điểm cần nhớ: **trong EEPROM không có chỗ nào chứa DEK hay KEK rõ**; chỉ có DEK **đã bọc** và giá trị đối chiếu. Đây là câu trả lời cho "thẻ lưu PIN ở đâu?": **không lưu**.

---

## 5. Vì sao PBKDF2 (và không phải SHA-256 đơn hay Argon2)

Bản đầu của nhóm chỉ băm SHA-256 một lần. Phát hiện **F-11**: kẻ có bản sao EEPROM dò hết 10⁶ PIN trong chừng **0,2 giây** (số trong `03-thiet-ke.md`). PBKDF2 sửa bằng cách **lặp hàm băm nhiều lần** để mỗi lần đoán tốn nhiều công hơn.

![Hình 4. So sánh KDF](hinh/h04-so-sanh-kdf.svg)

| Tiêu chí | SHA-256 đơn (bản cũ) | **PBKDF2-HMAC-SHA256** (đang dùng) | Argon2 |
|---|---|---|---|
| Chống dò PIN bằng cách nào | không (1 phép băm) | lặp N vòng (N = `kdfIter`) | tốn **RAM** (memory-hard) |
| Thời gian dò 10⁶ PIN trên PC, 1 luồng | ≈ 0,14 s (đo hôm nay, 142 ns/lần) | **271 s** (số đo trong thiết kế); chạy lại hôm nay 160–320 s tùy máy và độ "nóng" JIT | không đo (không chạy được trên thẻ) |
| RAM cần | ~100 B | ~496 B (`tmp` 240 + `kdf` 256) | hàng chục MiB (ví dụ profile RFC 9106 t=3, m=64 MiB) |
| Có chạy được trên Java Card 2.2.2? | có | **có**, tự cài từ `MessageDigest` | **không**: RAM thẻ chỉ cỡ vài trăm byte đến vài KB tùy chip |
| Có sẵn trong API thẻ? | `MessageDigest` | **không có**, phải tự cài HMAC + vòng lặp | không |
| Chuẩn | | RFC 8018 (PKCS #5 v2.1) | RFC 9106 |

**Vì sao PBKDF2 là lựa chọn duy nhất khả thi trên thẻ:** Java Card 2.2.2 chỉ cho `MessageDigest` (SHA-1, SHA-256...). Không có `Mac`, không có `SecretKeyFactory`, không có kiểu `int`. Argon2 cần hàng chục MB RAM; thẻ chỉ có vài trăm byte đến vài KB RAM. PBKDF2 chỉ cần vài trăm byte và một vòng lặp, nên khớp.

**Số vòng là sự đánh đổi:**

| Số vòng | 1 lệnh APDU cần | Dò 10⁶ PIN (ước theo bảng đo PC) | Ghi chú |
|---|---|---|---|
| 1 | 6 lệnh `md.*` (4 lần nén SHA-256) | ~3,3 µs × 10⁶ ≈ 3 s | vẫn chậm hơn băm đơn (0,14 s) khoảng 20 lần |
| **1000 (mặc định)** | 6000 lệnh `md.*` | **160–320 s** | chạy tốt trên jCardSim |
| 10000 (tối đa) | 60000 lệnh `md.*` | ≈ 1600 s (ước, nhân 10) | thẻ thật có thể chậm hơn cho **mọi** lệnh PIN |

> **Chưa đo trên thẻ thật.** Mỗi vòng PBKDF2 = 1 lần HMAC = 2 lần băm = 4 lần nén SHA-256, cộng vòng XOR 32 byte bằng bytecode. Thời gian một lệnh APDU trên chip thật chưa đo; nhóm mới chỉ chạy trên jCardSim (INIT_CARD + RSA ≈ 14 ms, vô nghĩa với chip). Đừng nói "trên thẻ thật mất X ms". Nói: *"thẻ thật chậm hơn PC nhiều, nên số vòng phải chọn theo thời gian chấp nhận được, nhóm để tham số cài đặt để chỉnh khi thử thẻ thật"*.

**Salt = `salt_thẻ` (16 B, sinh lúc cài applet) ‖ 1 byte vai trò.** Salt riêng mỗi thẻ ngăn bảng dò dùng chung cho nhiều thẻ. Byte vai trò làm cho cùng một chuỗi `111111` dùng làm PIN, PUK hay PIN quản trị vẫn cho DK **khác nhau**:

| Byte vai trò | Chữ | Dùng cho |
|---|---|---|
| `0x4E` | `'N'` | PIN sinh viên (`ROLE_PIN`) |
| `0x55` | `'U'` | PUK sinh viên (`ROLE_PUK`) |
| `0x41` | `'A'` | PIN quản trị (`ROLE_ADMIN`) |
| `0x42` | `'B'` | PUK quản trị (`ROLE_ADMIN_PUK`) |

Tách miền khi băm DK ra: `'P'` (0x50, `DOM_VERIFY`) cho giá trị đối chiếu, `'K'` (0x4B, `DOM_KEK`) cho KEK, `'E'` (0x45, `DOM_ESCROW`) cho giá trị kiểm khóa khôi phục. Hai chữ cái khác nhau nghĩa là **biết giá trị đối chiếu (có trong EEPROM) không suy ra được KEK** (mục 7).

---

## 6. PBKDF2 từng bước (hàm `deriveDk`)

PBKDF2 ở đây lấy **một khối** (32 byte = một lần SHA-256), nên công thức gọn:

```
U1 = HMAC(P, salt ‖ vai_trò ‖ 00 00 00 01)
Ui = HMAC(P, U(i-1))                 với i = 2 ... N
DK = U1 ⊕ U2 ⊕ ... ⊕ UN              (XOR cộng dồn)
```

và HMAC tự cài: `HMAC(P, m) = H( (P ⊕ opad) ‖ H( (P ⊕ ipad) ‖ m ) )`, `ipad` = 0x36 lặp 64 lần, `opad` = 0x5C lặp 64 lần. PIN (tối đa 16 byte) ngắn hơn khối 64 byte nên **không phải băm khóa trước**.

![Hình 3. PBKDF2 từng vòng, đúng như deriveDk](hinh/h03-boc-pbkdf2.svg)

**Mã giả khớp từng dòng với `deriveDk` (StudentCard.java, dòng 971):**

```text
IPAD = 36 36 ... 36 (64 B)          OPAD = 5C 5C ... 5C (64 B)       // arrayFillNonAtomic
với i = 0..len-1:  IPAD[i] ^= PIN[i];  OPAD[i] ^= PIN[i]             // "nạp khóa" vào hai miếng đệm
IN = salt(16) ‖ role(1) ‖ 00 00 00 01        // 21 byte, tại kdf[KD_IN]
U  = hmac(IN)           ;  T = U                                     // U1, T = U1
lặp j = 1 .. kdfIter-1:   U = hmac(U) ;  T ^= U                      // vòng lặp XOR 32 byte
tmp[OFF_DK] = T         ;  xóa kdf[0..255] = 0                       // DK, rồi dọn RAM
```

và `hmac(inOff, inLen, outOff)` (dòng 957) gồm **6 lệnh** `md.*`: `reset, update(IPAD), doFinal(in) → MID`, rồi `reset, update(OPAD), doFinal(MID) → out`.

**Ví dụ thật** (tính bằng JDK và bằng bản mô phỏng `deriveDk`, hai bên trùng nhau): PIN `111111`, salt thẻ `00 01 02 ... 0F`, vai trò `'N'`, 1000 vòng.

| Đại lượng | Giá trị (hex) |
|---|---|
| Đầu vào vòng 1 `S = salt‖'N'‖00000001` (21 B) | `000102030405060708090a0b0c0d0e0f4e00000001` |
| `ipad` bắt đầu | `07 07 07 07 07 07 36 36 ...` (vì `'1'` = 0x31, `0x31 ⊕ 0x36 = 0x07`, sáu ký tự đầu) |
| U1 | `f36d4c5a5d6882b3…` |
| U2 | `3c65e5ea7fff3c06…` |
| U3 | `2aefa0eca04ef12f…` |
| T2 = U1⊕U2 (đây là DK nếu chỉ 2 vòng) | `cf08a9b02297beb5…` |
| T3 = T2⊕U3 | `e5e7095c82d94f9a…` |
| U1000 | `6064205fbd030462…` |
| **DK = T1000** | `45d4554bda933736fd538a79583bb57e5377c45713d84bbf57629f08936d957b` |
| `H('P' ‖ DK)` (giá trị đối chiếu) | `aa092974b725fd45de814952ba7bb188f1cb91ea82892b7850ddfb41fde572f1` |
| **KEK** = `H('K' ‖ DK)[0..16]` | `5cb6ea6884caf0adafef9f1124047188` |
| Với DEK ví dụ `a0a1a2…af`: `dekByPin` | `51bc6bf5c74fb4590513f807f93d1ef4` |
| Cùng chuỗi `111111` nhưng vai trò `'U'` (PUK): DK | `d23fa829e85ecf67c3b60fc2acfd8f68a7a81d4c6a98f8ffd462bbe9f7af56ca` (khác hẳn DK ở trên) |

Bố cục RAM của `kdf[256]` (mảng `CLEAR_ON_RESET`) và `tmp[240]`, đúng các hằng ở `StudentCard.java` dòng 126–142:

| `kdf[256]` | Offset | Dài | Nội dung |
|---|---|---|---|
| `KD_IPAD` | 0 | 64 | PIN ⊕ 0x36 |
| `KD_OPAD` | 64 | 64 | PIN ⊕ 0x5C |
| `KD_U` | 128 | 32 | Ui hiện tại |
| `KD_T` | 160 | 32 | tổng XOR |
| `KD_IN` | 192 | 21 | salt ‖ vai trò ‖ 00000001 |
| `KD_MID` | 224 | 32 | kết quả HMAC bên trong |

`tmp[240]`: `OFF_IN` 0, `OFF_H1` 48, `OFF_H2 = OFF_DK` 80, `OFF_K` 112, `OFF_IV` 128, `OFF_S` 144. **`kdf` được `arrayFill` bằng 0 ở cuối `deriveDk`**; còn DK nằm ở `tmp[OFF_DK]` nên **người gọi phải gọi `wipeDk()`**.

**Chi phí mỗi vòng** (đếm lệnh, không phải đo giờ): 6 lệnh `md.*`; 4 lần nén SHA-256 (mỗi lần băm xử lý khối đệm 64 byte rồi tới thông điệp = 2 lần nén, và có hai lần băm); vòng XOR 32 byte bằng bytecode. 1000 vòng = 6000 lệnh `md.*`, 4000 lần nén.

**Mỗi lệnh APDU chạy PBKDF2 bao nhiêu lần?**

| Lệnh | Số lần PBKDF2 | Vì sao |
|---|---|---|
| Cài applet | 1 (PIN quản trị) + 1 nếu có PUK quản trị | nạp `admin`, `adminPukHash` |
| `INIT_CARD` | 2 | PIN, PUK (RK **không** qua KDF) |
| `VERIFY_PIN` | 1 | tính DK vừa để đối chiếu vừa để lấy KEK |
| `CHANGE_PIN` | 2 | PIN cũ, rồi PIN mới |
| `UNBLOCK_PIN` | 2 | PUK, rồi PIN mới |
| `RESET_PIN_ESCROW` | 1 | chỉ PIN tạm mới |
| `TOPUP`, `PAY` | 1 | kiểm PIN gửi kèm lệnh |
| `VERIFY_ADMIN` | 1 | |
| `UNBLOCK_ADMIN` | 2 | PUK quản trị, rồi PIN quản trị mới |

Mọi PBKDF2 chạy **ngoài** giao dịch (`beginTransaction` chỉ bao các lần ghi EEPROM), vì giao dịch Java Card chỉ nên giữ các lần ghi bền.

---

## 7. Từ DK ra hai giá trị: giá trị đối chiếu và KEK

Một DK, hai việc khác nhau, nên băm DK **kèm một chữ cái tách miền**:

```
giá trị đối chiếu  =  SHA-256( 'P' ‖ DK )          → OwnerPIN.update()   → nằm lại EEPROM
KEK                =  SHA-256( 'K' ‖ DK )[0..16]   → khóa AES-128 tạm    → bọc / mở DEK, xong là xóa
giá trị kiểm RK    =  SHA-256( 'E' ‖ RK )          → escCheck            → nằm lại EEPROM
```

**Vì sao tách?** Giá trị đối chiếu **nằm trong EEPROM** (để `OwnerPIN` so sánh), còn KEK là thứ mở DEK. Nếu hai thứ là một, kẻ chép được EEPROM đã có luôn khóa mở DEK, **không cần dò PIN**. Băm với `'P'` và `'K'` khác nhau, biết cái này không suy ra được cái kia (SHA-256 một chiều), và DeepTest kiểm đúng điều đó: *"KEK(PIN) khác giá trị kiểm tra PIN (tách miền băm 'K' / 'P')"*.

Còn một ý ít người để ý: `verifyPin` chạy **một** PBKDF2 duy nhất rồi dùng DK cho cả hai việc (so PIN, mở DEK), nên PIN đúng không tốn gấp đôi thời gian.

---

## 8. Mã hóa dữ liệu: AES-CBC, IV và đệm M2

![Hình 5. AES-CBC với IV = IV_gốc ⊕ số khối, và AES-ECB để bọc khóa](hinh/h05-cbc-iv-so-khoi.svg)

**Dữ liệu** (INFO, CONTACT, PHOTO) mã bằng **AES-128-CBC**, mỗi **khối 240 byte** (= 15 khối AES) là **một dây CBC riêng** (vừa một APDU):

- `IV_gốc`: 16 byte ngẫu nhiên, thẻ sinh **mỗi lần ghi khối số 0** của một đối tượng, lưu ở `objIv[obj*16]` (EEPROM).
- `IV_k = IV_gốc` với **chỉ byte cuối (byte 15)** XOR với số thứ tự khối `k` (`makeIv`: `tmp[OFF_IV+15] ^= chunk`). Ví dụ `IV_gốc` kết thúc bằng `C3` thì khối 0, 1, 2 có IV kết thúc bằng `C3`, `C2`, `C1`.
- **Đệm ISO/IEC 9797-1 phương pháp 2 (M2)** do **máy tính** làm (`CardCrypto.pad`): thêm `0x80` rồi `0x00` cho tròn bội 16, luôn thêm ít nhất 1 byte (`(len/16+1)*16`). Thẻ **chỉ nhận độ dài bội 16**, khác thì trả `6700`. Ví dụ `"Hà Nội"` (9 byte UTF-8): `48 C3 A0 20 4E E1 BB 99 69` ‖ `80 00 00 00 00 00 00` = 16 byte.
- Ghi khối `k>0` phải **nối tiếp** khối trước (thẻ so `off != objLen`, sai trả `6B00`).
- Thẻ **giải mã tại thẻ** rồi gửi bản rõ ra đầu đọc (không có kênh bảo mật): bảo vệ ở đây là dữ liệu **khi nằm trong EEPROM / khi mất thẻ**, không phải khi đang trên dây.

**Vì sao khác IV cho mỗi khối?** Hai khối giống hệt nhau (ví dụ hai ảnh có vùng trắng giống nhau) mà cùng khóa, cùng IV thì cho **bản mã giống nhau**, lộ cấu trúc. IV khác nhau theo số khối làm bản mã khác dù bản rõ giống.

**Vì sao DEK, KEK lại dùng ECB?** `dekByPin = AES-ECB(KEK, DEK)`: đây là **đúng một khối 16 byte, ngẫu nhiên hoàn toàn**. ECB chỉ có điểm yếu khi mã **nhiều khối giống nhau**; một khối ngẫu nhiên thì không có mẫu nào để lộ, và không cần IV (đỡ phải lưu thêm). (Đây là cách bọc khóa đơn giản, không phải chuẩn AES Key Wrap RFC 3394.)

**Kích thước thật:** INFO tối đa 480 B (2 khối), CONTACT 240 B (1 khối), PHOTO 7680 B (32 khối). Tổng tối đa **35 khối**. Ảnh trong test dài 21 khối. `app.photo.maxBytes=7600` để sau đệm còn ≤ 7680.

---

## 9. Đổi PIN = bọc lại khóa

![Hình 6. Đổi PIN là bọc lại DEK](hinh/h06-doi-pin-boc-lai.svg)

`CHANGE_PIN` (INS 0x22, dữ liệu `[Lold][PIN cũ][Lnew][PIN mới]`) làm theo thứ tự (hàm `changePin`, dòng 495):

1. `checkSecret(pin, 'N', PIN cũ)`: PBKDF2 PIN cũ, so với `OwnerPIN`. Sai thì trừ lượt, trả `63Cx` / `6983`.
2. `dkToKek()` → `unwrapDek(dekByPin)`: **mở DEK** vào khóa RAM.
3. (Chỉ lần đổi PIN đầu tiên) nếu PIN mới **giống** PIN cũ: `dek.clearKey()` và trả `6A80` ("đổi mà không đổi là vô nghĩa").
4. `rewrapDekWithNewPin(…, reopen = true, mustChange = false)`:
   - ngoài giao dịch: `deriveDk` PIN mới → `dkToKek` → `wrapDekInto(tmp)` → `dkToVerifier`;
   - **trong giao dịch** `beginTransaction … commitTransaction`: ghi `dekByPin` mới, `pin.update(...)`, `pinMustChange = false`;
   - `pin.check(...)` mở lại phiên bằng PIN mới (vì `update` bỏ cờ đã xác thực); xóa `tmp`.

**Thay đổi mỗi lần đổi PIN:** `dekByPin` 16 B + `OwnerPIN` 32 B + 1 cờ ≈ **49 byte**. Không đụng: `dekByPuk`, `dekByEsc`, DEK, 35 khối dữ liệu, IV, ví, nhật ký. Nếu mất điện giữa chừng: giao dịch bị hủy, PIN **cũ vẫn còn nguyên**, không có trạng thái nửa nọ nửa kia.

| | Cách ngây thơ (khóa = f(PIN)) | Cách của nhóm (DEK + hộp) |
|---|---|---|
| Đổi PIN ghi | cả 35 khối + IV | **49 byte** |
| Số APDU | ≥ 35 | 1 (`CHANGE_PIN`) |
| Mất điện giữa chừng | dữ liệu nửa cũ nửa mới, **không đọc lại được** | giao dịch hủy, PIN cũ còn |
| Quên PIN | mất sạch dữ liệu | mở bằng hộp PUK / escrow |

`UNBLOCK_PIN` và `RESET_PIN_ESCROW` **dùng chung** `rewrapDekWithNewPin`, chỉ khác tham số: mở DEK từ hộp khác (`dekByPuk` / `dekByEsc`), `reopen = false`, và `mustChange` = `false` (PUK) hay `true` (escrow). Chi tiết luồng ở [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md).

---

## 10. Khóa trường, escrow và ảnh trong CSDL

![Hình 7. Khóa trường: RK từng thẻ và ảnh mã hóa trong CSDL](hinh/h07-khoa-truong-rk-anh-db.svg)

**Khóa trường** là một file `escrow.key` (một dòng `SBC-SCHOOL-KEY-V1 ` + 64 ký tự hex = 32 byte), tự sinh ở **lần chạy đầu** nằm cạnh `app.properties`, **đã đưa vào `.gitignore`** (cấu hình đường dẫn bằng `app.escrow.keyFile`). Từ khóa trường `K` có hai nhánh:

| Nhánh | Công thức | Dùng để |
|---|---|---|
| **RK** của từng thẻ | `HMAC-SHA256(K, "ESC1\|" ‖ số_thẻ ‖ "\|" ‖ nonce)` lấy 16 byte đầu (`SchoolKey.escrowKey`) | bọc DEK vào `dekByEsc` lúc phát hành; admin tính lại khi cấp lại PIN |
| **Khóa ảnh** | `HMAC-SHA256(K, "PHOTO1")` lấy 16 byte đầu | mã hóa ảnh sinh viên trong CSDL bằng **AES-128-GCM** |

- **Nonce** = 8 byte ngẫu nhiên (16 hex, `SchoolKey.newNonce`), lưu ở `the.escrow_nonce`, **không bí mật**. Có nonce thì hai lần cấp thẻ cho cùng một số thẻ vẫn ra RK khác nhau.
- Thẻ chỉ giữ `dekByEsc` và `escCheck = H('E' ‖ RK)`. **Thẻ không giữ RK**. Lúc `RESET_PIN_ESCROW`, thẻ kiểm `H('E'‖RK_gửi_xuống)` có khớp `escCheck` **trước** khi giải mã (sai thì `6984`, chưa đụng gì). Lý do: giải mã bằng khóa sai vẫn "thành công" ra một DEK rác, ghi đè `dekByPin` bằng nó là **mất dữ liệu vĩnh viễn**.
- RK là khóa AES ngẫu nhiên 128 bit nên **dùng thẳng làm KEK, không qua KDF** (KDF chỉ cần cho thứ yếu như PIN).
- **Ảnh trong CSDL:** `"SBC1" ‖ IV(12) ‖ ciphertext+tag(16)`, AAD = mã sinh viên, nên ảnh của người này không "cắt dán" sang dòng người khác được (GCM báo lỗi). Ảnh cũ chưa mã hóa vẫn đọc được (`isEncryptedPhoto` nhận ra bằng 4 byte `SBC1`; ảnh JPEG thật bắt đầu `FF D8`).
- **Mất `escrow.key`**: thẻ vẫn dùng bình thường, nhưng **mất khả năng cấp lại PIN bằng escrow** và **không đọc được ảnh trong CSDL**. Phải **sao lưu riêng** (không đưa vào git, không để chung chỗ với CSDL).
- `fingerprint()` = 8 ký tự hex đầu của SHA-256(K): để hai máy đối chiếu cùng khóa mà không lộ khóa.

---

## 11. Khóa sống ở đâu và bị xóa khi nào

| Thứ | Loại bộ nhớ | Xóa khi nào |
|---|---|---|
| `dek`, `kek` (khóa AES) | RAM kiểu **`TYPE_AES_TRANSIENT_DESELECT`** (nếu thẻ không có kiểu này thì khóa bền + `clearKey()` trong `deselect()`) | bỏ chọn applet (`deselect()` gọi `dek.clearKey()`, `kek.clearKey()`); `kek.clearKey()` ngay sau mỗi lần bọc/mở |
| `tmp[240]`, `kdf[256]` | RAM **`CLEAR_ON_RESET`** | `Util.arrayFillNonAtomic(...,0)` **bằng tay** ngay sau khi dùng; JCRE xóa khi reset thẻ |
| Cờ "đã xác thực" của `OwnerPIN` | RAM, do JCRE quản | `pin.reset()`, `puk.reset()`, `admin.reset()` trong `deselect()`; mất khi reset |
| Bộ đếm sai của `OwnerPIN` | **EEPROM** (bền) | `update()` hoặc đúng PIN thì về đầy |
| `dekByPin` … `dekByEsc`, `salt`, `escCheck` | EEPROM | ghi đè khi đổi |

**Vì sao `tmp` và `kdf` là `CLEAR_ON_RESET` mà không phải `CLEAR_ON_DESELECT`?** Hàm tạo applet cần dùng `tmp` để băm PIN quản trị **trong lúc cài đặt**, khi đó applet **chưa được chọn**; truy cập mảng `CLEAR_ON_DESELECT` lúc ấy sẽ lỗi. Vì vậy nhóm chọn `CLEAR_ON_RESET` và **tự tay xóa** mọi thứ nhạy cảm ngay sau khi dùng (`wipeDk`, `arrayFillNonAtomic`, `kek.clearKey`). Giải thích ở `03-thiet-ke.md` mục 2.2.

> Đề cương có thể ghi "CLEAR_ON_DESELECT" cho khóa phiên; trong code thật khóa phiên dùng **`TYPE_AES_TRANSIENT_DESELECT`** (kiểu khóa), còn mảng `tmp`/`kdf` là `CLEAR_ON_RESET`. Nói đúng tên khi bị hỏi.

**Giới hạn của mô phỏng (SIM-02):** `reset()` của jCardSim **không** xóa phiên PIN/admin, nên không chứng minh được "rút nguồn thì mất phiên" bằng giả lập. Đường `deselect()` đã được kiểm (DeepTest mục 6). Phải thử trên JCIDE / thẻ thật.

---

## 12. Đối chiếu độc lập bằng JDK

Để chắc là **hàm `deriveDk` tự cài trên thẻ đúng**, nhóm không tin test do chính mình viết gọi lại chính mình. `DeepTest.secCrypto` (dòng 576) **tính lại bằng JDK** (`SecretKeyFactory "PBKDF2WithHmacSHA256"`, `Cipher AES/ECB`, `AES/CBC`) và so với dữ liệu lấy ra từ thẻ giả lập:

| Kiểm tra (DeepTest mục 4) | Kết quả 18/12/2026 |
|---|---|
| Số vòng PBKDF2 trên thẻ = 1000 và `GET_STATUS` báo đúng số đó | OK |
| `OwnerPIN(PIN) = SHA-256('P' ‖ PBKDF2(PIN, salt‖'N', 1000))` (JDK tính) | OK |
| `OwnerPIN(PUK) = SHA-256('P' ‖ PBKDF2(PUK, salt‖'U', 1000))` | OK |
| Cùng chuỗi PIN, khác vai trò N/U/A/B → DK khác nhau | OK |
| PBKDF2 1 vòng khác 1000 vòng (số vòng thật sự được áp dụng) | OK |
| `dekByPin = AES-ECB(SHA-256('K'‖DK_PIN)[0..16], DEK)`, tương tự PUK | OK |
| KEK(PIN) khác giá trị đối chiếu PIN (tách miền) | OK |
| INFO và PHOTO (21 khối) giải được bằng AES-CBC độc lập với IV = byte 15 ⊕ số khối | OK |

Muốn tự tin hơn, bạn tự chạy 5 dòng này (JDK, không cần thẻ) và so với bảng ở mục 6:

```java
byte[] salt = new byte[16]; for (int i = 0; i < 16; i++) salt[i] = (byte) i;
byte[] s = java.util.Arrays.copyOf(salt, 17); s[16] = 0x4E;                      // role 'N'
byte[] dk = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    .generateSecret(new javax.crypto.spec.PBEKeySpec("111111".toCharArray(), s, 1000, 256)).getEncoded();
// dk phải bằng 45d4554bda933736...957b
```

Ý nghĩa: hai bản cài **viết độc lập** (applet tự cài, JDK dựng sẵn) cho cùng từng bit, nên hàm tự cài không thể "sai mà vẫn tự khớp với chính nó".

---

## 13. Tấn công và giới hạn: nói thật với cô

| Mã | Điều phát hiện | Mức | Hậu quả thật | Giảm nhẹ hiện có | Còn lại |
|---|---|---|---|---|---|
| **F-11** | Có bản sao EEPROM thì dò PIN offline được: `DeepTest2.secOffline` **tìm ra PIN `123456` trong một cửa sổ** thử | TB (thiết kế) | PIN 6 số ≈ 20 bit; mỗi lần thử 1 PBKDF2 1000 vòng, ≈ 0,27–0,32 ms trên PC → 10⁶ PIN ≈ **271–319 s một luồng**; nhiều luồng/GPU nhanh hơn. PUK 8 số ≈ 4,8 nghìn lần thử/s → 10⁸ ≈ 5,8 giờ một luồng | PBKDF2 (chậm ~1000 lần so với bản cũ); đọc EEPROM thẻ thật khó | **Độ mạnh dữ liệu = độ mạnh PIN × số vòng**, không phải AES-128. Tăng vòng, PIN dài hơn |
| **F-12** | Thẻ nhận PIN = PUK, và PIN yếu (0000, 1234, 111111) | Thấp | Người đoán đúng PIN yếu mở được dữ liệu. **Không** làm DK trùng nhau (vai trò khác → DK khác) | `PinPolicy` chặn ở **phần mềm** (7 luật) | Applet tự không chặn. Thẻ gắn vào phần mềm khác (hoặc APDU thẳng) thì lọt |
| **F-13** | Dữ liệu AES-CBC **không có MAC**: lật 1 bit ở bản mã khối 0 thì thẻ vẫn trả dữ liệu, khối 0 thành rác, khối 1 bị lật đúng bit đó (kẻ tấn công điều khiển được) | Thấp (cần ghi được EEPROM) | Sửa trộm dữ liệu mà không bị phát hiện, trừ khi phá byte đệm cuối | Đệm M2 báo lỗi khi byte cuối hỏng | Cần AES-GCM hoặc HMAC; Java Card 2.2.2 không có GCM |
| **SIM-01** | jCardSim trả **cùng một dãy ngẫu nhiên** cho mọi thẻ mới | Giới hạn mô phỏng | Hai thẻ giả lập có salt, DEK **trùng** | Thẻ thật có RNG thật | Không phải lỗi applet |
| **SIM-02** | jCardSim `reset()` không xóa phiên (mục 11) | Giới hạn mô phỏng | Không chứng minh được xóa phiên khi rút nguồn | `deselect()` đã test | Thử JCIDE/thẻ thật |
| **Escrow = cửa hậu có kiểm soát** | Ai có `escrow.key` **và** vào được CSDL (số thẻ, nonce) và cắm thẻ + biết PIN quản trị thẻ thì cấp lại PIN, **đọc được dữ liệu** | Thiết kế | Đổi lấy tiện lợi (quên PIN không mất dữ liệu) | RK sai thì `6984`; cần PIN quản trị thẻ; để lại dấu vết: `the.ngay_kich_hoat` về `NULL` và chủ thẻ bị ép đổi PIN ở lần dùng sau | Bảo vệ `escrow.key` như khóa gốc: sao lưu riêng, hạn chế người truy cập |
| **Lộ `escrow.key`** | Kẻ có file + CSDL tính được RK của **mọi** thẻ | Cao nếu xảy ra | Kèm thẻ vật lý + PIN quản trị thẻ mới đọc được; ảnh trong CSDL giải mã được | `.gitignore`; quyền file | Muốn xoay khóa phải cấp lại **tất cả** thẻ |
| **Mất `escrow.key`** | Không cấp lại PIN bằng escrow, không đọc ảnh CSDL | Vận hành | Thẻ vẫn dùng bình thường | Sao lưu riêng | Còn đường PUK |

> **Kết luận nên nói:** thiết kế bảo vệ tốt trước kẻ chỉ có thẻ và đầu đọc (3 lần sai là khóa), chống được nhiều ca "nhặt được thẻ". Với kẻ **có cả EEPROM** thì độ mạnh là PIN × số vòng PBKDF2; nhóm **biết và ghi lại** (F-11) chứ không giấu.

---

## 14. Cô bắt sửa code ngay tại chỗ

| Cô bảo | Sửa ở đâu | Hậu quả / nhớ làm |
|---|---|---|
| **Đổi số vòng PBKDF2** (ví dụ 1000 → 2000) cho **thẻ giả lập** | `host/app.properties`: `card.sim.kdfIter=2000` (`AppConfig.simKdfIter()` → `SimCardChannel` nạp vào tham số cài đặt thứ 3) | Chỉ có tác dụng với **thẻ mới** (cài lại applet). Chạy lại: thoát app, mở lại để có thẻ trắng |
| Đổi số vòng cho **thẻ thật** | Tham số cài đặt thứ 3 trong JCIDE: `PIN QT` ‖ `00` ‖ `PUK QT` ‖ `00` ‖ `2000` (chữ số ASCII). Không có PUK quản trị: `PIN 00 00 2000` | Phải nằm trong 1..10000 và tối đa 5 chữ số, nếu không `6A80` và **không cài được** |
| Đổi **mặc định** khi không truyền tham số | `StudentCard.java` dòng 115: `KDF_ITER_DEFAULT = 1000` (và `KDF_ITER_MAX = 10000` dòng 116) | Build lại CAP (`applet\build-cap.cmd`); nạp lại thẻ; sửa test `DeepTest` dòng 591 (đang khẳng định `iter == 1000`) |
| **Số vòng gắn với thẻ suốt đời** | `kdfIter` ghi lúc cài; không có lệnh đổi | Thẻ đã phát hành **giữ số vòng cũ**. Muốn đổi: cài lại applet (thẻ trắng), **cấp lại thẻ**. Không đổi số vòng giữa chừng được vì PIN/PUK hiện có đều đã dẫn xuất bằng số vòng cũ |
| Đổi **độ dài khóa** AES-128 → 256 | Hiện dùng `KeyBuilder.LENGTH_AES_128` và `KEY_LEN = 16` (dòng 85). API Java Card 2.2.2 có `LENGTH_AES_256` nhưng chip có hỗ trợ không là tùy thẻ; **nhóm chưa thử** | Các chỗ phải đổi: `KEY_LEN`, `buildSessionKey`, độ dài `dekByPin/Puk/Esc`, `ESCROW_KEY_LEN`, `RK` 16 → 32 ở `SchoolKey.escrowKey`, KEK lấy 32 byte của `H('K'‖DK)` ở `dkToKek`, và test `secCrypto` (đang cắt `[0..16]`). Phải thử trên thẻ thật trước khi hứa |
| Dùng **HMAC-SHA1** thay SHA-256 | `hmac()` dùng `md` chọn ở hàm tạo (dòng 286: `ALG_SHA_256`, dự phòng `ALG_SHA` ở dòng 288). Đổi sang `ALG_SHA` thì `hashLen = 20` | Số khối XOR `hashLen` tự đổi; DK ngắn lại 20 byte; KEK vẫn lấy 16 byte. **Yếu hơn**, và phải sửa `DeepTest.pbkdf2()` (JDK `PBKDF2WithHmacSHA1`) cùng `hashDk()`. Thẻ cũ không dùng chung được |
| Thêm **pepper** (một bí mật chung ngoài thẻ) | Ghép thêm một hằng vào `S` ở `deriveDk` (hoặc vào mật khẩu `P` trước khi nạp ipad/opad) | Hằng phải có ở **mọi nơi gọi** (`checkSecret`, `setSecret`, `rewrapDek...`). Thẻ cũ **mở không được** nếu đổi giữa chừng. Không bảo vệ gì khi kẻ tấn công cũng chép được applet (pepper nằm trong code) |
| Đổi **domain** `'P'`, `'K'`, `'E'` | `DOM_VERIFY`, `DOM_KEK`, `DOM_ESCROW` (dòng 108–110) | Thẻ cũ không mở được; sửa test `secCrypto` |
| Đổi độ dài **salt** | `SALT_LEN` (dòng 84) | `SALT_LEN + 5` phải ≤ 32 (vùng `KD_IN` 192..223 rồi tới `KD_MID` 224), tức `SALT_LEN` ≤ 27 |
| Thêm vai trò mới | thêm `ROLE_*` (byte khác 4E/55/41/42) | gọi `deriveDk(ROLE_..., ...)` |

**Test phải chạy lại sau khi sửa** (xem mục 18 cách chạy): `FeatureTest` (mục "KDF (PBKDF2) và khóa PIN"), `DeepTest` (mục 4 `secCrypto`), `DeepTest2` (`secOffline` đo lại thời gian dò), `SimTest`, và `applet\build-cap.cmd` (kiểm CAP). Nhớ: **jCardSim đo thời gian rất khác thẻ thật**.

**Mẹo thi:** trước khi sửa hãy hỏi lại cô "thẻ đã phát hành có phải còn dùng được không?". Câu trả lời sẽ quyết định bạn sửa hằng (thẻ mới) hay cần cả đường chuyển đổi.

---

## 15. Nếu cô hỏi…

| # | Câu hỏi | Trả lời ngắn (nói được trong 20 giây) |
|---|---|---|
| 1 | Khóa mã hóa dữ liệu lấy ở đâu? PIN có phải khóa không? | DEK 16 byte ngẫu nhiên do **thẻ** sinh lúc `INIT_CARD`. PIN **không** phải khóa; PIN chỉ dẫn xuất ra khóa mở "hộp" chứa DEK |
| 2 | Vì sao không dùng PIN làm khóa AES? | Không gian PIN 6 số chỉ ≈ 2²⁰; và đổi PIN sẽ buộc mã hóa lại cả 35 khối dữ liệu (mục 3) |
| 3 | Đổi PIN thì dữ liệu có phải mã lại không? | Không. Chỉ **bọc lại DEK** bằng KEK mới (≈ 49 byte), trong một giao dịch nguyên tử (mục 9) |
| 4 | Quên PIN thì sao? Quên cả PUK thì sao? | PUK mở hộp `dekByPuk`. Quên cả hai: admin dùng RK (từ `escrow.key` + số thẻ + nonce) mở `dekByEsc`. Cả hai cách **giữ nguyên DEK** nên dữ liệu cũ còn |
| 5 | KDF là gì, vì sao chọn PBKDF2? | Hàm dẫn xuất khóa, **làm chậm** đoán mò. Java Card 2.2.2 chỉ có SHA-256, nên tự cài PBKDF2-HMAC-SHA256; Argon2 cần quá nhiều RAM |
| 6 | Có dùng sẵn thư viện PBKDF2 trên thẻ không? | Không có. Tự cài `hmac()` và `deriveDk()` từ `MessageDigest`, **đối chiếu độc lập với JDK** cho kết quả trùng từng bit |
| 7 | Salt để làm gì? Lấy ở đâu? | Chặn bảng dò chung. `salt_thẻ` 16 B sinh lúc **cài applet**, giữ suốt đời, nối thêm 1 byte vai trò (N/U/A/B) |
| 8 | Vì sao có chữ `'P'`, `'K'`, `'E'` khi băm DK? | **Tách miền**: giá trị đối chiếu (nằm EEPROM) và KEK (mở DEK) khác nhau, biết cái này không suy ra cái kia |
| 9 | Số vòng bao nhiêu? Tăng lên thì sao? | Mặc định **1000**, tối đa **10000**. Tăng vòng thì dò chậm hơn nhưng **mọi lệnh PIN** cũng chậm hơn (trên thẻ thật cần đo). Gắn với thẻ suốt đời |
| 10 | Vì sao DEK dùng CBC mà bọc khóa dùng ECB? | Dữ liệu dài, nhiều khối → CBC. Khóa 16 byte ngẫu nhiên = đúng 1 khối → ECB không có mẫu để lộ, không cần IV |
| 11 | IV tính thế nào? | `IV_gốc` ngẫu nhiên mỗi lần ghi khối 0, byte 15 XOR số khối (`makeIv`). Mỗi khối 240 B là một dây CBC riêng |
| 12 | Escrow là gì? Có phải cửa hậu không? | Hộp thứ ba bọc bằng RK. **Có**, là cửa hậu **có kiểm soát**: cần `escrow.key` + CSDL + PIN quản trị thẻ; đổi lại quên PIN không mất dữ liệu. Phải bảo vệ `escrow.key` |
| 13 | Thẻ có lưu RK không? | Không. Thẻ chỉ lưu `dekByEsc` và `H('E'‖RK)`. RK tính lại từ khóa trường, số thẻ và nonce |
| 14 | Sao thẻ kiểm RK **trước** khi mở DEK? | Mở bằng khóa sai ra DEK rác; ghi đè `dekByPin` bằng nó là mất dữ liệu vĩnh viễn. Kiểm trước, sai thì `6984` và chưa đụng gì |
| 15 | Kẻ chép được EEPROM làm được gì? | Dò PIN offline. PIN 6 số ≈ 20 bit, mỗi lần thử 1 PBKDF2 ≈ 0,3 ms trên PC → 10⁶ PIN cỡ 5 phút/luồng. Đây là F-11, nhóm đã ghi nhận và giảm nhẹ chứ chưa loại bỏ |
| 16 | Dữ liệu có bị sửa trộm được không? | Có thể (F-13): CBC không có MAC, lật 1 bit bản mã sẽ lật đúng bit tương ứng ở khối sau mà thẻ không báo. Cần GCM/HMAC (Java Card 2.2.2 không có GCM) |
| 17 | Khóa trong RAM thẻ xóa khi nào? | DEK/KEK là khóa AES kiểu `TRANSIENT_DESELECT` + `clearKey()` trong `deselect()`; `tmp`, `kdf` xóa tay ngay sau khi dùng |
| 18 | Ảnh trong CSDL mã hóa kiểu gì? | AES-128-**GCM**, khóa = `HMAC(K_trường,"PHOTO1")[0..16]`, AAD = mã SV. Có thẻ xác thực nên sửa/cắt dán là lỗi |
| 19 | Bằng chứng hàm PBKDF2 tự cài là đúng? | `DeepTest.secCrypto` tính lại bằng JDK `PBKDF2WithHmacSHA256` và AES độc lập, so với EEPROM: trùng |
| 20 | Đã chạy trên thẻ thật chưa? | **Chưa.** Chạy jCardSim; CAP build 0 lỗi (9324 B) và Off-card Verifier 0 lỗi; thời gian APDU thật chưa đo |

---

## 16. Tự kiểm tra

1. **Vẽ chuỗi từ PIN tới dữ liệu, ghi tên từng mũi tên.** *Đáp:* PIN → (PBKDF2, salt‖vai trò, N vòng) → DK → (`'K'`) → KEK → (AES-ECB mở `dekByPin`) → DEK → (AES-CBC, IV = IV_gốc ⊕ khối) → INFO/CONTACT/PHOTO; nhánh phụ DK → (`'P'`) → giá trị đối chiếu trong `OwnerPIN`.
2. **Sau khi đổi PIN, byte nào trong EEPROM thay đổi, byte nào không?** *Đáp:* đổi `dekByPin` (16 B), `OwnerPIN` (32 B), cờ `pinMustChange`. Không đổi: `dekByPuk`, `dekByEsc`, `salt`, `kdfIter`, IV, bản mã, ví.
3. **Tại sao PBKDF2 1000 vòng không "an toàn tuyệt đối"?** *Đáp:* PIN 6 số chỉ 10⁶ khả năng; 1000 vòng chỉ nhân công dò lên ~1000 lần: vài phút/luồng trên PC. An toàn dữ liệu = độ mạnh PIN × số vòng.
4. **Hai thẻ cùng PIN `111111` có cùng `dekByPin` không?** *Đáp:* Không: salt thẻ khác (và DEK khác). Ngay trên một thẻ, PIN và PUK cùng chuỗi vẫn ra DK khác vì byte vai trò khác.
5. **Admin gửi sai RK thì chuyện gì xảy ra với dữ liệu?** *Đáp:* thẻ trả `6984`, **chưa mở DEK**, chưa ghi gì, PIN cũ vẫn khóa nguyên như cũ, dữ liệu an toàn (có test: lệch 1 bit vẫn `6984`).
6. **Muốn thẻ mới dùng 5000 vòng thì làm sao? Thẻ cũ có tự đổi theo không?** *Đáp:* truyền `5000` vào tham số cài đặt thứ 3 (hoặc `card.sim.kdfIter=5000` ở giả lập). Thẻ cũ **không** tự đổi, phải cài lại applet và cấp lại thẻ.

---

## 17. Bẫy khi demo / khi bị hỏi

| Bẫy | Cách tránh |
|---|---|
| Nói "thẻ lưu PIN, so khớp rồi mở khóa" | Thẻ **không lưu PIN**. Chỉ lưu giá trị đối chiếu `H('P'‖DK)` và DEK đã bọc |
| Nói "PIN là khóa AES" hoặc "KEK = PIN" | PIN → PBKDF2 → DK → **băm 'K'** → KEK (16 B). Hai lớp |
| Nói "đổi PIN thì mã lại dữ liệu" | **Sai.** Chỉ bọc lại DEK |
| Nói "RK nằm trong thẻ" | **Không.** Thẻ chỉ có `dekByEsc` và `H('E'‖RK)`. RK tính tại máy trường |
| Nói "salt sinh lúc phát hành thẻ" | salt sinh lúc **cài applet**; DEK mới sinh lúc `INIT_CARD` |
| Nói "IV = IV_gốc XOR số khối" mà không nói rõ | Chỉ **byte cuối (byte 15)** bị XOR, 15 byte đầu giữ nguyên |
| Đọc "CLEAR_ON_DESELECT" cho khóa phiên | Đúng là kiểu khóa `TYPE_AES_TRANSIENT_DESELECT`; mảng `tmp`/`kdf` là `CLEAR_ON_RESET` |
| Nói "thẻ thật tính PBKDF2 mất X ms" | **Chưa đo.** Chỉ có số đo PC và jCardSim |
| Nói "Argon2 an toàn hơn nên nhóm dùng" | Argon2 **không chạy được** trên Java Card 2.2.2 (RAM). PBKDF2 là lựa chọn khả thi |
| Quên rằng số vòng gắn với thẻ | Đổi `card.sim.kdfIter` **không** đổi thẻ đã phát hành; chỉ thẻ mới |
| Đưa `escrow.key` thật vào tài liệu, ảnh chụp, git | Chỉ nói "file `escrow.key`"; trong tài liệu không có nội dung nó. Đã `.gitignore` |
| Chạy `run-deep-test.cmd` hay `run-deep-test2.cmd` song song với người khác | Hai file này **xóa `build\`** (`rmdir /s /q`) trước khi biên dịch; chạy cùng lúc dễ đạp lên nhau |

---

## 18. Bản đồ code và cách chạy test

| Việc | File (trong `code/`) | Hàm / hằng |
|---|---|---|
| HMAC tự cài | `applet/src/sinhvien/StudentCard.java` | `hmac` (957) |
| PBKDF2 tự cài | cùng file | `deriveDk` (971), `wipeDk` (996) |
| Từ DK ra giá trị đối chiếu / KEK / giá trị kiểm RK | cùng file | `hashOfDk` (1001), `dkToVerifier` (1010), `dkToKek` (1015), `escrowCheckValue` (1022) |
| Kiểm PIN / PUK, trừ lượt | cùng file | `setSecret` (1031), `checkSecret` (1043), `throwWrongSecret` (1057) |
| Bọc / mở DEK | cùng file | `wrapDekInto` (1065), `unwrapDek` (1073) |
| IV theo khối | cùng file | `makeIv` (1082); ghi/đọc khối: `writeObj` (753), `readObj` (788) |
| Phát hành: sinh DEK, 3 hộp | cùng file | `initCard` (603) |
| Đổi PIN, bọc lại | cùng file | `changePin` (495), `rewrapDekWithNewPin` (581), `unblockPin` (521), `resetPinEscrow` (552) |
| Hằng số | cùng file | `PIN_TRY_LIMIT` 74, `PUK_TRY_LIMIT` 75, `SALT_LEN` 84, `KEY_LEN` 85, `CHUNK` 91, `DOM_*` 108–110, `ROLE_*` 111–114, `KDF_ITER_DEFAULT` 115, `KDF_ITER_MAX` 116, bố cục `tmp`/`kdf` 126–142 |
| Tham số cài đặt (số vòng) | cùng file | hàm tạo `StudentCard(...)` (187) |
| Khóa trường, RK, ảnh CSDL | `host/src/sinhvien/host/SchoolKey.java` | `loadOrCreate`, `fingerprint`, `newNonce`, `escrowKey`, `encryptPhoto`, `decryptPhoto` |
| Đệm M2, ghi / đọc khối 240 B | `host/src/sinhvien/host/CardCrypto.java`, `CardClient.java` | `pad`, `unpad`; `writeObject`, `readObject`, `resetPinEscrow` |
| Số vòng ở phía phần mềm | `host/src/sinhvien/host/AppConfig.java`, `SimCardChannel.java` | `simKdfIter`, hàm tạo `SimCardChannel(…, kdfIter)` |
| Cấu hình | `host/app.properties` | `card.sim.kdfIter`, `card.sim.adminPin`, `card.sim.adminPuk`, `app.escrow.keyFile` |
| Test PBKDF2, khóa, escrow | `test/src/FeatureTest.java`; `test/src/DeepTest.java` (`secCrypto` 576); `test/src/DeepTest2.java` (`secOffline` 140, `secWeakSecrets` 197, `secIntegrity` 219) | |
| Build CAP + Off-card Verifier | `applet/build-cap.cmd` | đã chạy thật 23/11/2026: 0 lỗi, 0 cảnh báo |

**Cách chạy test (đã chạy 18/12/2026 bằng bản biên dịch riêng, không dùng `.cmd`):**

| Bộ test | Kết quả | Ghi chú |
|---|---|---|
| `FeatureTest` | **126/126** đúng | chạy bằng `code\run-feature-test.cmd` (đã sửa 18/12: lệnh `javac` biên dịch cả `test\src\SimTest.java`, vì `FeatureTest` gọi `SimTest.dropTestDatabase`) |
| `DeepTest` | **170 đúng / 0 sai / 11 điểm yếu** | `run-deep-test.cmd` **xóa `build\`** trước khi chạy |
| `DeepTest2` | **32 đúng / 0 sai / 5 điểm yếu** (SIM-02, F-11, F-12, F-13, F-14) | biên dịch chung `DeepTest.java`; cũng xóa `build\` |
| `SimTest` | 49 kịch bản applet + thư viện + CSDL | trong `run-test.cmd` |

"PHÁT HIỆN" trong output là điểm yếu **đã chứng minh**, không phải test hỏng; mã thoát 0 nghĩa là không có kiểm tra SAI.

Tiếp theo: [../04-pin-vong-doi/README.md](../04-pin-vong-doi/README.md) (PIN đi qua những trạng thái nào, khóa 3 lần, PUK, escrow bấm nút thế nào) · [../05-phat-hanh-xac-thuc/README.md](../05-phat-hanh-xac-thuc/README.md) (lúc phát hành sinh DEK và RK ra sao). Hình nền tảng về mật mã: [../../kien-thuc/hinh/h05-che-do-cbc-ecb.svg](../../kien-thuc/hinh/h05-che-do-cbc-ecb.svg), [../../kien-thuc/hinh/h10-bo-nho-ben-tam.svg](../../kien-thuc/hinh/h10-bo-nho-ben-tam.svg), [../../kien-thuc/hinh/h01-cau-truc-chip.svg](../../kien-thuc/hinh/h01-cau-truc-chip.svg). Thiết kế: [../../03-thiet-ke.md](../../03-thiet-ke.md) mục 5.1.
