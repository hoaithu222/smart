# AES, khóa sinh từ PIN, chế độ mã, đệm, và trao đổi khóa (phân tích sâu)

> Soạn 02/12/2026 theo các ý cô giảng: RSA chậm nên dữ liệu mã bằng khóa bí mật (AES); AES = bản rõ + khóa → bản mã theo khối; đề tài yêu cầu khóa sinh từ PIN (PIN ngắn hơn khóa thì sao); mỗi chế độ mã một cách; giải mã xong phải bỏ phần đệm (số 0); khóa công khai dùng để **trao đổi khóa** (ví dụ chat nhóm mã hóa đầu cuối).
> Số liệu **chạy thật** trên máy này (Java 21, một luồng) ngày 02/12/2026. Liên quan: [th6-mat-ma.md mục 3](th6-mat-ma.md#3-mật-mã-khóa-bí-mật-aes-slide-1113), [lan-2.md mục 3](../lan-2.md#3-aes-thiết-kế-và-luồng).
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Bức tranh lớn: mã lai (hybrid)

| | Khóa bí mật (AES) | Khóa công khai (RSA) |
|---|---|---|
| Tốc độ (đo trên máy này) | AES-128-CBC **≈ 729 MB/giây** | RSA-2048 giải mã ≈ 0,63 ms cho mỗi khối ≤ 190 byte → **≈ 0,29 MB/giây** |
| Mã 1 MB | ≈ 1,4 ms | 5 519 khối, **≈ 3,5 giây** |
| Tỉ lệ | | AES nhanh hơn **≈ 2 500 lần** |
| Dùng cho | **Dữ liệu** | **Trao khóa**, chữ ký, xác thực |
| Khó khăn | Hai bên phải **có chung khóa** trước | Chậm, mã được ít byte mỗi lần |

Hai loại bù cho nhau, nên mọi hệ thống thật (HTTPS, Signal/WhatsApp, thẻ ngân hàng) đều làm **mã lai**: dùng khóa công khai để **chuyển/thỏa thuận một khóa AES**, rồi dùng AES để mã dữ liệu. Trên thẻ còn chậm hơn PC nhiều (CPU 8 bit, có bộ đồng xử lý mật mã, bài 1 slide 19–20).

## 2. AES làm gì với một khối

```text
bản rõ P (16 byte) ──┐
                     ├──▶  AES  ──▶  bản mã C (16 byte)        giải: C + cùng khóa K ──▶ P
khóa K (16/24/32 B) ─┘
```

- AES là **mã khối**: một hàm hoán vị trên khối 128 bit, chọn hoán vị nào là do khóa. Không có khóa thì C trông như ngẫu nhiên.
- **[Thêm]** Bên trong: 10 / 12 / 14 vòng (khóa 128 / 192 / 256 bit), mỗi vòng gồm thay byte qua bảng S-box, dịch hàng, trộn cột, cộng khóa vòng. Chưa có tấn công thực tế nào nhanh hơn thử hết khóa: 2¹²⁸ khả năng với khóa 128 bit.
- AES **chỉ biết mã đúng 16 byte**. Dữ liệu dài hơn cần **chế độ mã** (mục 4); dữ liệu không tròn 16 cần **đệm** (mục 5).

## 3. "Khóa sinh từ PIN": PIN 6 số làm sao thành khóa 16 byte

### 3.1 Vấn đề

| | PIN `123456` | Khóa AES-128 |
|---|---|---|
| Độ dài | 6 byte (ASCII `31 32 33 34 35 36`) | 16 byte |
| Số khả năng | 10⁶ ≈ 2²⁰ | 2¹²⁸ |

Hai câu hỏi khác nhau, hay bị lẫn:

1. **Làm sao cho đủ 16 byte?** (vấn đề định dạng)
2. **Khóa đó mạnh tới đâu?** (vấn đề an toàn): **không thể mạnh hơn số khả năng của PIN**. Biến PIN thành 16 byte bằng cách nào thì kẻ gian vẫn chỉ phải thử 10⁶ PIN. **Độ dài khóa ≠ độ mạnh khóa.**

### 3.2 Các cách và đánh giá

| Cách | Ví dụ (đã chạy) | Đủ 16 byte | Vấn đề |
|---|---|---|---|
| Đệm 0 cho đủ | `31323334353600000000000000000000` | có | 10 byte đã biết trước; không có salt nên mọi thẻ cùng PIN có cùng khóa |
| Lặp PIN | `313233343536313233343536…` | có | như trên |
| **Băm** (hàm dẫn xuất khóa, KDF): `SHA-256('K' ‖ salt ‖ PIN)` lấy 16 byte | `0154EAD4A698B7BD7721CCAA69E75EFF` | có | Trông ngẫu nhiên, mỗi thẻ khác nhau nhờ salt. **Vẫn dò được**: hết 10⁶ PIN trong **0,25 giây** (đã chạy, tìm ra `123456`) |
| KDF **chậm** có chủ đích: PBKDF2-HMAC-SHA256 100 000 vòng | 0,017 giây / PIN | có | Dò 10⁶ PIN mất **≈ 4,7 giờ** một luồng: chậm hơn ~70 000 lần, nhưng vẫn dò được vì 10⁶ quá nhỏ. Trên **thẻ** không chạy được 100 000 vòng (mỗi lần băm trên thẻ tốn cỡ mili giây) |

### 3.3 Đề tài làm thế nào và vì sao vẫn chấp nhận được

```text
KEK = 16 byte đầu SHA-256('K' ‖ salt(16) ‖ PIN)            ← "khóa sinh từ PIN" (đúng yêu cầu của cô)
DEK = 16 byte ngẫu nhiên thật (2¹²⁸ khả năng)               ← khóa MÃ DỮ LIỆU
dekByPin = AES-ECB(KEK, DEK)                                 ← chỉ 16 byte được mã bằng khóa từ PIN
```

| Lớp bảo vệ | Chống |
|---|---|
| Thẻ **không cho ai đọc** `salt`, `dekByPin`, bản mã (không có lệnh APDU nào) | Lấy dữ liệu để dò offline |
| `OwnerPIN`: sai 3 lần khóa | Dò qua đầu đọc: chỉ được 3 lần thử, không phải 10⁶ |
| Phần cứng thẻ thật chống đọc EEPROM | Mổ chip lấy dữ liệu |
| Tiền tố `'K'` khác `'P'` | Biết giá trị kiểm PIN không suy ra KEK |

Điểm yếu nói thẳng (F-11): **nếu** ai lấy được bản sao toàn bộ EEPROM (giả lập thì dễ, thẻ thật thì rất khó) thì dò PIN 6 số trong dưới 1 giây. Mô hình "khóa sinh từ PIN" của đề bài có chung đặc điểm này. Hướng giảm: PIN dài / có chữ; KDF lặp nhiều vòng nếu thẻ đủ nhanh.

Vì sao DEK ngẫu nhiên mà không dùng thẳng KEK mã dữ liệu: đổi PIN chỉ bọc lại 16 byte, quên PIN mở bằng PUK ([lan-2 mục 3.1](../lan-2.md#31-khóa-được-tạo-ra-từ-mã-pin-vì-sao-dùng-dek--kek)).

## 4. Chế độ mã: mỗi chế độ một cách

### 4.1 Công thức

`E_K` = mã một khối bằng AES; `P_i`, `C_i` = khối rõ / khối mã thứ i; `⊕` = XOR.

| Chế độ | Mã | Giải | Cần đệm | Cần IV / nonce |
|---|---|---|---|---|
| **ECB** | `C_i = E_K(P_i)` | `P_i = D_K(C_i)` | có | không |
| **CBC** | `C_i = E_K(P_i ⊕ C_{i−1})`, `C_0 = IV` | `P_i = D_K(C_i) ⊕ C_{i−1}` | có | IV 16 byte, **không đoán trước được** |
| **CTR** **[Thêm]** | `C_i = P_i ⊕ E_K(nonce ‖ i)` | như mã | **không** | nonce **không bao giờ lặp** với cùng khóa |
| **GCM** **[Thêm]** | CTR + **thẻ xác thực** 16 byte (GHASH) | kiểm thẻ trước, sai thì từ chối | không | nonce 12 byte không lặp |

### 4.2 Thực nghiệm: bản rõ 3 khối giống nhau `AAAA…`

```text
ECB : B1074472445112F4... | B1074472445112F4... | B1074472445112F4...   ← 3 khối mã GIỐNG NHAU: lộ cấu trúc
CBC : 3844A7AF35AC05B6... | 1B0D30FEB90CB746... | 4987A88C670674ED...   ← khác nhau
CBC mã lại cùng bản rõ với IV mới → bản mã khác lần trước                  ← kẻ nghe không biết hai lần gửi cùng nội dung
CTR : bản rõ 21 byte → bản mã 21 byte                                       ← không cần đệm
GCM : bản rõ 21 byte → bản mã 37 byte (21 + 16 byte thẻ xác thực)
```

### 4.3 Thực nghiệm: kẻ gian lật **1 bit** bản mã (bit đầu khối 0)

| Chế độ | Giải ra | Ý nghĩa |
|---|---|---|
| CBC | khối 0 thành **rác** `ECCA1702…`; khối 1 **chỉ byte đầu đổi** `41 → 40`; khối 2 nguyên vẹn | Kẻ gian **điều khiển được** việc lật đúng bit ở khối sau, đổi lại phá khối hiện tại. Đây là F-13 của đề tài |
| CTR | byte 0 `41 → 40`, **không ai biết** | Lật bit nào ra bit đó: rất dễ sửa có chủ đích (vd sửa số tiền) |
| GCM | **từ chối** (`AEADBadTagException`) | Có xác thực toàn vẹn |

Kết luận: **mã hóa ≠ chống sửa**. ECB/CBC/CTR chỉ giữ bí mật. Muốn phát hiện sửa phải có MAC hoặc dùng chế độ có xác thực (GCM).

### 4.4 So sánh tổng hợp

| | ECB | CBC | CTR | GCM |
|---|---|---|---|---|
| Giấu mẫu lặp | **không** | có | có | có |
| Chạy song song khi mã | có | **không** | có | có |
| Lỗi/sửa 1 bit lan ra | 1 khối | 1 khối + 1 bit khối sau | đúng 1 bit | bị từ chối |
| Phát hiện sửa | không | không | không | **có** |
| Dùng lại IV/nonce | — | lộ bản rõ trùng phần đầu | **thảm họa**: XOR hai bản mã ra XOR hai bản rõ | thảm họa (lộ cả khóa xác thực) |
| Java Card 2.2.2 | `ALG_AES_BLOCK_128_ECB_NOPAD` | `ALG_AES_BLOCK_128_CBC_NOPAD` | không có | không có (từ 3.0.x) |

### 4.5 Đề tài chọn gì, vì sao

| Việc | Chế độ | Lý do |
|---|---|---|
| Bọc DEK bằng KEK | **ECB** | DEK đúng 1 khối 16 byte ngẫu nhiên: không có mẫu lặp để lộ; ECB không cần IV |
| Mã thông tin, ảnh | **CBC** | Giấu mẫu lặp (ảnh JPEG có nhiều khối giống nhau); có sẵn trong 2.2.2 |
| IV | IV gốc **ngẫu nhiên mới mỗi lần ghi lại** đối tượng; IV khối k = IV gốc XOR k (byte cuối) | Mỗi khối 240 byte giải độc lập được; không lặp IV với cùng DEK |
| Toàn vẹn | **chưa có** | 2.2.2 không có GCM; hướng sửa: thêm MAC từng khối (F-13) |

## 5. Đệm, và vì sao "giải mã xong phải bỏ số 0"

### 5.1 Vì sao phải đệm

ECB và CBC chỉ nhận dữ liệu **bội 16 byte**. Dữ liệu 4 byte phải thêm 12 byte. Sau giải mã, phần thêm vào phải **bỏ đi** mới ra đúng dữ liệu gốc. Đó là bước "xóa số 0" cô nói. Nhưng **bỏ thế nào** mới đúng phụ thuộc cách đệm.

### 5.2 Thực nghiệm: dữ liệu thật kết thúc bằng `00 00`

```text
Dữ liệu 4 byte : 12 34 00 00
Đệm 0          : 12 34 00 00 00 00 00 00 00 00 00 00 00 00 00 00
                 → "xóa hết số 0 cuối" → 12 34                     ← MẤT 2 byte 00 thật!
ISO 9797-1 c.2 : 12 34 00 00 80 00 00 00 00 00 00 00 00 00 00 00
                 → bỏ các 00 cuối, rồi bỏ byte 80 → 12 34 00 00    ← đúng
PKCS#7         : 12 34 00 00 0C 0C 0C 0C 0C 0C 0C 0C 0C 0C 0C 0C   ← đọc byte cuối (0C = 12) rồi bỏ 12 byte
Dữ liệu đúng 16 byte → đệm ISO thành 32 byte (thêm NGUYÊN một khối 80 00 …)
```

| Cách đệm | Bỏ đệm | Mơ hồ? |
|---|---|---|
| Đệm 0 | bỏ mọi `00` cuối | **Có**: không phân biệt `00` của dữ liệu với `00` đệm. Chỉ dùng được khi dữ liệu **không bao giờ** kết thúc bằng `00` hoặc độ dài được lưu riêng |
| **ISO/IEC 9797-1 cách 2** (đề tài) | bỏ `00` cuối tới khi gặp `80`, bỏ `80` | Không: luôn có ít nhất byte `80` |
| PKCS#7 (Java gọi `PKCS5Padding`) | đọc byte cuối = số byte cần bỏ | Không |

### 5.3 Trong đề tài

```text
Ghi : máy tính TLV ─ CardCrypto.pad (thêm 80, rồi 00 cho đủ bội 16) ─▶ WRITE_OBJ ─▶ thẻ AES-CBC NOPAD ─▶ EEPROM
Đọc : EEPROM ─▶ thẻ AES-CBC giải ─▶ READ_OBJ (vẫn còn 80 00…) ─▶ CardCrypto.unpad (bỏ 00, bỏ 80) ─▶ TLV
```

- Đệm và bỏ đệm làm **ở máy tính** ([CardCrypto.pad/unpad](../../code/host/src/sinhvien/host/CardCrypto.java)); thẻ chỉ nhận bội 16 và trả nguyên khối, vì Java Card 2.2.2 chỉ có AES `NOPAD`.
- `unpad` không thấy byte `80` → báo lỗi "sai khóa hoặc dữ liệu hỏng": một kiểm tra **yếu** (không thay được MAC).
- **[Thêm]** Ở hệ thống mạng, nếu bên giải mã **báo lỗi đệm khác với lỗi khác**, kẻ gian gửi hàng nghìn bản mã đã sửa và nhìn thông báo để đoán bản rõ (tấn công "padding oracle", Vaudenay 2002). Đề tài không bị kiểu này vì thẻ chỉ giải mã sau khi có PIN và trả bản rõ cho chính chủ thẻ; nhưng hệ thống mạng thì nên dùng GCM.

## 6. Trao đổi khóa: khóa công khai giải bài toán "chia sẻ khóa"

### 6.1 Vấn đề của khóa bí mật

AES nhanh nhưng **hai bên phải có chung khóa trước**. Gửi khóa qua chính kênh đang bị nghe là lộ khóa. Với n người liên lạc từng cặp cần n(n−1)/2 khóa (100 người: 4 950 khóa). Khóa công khai giải quyết bằng hai cách.

### 6.2 Cách 1: bọc khóa (key transport) – ví dụ chat nhóm của cô (đã chạy)

```text
Cô sinh khóa nhóm AES-128 ngẫu nhiên K = 00A8E513BC52A63A42930324FEA4683E
Cô bọc K bằng khóa CÔNG KHAI của từng bạn (RSA-2048 OAEP):
   gói cho Ngọc (256 byte), gói cho Thảo (256 byte), gói cho Thu (256 byte)   → gửi qua server chat
Mỗi bạn mở gói của mình bằng khóa BÍ MẬT của mình → ra đúng K                  (3/3 đúng)
Thảo thử mở gói dành cho Ngọc                                                → KHÔNG được
Từ đây mọi tin nhắn mã bằng AES-GCM với K: "Chieu nay hop luc 3h" → 36 byte; Thu giải đúng
```

**Vì sao "bắt được gói trao khóa cũng không làm gì được"**: kẻ nghe trộm (kể cả server chat) thấy khóa công khai của mọi người, ba gói 256 byte và các tin nhắn đã mã. Muốn ra K phải mở một gói, mà mở gói cần **khóa bí mật** của người nhận (chưa từng đi trên mạng), tức phải phá RSA (phân tích thừa số). Đó là **mã hóa đầu cuối**: chỉ hai đầu (các thành viên) có khóa; server chỉ chuyển tiếp bản mã.

### 6.3 Cách 2: thỏa thuận khóa Diffie–Hellman **[Thêm]** (đã chạy, X25519)

```text
Cô: cặp (a, A = a·G)         Ngọc: cặp (b, B = b·G)        gửi cho nhau A và B (công khai)
Cô tính  a·B = 05C11A440F661342F527A63C101AEA04...
Ngọc tính b·A = 05C11A440F661342F527A63C101AEA04...   ← TRÙNG NHAU; khóa chung không bao giờ đi trên đường truyền
```

Kẻ nghe thấy A, B nhưng tính a·b·G từ A, B là bài toán logarit rời rạc, không làm được. Dùng khóa DH **tạm thời** mỗi phiên còn cho **bí mật chuyển tiếp** (forward secrecy): sau này lộ khóa dài hạn cũng không giải được phiên cũ. Cách 1 (bọc bằng RSA) **không** có tính chất này: lộ khóa bí mật của Ngọc → mở được mọi gói đã ghi lại → đọc được mọi tin cũ. Vì vậy TLS 1.3, Signal dùng DH tạm thời.

### 6.4 Giới hạn: kẻ đứng giữa chủ động (đã chạy)

Nghe trộm **thụ động** thì vô ích. Nhưng kẻ **chủ động** chen vào lúc trao khóa công khai và đưa cho cô **khóa công khai của hắn** thay vì của Ngọc:

```text
Cô bọc K bằng "khóa của Ngọc" (thật ra của kẻ gian) → kẻ gian mở được K: true
Vân tay khóa thật của Ngọc : 63C941F3713942B7...
Vân tay khóa kẻ gian       : 67BF9EA01B6AFF8D...     ← khác: so vân tay qua kênh khác là phát hiện
```

Cách chống: **xác thực khóa công khai**: chứng thư số (HTTPS), so "mã an toàn / vân tay" khi gặp trực tiếp (Signal gọi là *safety number*, WhatsApp gọi là *security code*), hoặc khóa công khai được ký bởi bên tin cậy. Đây cũng là lý do đề tài lấy khóa công khai của thẻ **lúc phát hành, tại chỗ** và tin CSDL chứ không tin thẻ tự đưa ([dang-ky-xac-thuc.md](dang-ky-xac-thuc.md)).

### 6.5 Thêm cho chat nhóm **[Thêm]**

| Vấn đề | Cách làm |
|---|---|
| Thêm thành viên | Bọc khóa nhóm cho người mới (họ đọc được tin từ lúc vào nếu dùng khóa mới) |
| **Xóa thành viên** | **Sinh khóa nhóm mới**, bọc cho những người còn lại; nếu không, người bị xóa vẫn đọc được tin sau |
| Tin có bị sửa không | AES-GCM (thẻ xác thực) hoặc ký tin nhắn |
| Ai gửi tin | Ký bằng khóa bí mật của người gửi (khóa nhóm chung không cho biết ai gửi) |

## 7. Áp vào thẻ sinh viên

| Ý của cô | Đề tài |
|---|---|
| Dữ liệu mã bằng khóa bí mật vì RSA chậm | Thông tin + ảnh (tới 8,4 KB) mã **AES-128** trên thẻ; RSA chỉ ký challenge và biên nhận |
| Bản rõ + khóa → bản mã theo khối | 240 byte mỗi lệnh = 15 khối AES, CBC |
| Khóa sinh từ PIN, PIN ngắn hơn khóa | **KDF**: 16 byte đầu `SHA-256('K'‖salt‖PIN)` (mục 3.3) → bọc DEK ngẫu nhiên |
| Mỗi chế độ một cách | ECB bọc DEK (1 khối), CBC cho dữ liệu, IV ngẫu nhiên mỗi lần ghi (mục 4.5) |
| Giải mã xong bỏ số 0 | ISO 9797-1 cách 2: bỏ `00` cuối và byte `80` (`CardCrypto.unpad`), không bị mất `00` thật |
| Khóa công khai để trao đổi khóa | Đề tài **không cần** (dữ liệu nằm trên thẻ, một máy, không gửi qua mạng). Mở rộng: máy tính sinh khóa phiên AES, bọc bằng **khóa công khai của thẻ**, thẻ mở bằng khóa bí mật → mã đường truyền APDU ([th6 mục 4.5](th6-mat-ma.md#45-gửi-dữ-liệu-bí-mật-cho-một-người-bằng-mật-mã-khóa-công-khai-slide-8)) |
| (chưa có) Chống sửa bản mã | F-13: CBC không có MAC (mục 4.3 chứng minh kẻ gian lật được bit) |

## 8. Câu hỏi vấn đáp

**AES, tốc độ**
1. ★ Vì sao dữ liệu mã bằng AES mà không bằng RSA? RSA chậm hơn hàng nghìn lần (đo: ≈ 2 500 lần) và mỗi lần chỉ mã được ≤ 190 byte (RSA-2048 OAEP) / ≤ 117 byte (RSA-1024 PKCS#1).
2. AES khối bao nhiêu, khóa bao nhiêu, mấy vòng? 128 bit; 128/192/256; 10/12/14 vòng.
3. Mã lai là gì? Khóa công khai chuyển khóa AES, AES mã dữ liệu.

**Khóa từ PIN**
4. ★ PIN 6 số mà khóa AES 16 byte thì làm sao? Dùng hàm dẫn xuất khóa: băm (có salt) rồi lấy 16 byte; không đệm 0, không lặp PIN.
5. ★ Khóa 16 byte sinh từ PIN có mạnh bằng khóa ngẫu nhiên 16 byte không? Không: chỉ 10⁶ khả năng; dò hết trong 0,25 giây nếu có dữ liệu (đã đo).
6. Vì sao cần salt? Mỗi thẻ khác khóa dù cùng PIN; chặn bảng tính sẵn.
7. PBKDF2 giúp gì, sao thẻ không dùng? Làm chậm dò (≈ 4,7 giờ thay vì 0,25 giây); thẻ băm chậm, không chạy nổi 100 000 vòng.
8. Vậy đề tài dựa vào gì? Thẻ không cho đọc dữ liệu, `OwnerPIN` khóa sau 3 lần, phần cứng chống đọc trộm.

**Chế độ**
9. ★ ECB khác CBC? Mỗi khối độc lập / khối rõ XOR khối mã trước; ECB lộ mẫu lặp (đã chạy: 3 khối mã giống nhau).
10. IV là gì, phải thế nào? Giá trị khởi tạo cho CBC, không bí mật, không đoán trước, không lặp với cùng khóa.
11. CTR, GCM khác gì? CTR biến AES thành dòng khóa, không cần đệm; GCM = CTR + thẻ xác thực.
12. ★ Sửa 1 bit bản mã CBC thì sao? Khối đó thành rác, khối sau lật đúng bit đó; không bị phát hiện (đã chạy).
13. Mã hóa có chống sửa không? Không; cần MAC hoặc GCM.
14. Vì sao đề tài bọc DEK bằng ECB mà dữ liệu bằng CBC? DEK 1 khối ngẫu nhiên; dữ liệu nhiều khối có mẫu lặp.
15. Dùng lại nonce trong CTR thì sao? XOR hai bản mã ra XOR hai bản rõ.

**Đệm**
16. ★ Vì sao phải đệm? ECB/CBC chỉ mã bội 16 byte.
17. ★ Vì sao không đệm bằng 0 rồi "xóa số 0"? Dữ liệu thật kết thúc bằng `00` sẽ bị mất (đã chạy: `12 34 00 00` → `12 34`).
18. Đề tài đệm thế nào? ISO 9797-1 cách 2: `80` rồi `00`; bỏ ngược lại. Dữ liệu đúng 16 byte thì thêm hẳn một khối.
19. Ai đệm, thẻ hay máy tính? Máy tính; Java Card 2.2.2 chỉ có AES NOPAD.
20. Padding oracle là gì? Báo lỗi đệm khác lỗi khác làm lộ bản rõ; đề tài không bị vì giải mã cần PIN.

**Trao đổi khóa**
21. ★ Mật mã khóa bí mật khó ở đâu? Hai bên phải có chung khóa trước; n người cần n(n−1)/2 khóa.
22. ★ Khóa công khai giải quyết thế nào? Bọc khóa AES bằng khóa công khai của người nhận, hoặc thỏa thuận Diffie–Hellman.
23. ★ Bắt được gói trao khóa thì có làm gì được không? Không: mở gói cần khóa bí mật của người nhận (đã chạy: Thảo không mở được gói của Ngọc).
24. Mã hóa đầu cuối là gì? Chỉ các đầu (người dùng) giữ khóa; server chỉ chuyển bản mã.
25. ★ Vậy có tấn công được không? Có, nếu kẻ đứng giữa tráo khóa công khai (đã chạy) → phải xác thực khóa công khai (vân tay, chứng thư).
26. Bí mật chuyển tiếp là gì? Lộ khóa dài hạn không giải được phiên cũ; có với DH tạm thời, không có với bọc khóa bằng RSA.
27. Xóa một người khỏi nhóm thì làm gì với khóa? Sinh khóa nhóm mới, bọc lại cho người còn lại.
28. Đề tài có dùng trao đổi khóa không? Không (dữ liệu trên thẻ, một máy); hướng mở rộng: khóa phiên bọc bằng khóa công khai của thẻ để mã đường truyền.
