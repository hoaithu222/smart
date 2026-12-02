# Lần 2 (14/12/2026): mã hóa thông tin bằng AES, xác thực thẻ bằng RSA

> Soạn 02/12/2026. Mã đã có đủ trong [StudentCard.java](../code/applet/src/sinhvien/StudentCard.java); kiểm thử trên giả lập đạt (SimTest 49/49, DeepTest 167/0, DeepTest2 31/0 + 4 200 thao tác). **Đã chạy applet đề tài trên JCIDE 7.3.0.0 ngày 02/12 tối**: AES khóa tạm, RSA-1024 (CRT), ảnh nhiều khối, xác thực challenge–response, biên nhận có chữ ký, thẻ giả bị chặn đều chạy đúng; đo ký RSA ~40 ms ([kiem-tra-02-12.md mục 6](kiem-tra-02-12.md#6-nhật-ký-chạy-trên-jcide), video [lan2.mp4](video/lan2.mp4)). Mục 6 dưới đây giữ nguyên để làm lại trên máy khác.

## 1. Yêu cầu

| Nguồn | Nội dung |
|---|---|
| Mốc Lần 2 | Triển khai lưu thông tin và **mã hóa thông tin trên thẻ bằng AES** · **Xác thực thẻ bằng RSA** |
| Đề mẫu | Thông tin trước khi lưu phải được mã hóa (**AES với khóa được tạo ra từ mã PIN**), đổi được thông tin · Nạp, thanh toán: **mỗi lần phải xác thực PIN và dùng RSA hoặc ECC** |
| Thang điểm | Mã hóa được thông tin **1** · Thay đổi mã PIN, mã hóa mã PIN 0,5 · Tạo được cặp khóa RSA 0,5 · Xác thực được theo chức năng 0,5 |

## 2. Hiện trạng

| Ý | Lệnh / dòng | Kiểm thử | JCIDE |
|---|---|---|---|
| DEK ngẫu nhiên, bọc bằng KEK(PIN), KEK(PUK) | `INIT_CARD` [466–474](../code/applet/src/sinhvien/StudentCard.java#L466), `loadKek`/`wrapDekInto`/`unwrapDek` [784–804](../code/applet/src/sinhvien/StudentCard.java#L784) | SimTest, DeepTest | chưa |
| Mã/giải AES-CBC từng khối | `writeObj` [578–582](../code/applet/src/sinhvien/StudentCard.java#L578), `readObj` [603–605](../code/applet/src/sinhvien/StudentCard.java#L603) | SimTest soi EEPROM; DeepTest đối chiếu bằng AES của JDK | chưa |
| PIN băm có salt | `hashSecret`/`setSecret` [749–763](../code/applet/src/sinhvien/StudentCard.java#L749) | SimTest: `OwnerPIN` chỉ giữ 32 byte băm | chưa |
| Cặp khóa RSA trên thẻ | `new KeyPair(ALG_RSA_CRT, 1024)` [212–216](../code/applet/src/sinhvien/StudentCard.java#L212), `genKeyPair()` [480](../code/applet/src/sinhvien/StudentCard.java#L480) | SimTest: 1024 bit, e = 65537 | chưa |
| Lấy khóa công khai | `GET_PUBKEY 31` [498–508](../code/applet/src/sinhvien/StudentCard.java#L498) | có | chưa |
| Xác thực thẻ | `AUTH_CARD 32` [514–527](../code/applet/src/sinhvien/StudentCard.java#L514) | có | chưa |
| Biên nhận có chữ ký | `signReceipt` [731–746](../code/applet/src/sinhvien/StudentCard.java#L731) | DeepTest2: 1 302 biên nhận kiểm chữ ký | chưa |
| Phần mềm kiểm chữ ký | `CardCrypto.verify` (`SHA1withRSA`), `CardSession.refresh`, `CardRepository.recordReceipt` | có | chưa |

## 3. AES: thiết kế và luồng

### 3.1 "Khóa được tạo ra từ mã PIN": vì sao dùng DEK + KEK

| | Mã thẳng bằng khóa sinh từ PIN | DEK ngẫu nhiên bọc bằng KEK(PIN) (nhóm chọn, đã hỏi cô 08/11) |
|---|---|---|
| Đổi PIN | Giải mã + mã lại toàn bộ ~8 KB; mất điện giữa chừng là hỏng | Bọc lại 16 byte DEK + đổi băm PIN trong 1 giao dịch |
| Quên PIN | Mất hết dữ liệu | PUK mở bản DEK thứ hai, dữ liệu còn |
| Đúng yêu cầu "khóa tạo từ PIN"? | Có | Có: không có PIN (hoặc PUK) thì không lấy được DEK |

### 3.2 Công thức

```text
salt       = 16 byte ngẫu nhiên, sinh lúc cài applet (riêng từng thẻ)
KEK(x)     = 16 byte đầu của SHA-256( 'K' ‖ salt ‖ x )          x = PIN hoặc PUK
Băm kiểm x = SHA-256( 'P' ‖ salt ‖ x )                           lưu trong OwnerPIN
DEK        = 16 byte ngẫu nhiên (RandomData.ALG_SECURE_RANDOM), sinh lúc phát hành
dekByPin   = AES-128-ECB( KEK(PIN), DEK )                        lưu EEPROM
dekByPuk   = AES-128-ECB( KEK(PUK), DEK )                        lưu EEPROM
```

- `'K'` (0x4B) khác `'P'` (0x50): giá trị kiểm PIN và khóa bọc DEK **không bao giờ trùng**; biết một cái không suy ra cái kia.
- Bọc DEK dùng **ECB** vì DEK đúng 1 khối 16 byte (ECB một khối không lộ mẫu lặp). Dữ liệu nhiều khối dùng **CBC**.
- Thẻ không có SHA-256 thì applet tự lùi về SHA-1 (20 byte, vẫn đủ lấy 16 byte làm KEK).

### 3.3 Vòng đời DEK

```text
Phát hành (INIT_CARD) : sinh DEK → bọc 2 bản (PIN, PUK) → xóa DEK khỏi RAM
Nhập PIN (VERIFY_PIN) : KEK(PIN) → giải dekByPin → DEK nằm trong khóa TẠM (TYPE_AES_TRANSIENT_DESELECT)
Đọc / ghi thông tin   : dùng DEK trong RAM; cần cả cờ PIN (requireSession)
Bỏ chọn / rút thẻ     : deselect() xóa khóa; JCRE xóa khóa tạm khi reset
Đổi PIN               : PIN cũ mở DEK → bọc bằng KEK(PIN mới) → ghi dekByPin + băm PIN mới trong 1 giao dịch
Quên PIN (UNBLOCK_PIN): KEK(PUK) giải dekByPuk → bọc bằng KEK(PIN mới) → xóa DEK, bắt nhập PIN mới
```

Khóa phiên tạo bằng `buildSessionKey` ([240–248](../code/applet/src/sinhvien/StudentCard.java#L240)): ưu tiên `TYPE_AES_TRANSIENT_DESELECT` (khóa nằm RAM, tự xóa); thẻ không hỗ trợ thì dùng khóa bền và `deselect()` tự `clearKey()`.

### 3.4 Mã hóa từng khối

```text
Máy tính: TLV → đệm 80 00… (bội 16) → khối 240 byte
Thẻ, khối k của đối tượng obj:
   k = 0  → sinh IV gốc 16 byte ngẫu nhiên cho obj (mỗi lần ghi lại từ đầu là IV mới)
   IV_k   = IV gốc, byte cuối XOR k
   bản mã = AES-128-CBC-NOPAD( DEK, IV_k, khối )
   chép bản mã vào infoData / contactData / photoData tại k × 240, rồi cập nhật objLen
Đọc: cùng IV_k, giải trên thẻ, trả bản rõ (còn đệm) → máy tính bỏ đệm, giải TLV
```

- Java Card 2.2.2 chỉ có `ALG_AES_BLOCK_128_CBC_NOPAD` / `ECB_NOPAD` nên **máy tính đệm** (ISO/IEC 9797-1 cách 2), thẻ chỉ nhận bội 16.
- Mỗi khối có IV riêng để đọc/ghi từng khối độc lập (không phải giải từ đầu).
- IV gốc lưu ở `objIv` (64 byte = 4 × 16), không bí mật; bí mật là DEK.

### 3.5 Chứng minh "đã mã hóa" (tiêu chí 1 điểm)

Trên JCIDE không đọc trực tiếp được EEPROM, nên chứng minh bằng 3 lớp:

| Lớp | Cách | Ở đâu |
|---|---|---|
| Mã | Chỉ dòng `aesCbc.init(dek, MODE_ENCRYPT…)` + `doFinal` trước khi `arrayCopy` vào mảng bền | [578–581](../code/applet/src/sinhvien/StudentCard.java#L578) |
| Kiểm thử soi bộ nhớ | SimTest đọc thẳng mảng `infoData`, `photoData` của applet: không có "Vũ Thị Hoài Thu", không có 32 byte đầu của ảnh; `OwnerPIN` không có "123456" | `code\run-test.cmd`, dòng "EEPROM không chứa họ tên…" |
| Kiểm thử độc lập | DeepTest tự giải bản mã bằng AES của JDK với DEK/IV tính lại, khớp bản rõ | `code\run-deep-test.cmd` |
| Hành vi | Chưa nhập PIN thì `READ_OBJ` trả `69 82`; đổi PIN vẫn đọc được; PIN sai không đọc được | Demo |

Nên chụp kết quả hai dòng kiểm thử soi bộ nhớ đưa vào báo cáo Word ([th6 mục 3](../th/th6-mat-ma.md#3-việc-cần-làm)).

### 3.6 Hạn chế phải nói thẳng

| Mã | Hạn chế | Trả lời |
|---|---|---|
| F-11 | Ai có **bản sao toàn bộ EEPROM** dò được PIN 6 số rất nhanh (lần chạy 02/12 đo ~40 ms; ngày 24/11 ~0,2 giây) vì chỉ 1 lần SHA-256 | Đây là đặc điểm của mô hình "khóa từ PIN" trong đề; thẻ thật chống đọc EEPROM; hướng sửa: PIN dài/hỗn hợp, băm lặp |
| F-13 | AES-CBC **không có MAC**: ai ghi được EEPROM lật bit bản mã thì khối sau bị lật đúng bit đó | Hướng sửa: thêm MAC từng khối |
| F-12 | PIN trùng PUK làm hai bản bọc DEK giống nhau | Chặn ở phần mềm |
| SIM-01 | jCardSim cho mọi thẻ cùng dãy ngẫu nhiên (salt/DEK trùng) | Giới hạn giả lập, thẻ thật/JCIDE không bị |

## 4. RSA: thiết kế và luồng

### 4.1 Sinh và lưu khóa

```text
Cài applet : rsaPair = new KeyPair(ALG_RSA_CRT, LENGTH_RSA_1024)   (không hỗ trợ CRT → ALG_RSA)
Phát hành  : rsaPair.genKeyPair()          ← trên thẻ, khóa bí mật không có lệnh nào đọc ra
             GET_PUBKEY → [Lmod(2)][modulus 128][Lexp(2)][exponent 3 = 01 00 01]
Phần mềm   : lưu modulus, exponent (hex) vào bảng `the`, trang_thai ACTIVE; thẻ cũ của mã SV đó → REVOKED
```

Khóa công khai lấy **lúc phát hành, khi thẻ còn ở phòng Đào tạo**. Về sau phần mềm chỉ tin khóa trong CSDL, không tin khóa thẻ đang cắm tự đưa (thẻ giả cũng tự đưa được khóa của nó).

### 4.2 Xác thực thẻ: challenge–response (`AUTH_CARD 32`)

```text
Phần mềm                                   Thẻ
challenge = 16 byte ngẫu nhiên  ── B0 32 00 00 10 <challenge> ──▶
                                           thông điệp = 'A'(41) ‖ Lid ‖ mã SV ‖ challenge
                                           chữ ký = RSA-SHA1-PKCS#1 v1.5 (khóa bí mật)
                                ◀── 128 byte chữ ký, 90 00 ──
khóa = khóa công khai của mã SV trong CSDL (ACTIVE)
SHA1withRSA.verify(khóa, 'A'‖Lid‖mã SV‖challenge, chữ ký)
   đúng → chip xanh "Thẻ thật"; sai → chip đỏ "Không xác thực được", mọi màn bị chặn
```

- Chạy **mỗi lần cắm thẻ** và sau mỗi thao tác làm đổi thẻ (`CardSession.refresh`).
- Challenge mới mỗi lần → chép chữ ký cũ không dùng được (chống phát lại).
- Đưa mã SV vào thông điệp → chữ ký gắn với đúng thẻ của sinh viên đó.
- Tiền tố `'A'` khác tiền tố biên nhận (`01/02/03`) → chữ ký xác thực không dùng giả làm biên nhận được; phần mềm còn từ chối mọi biên nhận có loại ngoài {1, 2, 3} (F-10, đã sửa).

### 4.3 Chữ ký biên nhận: "mỗi lần nạp/thanh toán xác thực PIN và dùng RSA"

```text
TOPUP 51 / PAY 52 : [Lpin][PIN][số tiền(2)][thời gian(4)][nonce(8)]
  thẻ: kiểm PIN (ngay trong lệnh) → kiểm số tiền → giao dịch {số dư, bộ đếm, nhật ký} → ký
  ký : [loại][Lid][mã SV][số tiền(2)][số dư sau(2)][bộ đếm(2)][thời gian(4)][nonce(8)]
  trả: [số dư(2)][bộ đếm(2)][chữ ký 128]
Phần mềm (recordReceipt):
  loại ∉ {1,2,3} → BAD_TYPE ; chữ ký sai → BAD_SIGNATURE ; bộ đếm ≤ bo_dem_cuoi → REPLAY ; còn lại ghi giao_dich, cập nhật bo_dem_cuoi
```

- **PIN**: nằm trong chính lệnh `51/52`, không dựa vào phiên trước (mỗi giao dịch đều nhập PIN).
- **RSA**: thẻ ký biên nhận; phần mềm kiểm bằng khóa CSDL trước khi ghi sổ.
- **Chống lặp**: bộ đếm tăng mỗi giao dịch + `UNIQUE(the_id, bo_dem)` + nonce + thời gian.
- Điểm danh `CHECK_IN 60` cũng ký như vậy nhưng **không cần PIN** (chứng minh có thẻ thật tại máy).

### 4.4 Vì sao SHA-1 trong chữ ký

Java Card 2.2.2 chỉ có `ALG_RSA_SHA_PKCS1` (SHA-1) và MD5 cho chữ ký RSA, không có `ALG_RSA_SHA_256_PKCS1` (đã đối chiếu tài liệu API 2.2.2 ngày 24/11). Nêu là giới hạn nền tảng; lên Java Card 3.x thì đổi.

## 5. Kịch bản demo Lần 2

Chuẩn bị như Lần 1 ([lan-1 mục 3](lan-1.md#3-cấu-hình)); có thể làm tiếp trên thẻ đã phát hành ở Lần 1.

| # | Thao tác | Thấy gì | Chứng minh |
|---|---|---|---|
| 1 | Phát hành thẻ (có ảnh) | 7 bước tick; hộp thoại modulus | Tạo cặp khóa RSA trên thẻ |
| 2 | **Bảo mật thẻ** → Đọc khóa công khai | "Trùng với khóa lưu trong CSDL" | Khóa thẻ = khóa CSDL |
| 3 | SSMS: `SELECT ma_sv, rsa_modulus, trang_thai FROM the` | modulus hex 256 ký tự | Lưu khóa công khai |
| 4 | **Bảo mật thẻ** → Xác thực thẻ | challenge, chữ ký 128 byte, "Chữ ký hợp lệ → THẺ THẬT", thời gian ký | Xác thực bằng RSA |
| 5 | Bấm Xác thực lần nữa | challenge **khác**, chữ ký **khác** | Chống phát lại |
| 6 | Thông tin thẻ → Đọc (PIN) | Ảnh + thông tin | Thẻ giải mã AES khi có PIN |
| 7 | Rút thẻ, cắm lại, Đọc khi chưa nhập PIN (Nhật ký APDU: `B0 41` → `69 82`) | bị chặn | Không có PIN thì không có DEK |
| 8 | Đổi PIN → đọc lại bằng PIN mới | dữ liệu còn | DEK chỉ được bọc lại |
| 9 | Thu ngân: nạp 500, trả 25 | "Chữ ký RSA hợp lệ · đã ghi sổ" | Xác thực theo chức năng |
| 10 | **Thẻ giả**: trong phần mềm bấm Rút thẻ. JCIDE: Shift+F5, Ctrl+F8 (cài lại = thẻ trắng, sẽ sinh khóa RSA mới). Phát hành "lậu" ngoài phần mềm bằng Debug Shell: `/select 4B4D4153560101`, `/send B0200000083837363534333231`, rồi lệnh `INIT_CARD` của [kịch bản Lần 1](kich-ban/lan1-jcide.apdu) với **cùng mã SV** `CT070254`. Phần mềm: Kết nối thẻ | Chip đỏ "CT070254 · Không xác thực được"; vào Thông tin thẻ bị chặn | Thẻ không do phòng Đào tạo phát hành (khóa không khớp CSDL) bị từ chối |
| 11 | Phát hành lại đúng quy trình trên phần mềm | Chip xanh; bảng `the`: dòng cũ `REVOKED`, dòng mới `ACTIVE` | Thu hồi khóa cũ |
| 12 | Chạy `code\run-test.cmd`, chỉ 2 dòng soi EEPROM | `OK EEPROM không chứa họ tên…`, `OK OwnerPIN chỉ giữ giá trị băm 32 byte…` | Đã mã hóa thông tin + PIN |

Bước 10 chưa thử trên JCIDE; trên lý thuyết đúng vì `CardSession.refresh` kiểm chữ ký bằng khóa **trong CSDL** (khóa của lần phát hành trước), còn thẻ vừa INIT có khóa mới. Bước 11: màn Phát hành chỉ nhận thẻ trắng, nên phải Run lại JCIDE trước. Phần mềm **chưa có nút "sửa 1 byte biên nhận"** ([01 mục 5](../01-de-tai.md#5-đối-chiếu-thang-điểm-5-điểm-phần-project) có nhắc), việc này mới có trong bộ test (SimTest: "biên nhận bị sửa số tiền → BAD_SIGNATURE").

## 6. Việc phải làm trước buổi Lần 2

| # | Việc | Vì sao | Cách |
|---|---|---|---|
| 1 | Chạy applet đề tài trên JCIDE (Lần 1 mục 3) | Chưa từng chạy | [lan-1 mục 3.4](lan-1.md#34-kiểm-nhanh-sau-khi-cấu-hình) |
| 2 | Xác nhận thẻ ảo JCIDE nhận `ALG_RSA_CRT` và `TYPE_AES_TRANSIENT_DESELECT` | Bài 6 trên JCIDE chỉ dùng `ALG_RSA` và `TYPE_AES` bền; `StudentCard` có `try/catch` lùi về hai loại đó nhưng nên biết đang chạy loại nào | Phát hành thẻ thành công + `GET_PUBKEY` trả modulus 128 byte là đủ; ghi thời gian sinh khóa |
| 3 | Ghi/đọc ảnh nhiều khối 240 byte trên JCIDE | `writeObj` lấy số byte từ một lần `setIncomingAndReceive()`; bộ đệm APDU < 245 byte sẽ nhận thiếu ([kiem-tra mục 4](kiem-tra-02-12.md#4-rủi-ro-mới-tìm-hôm-nay)) | Phát hành có ảnh ~5 KB, đọc lại so ảnh |
| 4 | Đo thời gian sinh RSA, thời gian ký trên JCIDE | Đưa vào báo cáo; màn Bảo mật thẻ có hiện ms | |
| 5 | Chụp ảnh màn Bảo mật thẻ, Nhật ký APDU trên JCIDE | Ảnh hiện có là giả lập | |
| 6 | Người phụ trách bảo mật trả lời trôi chảy mục 7 | 4/10 điểm vấn đáp | |

## 7. Câu hỏi Lần 2 và trả lời

★ = gần như chắc chắn bị hỏi. `[05-xx]` = câu cùng ý trong [05](../05-on-tap-van-dap.md).

### A. AES

1. ★ **Khóa AES lấy từ đâu? Có đúng "tạo từ PIN" không?** DEK ngẫu nhiên mã dữ liệu; DEK được bọc bằng KEK = 16 byte đầu `SHA-256('K'‖salt‖PIN)`. Không có PIN thì không mở được DEK → đúng yêu cầu. [05-40]
2. ★ **Sao không dùng thẳng khóa sinh từ PIN?** Đổi PIN sẽ phải mã lại toàn bộ; quên PIN là mất dữ liệu. Bảng mục 3.1.
3. **AES mấy bit, chế độ gì, đệm thế nào?** AES-128; dữ liệu CBC, bọc DEK ECB (1 khối); thẻ chỉ có NOPAD nên máy tính đệm `80 00…`. [05-38]
4. **IV lấy ở đâu? Có bí mật không?** IV gốc ngẫu nhiên mỗi lần ghi lại đối tượng, lưu trên thẻ; IV khối = IV gốc XOR số khối. IV không cần bí mật, chỉ cần không lặp với cùng khóa.
5. **Vì sao bọc DEK bằng ECB không sao?** DEK đúng 1 khối, ECB một khối không lộ mẫu; mỗi KEK chỉ bọc 1 giá trị.
6. **Khóa AES nằm ở đâu lúc dùng? Bao giờ mất?** Khóa tạm `TYPE_AES_TRANSIENT_DESELECT` trong RAM; mất khi bỏ chọn applet hoặc reset; `deselect()` còn tự `clearKey()`.
7. **Máy tính có thấy khóa AES không?** Không. Thẻ tự mã/giải; máy tính chỉ thấy bản rõ **sau khi** chủ thẻ nhập PIN.
8. ★ **Chứng minh dữ liệu trên thẻ đã mã hóa?** Mục 3.5: chỉ dòng mã, kiểm thử soi EEPROM, kiểm thử đối chiếu AES bằng JDK, hành vi `69 82` khi chưa có PIN.
9. **Tại sao `'P'` và `'K'` khác nhau?** Nếu giống nhau, ai đọc được giá trị kiểm PIN là có luôn khóa dữ liệu. [05-43]
10. **Quên PIN thì làm sao vẫn giải mã được?** PUK có bản bọc DEK riêng (`dekByPuk`). [05-42]
11. **Đổi PIN giữa chừng mất điện thì sao?** Ghi `dekByPin` + băm PIN mới trong 1 giao dịch: cùng còn hoặc cùng mất. [05-41]
12. **Ảnh có mã hóa không? Mã thế nào?** Có; JPEG ≤ 7,6 KB, đệm, 32 khối 240 byte, mỗi khối CBC với IV riêng. [05-52]
13. **Đọc được EEPROM thì sao?** Dò offline được PIN ngắn (F-11). Nói thẳng + hướng sửa. [05-70]
14. **Dữ liệu có bị sửa lén mà thẻ không biết không?** Có thể nếu ghi được EEPROM: không có MAC (F-13). Hướng sửa: MAC từng khối. [05-71]
15. **Vì sao không dùng `Cipher.ALG_AES_CBC_PKCS5`?** Java Card 2.2.2 không có; chỉ NOPAD.

### B. Mã hóa PIN

16. ★ **"Mã hóa mã PIN" làm thế nào?** Lưu băm `SHA-256('P'‖salt‖PIN)` trong `OwnerPIN`, không lưu PIN. Đây là băm một chiều, không giải ngược. [05-39]
17. **Sao gọi là "mã hóa" mà lại dùng băm?** PIN chỉ cần **so sánh**, không cần lấy lại → băm an toàn hơn mã hóa (không có khóa nào để lộ).
18. **Salt để làm gì?** Hai thẻ cùng PIN khác băm; không dùng bảng tính sẵn.
19. **`OwnerPIN` có tự băm không?** Không; `OwnerPIN` so mảng byte. Applet băm trước rồi đưa bản băm cho `OwnerPIN.update/check`.

### C. RSA

20. ★ **Cặp khóa RSA sinh ở đâu, khi nào? Khóa bí mật có rời thẻ không?** Trên thẻ, lúc phát hành (`genKeyPair`); không có lệnh nào đọc khóa bí mật. [05-44]
21. **RSA bao nhiêu bit? Muốn 2048?** 1024; đổi `LENGTH_RSA_1024` → `2048` nếu thẻ hỗ trợ, chữ ký 256 byte vẫn vừa APDU thường. [05-56]
22. **`ALG_RSA_CRT` là gì? Sao có `try/catch`?** Khóa bí mật dạng CRT (p, q, dp, dq, qInv) ký nhanh hơn; thẻ không hỗ trợ thì lùi về `ALG_RSA` thường.
23. ★ **Phần mềm biết thẻ thật bằng cách nào?** Challenge–response, kiểm bằng khóa đã lưu CSDL lúc phát hành, không tin khóa thẻ tự đưa. [05-45]
24. **Sao không lấy khóa công khai từ thẻ đang cắm để kiểm?** Thẻ giả cũng tự sinh khóa và tự đưa khóa của nó → kiểm luôn đúng, vô nghĩa.
25. **Challenge dài bao nhiêu, sinh ở đâu?** 16 byte (`card.challenge.bytes`, thẻ nhận 8–64), `SecureRandom` trên máy tính.
26. **Thẻ ký thông điệp gì? Vì sao có mã SV và chữ `'A'`?** `'A'‖Lid‖mã SV‖challenge`; mã SV gắn chữ ký với đúng chủ thẻ; `'A'` tách chữ ký xác thực khỏi chữ ký biên nhận.
27. **Chữ ký số làm thế nào?** Băm thông điệp, mã bản băm bằng khóa bí mật (PKCS#1 v1.5). Kiểm: dùng khóa công khai, so bản băm. [05-36]
28. **Sao dùng SHA-1 cho chữ ký?** Java Card 2.2.2 chỉ có `ALG_RSA_SHA_PKCS1` (SHA-1) / MD5 cho RSA. Giới hạn nền tảng.
29. ★ **"Mỗi lần nạp/thanh toán xác thực PIN và dùng RSA" làm thế nào?** PIN trong chính lệnh `51/52`; thẻ ký biên nhận; phần mềm kiểm chữ ký + bộ đếm trước khi ghi sổ. [05-46]
30. **Chống phát lại thế nào?** Challenge mới mỗi lần; biên nhận có nonce, thời gian, bộ đếm; CSDL `UNIQUE(the_id, bo_dem)` và `bo_dem > bo_dem_cuoi`. [05-47]
31. **Sửa số tiền trên biên nhận thì sao?** Chữ ký không khớp → `BAD_SIGNATURE`, không ghi sổ (SimTest có kịch bản).
32. **Chữ ký xác thực có bị dùng làm biên nhận giả không?** Trước 24/11 có (loại `41`, F-10); đã sửa: phần mềm chỉ nhận loại 1, 2, 3. [05-72]
33. **Phát hành lại thẻ thì khóa cũ thế nào?** Bảng `the` chuyển dòng cũ sang `REVOKED`; thẻ cũ không còn xác thực được.
34. **RSA hay ECC? Sao chọn RSA?** Đề cho chọn; RSA có trong Java Card 2.2.2 và đã học ở bài 6; ECC tùy thẻ.
35. **Ký mất bao lâu?** Màn Bảo mật thẻ hiện số ms; ghi số đo trên JCIDE vào báo cáo (chưa đo).

### D. Phản biện

36. **Kẻ cầm thẻ không có PIN làm được gì?** Đọc mã SV (rõ), xác thực thẻ (`AUTH_CARD` không cần PIN), điểm danh (F-04). Không đọc thông tin, không nạp/trả, không đổi PIN.
37. **Mất thẻ thì sao?** Phòng Đào tạo khóa trong CSDL (chip "Đã báo mất") và/hoặc `SET_LOCK 01` khi thẻ được cắm; dữ liệu vẫn mã hóa.
38. **Hai thẻ cùng mã SV?** Chỉ một dòng `the` ACTIVE cho mỗi mã SV; thẻ có khóa khác bị chặn.
