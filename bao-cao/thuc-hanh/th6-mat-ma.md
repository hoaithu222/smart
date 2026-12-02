# TH6 – Mật mã trong Java Card: băm, AES, RSA, áp vào thẻ sinh viên

> Tổng hợp từ: slide bài 6 của cô ([th6-mat-ma-trong-java-card.md](../../smart/docs/th6-mat-ma-trong-java-card.md), 13 slide), bài 4 slide 24 (gói `javacard.security`, `javacardx.crypto`), bài 2 (bảng phiên bản: Java Card 2.2.2 "bổ sung các hàm băm"), bài 1 slide 17, 20 (bộ đồng xử lý mật mã), notes [th/th6](../../th/th6-mat-ma.md), phân tích mã bài [thuc-hanh/phan-tich/th6.md](../../thuc-hanh/phan-tich/th6.md), [03 mục 5](../../03-thiet-ke.md#5-thiết-kế-bảo-mật) và mã `StudentCard`.
> **[Thêm]** = ngoài tài liệu của cô (đặc tả, API Java Card 2.2.2).

## 1. Cốt lõi của bài

Mật mã trên thẻ trả lời 5 câu hỏi bảo mật khác nhau, mỗi câu một công cụ. Nhầm công cụ là sai thiết kế.

| Muốn bảo đảm | Câu hỏi | Công cụ | Đề tài dùng ở |
|---|---|---|---|
| **Bí mật** | Người không có khóa có đọc được không? | Mã hóa khóa bí mật (AES) | Thông tin sinh viên, ảnh |
| **Lưu mật khẩu / PIN** | Thẻ kiểm được PIN mà không giữ PIN? | **Hàm băm** (lưu băm, không mã hóa) | PIN, PUK, PIN quản trị |
| **Toàn vẹn + nguồn gốc** | Dữ liệu có bị sửa? Ai tạo ra nó? | **Chữ ký số** (RSA) | Biên nhận nạp, trả, điểm danh |
| **Xác thực thực thể** | Thẻ đang cắm có phải thẻ thật? | **Thử thách – phản hồi** dùng chữ ký | Mỗi lần cắm thẻ (`AUTH_CARD`) |
| **Không đoán trước** | Giá trị có lặp/đoán được không? | **Số ngẫu nhiên** | salt, khóa DEK, IV; challenge, nonce (máy tính) |

Thẻ thông minh làm được những việc này **ngay trên chip** nhờ **bộ đồng xử lý mật mã** (bài 1 slide 17, 20) chuyên tính modulo, số nguyên lớn: đó là lý do thẻ có thể sinh và giữ khóa bí mật mà không bao giờ đưa ra ngoài.

## 2. Hàm băm (slide 2–5)

### 2.1 Tính chất

| Tính chất | Ý nghĩa | Ví dụ trên slide |
|---|---|---|
| Đầu vào độ dài bất kỳ → đầu ra **độ dài cố định** | MD5 16 byte, SHA-1 20 byte, SHA-256 32 byte | |
| **Một chiều** | Có đầu ra không tìm lại được đầu vào | Máy xay sinh tố: trái cây → nước ép, không có chiều ngược (slide 4) |
| Một đầu vào → **đúng một** giá trị băm | Cùng đầu vào luôn ra cùng kết quả (nhờ vậy dùng để **so sánh** được) | |
| Đầu vào khác → giá trị băm khác; khác 1 chữ thì đầu ra khác hẳn | "runs" / "walks" cho `52ED879E…` / `46042841…` | slide 3 |
| **Có thể xung đột** | Đầu vào khác nhau mà cùng giá trị băm (vì đầu ra hữu hạn) | slide 5 |

**[Thêm]** MD5 và SHA-1 đã bị tìm ra cách tạo xung đột; dùng SHA-256 cho việc mới. SHA-1 vẫn còn trong chữ ký của đề tài vì Java Card 2.2.2 chỉ có chữ ký RSA kèm SHA-1 / MD5 (mục 4.3).

### 2.2 API Java Card

```java
MessageDigest md = MessageDigest.getInstance(MessageDigest.ALG_SHA_256, false);  // tạo MỘT lần trong hàm tạo
md.reset();
md.update(buf, off, n);                       // các đoạn giữa (dữ liệu dài hơn bộ đệm APDU)
short len = md.doFinal(buf, off, n, out, 0);  // đoạn cuối, trả độ dài băm
```

Hằng trong 2.2.2: `ALG_SHA` (SHA-1), `ALG_MD5`, `ALG_RIPEMD160`, `ALG_SHA_256` (và `_384`, `_512` tùy thẻ) **[Thêm]**. Thẻ không hỗ trợ thì `getInstance` ném `CryptoException` → đề tài bắt và lùi về SHA-1 ([201–206](../../code/applet/src/sinhvien/StudentCard.java#L201)).

Đã kiểm trên JCIDE 7.3 (29/11, bài thực hành `HashApplet`): `SHA-1("Fox")` = `DF CD 34 54 BB EA 78 8A 75 1A 69 6C 24 D9 70 09 CA 99 2D 17`, đúng slide 3; SHA-256 chạy được.

### 2.3 Lưu băm hay mã hóa? (trọng tâm bài 6)

**Quy tắc**: cần **lấy lại** dữ liệu gốc → **mã hóa**. Chỉ cần **so sánh** (đúng/sai) → **lưu băm**.

| | PIN / PUK / PIN quản trị | Thông tin sinh viên, ảnh |
|---|---|---|
| Thẻ có cần biết lại giá trị gốc? | **Không**, chỉ cần biết người nhập đúng hay sai | **Có**, phải trả họ tên, ảnh cho phần mềm |
| Cách lưu | **Băm**: `SHA-256('P' ‖ salt ‖ PIN)` trong `OwnerPIN` | **Mã hóa AES-128-CBC** bằng khóa DEK |
| Lấy lại được không | Không ai lấy lại được PIN (kể cả thẻ) | Được, khi có DEK (mở bằng PIN) |
| Nếu kẻ gian đọc được EEPROM | Thấy 32 byte băm; phải **dò** từng PIN | Thấy bản mã; muốn giải phải có DEK → phải có PIN |

Vì sao **không mã hóa PIN** bằng AES:

1. Mã hóa cần khóa; khóa đó phải **nằm trên thẻ** cạnh bản mã PIN → ai đọc được EEPROM thì đọc được cả khóa → coi như lưu rõ.
2. Thẻ không bao giờ cần giải ra PIN, nên khả năng "giải ngược" của mã hóa chỉ là rủi ro thừa.
3. Băm không có khóa nào để lộ.

Tiêu chí điểm "**mã hóa mã PIN**" (0,5) được đáp ứng bằng **lưu băm có salt**; nói rõ khi trình bày: "PIN không được lưu, chỉ lưu giá trị băm một chiều".

**Ba chi tiết làm việc băm PIN an toàn hơn băm "trần":**

| Chi tiết | Mã | Chống |
|---|---|---|
| **Salt** 16 byte ngẫu nhiên riêng từng thẻ | `salt` tạo trong hàm tạo [218](../../code/applet/src/sinhvien/StudentCard.java#L218) | Bảng băm tính sẵn; hai thẻ cùng PIN có băm khác nhau |
| **Tách miền** bằng tiền tố `'P'` (kiểm PIN) và `'K'` (sinh khóa AES) | `DOM_VERIFY`, `DOM_KEK` [91–92](../../code/applet/src/sinhvien/StudentCard.java#L91) | Biết giá trị kiểm PIN không suy ra được khóa dữ liệu |
| **`OwnerPIN`** giữ băm + bộ đếm sai | `checkSecret` [765–773](../../code/applet/src/sinhvien/StudentCard.java#L765) | Dò PIN qua đầu đọc: 3 lần là khóa; bộ đếm không bị giao dịch hoàn tác |

**Giới hạn phải nói thẳng (F-11):** PIN 6 số chỉ có 10⁶ khả năng. Kẻ có **bản sao toàn bộ EEPROM** (salt + băm) dò offline hết trong dưới 1 giây trên PC (đo được trong `run-deep-test2.cmd`). Băm chỉ làm **chậm** việc dò khi PIN đủ dài; với PIN ngắn, bảo vệ thật nằm ở **phần cứng chống đọc trộm** của thẻ và **giới hạn 3 lần** khi dò qua đầu đọc. Hướng sửa: PIN dài hơn/hỗn hợp; băm lặp nhiều vòng nếu thẻ đủ nhanh.

### 2.4 Băm để kiểm toàn vẹn dữ liệu

Lưu kèm `băm(dữ liệu)` giúp phát hiện **hỏng ngẫu nhiên**, nhưng **không** chống kẻ cố ý sửa: kẻ đó sửa dữ liệu rồi tính lại băm. Muốn chống sửa cố ý cần băm **có khóa** (MAC) hoặc **chữ ký**. Đề tài:

- Biên nhận: **chữ ký RSA** (có khóa) → sửa 1 byte là phát hiện.
- Thông tin trên thẻ: AES-CBC **chưa có MAC** (F-13) → ai ghi được EEPROM lật bit bản mã thì khối sau bị lật đúng bit đó mà thẻ không biết. Hướng sửa: thêm MAC cho từng khối.

## 3. Mật mã khóa bí mật: AES (slide 11–13)

> Phân tích sâu có thực nghiệm (tốc độ AES/RSA, khóa từ PIN, 4 chế độ, đệm và "xóa số 0", trao đổi khóa): [aes-va-trao-doi-khoa.md](aes-va-trao-doi-khoa.md).

### 3.1 Tính chất

Một khóa `K_S` cho cả mã hóa và giải mã (slide 11). Ứng dụng: **mã hóa dữ liệu** (slide 12). Ví dụ AES, DES.

| AES | |
|---|---|
| Khối | **128 bit = 16 byte** |
| Khóa | 128 / 192 / 256 bit (đề tài: 128) |
| Khối cuối thiếu | **Đệm** (padding) cho đủ 16 byte (slide 13) |

### 3.2 Chế độ, IV, đệm **[Thêm]**

| | ECB | CBC |
|---|---|---|
| Cách mã | Mỗi khối độc lập | Khối rõ XOR khối mã trước, rồi mã |
| IV | Không | Có, 16 byte, không cần bí mật, **không được lặp** với cùng khóa |
| Hai khối rõ giống nhau | Hai khối mã **giống nhau** (lộ cấu trúc) | Khác nhau |
| Đề tài | Bọc DEK (đúng 1 khối ngẫu nhiên, ECB an toàn) | Mã thông tin, ảnh |

Thí nghiệm `AesApplet` (khóa `00..0F`, rõ 32 chữ `A`): ECB ra hai khối giống hệt `DD4B…A6AE | DD4B…A6AE`; CBC ra hai khối khác nhau.

Đệm: Java Card 2.2.2 chỉ có `ALG_AES_BLOCK_128_ECB_NOPAD`, `ALG_AES_BLOCK_128_CBC_NOPAD` (chế độ tự đệm PKCS#5 có từ 3.x) → **máy tính tự đệm** theo ISO/IEC 9797-1 cách 2: thêm `80` rồi `00…` cho đủ bội 16 (`CardCrypto.pad`). Luôn thêm ít nhất `80` để bỏ đệm không nhầm.

### 3.3 API Java Card

```java
AESKey k = (AESKey) KeyBuilder.buildKey(KeyBuilder.TYPE_AES_TRANSIENT_DESELECT, KeyBuilder.LENGTH_AES_128, false);
k.setKey(src, off);                                   // nạp 16 byte
Cipher c = Cipher.getInstance(Cipher.ALG_AES_BLOCK_128_CBC_NOPAD, false);
c.init(k, Cipher.MODE_ENCRYPT, iv, ivOff, (short) 16);
c.doFinal(in, inOff, len, out, outOff);               // in và out có thể trùng (mã tại chỗ)
```

| Kiểu khóa | Nằm ở | Đề tài |
|---|---|---|
| `TYPE_AES` | EEPROM | lùi về khi thẻ không có khóa tạm |
| `TYPE_AES_TRANSIENT_DESELECT` | RAM, xóa khi bỏ chọn | `dek`, `kek` |
| `TYPE_AES_TRANSIENT_RESET` | RAM, xóa khi reset | — |

Tham số cuối `false` của `getInstance` là `externalAccess`: `true` khi đối tượng phải dùng được lúc applet sở hữu **không được chọn** (gọi qua `Shareable`). Bài 5 mở rộng đã gặp lỗi này trên JCIDE ([TH5](th5-chia-se-tuong-lua.md)).

### 3.4 "AES với khóa tạo ra từ mã PIN": cách đề tài làm

```text
KEK(x)   = 16 byte đầu SHA-256('K' ‖ salt ‖ x)       x = PIN hoặc PUK     ← khóa TẠO TỪ PIN
DEK      = 16 byte ngẫu nhiên, sinh lúc phát hành                          ← khóa MÃ DỮ LIỆU
dekByPin = AES-ECB(KEK(PIN), DEK) ; dekByPuk = AES-ECB(KEK(PUK), DEK)     ← lưu EEPROM
dữ liệu  = AES-CBC(DEK, IV_khối, khối 240 byte)                           ← lưu EEPROM
```

Vì sao hai tầng khóa: đổi PIN chỉ bọc lại 16 byte (không mã lại 8 KB), quên PIN có PUK mở bản bọc thứ hai. Chi tiết luồng: [lan-2 mục 3](../lan-2.md#3-aes-thiết-kế-và-luồng).

**Mã hóa ở đâu?** Có hai cách, đề tài chọn cách 1:

| | 1. Thẻ tự mã (đề tài) | 2. Máy tính mã rồi ghi bản mã xuống thẻ |
|---|---|---|
| Khóa ở đâu | Chỉ trên thẻ, không ra ngoài | Máy tính phải biết khóa |
| Mất thẻ | Không có PIN thì không giải được | Như cách 1 nếu khóa không lưu ở máy |
| Đúng ý "thông tin trước khi **lưu** phải được mã hóa" | Có | Có |
| Yếu | Dữ liệu **rõ** đi qua đầu đọc lúc ghi/đọc (đề tài mã khi lưu, không mã đường truyền) | Phần mềm giữ khóa = điểm yếu mới |

## 4. Mật mã khóa công khai: RSA (slide 6–10)

### 4.1 Tính chất và ba ứng dụng

Cặp khóa có quan hệ toán học: **khóa công khai** (cho mọi người) và **khóa bí mật** (chỉ chủ sở hữu). Không cần trao đổi khóa bí mật trước (slide 6). Ba ứng dụng (slide 7):

| Ứng dụng | Khóa dùng | Slide | Đề tài |
|---|---|---|---|
| Mã hóa / giải mã | Mã bằng **công khai** của người nhận, giải bằng **bí mật** | 8 | Không dùng (không cần gửi bí mật cho thẻ); hướng mở rộng |
| **Chữ ký số** | Ký bằng **bí mật**, kiểm bằng **công khai** | 9 | Biên nhận |
| **Xác thực** | Thẻ ký thử thách bằng **bí mật**, máy chủ kiểm bằng **công khai** đã lưu | 10 | `AUTH_CARD` |

Ví dụ thuật toán: RSA, ECC (slide 7). **[Thêm]** API 2.2.2 có hằng cho ECC (`KeyPair.ALG_EC_FP`, `Signature.ALG_ECDSA_SHA`) nhưng tùy thẻ hỗ trợ; RSA có mặt rộng hơn và là thứ đã chạy trên JCIDE ở bài 6.

### 4.2 Sinh khóa trên thẻ

```java
KeyPair kp = new KeyPair(KeyPair.ALG_RSA_CRT, KeyBuilder.LENGTH_RSA_1024);  // hàm tạo (CRT: ký nhanh hơn)
kp.genKeyPair();                                                             // lúc phát hành
RSAPublicKey pub = (RSAPublicKey) kp.getPublic();
pub.getModulus(buf, off); pub.getExponent(buf, off);                         // chỉ khóa CÔNG KHAI được đọc ra
```

Khóa bí mật **không có lệnh nào đọc ra**. Sinh trên thẻ (không sinh ở máy tính rồi nạp xuống) vì như vậy khóa bí mật **chưa từng tồn tại ngoài chip**.

### 4.3 Chữ ký số (slide 9): ứng dụng thứ hai, phân tích sâu

> Phân tích học thuật đầy đủ (toán RSA, băm và đệm, tạo / thẩm định từng bước, văn bản bị thêm chữ, chối bỏ): [chu-ky-so.md](chu-ky-so.md).

#### 4.3.1 Chữ ký số để làm gì

Chữ ký tay chứng minh "tôi đã duyệt văn bản này". Chữ ký số làm việc đó cho dữ liệu, và mạnh hơn: gắn chặt với **từng byte** nội dung.

| Bảo đảm | Nghĩa | Nhờ đâu |
|---|---|---|
| **Toàn vẹn** | Sửa dù 1 bit nội dung thì chữ ký không còn khớp | Ký trên bản băm của **toàn bộ** thông điệp |
| **Xác thực nguồn gốc** | Chỉ người giữ khóa bí mật tạo được chữ ký kiểm đúng | Khóa bí mật không ai khác có |
| **Chống chối bỏ** | Người ký không chối được "tôi không ký" | Người kiểm chỉ cần khóa công khai, bên thứ ba cũng kiểm được |

Chữ ký số **không** bảo đảm: **bí mật** (nội dung vẫn đọc được), **mới** (chép lại chữ ký cũ vẫn kiểm đúng, xem 4.3.6), **người** ký là ai về mặt con người (chỉ biết là **khóa** đã ký; đề tài bù bằng PIN trong chính lệnh thanh toán).

#### 4.3.2 Quy trình trên slide 9

```text
TẠO CHỮ KÝ (người ký, có Kpriv)                    THẨM ĐỊNH (bất kỳ ai, có Kpub)
M ──Hàm băm──▶ h = H(M)                             nhận (M', S)
h ──"Mã hóa" bằng Kpriv──▶ S                        h1 = "Giải mã" S bằng Kpub
gửi M kèm S  ─────────────────────────────────▶     h2 = H(M')
                                                    h1 == h2 ? → toàn vẹn, đúng nguồn gốc
                                                              : → nội dung bị thay đổi (hoặc sai người ký)
```

Vì sao **băm trước rồi mới ký**:

1. RSA-1024 chỉ xử lý được một khối < 128 byte; thông điệp có thể dài bất kỳ, bản băm thì luôn 20 byte (SHA-1) / 32 byte (SHA-256).
2. Phép tính RSA chậm; băm nhanh. Ký 20 byte thay vì cả thông điệp.
3. Vì ký trên bản băm, **độ an toàn của chữ ký phụ thuộc hàm băm**: nếu tìm được hai thông điệp cùng giá trị băm (xung đột, slide 5), chữ ký của thông điệp này dùng được cho thông điệp kia. Đó là lý do SHA-1 bị khuyên bỏ cho chữ ký mới.

Slide gọi bước ký là "mã hóa bản tóm lược bằng khóa bí mật". Với RSA, về toán đúng là phép lũy thừa bằng khóa bí mật, nhưng trong lập trình **đừng** dùng `Cipher` mã bằng khóa bí mật để "ký": chữ ký có **cách đệm riêng** (mục 4.3.3). Java Card có lớp riêng: `Signature`.

#### 4.3.3 Bên trong một chữ ký RSA: kết quả chạy thật

Cho thẻ giả lập ký thông điệp xác thực rồi "mở" chữ ký bằng khóa công khai (`s^e mod n`), ngày 02/12/2026:

```text
Thông điệp (26 byte): 41 08 43 54 30 37 30 32 35 34 00 11 22 33 44 55 66 77 88 99 AA BB CC DD EE FF
                      'A' Lid "CT070254"                challenge 16 byte
SHA-1(thông điệp)   : 7B 17 EF 95 A2 4D 0C 54 72 2E 47 20 FF DE C9 C4 1B AD A4 3F

s^e mod n (128 byte):
00 01 | FF FF … FF (90 byte) | 00 | 30 21 30 09 06 05 2B 0E 03 02 1A 05 00 04 14 | 7B 17 EF … A4 3F
khối 01  đệm PKCS#1 v1.5   ngăn   DigestInfo: "đây là SHA-1, dài 20 byte" (15)   bản băm (20)
```

| Kiểm | Kết quả |
|---|---|
| 20 byte cuối = SHA-1 của thông điệp | đúng |
| `SHA1withRSA.verify` | `true` |
| Sửa 1 bit thông điệp rồi kiểm | `false` |
| Ký 2 lần cùng thông điệp | **cùng** chữ ký (PKCS#1 v1.5 ký không có yếu tố ngẫu nhiên) |
| Độ dài | chữ ký 128 byte; modulus jCardSim trả 129 byte (thêm `00` đầu) |

So với **mã hóa** RSA PKCS#1 v1.5 (mục 4.5): khối bắt đầu `00 02`, đệm là byte **ngẫu nhiên** khác 0 → mã hai lần ra hai bản mã khác nhau. Chữ ký dùng `00 01` + `FF` cố định → ký hai lần ra cùng chữ ký.

Phép toán: ký `s = m^d mod n` (d bí mật), kiểm `m = s^e mod n` (e = 65537 công khai) rồi so phần đệm + DigestInfo + băm.

#### 4.3.4 Slide 9 ↔ mã đề tài

| Bước trên slide | Đề tài |
|---|---|
| Thông điệp dữ liệu | `[loại][Lid][mã SV][số tiền][số dư sau][bộ đếm][thời gian][nonce]` |
| Hàm băm → bản tóm lược | SHA-1 (bên trong `ALG_RSA_SHA_PKCS1`) |
| Mã hóa bằng **khóa bí mật** → chữ ký | `rsaSig.init(rsaPair.getPrivate(), MODE_SIGN)` → 128 byte ([741–742](../../code/applet/src/sinhvien/StudentCard.java#L741)) |
| Gắn với thông điệp | Thẻ trả `[số dư][bộ đếm][chữ ký]`; máy tính tự dựng lại phần còn lại của thông điệp |
| Tách, giải chữ ký bằng **khóa công khai** → tóm lược 1 | `Signature.getInstance("SHA1withRSA").initVerify(khóa CSDL)` |
| Băm thông điệp → tóm lược 2; so sánh | `verify(chữ ký)`; giống → toàn vẹn; khác → `BAD_SIGNATURE` |

Chữ ký bảo đảm **toàn vẹn**, **nguồn gốc** (chỉ thẻ thật có khóa bí mật), **chống chối bỏ**. Chữ ký **không** che giấu nội dung (số tiền vẫn đọc được).

**[Thêm]** RSA PKCS#1 v1.5 ký hai lần cùng dữ liệu ra **cùng** chữ ký (không ngẫu nhiên) → thông điệp phải có thành phần mới mỗi lần (nonce, bộ đếm, challenge). Mã hóa RSA PKCS#1 thì có đệm ngẫu nhiên, hai lần ra khác nhau. RSA-1024 mã được tối đa 117 byte (128 − 11 byte đệm) → không dùng RSA mã dữ liệu lớn, dùng AES.

#### 4.3.5 Đề tài ký những gì, từng trường để làm gì

Thẻ ký 4 loại thông điệp. Mã: `authCard` [514–527](../../code/applet/src/sinhvien/StudentCard.java#L514), `signReceipt` [731–746](../../code/applet/src/sinhvien/StudentCard.java#L731); phía máy tính dựng lại đúng thông điệp ở `CardCrypto.authMessage`, `receiptMessage`.

| Loại | Thông điệp thẻ ký | Khi nào | Cần PIN |
|---|---|---|---|
| Xác thực | `41 'A'` ‖ Lid ‖ mã SV ‖ challenge (8–64 byte) | mỗi lần cắm thẻ | không |
| Nạp tiền | `01` ‖ Lid ‖ mã SV ‖ số tiền(2) ‖ số dư sau(2) ‖ bộ đếm(2) ‖ thời gian(4) ‖ nonce(8) | `TOPUP 51` | có |
| Thanh toán | `02` ‖ … như trên | `PAY 52` | có |
| Điểm danh | `03` ‖ Lid ‖ mã SV ‖ mã phòng(2) ‖ số dư(2) ‖ bộ đếm(2) ‖ thời gian(4) ‖ nonce(8) | `CHECK_IN 60` | không |

| Trường | Vì sao phải có trong phần được ký |
|---|---|
| **Loại** (`41`/`01`/`02`/`03`) | **Tách miền**: chữ ký xác thực không dùng giả làm biên nhận, biên nhận nạp không đổi thành biên nhận trả. Phần mềm còn từ chối loại ngoài {1, 2, 3} (F-10) |
| **Lid + mã SV** | Gắn chữ ký với đúng sinh viên; có độ dài để không ghép nhầm ranh giới |
| **Số tiền / mã phòng** | Nội dung nghiệp vụ; sửa là chữ ký sai |
| **Số dư sau** | Thẻ cam kết trạng thái ví sau giao dịch; đối soát được |
| **Bộ đếm** | Thứ tự, chống ghi lại biên nhận cũ (`bo_dem > bo_dem_cuoi`, `UNIQUE(the_id, bo_dem)`) |
| **Thời gian** | Ghi sổ (do máy tính gửi; thẻ không có đồng hồ nên **không** dùng làm điều kiện bảo mật) |
| **Nonce** 8 byte do máy tính sinh | Mỗi biên nhận duy nhất; thẻ không đoán trước để ký sẵn |

Thẻ ký **sau** `commitTransaction`: chữ ký luôn nói về trạng thái đã ghi bền (TH3).

#### 4.3.6 Phần mềm kiểm biên nhận, và các kiểu tấn công

`CardRepository.recordReceipt` ([331](../../code/host/src/sinhvien/host/CardRepository.java#L331)) kiểm theo thứ tự:

```text
1. khóa công khai ACTIVE của mã SV trong bảng `the`        không có → UNKNOWN_CARD
2. loại ∈ {1, 2, 3}                                          sai → BAD_TYPE
3. SHA1withRSA.verify(khóa, thông điệp dựng lại, chữ ký)     sai → BAD_SIGNATURE
4. bộ đếm > bo_dem_cuoi                                      sai → REPLAY
5. INSERT giao_dich + UPDATE bo_dem_cuoi  (một giao dịch CSDL; UNIQUE(the_id, bo_dem) chặn trùng)
```

| Tấn công | Bị chặn ở | Kết quả |
|---|---|---|
| Sửa số tiền trên biên nhận | 3 | `BAD_SIGNATURE` (SimTest có kịch bản) |
| Gửi lại biên nhận cũ | 4 | `REPLAY` (SimTest) |
| Lấy chữ ký `AUTH_CARD` (không cần PIN) ghép thành biên nhận | 2 | `BAD_TYPE` (F-10, đã sửa) |
| Đổi mã SV sang người khác | 1, 3 | kiểm bằng khóa của người khác → sai |
| Thẻ giả không có khóa thật | 3 | sai (và đã bị chặn từ lúc cắm thẻ) |
| Có **khóa bí mật** thật (lộ khóa) | **không chặn được** | mục 4.6 |
| Biên nhận thật đến muộn (bộ đếm nhỏ hơn bản đã ghi) | 4 | bị coi `REPLAY` → **giới hạn** F-08 |
| Bộ đếm 16 bit quay vòng 65535 → 0 | 4 | mọi biên nhận sau bị `REPLAY` → **giới hạn** F-09 |

Chữ ký tự nó **không chống phát lại**: kiểm thử ở 4.3.3 cho thấy cùng dữ liệu ra cùng chữ ký. Chống phát lại là việc của **bộ đếm, nonce, challenge**.

#### 4.3.7 Chống chối bỏ trong đề tài mạnh tới đâu

Biên nhận `PAY` có chữ ký hợp lệ chứng minh: **thẻ đó** đã trừ tiền, sau khi **PIN đúng** được nhập trong chính lệnh. Sinh viên khó chối "tôi không trả" (phải giải thích vì sao thẻ và PIN của mình được dùng). Độ mạnh phụ thuộc: khóa bí mật không bị lộ (4.6), PIN không bị lộ, và khóa công khai trong CSDL đúng là khóa lấy lúc phát hành.

#### 4.3.8 Giới hạn và hướng nâng cấp

| Giới hạn | Vì sao | Nâng cấp |
|---|---|---|
| SHA-1 trong chữ ký | Java Card 2.2.2 chỉ có `ALG_RSA_SHA_PKCS1` (SHA-1) / MD5 | Java Card 3.0.x có `ALG_RSA_SHA_256_PKCS1` |
| RSA-1024 | nhanh trên giả lập | ≥ 2048 bit **[Thêm]** |
| Ký không ngẫu nhiên (PKCS#1 v1.5) | đặc điểm của chuẩn | không phải lỗi; đã bù bằng nonce/bộ đếm |
| Nhật ký trên thẻ không có chữ ký | thiết kế | ký cả bản ghi nhật ký để ghi bù CSDL khi mất biên nhận (F-08) |
| Chữ ký ECDSA ngắn hơn, nhanh hơn | tùy thẻ hỗ trợ | **[Thêm]** `Signature.ALG_ECDSA_SHA` |

### 4.4 Xác thực thử thách – phản hồi (slide 10) áp vào `AUTH_CARD`

| Slide 10 | Đề tài |
|---|---|
| Login (user ID) | `GET_STATUS` → mã SV in trên thẻ (lưu rõ) |
| ID Database: user ID ⇒ K_pub | Bảng `the`: mã SV ⇒ modulus, exponent (lưu lúc phát hành) |
| generate challenge (cha) | Máy tính `SecureRandom` 16 byte |
| response = sign(cha, K_priv) | Thẻ ký `'A' ‖ Lid ‖ mã SV ‖ challenge` ([514–527](../../code/applet/src/sinhvien/StudentCard.java#L514)) |
| verify(…, K_pub) → compare → equal → auth success | `CardCrypto.verify` → chip xanh "Thẻ thật"; sai → chip đỏ, mọi màn bị chặn |

Ba điểm phải hiểu:

1. Khóa công khai lấy từ **CSDL**, không từ thẻ đang cắm (thẻ giả cũng tự đưa khóa của nó).
2. Thử thách **mới mỗi lần** → chép lại chữ ký cũ vô dụng.
3. Thông điệp có tiền tố `'A'` khác tiền tố biên nhận `01/02/03` → không lấy chữ ký xác thực làm biên nhận giả (F-10, phần mềm còn kiểm loại).

### 4.5 Gửi dữ liệu bí mật cho một người bằng mật mã khóa công khai (slide 8)

Tình huống: **A muốn gửi cho B** một dữ liệu mà người khác (kể cả người nghe trộm đường truyền) không đọc được.

**Quy tắc: mã bằng khóa CÔNG KHAI của NGƯỜI NHẬN (B); chỉ khóa BÍ MẬT của B giải được.**

```text
            B có cặp khóa (Kpub_B, Kpriv_B); Kpub_B công bố, Kpriv_B chỉ B giữ
A:  lấy Kpub_B (phải chắc là của B thật)
    C = E(Kpub_B, M)               ── C đi qua kênh không an toàn ──▶   B:  M = D(Kpriv_B, C)
                                       kẻ nghe trộm thấy C và Kpub_B,
                                       không có Kpriv_B → không giải được
```

| Bước | Chi tiết | Sai thường gặp |
|---|---|---|
| 1. Lấy khóa công khai **của người nhận** | Từ nguồn tin cậy: chứng chỉ do bên thứ ba ký, hoặc so "dấu vân tay" khóa qua kênh khác; trong đề tài: bảng `the` lưu lúc phát hành | Lấy khóa từ chính kênh đang bị nghe → kẻ giữa đường đưa khóa của hắn (tấn công người đứng giữa) |
| 2. Đệm thông điệp | RSA PKCS#1 v1.5: `00 02 <≥ 8 byte ngẫu nhiên khác 0> 00 M`, đủ 128 byte với RSA-1024 | Không đệm (RSA "trần"): cùng M ra cùng C, đoán được thông điệp ngắn |
| 3. Mã: `C = m^e mod n` | `e`, `n` là khóa công khai | Mã bằng **khóa bí mật của mình**: ai có khóa công khai của mình cũng giải được → đó là **chữ ký**, không phải giữ bí mật |
| 4. Gửi `C` | 128 byte | |
| 5. B giải: `m = C^d mod n`, bỏ đệm | `d` là khóa bí mật của B | |

**Giới hạn và cách làm thật (mã lai)**

- RSA-1024 với PKCS#1 v1.5 chỉ mã được **≤ 117 byte** mỗi lần (128 − 11 byte đệm) và chậm. Dữ liệu dài thì dùng **mã lai** (hybrid):

  ```text
  A: K = khóa AES ngẫu nhiên 16 byte
     C1 = RSA(Kpub_B, K)            ← chỉ 16 byte qua RSA
     C2 = AES-CBC(K, IV, dữ liệu)    ← dữ liệu dài qua AES
     gửi C1, IV, C2
  B: K = RSA⁻¹(Kpriv_B, C1) ; dữ liệu = AES⁻¹(K, IV, C2)
  ```

- Mã hóa chỉ cho **bí mật**. B **không biết** ai gửi (ai cũng có `Kpub_B`). Muốn B biết chắc là A và nội dung không bị sửa: A **ký** thêm bằng `Kpriv_A` (mục 4.3), B kiểm bằng `Kpub_A`. Muốn chống gửi lại bản cũ: thêm nonce/thời gian vào nội dung.
- **[Thêm]** Đệm OAEP an toàn hơn PKCS#1 v1.5 cho mã hóa; dùng nếu nền tảng có.

**Áp vào thẻ** (đề tài **chưa** làm, đây là hướng mở rộng):

| Ai gửi → ai nhận | Khóa công khai dùng để mã | Ví dụ |
|---|---|---|
| Phần mềm → **thẻ** | Khóa công khai của thẻ (lấy từ bảng `the`) | Gửi PIN mới / khóa mới xuống thẻ mà người cắm đầu đọc trộm không đọc được: phần mềm mã bằng `Kpub_thẻ`, thẻ giải bằng `Cipher.ALG_RSA_PKCS1` với khóa bí mật (có trong Java Card 2.2.2; `RsaApplet` lệnh `00 23` đã minh họa) |
| Thẻ → phần mềm | Khóa công khai của **máy chủ** (nạp vào thẻ lúc phát hành) | Thẻ gửi dữ liệu bí mật lên máy chủ |
| Thẻ → chính nó | (không dùng) | `RsaApplet` lệnh `00 22` mã bằng khóa công khai của chính thẻ: chỉ để minh họa thuật toán |

Hiện đề tài **mã hóa lúc lưu** (dữ liệu trên EEPROM), **không mã đường truyền**: PIN và thông tin rõ đi qua đầu đọc. Đây là giới hạn nên nói thẳng; muốn mã đường truyền thì dùng cách ở bảng trên (hoặc kênh bảo mật kiểu GlobalPlatform Secure Channel **[Thêm]**).

### 4.6 Bất đối xứng, và chuyện lộ khóa bí mật

**Khóa mã hóa và khóa giải mã khác nhau → mật mã bất đối xứng** (khóa công khai). Ngược lại, AES dùng một khóa cho cả hai chiều → **đối xứng** (khóa bí mật, slide 11).

| | Đối xứng (AES) | Bất đối xứng (RSA) |
|---|---|---|
| Khóa mã / khóa giải | **Giống nhau** (`K_S`) | **Khác nhau** (`Kpub` / `Kpriv`) |
| Trao khóa trước | Cần một kênh bí mật để hai bên có cùng khóa | **Không cần**: khóa công khai phát cho mọi người |
| Số khóa cho n người liên lạc từng cặp | n(n−1)/2 | 2n (mỗi người một cặp) |
| Tốc độ | Nhanh | Chậm (số học số lớn) |
| Dùng cho | Mã dữ liệu | Trao khóa, chữ ký, xác thực |

Từ khóa công khai **không suy ra được** khóa bí mật (với RSA: phải phân tích `n = p · q` thành thừa số, không làm được trong thời gian thực tế khi `n` đủ lớn). Vì vậy:

| Lộ khóa nào | Hậu quả |
|---|---|
| Khóa **công khai** | **Không sao**: vốn để công khai |
| Khóa **bí mật** RSA | **Cực kỳ nguy hiểm**. Kẻ có nó: (1) giải mọi bản mã gửi cho chủ khóa, kể cả bản mã cũ đã ghi lại; (2) **ký giả** nhân danh chủ khóa, chữ ký giả kiểm vẫn đúng; (3) **qua mặt xác thực**, giả làm chủ khóa |
| Khóa AES (đối xứng) | Cũng nguy hiểm như vậy với dữ liệu mã bằng khóa đó: đọc được, và sửa/làm giả được bản mã |

**Trong đề tài, nếu khóa bí mật RSA của một thẻ bị lộ**, kẻ gian làm được **thẻ nhân bản** (một applet tự viết chứa khóa đó, cùng mã SV):

| Kẻ gian làm được | Vì sao |
|---|---|
| Qua bước xác thực khi cắm thẻ, phần mềm báo "Thẻ thật" | Chữ ký `AUTH_CARD` kiểm đúng bằng khóa công khai trong CSDL |
| **Thanh toán bằng tiền ảo**: thẻ nhân bản tự khai số dư bất kỳ, ký biên nhận `PAY` hợp lệ, căng tin chấp nhận → **mất tiền thật** | Số dư nằm trên thẻ, hệ thống tin thẻ; biên nhận có chữ ký đúng |
| **Điểm danh hộ** lại được | Thẻ nhân bản ký `CHECK_IN` hợp lệ |
| Đưa biên nhận giả vào CSDL | `recordReceipt` chỉ kiểm chữ ký và bộ đếm |

| Kẻ gian **không** làm được | Vì sao |
|---|---|
| Đọc họ tên, ảnh trên thẻ thật | Thông tin mã bằng **AES (DEK)**, mở bằng PIN; khóa RSA không dùng để mã dữ liệu |
| Biết PIN thật của sinh viên | PIN chỉ lưu dạng băm, trên thẻ thật |
| Giả thẻ của sinh viên **khác** | **Mỗi thẻ một cặp khóa**. Nếu dùng chung một khóa cho mọi thẻ thì lộ một là lộ tất cả |

**Phát hiện**: thẻ thật và thẻ nhân bản cùng được dùng thì bộ đếm giao dịch của hai thẻ đụng nhau. Biên nhận của bên đi sau bị CSDL báo `REPLAY` (bộ đếm không lớn hơn `bo_dem_cuoi`) dù chữ ký đúng: đây là dấu hiệu bị nhân bản. Phần mềm hiện chỉ trả `REPLAY`, **chưa** cảnh báo riêng.

**Xử lý (đã có trong mã)**: thu hồi khóa.

1. **Báo mất trong CSDL** (màn Sinh viên & thẻ, `setCardStatus` → `LOCKED`). `activePublicKey` chỉ lấy khóa có trạng thái `ACTIVE`, nên mọi máy từ chối cả thẻ thật lẫn bản sao: xác thực thất bại, biên nhận bị trả `UNKNOWN_CARD`.
2. **Phát hành thẻ mới với cặp khóa mới**: dòng khóa cũ chuyển `REVOKED` (`saveIssuedCard`); khóa bị lộ vô dụng từ đó.

**Phòng ngừa (đề tài đã làm)**:

| Biện pháp | Ở đâu |
|---|---|
| Sinh khóa **trên thẻ**, khóa bí mật chưa từng ra ngoài chip | `genKeyPair()` trong `INIT_CARD` |
| Không có lệnh APDU nào đọc khóa bí mật; chỉ đọc được khóa công khai | `GET_PUBKEY` chỉ trả modulus, exponent |
| Khóa nằm trong đối tượng `KeyPair` của applet, tường lửa chặn applet khác | TH5 |
| Mỗi thẻ một cặp khóa | phát hành |
| Khóa công khai lấy lúc phát hành, lưu CSDL; không tin khóa thẻ tự đưa | bảng `the` |
| Thu hồi được | trạng thái `LOCKED` / `REVOKED` |

**Giới hạn phải nói thẳng**: thẻ ảo JCIDE và jCardSim **không có** phần cứng chống đọc trộm; thẻ thật mới có (chống đo điện năng, chống dò, chống lỗi cố ý). **[Thêm]** RSA-1024 ngày nay được coi là yếu, nên dùng ≥ 2048 bit nếu thẻ hỗ trợ (đổi một hằng, [05 câu 56](../../05-on-tap-van-dap.md#l-câu-hỏi-nếu-và-chỉ-vào-mã)).

## 5. Số ngẫu nhiên **[Thêm]**

`RandomData.getInstance(RandomData.ALG_SECURE_RANDOM)` (bộ sinh an toàn) khác `ALG_PSEUDO_RANDOM` (giả ngẫu nhiên, đoán được nếu biết hạt giống). Đề tài dùng bản an toàn cho salt, DEK, IV gốc. Máy tính dùng `SecureRandom` cho challenge và nonce. Giới hạn của jCardSim: mọi thẻ mới cho cùng dãy số (SIM-01), JCIDE/thẻ thật không bị.

## 6. Bản đồ mật mã của đề tài

| Việc | Thuật toán | Khóa / bí mật | Ở đâu | Dòng mã |
|---|---|---|---|---|
| Lưu PIN, PUK, PIN QT | SHA-256 (lùi SHA-1) có salt, miền `'P'` | — | `OwnerPIN` (EEPROM) | 749–773 |
| Sinh KEK từ PIN/PUK | SHA-256, miền `'K'`, lấy 16 byte | PIN/PUK | khóa tạm `kek` | 784–788 |
| Bọc DEK | AES-128-ECB | KEK | `dekByPin`, `dekByPuk` | 790–804 |
| Mã thông tin, ảnh | AES-128-CBC, IV gốc ngẫu nhiên XOR số khối | DEK (khóa tạm) | `infoData`, `contactData`, `photoData` | 578–582, 603–605, 807–810 |
| Cặp khóa thẻ | RSA-1024 (CRT nếu có) | khóa bí mật trên thẻ | `rsaPair` | 212–216, 480 |
| Xác thực thẻ | RSA + SHA-1 PKCS#1 v1.5 | khóa bí mật | `AUTH_CARD` | 514–527 |
| Ký biên nhận | RSA + SHA-1 PKCS#1 v1.5 | khóa bí mật | `signReceipt` | 731–746 |
| Số ngẫu nhiên | `ALG_SECURE_RANDOM` | — | salt, DEK, IV | 211, 218, 467, 570 |
| Mật khẩu cán bộ (phần mềm) | SHA-256(salt + mật khẩu) | — | bảng `nguoi_dung` | `CardRepository.login` |

## 7. Các dạng bài thực hành 6 và kết quả

Slide bài 6 chỉ có lý thuyết; nhóm viết 3 applet minh họa ([src/bai6_Crypto](../../thuc-hanh/src/bai6_Crypto/)). Trên JCIDE 7.3 (29/11): `th6.apdu` 13/13, đối chiếu với thư viện Java 27/27.

| Applet | Làm gì | Chứng minh khái niệm |
|---|---|---|
| `HashApplet` | MD5 / SHA-1 / SHA-256, dữ liệu dài nhận nhiều đoạn | Độ dài cố định, "Fox" đúng slide 3, khác một chữ ra khác hẳn |
| `AesApplet` | nạp khóa 16/24/32 byte, mã/giải ECB/CBC, có/không đệm | Khóa 128/192/256; đệm; ECB lộ cấu trúc; giải bằng khóa sai → đệm hỏng `6A 80` |
| `RsaApplet` | sinh khóa, đọc khóa công khai, mã/giải, ký/kiểm | Ký bằng bí mật, kiểm bằng công khai; giới hạn 117 byte |

## 8. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Lưu PIN rõ trong `OwnerPIN` | Đọc EEPROM là thấy PIN; không đạt "mã hóa PIN" |
| Mã PIN bằng AES, khóa lưu trên thẻ | Như lưu rõ (khóa nằm cạnh) |
| Không có salt | Hai thẻ cùng PIN cùng băm; dùng được bảng tính sẵn |
| Dùng cùng một giá trị băm cho kiểm PIN và làm khóa AES | Ai đọc được giá trị kiểm PIN có luôn khóa dữ liệu |
| Dùng thẳng KEK(PIN) mã dữ liệu | Đổi PIN phải mã lại hết; quên PIN mất hết |
| ECB cho thông tin | Khối giống nhau lộ ra |
| IV cố định | Hai lần ghi cùng nội dung ra cùng bản mã |
| Khóa DEK lưu bền | Rút thẻ vẫn còn khóa trong EEPROM |
| Lấy khóa công khai từ thẻ để xác thực | Thẻ giả luôn qua |
| Challenge cố định | Phát lại chữ ký cũ là qua |
| Sinh khóa RSA ở máy tính rồi nạp | Khóa bí mật từng nằm ngoài chip |
| `Cipher.getInstance(…, false)` mà dùng qua `Shareable` | `SecurityException` trên JCIDE (TH5) |

## 9. Câu hỏi vấn đáp

**Hàm băm**
1. ★ Hàm băm là gì? Biến khối dữ liệu độ dài bất kỳ thành giá trị độ dài cố định; một chiều.
2. MD5, SHA-1, SHA-256 dài bao nhiêu? 16, 20, 32 byte.
3. Tính chất hàm băm? Một chiều; một đầu vào một giá trị; đầu vào khác → khác; vẫn có thể xung đột.
4. Xung đột là gì, vì sao không tránh tuyệt đối được? Hai đầu vào cùng giá trị băm; vì đầu ra hữu hạn.
5. ★ **Vì sao lưu băm PIN chứ không mã hóa PIN?** Chỉ cần so sánh; mã hóa cần khóa nằm trên thẻ, lộ khóa là lộ PIN; băm không có khóa (mục 2.3).
6. ★ **Vậy "mã hóa mã PIN" trong thang điểm đáp ứng thế nào?** Lưu `SHA-256('P'‖salt‖PIN)`, không lưu PIN.
7. Salt để làm gì? Cùng PIN khác băm; chống bảng tính sẵn.
8. Vì sao tiền tố `'P'` và `'K'`? Tách miền: giá trị kiểm PIN ≠ khóa dữ liệu.
9. Kẻ đọc được EEPROM dò PIN được không? Được nếu PIN ngắn (F-11); bảo vệ bằng phần cứng thẻ + giới hạn 3 lần qua đầu đọc.
10. Băm có chống được sửa dữ liệu cố ý không? Không; cần MAC hoặc chữ ký.
11. `update` khác `doFinal`? Đoạn giữa / đoạn cuối, trả kết quả.
12. Java Card bản nào có SHA-256? 2.2.2 (bài 2: "bổ sung các hàm băm").

**AES**
13. ★ Mật mã khóa bí mật là gì? Một khóa cho cả mã và giải; dùng mã hóa dữ liệu; AES, DES.
14. AES khối, khóa bao nhiêu? 128 bit; 128/192/256.
15. ★ Khóa AES của đề tài lấy từ đâu? DEK ngẫu nhiên, bọc bằng KEK sinh từ PIN (mục 3.4).
16. Đệm thế nào, vì sao máy tính đệm? ISO 9797-1 cách 2; 2.2.2 chỉ có NOPAD.
17. ECB khác CBC? Mục 3.2.
18. IV là gì, có bí mật không? Vector khởi tạo cho CBC; không bí mật, không lặp.
19. Khóa AES nằm đâu khi dùng? Khóa tạm `TRANSIENT_DESELECT` (RAM).
20. Thẻ mã hóa hay máy tính mã hóa? Thẻ (mục 3.4); khóa không rời thẻ.
21. ★ Chứng minh dữ liệu đã mã hóa? Kiểm thử soi EEPROM, đối chiếu AES độc lập, đọc khi chưa có PIN bị `69 82` ([lan-2 mục 3.5](../lan-2.md#35-chứng-minh-đã-mã-hóa-tiêu-chí-1-điểm)).

**RSA, chữ ký, xác thực**
22. ★ Mật mã khóa công khai là gì? Cặp khóa công khai/bí mật quan hệ toán học; không cần trao đổi khóa bí mật trước.
23. Ba ứng dụng? Mã hóa/giải mã, chữ ký số, xác thực.
24. Mã hóa dùng khóa nào, ký dùng khóa nào? Mã: công khai người nhận; ký: bí mật người ký.
25. ★ Quy trình chữ ký số? Băm → mã bản tóm lược bằng khóa bí mật; kiểm: giải bằng khóa công khai, băm lại, so (mục 4.3).
26. Chữ ký bảo đảm gì, không bảo đảm gì? Toàn vẹn, nguồn gốc, chống chối bỏ; không che nội dung.
27. ★ Xác thực thẻ thế nào? Mục 4.4.
28. Vì sao challenge phải ngẫu nhiên, mới mỗi lần? Chống phát lại; PKCS#1 v1.5 ký cùng dữ liệu ra cùng chữ ký.
29. Vì sao khóa công khai lấy từ CSDL? Thẻ giả cũng tự đưa khóa.
30. ★ Cặp khóa sinh ở đâu, khóa bí mật có ra ngoài không? Trên thẻ; không.
31. Vì sao không dùng RSA mã thông tin? ≤ 117 byte mỗi lần, chậm; AES cho dữ liệu.
32. RSA hay ECC? Đề cho chọn; RSA có sẵn và đã chạy trên JCIDE.
33. Vì sao SHA-1 trong chữ ký? 2.2.2 chỉ có `ALG_RSA_SHA_PKCS1`.
34. `ALG_RSA_CRT` khác `ALG_RSA`? Khóa bí mật dạng CRT (p, q, dp, dq, qInv), ký nhanh hơn.
35. ★ **Muốn gửi dữ liệu cho B mà người khác không đọc được, dùng mật mã khóa công khai thế nào?** Mã bằng **khóa công khai của B**, B giải bằng khóa bí mật của B; khóa công khai phải lấy từ nguồn tin cậy; dữ liệu dài thì mã lai RSA + AES (mục 4.5).
36. Mã bằng khóa bí mật của mình thì có giữ bí mật không? Không: ai có khóa công khai của mình đều giải được; đó là chữ ký.
37. Đã mã hóa rồi B có biết ai gửi không? Không; cần thêm chữ ký của người gửi.
38. Dữ liệu đi qua đầu đọc trong đề tài có được mã không? Không; đề tài mã lúc lưu trên thẻ. Hướng mở rộng: mã bằng khóa công khai của thẻ / kênh bảo mật.
39. ★ **Đối xứng khác bất đối xứng?** Đối xứng: khóa mã = khóa giải (AES). Bất đối xứng: khóa mã ≠ khóa giải, một cặp công khai/bí mật (RSA). Bảng mục 4.6.
40. Lộ khóa công khai có sao không? Không, vốn công khai.
41. ★ **Lộ khóa bí mật thì nguy hiểm thế nào?** Giải được mọi bản mã gửi cho chủ khóa, ký giả, giả danh khi xác thực.
42. ★ **Trong đề tài, khóa bí mật của một thẻ bị lộ thì sao?** Làm được thẻ nhân bản: qua xác thực, thanh toán bằng số dư tự khai (mất tiền thật), điểm danh hộ; không đọc được thông tin (AES) và PIN; chỉ ảnh hưởng thẻ đó (mục 4.6).
43. Phát hiện và xử lý thế nào? Bộ đếm đụng nhau gây `REPLAY` bất thường; báo mất (`LOCKED`) rồi phát hành lại thẻ mới, khóa cũ `REVOKED`.
44. Đề tài giữ khóa bí mật thế nào? Sinh trên thẻ, không lệnh đọc ra, tường lửa, mỗi thẻ một khóa.
45. Vì sao mỗi thẻ một cặp khóa mà không dùng chung? Lộ một thẻ không lộ thẻ khác; thu hồi từng thẻ được.

**Chữ ký số (ứng dụng thứ hai)**

46. ★ **Chữ ký số bảo đảm gì, không bảo đảm gì?** Toàn vẹn, nguồn gốc, chống chối bỏ; không bí mật, không chống phát lại, không biết "người" (chỉ biết khóa) (mục 4.3.1).
47. ★ **Vì sao băm rồi mới ký?** RSA chỉ ký được khối < 128 byte và chậm; bản băm ngắn, cố định (mục 4.3.2).
48. Nếu hàm băm bị xung đột thì chữ ký ra sao? Chữ ký của thông điệp này dùng được cho thông điệp kia → vì vậy bỏ SHA-1/MD5 cho chữ ký mới.
49. Bên trong chữ ký RSA có gì? `00 01`, đệm `FF`, `00`, DigestInfo (loại băm), bản băm (mục 4.3.3, đã chạy thật).
50. Ký hai lần cùng dữ liệu có ra cùng chữ ký không? PKCS#1 v1.5: có. Vì vậy thông điệp phải có nonce / bộ đếm / challenge.
51. "Mã hóa bằng khóa bí mật" có phải là ký? Về toán RSA thì cùng phép tính, nhưng đệm khác (`00 01` cho ký, `00 02` cho mã); lập trình dùng `Signature`, không dùng `Cipher`.
52. ★ **Đề tài ký những gì, mỗi trường để làm gì?** Bảng mục 4.3.5.
53. ★ **Phần mềm kiểm biên nhận theo thứ tự nào?** Khóa ACTIVE → loại → chữ ký → bộ đếm → ghi trong một giao dịch CSDL (mục 4.3.6).
54. Sửa số tiền / gửi lại biên nhận cũ / dùng chữ ký xác thực làm biên nhận thì sao? `BAD_SIGNATURE` / `REPLAY` / `BAD_TYPE`.
55. Vì sao thẻ ký sau `commitTransaction`? Chữ ký nói về trạng thái đã ghi bền.
56. Biên nhận có chữ ký thì sinh viên chối được không? Khó: chứng minh thẻ đó và PIN đúng đã được dùng; phụ thuộc khóa và PIN không lộ.

**Tổng hợp**
57. ★ Đề tài dùng mật mã ở những đâu? Bảng mục 6.
58. Bộ đồng xử lý mật mã để làm gì? Tính modulo, số lớn cho RSA/AES trên chip (bài 1 slide 20).
59. Gói nào chứa API mật mã? `javacard.security` (khóa, băm, chữ ký, số ngẫu nhiên), `javacardx.crypto` (`Cipher`) – bài 4 slide 24.
