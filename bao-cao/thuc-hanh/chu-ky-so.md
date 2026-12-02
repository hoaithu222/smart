# Chữ ký số: tạo, thẩm định, sửa văn bản, chối bỏ (phân tích học thuật)

> Soạn 02/12/2026. Mở rộng slide 9 bài 6 ([th6-mat-ma-trong-java-card.md](../../smart/docs/th6-mat-ma-trong-java-card.md)) và mục 4.3 của [th6-mat-ma.md](th6-mat-ma.md).
> Mọi con số trong file là **kết quả chạy thật** ngày 02/12/2026 bằng ba công cụ độc lập: Node (RSA số nhỏ), Java 21 (`SHA256withRSA`, `RSASSA-PSS`), OpenSSL 3.5.9. Băm SHA-256 do Java và OpenSSL tính **trùng nhau**.
> **[Thêm]** = ngoài tài liệu của cô (giáo trình mật mã, chuẩn PKCS#1 / RFC 8017, FIPS 186).

## 0. Tình huống

**Cô** soạn một văn bản gửi **anh Dũng**:

```text
M = "Kinh gui anh Dung: dong y thanh toan 5.000.000 dong truoc ngay 10/12/2026. Ky ten: Co"   (85 byte)
```

Ba câu hỏi:

1. Cô **tạo** chữ ký số cho `M` thế nào?
2. Anh Dũng **thẩm định** (verify) thế nào? Nếu **người khác thêm chữ "d"** vào văn bản thì anh Dũng có biết không?
3. Sau này cô **chối** "tôi không ký" được không?

## 1. Mô hình hình thức của chữ ký số **[Thêm]**

Một **lược đồ chữ ký số** gồm ba thuật toán:

| Thuật toán | Vào | Ra | Ai chạy |
|---|---|---|---|
| `Gen()` | độ dài khóa | cặp khóa `(pk, sk)` | người ký (cô), **một lần** |
| `Sign(sk, M)` | khóa bí mật, thông điệp | chữ ký `σ` | người ký |
| `Vrfy(pk, M, σ)` | khóa công khai, thông điệp, chữ ký | `1` (hợp lệ) / `0` | **bất kỳ ai** có `pk` |

- **Tính đúng**: với mọi `M`, `Vrfy(pk, M, Sign(sk, M)) = 1`.
- **Tính an toàn** (chuẩn học thuật: *không giả mạo được dưới tấn công chọn thông điệp*, EUF-CMA): kẻ tấn công được xem chữ ký của **bao nhiêu thông điệp tùy chọn cũng được**, vẫn không tạo được cặp `(M*, σ*)` hợp lệ với một `M*` **mới**, trừ xác suất không đáng kể.

Khác biệt cốt lõi với mật mã đối xứng: `Sign` cần `sk` (chỉ cô có), `Vrfy` chỉ cần `pk` (ai cũng có). **Khả năng ký và khả năng kiểm tách rời nhau**. Mọi tính chất của chữ ký số (toàn vẹn, nguồn gốc, chống chối bỏ) đều xuất phát từ sự bất đối xứng này.

## 2. Nền toán học của RSA

### 2.1 Sinh khóa, ký, kiểm

```text
Gen:   chọn hai số nguyên tố lớn p, q          n = p·q            φ(n) = (p−1)(q−1)
       chọn e với gcd(e, φ(n)) = 1 (thường 65537)
       d = e⁻¹ mod φ(n)       (e·d ≡ 1 mod φ(n))
       pk = (n, e)      sk = d   (giữ bí mật cả p, q)
Sign:  σ = x^d mod n           x = phần biểu diễn của bản băm (mục 3)
Vrfy:  x' = σ^e mod n ; so x' với biểu diễn tính lại từ M
```

**Vì sao kiểm được**: `σ^e = x^(e·d) mod n`. Vì `e·d = 1 + k·φ(n)` nên `x^(e·d) = x · (x^φ(n))^k ≡ x (mod n)` theo định lý Euler khi `gcd(x, n) = 1` (trường hợp còn lại chứng minh qua định lý số dư Trung Hoa).

**Vì sao an toàn**: biết `(n, e)` muốn tính `d` thì phải biết `φ(n)`, tức phải **phân tích `n` thành `p·q`**. Với `n` 2048 bit, chưa có thuật toán nào làm được trong thời gian thực tế. RSA-1024 được coi là không còn đủ cho chữ ký mới.

### 2.2 Ví dụ số nhỏ (tính tay được, đã chạy bằng Node)

```text
p = 61, q = 53 → n = 3233, φ(n) = 3120, e = 17 → d = 2753   (kiểm: 17·2753 mod 3120 = 1)
Cô ký "bản băm" x = 123:      σ = 123^2753 mod 3233 = 2746
Anh Dũng kiểm:                2746^17 mod 3233 = 123  = x   → HỢP LỆ
Văn bản bị sửa, băm thành 124: 2746^17 mod 3233 = 123 ≠ 124 → KHÔNG HỢP LỆ
```

## 3. Vì sao phải băm và đệm, không ký thẳng `M^d`

### 3.1 RSA "trần" bị giả mạo (đã chạy)

| Tấn công | Cách làm | Kết quả với số nhỏ |
|---|---|---|
| **Giả mạo tồn tại** | Chọn bừa `σ* = 100`, tính `M* = σ*^e mod n` | `M* = 1773`; kiểm `100^17 mod 3233 = 1773` → **hợp lệ** dù không biết `d` |
| **Tính nhân** | Có chữ ký của 5 và của 7 → nhân lại | `σ(5)·σ(7) mod n = 385·2667 mod 3233 = 1934 = σ(35)` → có chữ ký của 35 mà cô **chưa từng ký** |

Vậy ký thẳng là **không an toàn**. Hai biện pháp:

1. **Băm trước**: kẻ gian có `M*` "bừa" nhưng không tìm được văn bản có nghĩa nào có bản băm đúng bằng `M*`; tính nhân cũng vô dụng vì `H(a)·H(b) ≠ H(a·b)`.
2. **Đệm theo cấu trúc** (mục 3.3): phần lớn số `x` là hằng số cố định, kết quả phép nhân hay số chọn bừa gần như không bao giờ có đúng cấu trúc đó.

### 3.2 Ba tính chất của hàm băm và vai trò của chúng

| Tính chất | Nghĩa | Nếu mất thì |
|---|---|---|
| Kháng **tiền ảnh** | Có `h`, không tìm được `M` với `H(M) = h` | Giả mạo tồn tại ở 3.1 thành văn bản thật |
| Kháng **tiền ảnh thứ hai** | Có `M`, không tìm được `M' ≠ M` với `H(M') = H(M)` | Kẻ gian thay văn bản đã ký bằng văn bản khác cùng băm (kiểu "thêm d" mà vẫn khớp) |
| Kháng **xung đột** | Không tìm được **cặp** `M ≠ M'` cùng băm | Kẻ gian soạn trước hai văn bản cùng băm (một vô hại, một có hại), lừa cô ký bản vô hại → chữ ký dùng được cho bản có hại. Ngược lại, **chính người ký** cũng có thể soạn cặp như vậy để sau này chối "tôi ký bản kia" |

**[Thêm]** Tìm xung đột chung cho băm `k` bit tốn khoảng `2^(k/2)` phép thử (nghịch lý ngày sinh): SHA-1 (160 bit) còn `2^80` về lý thuyết, và năm 2017 đã có cặp PDF khác nhau cùng SHA-1 thật. SHA-256 cho `2^128`. Vì vậy chữ ký mới dùng SHA-256; SHA-1 trong đề tài là giới hạn của Java Card 2.2.2.

### 3.3 Biểu diễn chuẩn PKCS#1 v1.5 (RFC 8017) **[Thêm]**

```text
x = 00 01 | FF FF … FF | 00 | DigestInfo (tên thuật toán băm, mã ASN.1) | H(M)
```

Đã "mở" chữ ký thật bằng khóa công khai (`σ^e mod n`):

| Ở đâu | Phần DigestInfo thấy được | Bản băm |
|---|---|---|
| Thẻ giả lập, RSA-1024, SHA-1 ([th6 mục 4.3.3](th6-mat-ma.md#433-bên-trong-một-chữ-ký-rsa-kết-quả-chạy-thật)) | `00 01`, 90 byte `FF`, `00`, `30 21 30 09 06 05 2B 0E 03 02 1A 05 00 04 14` | 20 byte |
| OpenSSL, RSA-2048, SHA-256 (văn bản của cô) | `30 31 30 0D 06 09 60 86 48 01 65 03 04 02 01 05 00 04 20` | 32 byte `DE CC 0C 40 …` = đúng SHA-256(M) |

DigestInfo ghi **thuật toán băm** vào phần được ký: kẻ gian không đổi được "ký bằng SHA-256" thành "ký bằng MD5" để lợi dụng hàm băm yếu.

**[Thêm]** Bên kiểm phải so **toàn bộ** cấu trúc, không chỉ "tìm bản băm ở cuối". Năm 2006 Bleichenbacher chỉ ra: thư viện kiểm lỏng lẻo + số mũ `e = 3` thì giả mạo được chữ ký. Lập trình đúng là dùng hàm kiểm của thư viện chuẩn (`Signature.verify`), không tự giải rồi so tay.

### 3.4 PKCS#1 v1.5 và RSA-PSS (đã chạy)

| | PKCS#1 v1.5 | RSA-PSS |
|---|---|---|
| Ký hai lần cùng văn bản | **Cùng** chữ ký (kiểm 7: `true`) | **Khác** chữ ký (kiểm 8: `false`) nhờ muối ngẫu nhiên |
| Chứng minh an toàn | Chưa có chứng minh hình thức; chưa bị phá khi kiểm đúng | Có chứng minh (mô hình tiên tri ngẫu nhiên, Bellare–Rogaway 1996) **[Thêm]** |
| Java Card 2.2.2 | `ALG_RSA_SHA_PKCS1` (đề tài dùng) | Không có |

## 4. Cô tạo chữ ký số: từng bước

| Bước | Việc | Ghi chú học thuật |
|---|---|---|
| 0 | **Sinh cặp khóa** `(pk, sk)` trên thiết bị an toàn (thẻ thông minh / token USB). `sk` không bao giờ rời thiết bị | Đây là thứ đề tài làm: `genKeyPair()` trên thẻ |
| 0' | **Gắn danh tính với khóa công khai**: tổ chức chứng thực (CA) xác minh cô, cấp **chứng thư số** (X.509: họ tên, `pk`, hạn dùng, chữ ký của CA) | Không có bước này, `pk` chỉ là một con số, không biết của ai |
| 1 | Xác định **chính xác dãy byte** được ký (file PDF, chuỗi UTF-8…) | Ký là ký byte, không ký "ý nghĩa". Đổi bảng mã, thêm dấu cách là văn bản khác |
| 2 | Băm: `h = SHA-256(M)` = `DECC0C40 D25E6338 9DB8E205 D9EC5472 F6D93E49 9303A21F B7224687 3C5B323E` | |
| 3 | Biểu diễn: `x = 00 01 FF…FF 00 ‖ DigestInfo(SHA-256) ‖ h` (256 byte với RSA-2048) | Mục 3.3 |
| 4 | Ký: `σ = x^d mod n` (256 byte) | Phép tính chỉ người có `d` làm được |
| 5 | (Nên có) **Dấu thời gian** của bên thứ ba tin cậy trên `σ` | Chứng minh chữ ký **đã tồn tại** tại thời điểm t, quan trọng khi có tranh chấp (mục 7) |
| 6 | Gửi anh Dũng: `M`, `σ`, chứng thư của cô (, dấu thời gian) | Chữ ký **không giấu** `M`; muốn giấu thì mã thêm bằng khóa công khai của anh Dũng ([th6 mục 4.5](th6-mat-ma.md#45-gửi-dữ-liệu-bí-mật-cho-một-người-bằng-mật-mã-khóa-công-khai-slide-8)) |

Trong lập trình (Java, đã chạy):

```java
Signature s = Signature.getInstance("SHA256withRSA");   // gói bước 2–4
s.initSign(khoaBiMatCuaCo);
s.update(M.getBytes(StandardCharsets.UTF_8));
byte[] sigma = s.sign();                                 // 256 byte
```

OpenSSL (đã chạy):

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out co-bimat.pem
openssl pkey -in co-bimat.pem -pubout -out co-congkhai.pem
openssl dgst -sha256 -sign co-bimat.pem -out vanban.sig vanban.txt
```

## 5. Anh Dũng thẩm định: từng bước

| Bước | Việc | Sai thì |
|---|---|---|
| 1 | **Lấy khóa công khai đúng của cô**: kiểm chứng thư (chữ ký CA, chuỗi lên CA gốc tin cậy, còn hạn, **chưa bị thu hồi**) | Dùng nhầm khóa của kẻ gian → chữ ký giả vẫn "hợp lệ" (kiểm 5) |
| 2 | Tính lại `h' = SHA-256(M')` trên văn bản **nhận được** | |
| 3 | `x' = σ^e mod n` | |
| 4 | Kiểm `x'` có **đúng cấu trúc** `00 01 FF…FF 00 ‖ DigestInfo(SHA-256) ‖ h'` | sai → văn bản bị sửa, hoặc chữ ký không phải của khóa này |
| 5 | Kiểm thời điểm ký (dấu thời gian) nằm trong hạn chứng thư, trước lúc thu hồi | ngoài hạn → không có giá trị |

```java
Signature v = Signature.getInstance("SHA256withRSA");
v.initVerify(khoaCongKhaiCuaCo);
v.update(Mnhan.getBytes(StandardCharsets.UTF_8));
boolean hopLe = v.verify(sigma);
```

```bash
openssl dgst -sha256 -verify co-congkhai.pem -signature vanban.sig vanban.txt        # Verified OK
openssl dgst -sha256 -verify co-congkhai.pem -signature vanban.sig vanban-sua.txt    # Verification failure
```

Ai cũng thẩm định được (anh Dũng, kế toán, tòa án), vì chỉ cần khóa công khai. Đó là điều làm nên **chống chối bỏ**.

## 6. Người khác thêm chữ "d" vào văn bản

`M' = M ‖ "d"` (86 byte). Kết quả chạy thật:

```text
SHA-256(M)     = DECC0C40D25E63389DB8E205D9EC5472F6D93E499303A21FB72246873C5B323E
SHA-256(M + d) = A018EECFCBFB4E46D1CAAA0A282CFFFFF03ACA043CEA52F2B7F29173727E5E10
Khác nhau 131 / 256 bit (≈ 51 %): thêm MỘT ký tự làm thay đổi khoảng một nửa số bit — "hiệu ứng thác đổ"
```

| # | Tình huống | Thẩm định bằng khóa công khai của cô | Vì sao |
|---|---|---|---|
| 1 | Văn bản gốc, chữ ký gốc | **hợp lệ** | |
| 2 | **Thêm "d"**, giữ chữ ký cũ | **không hợp lệ** | `h'` khác `h`; chữ ký chỉ khớp với `h` |
| 3 | Sửa `5.000.000` → `50.000.000`, giữ chữ ký cũ | không hợp lệ | như trên |
| 4 | Thêm "d" rồi kẻ gian **ký lại bằng khóa của hắn** | không hợp lệ | chữ ký của hắn không kiểm được bằng khóa của cô |
| 5 | Như 4, **và lừa được anh Dũng dùng khóa công khai của hắn** | **hợp lệ** (!) | Toán học đúng; sai ở **niềm tin vào khóa** → vì vậy cần chứng thư số / CA (bước 1 mục 5) |
| 6 | Sửa 1 bit trong chữ ký | không hợp lệ | |
| 7 | Cô ký lại cùng văn bản (PKCS#1 v1.5) | ra **cùng** chữ ký | ký tất định; chống gửi lại bản cũ phải nhờ số thứ tự / thời gian trong văn bản |

Kết luận: kẻ sửa văn bản **không làm được chữ ký hợp lệ mới** vì không có khóa bí mật của cô (giả định bài toán phân tích thừa số khó). Cách duy nhất là tráo **khóa công khai** mà người kiểm tin, nên chuỗi tin cậy của khóa công khai (PKI) quan trọng ngang với thuật toán.

Lưu ý: chữ ký số **phát hiện** việc sửa, không **ngăn** được việc sửa, và không cho biết sửa chỗ nào. Văn bản bị sửa đơn giản là mất giá trị.

## 7. Cô có chối bỏ được không?

**Về kỹ thuật**: chữ ký hợp lệ theo khóa công khai của cô chứng minh **người giữ khóa bí mật của cô** đã ký đúng dãy byte đó. Nếu chỉ cô giữ khóa thì cô **không chối được**. Đây là điều mã xác thực đối xứng (MAC) không làm được:

| | MAC (HMAC, khóa chung) | Chữ ký số |
|---|---|---|
| Ai tạo được | **Cả cô và anh Dũng** (cùng khóa) | Chỉ cô (`sk`) |
| Toàn vẹn | Có | Có |
| Bên thứ ba phân xử được | **Không**: anh Dũng cũng tự tạo được MAC đó | **Có**: chỉ cần `pk` |
| Chống chối bỏ | **Không** | **Có** |

**Cô chỉ còn những lý lẽ sau, và cách hệ thống bác bỏ:**

| Cô nói | Phản bác bằng |
|---|---|
| "Khóa công khai đó không phải của tôi" | Chứng thư số do CA cấp sau khi xác minh cô, có chữ ký CA |
| "Khóa bí mật của tôi bị lộ/mất cắp" | Khóa nằm trong thẻ/token, không xuất ra được. Nếu thật sự mất thì cô phải **báo thu hồi**; chữ ký có **dấu thời gian trước** lúc báo thu hồi vẫn có giá trị |
| "Tôi ký văn bản khác" | Chữ ký gắn với từng byte; xung đột băm với SHA-256 không làm được trong thực tế. (Với SHA-1/MD5 lý lẽ này yếu đi: lý do bỏ hai hàm băm đó) |
| "Máy hiện cho tôi văn bản khác với cái bị ký" (**[Thêm]** "ký cái mình thấy") | Điểm yếu thật: phần mềm độc có thể hiện "5.000.000" mà đưa "50.000.000" vào thiết bị ký. Khắc phục: thiết bị ký có màn hình riêng, nhập PIN trên đầu đọc có bàn phím |
| "Chữ ký được tạo sau khi chứng thư hết hạn" | Dấu thời gian của bên thứ ba tin cậy |

**Về pháp lý [Thêm]**: ở Việt Nam, Luật Giao dịch điện tử 2023 (số 20/2023/QH15, hiệu lực 01/7/2024) công nhận chữ ký điện tử, trong đó có chữ ký số, có giá trị pháp lý khi đáp ứng điều kiện (chứng thư số hợp lệ, tổ chức cung cấp dịch vụ được cấp phép…). Muốn trích vào báo cáo thì tra văn bản gốc và nghị định hướng dẫn hiện hành.

Tóm lại: **chối bỏ được hay không phụ thuộc vào việc bảo vệ khóa bí mật và chuỗi tin cậy của khóa công khai**, không phụ thuộc vào thuật toán (thuật toán đã đủ mạnh).

## 8. Áp vào thẻ sinh viên

| Khái niệm | Trong đề tài | Đánh giá |
|---|---|---|
| Người ký | **Thẻ** (applet `StudentCard`) | |
| `Gen` | `rsaPair.genKeyPair()` trên thẻ lúc phát hành | Tốt: `sk` chưa từng ra ngoài chip |
| `sk` không xuất ra | Không có lệnh APDU đọc khóa bí mật | Tốt |
| Chứng thư số / CA | **Bảng `the`** trong CSDL: mã SV ↔ modulus, exponent, trạng thái | Không phải CA; **CSDL là gốc tin cậy**. Ai sửa được bảng `the` thì thay được khóa công khai → biên nhận giả được chấp nhận (giống kiểm 5). Hướng sửa: phân quyền CSDL chặt, hoặc trường ký lên bản ghi khóa |
| Thu hồi | `LOCKED` (báo mất), `REVOKED` (phát hành lại) | Có |
| "Ý chí" của người ký | `PAY`/`TOPUP` chỉ ký khi **PIN đúng nằm trong chính lệnh** | Tốt cho chống chối bỏ |
| `AUTH_CARD`, `CHECK_IN` | ký **không cần PIN** | Là chữ ký **xác thực thiết bị**, không phải "đồng ý"; đúng mục đích |
| Thông điệp | `[loại][mã SV][số tiền][số dư][bộ đếm][thời gian][nonce]` | Tách miền + chống gửi lại ([th6 mục 4.3.5](th6-mat-ma.md#435-đề-tài-ký-những-gì-từng-trường-để-làm-gì)) |
| Thẩm định | `CardRepository.recordReceipt` (`SHA1withRSA`) | Dùng hàm kiểm chuẩn của thư viện (mục 3.3) |
| Dấu thời gian | Thời gian do **máy tính** gửi xuống | Yếu cho tranh chấp: không phải bên thứ ba tin cậy |
| "Ký cái mình thấy" | Số tiền hiện trên màn hình phần mềm, PIN gõ trên máy tính | Phần mềm bị sửa có thể gửi số tiền khác xuống thẻ; thẻ ký số tiền nó nhận. Hướng sửa: đầu đọc có màn hình + bàn phím PIN |
| Thuật toán | RSA-1024 + SHA-1 (PKCS#1 v1.5) | Giới hạn Java Card 2.2.2; nâng cấp: ≥ 2048 bit, SHA-256 |

## 9. Tự làm lại

```bash
# trong một thư mục trống
printf 'Kinh gui anh Dung: dong y thanh toan 5.000.000 dong truoc ngay 10/12/2026. Ky ten: Co' > vanban.txt
cp vanban.txt vanban-sua.txt && printf 'd' >> vanban-sua.txt
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out co-bimat.pem
openssl pkey -in co-bimat.pem -pubout -out co-congkhai.pem
openssl dgst -sha256 -sign co-bimat.pem -out vanban.sig vanban.txt
openssl dgst -sha256 -verify co-congkhai.pem -signature vanban.sig vanban.txt       # Verified OK
openssl dgst -sha256 -verify co-congkhai.pem -signature vanban.sig vanban-sua.txt   # Verification failure
openssl dgst -sha256 vanban.txt vanban-sua.txt                                       # hai bản băm khác hẳn
openssl pkeyutl -verifyrecover -pubin -inkey co-congkhai.pem -in vanban.sig | od -An -tx1   # thấy DigestInfo + băm
```

Git Bash trên máy này có sẵn OpenSSL 3.5.9. Trên thẻ: lệnh `B0 32` (`AUTH_CARD`) cho thẻ ký; màn **Bảo mật thẻ** của phần mềm hiện challenge, chữ ký và kết quả kiểm.

## 10. Câu hỏi vấn đáp

**Khái niệm**
1. ★ Chữ ký số là gì? Lược đồ `(Gen, Sign, Vrfy)`: ký bằng khóa bí mật, ai có khóa công khai cũng kiểm được.
2. ★ Chữ ký số bảo đảm gì? Toàn vẹn, nguồn gốc, chống chối bỏ. Không bảo đảm bí mật, không chống gửi lại.
3. Chữ ký số khác chữ ký tay ở đâu? Gắn với từng byte nội dung: sửa nội dung là chữ ký mất hiệu lực; chữ ký tay thì giống nhau trên mọi văn bản.
4. "Không giả mạo được" hiểu chính xác là gì? Xem chữ ký của bao nhiêu văn bản cũng không tạo được chữ ký hợp lệ cho văn bản mới (EUF-CMA).

**Toán**
5. ★ RSA ký và kiểm thế nào? `σ = x^d mod n`; `σ^e mod n = x`.
6. Vì sao `σ^e` ra lại `x`? `e·d ≡ 1 mod φ(n)` và định lý Euler.
7. Vì sao không suy ra `d` từ `(n, e)`? Phải phân tích `n = p·q`.
8. Làm lại ví dụ số nhỏ? `n = 3233, e = 17, d = 2753`; ký 123 ra 2746; `2746^17 mod 3233 = 123`.

**Băm và đệm**
9. ★ Vì sao phải băm trước khi ký? RSA chỉ ký số < n; chậm; RSA trần bị giả mạo tồn tại và tính nhân (mục 3.1).
10. Ba tính chất của hàm băm, cái nào bảo vệ việc "thêm d"? Tiền ảnh thứ hai.
11. Xung đột băm ảnh hưởng gì tới chối bỏ? Người ký có thể soạn hai văn bản cùng băm để sau này chối; kẻ gian lừa ký bản vô hại.
12. DigestInfo để làm gì? Ghi thuật toán băm vào phần được ký, chống đổi sang hàm băm yếu.
13. PKCS#1 v1.5 khác PSS? Tất định / ngẫu nhiên; PSS có chứng minh an toàn.

**Tạo và thẩm định**
14. ★ Các bước cô tạo chữ ký? Sinh khóa trên thiết bị an toàn, có chứng thư → băm → biểu diễn → `x^d mod n` → gửi kèm (mục 4).
15. ★ Các bước anh Dũng thẩm định? Kiểm chứng thư (CA, hạn, thu hồi) → băm lại → `σ^e` → so cấu trúc → kiểm thời điểm (mục 5).
16. ★ **Người khác thêm "d" thì sao?** Băm khác hẳn (131/256 bit) → thẩm định thất bại → văn bản mất giá trị (mục 6).
17. Kẻ gian ký lại bằng khóa của hắn thì sao? Không kiểm được bằng khóa của cô; chỉ qua được nếu lừa người kiểm dùng khóa của hắn → cần PKI.
18. Chữ ký có cho biết sửa chỗ nào không? Không, chỉ biết đã bị sửa.

**Chối bỏ**
19. ★ **Ký số rồi có chối bỏ được không?** Về kỹ thuật không, nếu chỉ cô giữ khóa bí mật; các lý lẽ chối và cách bác bỏ ở mục 7.
20. Vì sao MAC không chống chối bỏ? Hai bên cùng khóa, ai cũng tạo được.
21. Khóa bị lộ thì chữ ký cũ còn giá trị không? Còn nếu có dấu thời gian trước lúc báo thu hồi.
22. "Ký cái mình thấy" là gì? Rủi ro thiết bị hiện một đằng, ký một nẻo; khắc phục bằng thiết bị ký có màn hình/bàn phím riêng.

**Đề tài**
23. ★ Đề tài dùng chữ ký số ở đâu? Xác thực thẻ, biên nhận nạp / trả / điểm danh.
24. Gốc tin cậy của khóa công khai trong đề tài là gì? Bảng `the` trong CSDL; đó cũng là điểm yếu nếu CSDL bị sửa.
25. Sinh viên chối "tôi không trả tiền" được không? Khó: biên nhận có chữ ký thẻ, chỉ tạo được sau khi PIN đúng; điểm yếu còn lại là thời gian do máy tính cấp và số tiền hiển thị trên phần mềm.
