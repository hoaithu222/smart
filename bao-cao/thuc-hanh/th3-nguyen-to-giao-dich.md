# TH3 – Thao tác nguyên tử và giao dịch: ví dụ thẻ trừ tiền

> Phân tích mã của bài: [thuc-hanh/phan-tich/th3.md](../../thuc-hanh/phan-tich/th3.md). Đề: [th3-thao-tac-nguyen-to-va-giao-dich.md](../../smart/docs/th3-thao-tac-nguyen-to-va-giao-dich.md). Hình: [h08-giao-dich-tru-tien.svg](../../kien-thuc/hinh/h08-giao-dich-tru-tien.svg).
> **[Thêm]** = ngoài tài liệu của cô.

## Đọc nhanh trong 1 phút

- Thẻ lấy điện từ đầu đọc. **Rút thẻ = mất điện ngay**, kể cả khi đang ghi dở.
- **Nguyên tử**: **một** lần ghi thì hoặc xong hẳn, hoặc như chưa ghi. Thẻ tự làm.
- **Giao dịch**: **nhiều** lần ghi thì hoặc được tất cả, hoặc không được gì. Applet phải tự gọi `beginTransaction` … `commitTransaction`.
- Chỉ **bộ nhớ bền** (EEPROM) được trả về giá trị cũ. RAM thì không.
- Trừ tiền an toàn: **kiểm hết → giao dịch (số dư + bộ đếm + nhật ký) → ký biên nhận**.

## 0. Vài từ cần hiểu trước

| Từ | Nghĩa dễ hiểu |
|---|---|
| Bộ nhớ **bền** (EEPROM) | Như ổ cứng: rút thẻ vẫn còn. Ví dụ `balance` (số dư) |
| Bộ nhớ **tạm** (RAM) | Rút thẻ là mất. Ví dụ mảng tạm, biến khai báo trong hàm |
| "Xé thẻ" | Rút thẻ khỏi đầu đọc khi thẻ đang chạy |
| JCRE | Phần mềm nền của thẻ chạy applet, giống "hệ điều hành" |
| APDU | Một gói lệnh máy tính gửi xuống thẻ. Mỗi lệnh chạy một lần hàm `process` |
| SW | 2 byte mã kết quả cuối phản hồi. `90 00` = thành công |
| Commit | Chốt: các thay đổi trở thành vĩnh viễn |
| Abort | Hủy: trả mọi thứ về như trước khi mở giao dịch |

## 1. Vấn đề: vì sao phải quan tâm

Giả sử số dư là 100, bộ đếm giao dịch là 4, người dùng trả 30. Thẻ phải ghi **3 thứ**:

1. số dư: 100 → 70
2. bộ đếm: 4 → 5
3. thêm một dòng vào nhật ký

Thẻ ghi lần lượt, không ghi cùng một lúc. Nếu người dùng rút thẻ ngay sau việc 1:

| | Đúng ra phải là | Thực tế còn lại trên thẻ |
|---|---|---|
| Số dư | 70 | 70 |
| Bộ đếm | 5 | **4** |
| Nhật ký | có dòng "trả 30" | **không có** |

Tiền đã mất mà không có dấu vết nào. Dữ liệu "nửa cũ nửa mới" như vậy gọi là **không nhất quán**. Bài TH3 dạy cách tránh.

## 2. Hai cấp bảo đảm

| Cấp | Bảo đảm | Ai lo |
|---|---|---|
| **Nguyên tử** | Ghi **một** trường bền (hoặc một phần tử mảng bền, hoặc một lần `Util.arrayCopy` vào mảng bền): xong hẳn hoặc giữ giá trị cũ | JCRE tự làm |
| **Giao dịch** | **Nhiều** lần ghi bền: tất cả hoặc không gì | Applet gọi `JCSystem.beginTransaction()` … `commitTransaction()` (hủy: `abortTransaction()`) |

### 2.1 Nguyên tử: bảo vệ từng lần ghi

Ví dụ của cô: một trường đang là `1`, đang ghi thành `2` thì rút thẻ. Cắm lại, trường là `1` hoặc `2`, **không bao giờ là giá trị rác**.

Nhưng nguyên tử **không** lo cho nhiều lần ghi. Chép mảng 8 byte bằng vòng `for`, rút thẻ sau phần tử thứ 3:

```text
u (nguồn) : 01 02 03 04 05 06 07 08
t (đích)  : 01 02 03 00 00 00 00 00     ← từng ô đều đúng, nhưng cả mảng thì dở dang
```

### 2.2 Giao dịch: bảo vệ cả nhóm

```java
JCSystem.beginTransaction();    // từ đây: nhớ lại giá trị cũ
   ... ghi nhiều thứ vào bộ nhớ bền ...
JCSystem.commitTransaction();   // chốt tất cả
// hoặc JCSystem.abortTransaction();  // trả tất cả về cũ
```

Cách hình dung (mô hình để hiểu; bên trong mỗi hãng thẻ cài đặt khác nhau):

```text
beginTransaction      mở một "sổ nháp" nằm trong bộ nhớ bền
mỗi lần ghi           chép giá trị CŨ vào sổ, rồi mới ghi giá trị mới
commitTransaction     vứt sổ  → giá trị mới là chính thức
abort / mất điện      chép giá trị cũ từ sổ trở lại  (mất điện: làm ở lần cấp điện sau)
```

Sổ nháp này tên là **bộ đệm giao dịch** (commit buffer). Nó có **dung lượng giới hạn**, nên giao dịch phải ngắn.

### 2.3 Cái gì được trả lại khi hủy

| Ghi vào đâu / bằng cách nào | Hủy có trả lại không? |
|---|---|
| Trường bền (`balance = …`) | **Có** |
| Phần tử mảng bền (`log[i] = …`) | **Có** |
| `Util.arrayCopy`, `Util.setShort` vào mảng bền | **Có** |
| `Util.arrayCopyNonAtomic`, `arrayFillNonAtomic` | **Không** |
| Mảng tạm (RAM) | **Không** |
| Biến cục bộ, tham số (RAM) | **Không** |
| Bộ đếm sai PIN khi `OwnerPIN.check` | **Không** **[Thêm]** |
| `OwnerPIN.update` (đặt PIN mới) | **Có** **[Thêm]** |

Hai dòng cuối dễ nhầm: **so PIN** thì bộ đếm nằm ngoài giao dịch, còn **đặt PIN mới** thì theo giao dịch.

## 3. Ba ví dụ trong bài, chạy từng bước

| Dạng | Applet | Kết quả | Rút ra |
|---|---|---|---|
| Chép mảng trong giao dịch, commit / abort | [Applet3](../../thuc-hanh/src/bai3_Transaction/Applet3.java#L43) (ví dụ 1) | commit: đủ 8 byte; abort: giữ giá trị **trước giao dịch** | Tất cả hoặc không |
| Abort giữa vòng lặp rồi mở giao dịch mới | [Applet1](../../thuc-hanh/src/bai3_Transaction/Applet1.java#L43) (ví dụ 2) | `00 00 00 00 00 00 06 07 08 09` | Phần trước abort bị hủy; phần sau commit được giữ |
| Cái gì được hoàn tác | [Applet2](../../thuc-hanh/src/bai3_Transaction/Applet2.java#L42) (mục 3.3) | bền `00 00 00`; tạm `02 04 06`; cục bộ `01` | Chỉ bền bị hoàn tác |

### 3.1 Ví dụ 1: chép hết hoặc không chép gì

`u = 01 … 08`, `t` ban đầu toàn `00`.

| Lệnh gửi | Thẻ làm | `t` sau lệnh |
|---|---|---|
| `00 01 00 00` | mở giao dịch, chép, **abort** | `00 00 00 00 00 00 00 00` |
| `00 00 00 00` | mở giao dịch, chép, **commit** | `01 02 03 04 05 06 07 08` |
| `00 01 00 00` | chép lại rồi **abort** | vẫn `01 … 08` |

Dòng cuối quan trọng: abort **không phải là xóa về 0**, mà là về **giá trị ngay trước `beginTransaction`**.

> Đề in `for(int i=0; i++; i<t.length)`: điều kiện và phần tăng bị đổi chỗ, và Java Card không dùng `int`. Bản đúng: `for (short i = 0; i < (short) t.length; i++)`.

### 3.2 Ví dụ 2: hủy giữa vòng lặp

`buffer1 = 00 01 … 09`, `buffer2` ban đầu toàn `00`.

```java
JCSystem.beginTransaction();                 // giao dịch 1
for (short i = 0; i < 10; i++) {
    buffer2[i] = buffer1[i];                 // (a) chép TRƯỚC
    if (i == (short) 5) {                    // (b) kiểm SAU
        JCSystem.abortTransaction();         //     hủy giao dịch 1
        JCSystem.beginTransaction();         //     mở giao dịch 2
    }
}
JCSystem.commitTransaction();                // chốt giao dịch 2
```

| Thời điểm | Thuộc giao dịch | `buffer2` |
|---|---|---|
| Bắt đầu | – | `00 00 00 00 00 00 00 00 00 00` |
| Chép xong `i` = 0…4 | 1 | `00 01 02 03 04 00 00 00 00 00` |
| Chép xong `i` = 5 | 1 | `00 01 02 03 04 05 00 00 00 00` |
| `abort` | hủy 1 | `00 00 00 00 00 00 00 00 00 00` |
| Chép `i` = 6…9 | 2 | `00 00 00 00 00 00 06 07 08 09` |
| `commit` | chốt 2 | `00 00 00 00 00 00 06 07 08 09` |

- **Vì sao phần tử 5 cũng mất?** Vì lệnh chép (a) đứng **trước** câu `if` (b), nên phần tử 5 đã được ghi trong giao dịch 1.
- **Bẫy nhỏ**: phần tử 0 nhìn vào luôn là `00` vì `buffer1[0] = 0`, không dùng nó để biết có hoàn tác hay không.

Hai biến thể để tự kiểm hiểu thật **[Thêm]** (suy ra từ quy tắc, chưa chạy):

| Nếu sửa mã | `buffer2` | Giải thích |
|---|---|---|
| Đặt khối `if` **trước** lệnh chép | `00 00 00 00 00 05 06 07 08 09` | Phần tử 5 được chép trong giao dịch 2 |
| Bỏ `beginTransaction` thứ hai | `00 00 00 00 00 00 06 07 08 09`, SW `6F 00` | `i` = 6…9 ghi ngoài giao dịch nên còn lại; `commit` cuối ném lỗi vì không có giao dịch nào |

### 3.3 Ví dụ 3: cái gì được hoàn tác

Ba nơi chứa, cùng ghi trong một giao dịch rồi **abort**:

```java
JCSystem.beginTransaction();
for (byte i = 0; i < 3; i++) {
    buffer1[i] = (byte) (i + 1);             // mảng BỀN
    buffer2[i] = (byte) (2 * (byte) (i + 1)); // mảng TẠM
}
byte a_local = 1;                            // biến CỤC BỘ
JCSystem.abortTransaction();
```

| Biến | Nằm ở đâu | Trước abort | Sau abort |
|---|---|---|---|
| `buffer1` | EEPROM | `01 02 03` | `00 00 00` ← bị trả lại |
| `buffer2` | RAM (mảng tạm) | `02 04 06` | `02 04 06` ← giữ |
| `a_local` | RAM (ngăn xếp) | `01` | `01` ← giữ |

Phản hồi: `00 00 00 | 02 04 06 | 01 | 90 00`.

Mã nhóm khác đề một điểm: đề viết `new byte[3]` ngay trong `process` (mỗi lần gọi tốn thêm EEPROM); [Applet2](../../thuc-hanh/src/bai3_Transaction/Applet2.java#L22) tạo một lần trong hàm tạo và đặt `buffer1` về 0 trước giao dịch.

> **Nói đúng khi vấn đáp**: ba kết quả trên khớp tài liệu của cô và chạy được bằng công cụ mô phỏng. jCardSim không tự hoàn tác giao dịch, công cụ của nhóm mô phỏng việc đó, nên vẫn cần xác nhận trên JCIDE.

## 4. Quy tắc của giao dịch

| Quy tắc | Chi tiết |
|---|---|
| Mất điện giữa giao dịch | Lần cấp điện sau, JCRE khôi phục giá trị cũ |
| `process` kết thúc khi giao dịch còn mở (kể cả vì `ISOException`) | JCRE tự **hủy** giao dịch **[Thêm]** |
| Giao dịch kéo qua 2 lệnh APDU | Không được, do quy tắc trên **[Thêm]** |
| Lồng giao dịch | Không được: `TransactionException.IN_PROGRESS` **[Thêm]** |
| `commit`/`abort` khi chưa mở | `TransactionException.NOT_IN_PROGRESS` **[Thêm]** |
| Ghi quá nhiều | Bộ đệm giao dịch đầy: `TransactionException.BUFFER_FULL`; xem `JCSystem.getMaxCommitCapacity()` **[Thêm]** |
| `Util.arrayCopy` vào mảng bền, ngoài giao dịch | Vẫn nguyên tử, và cũng dùng bộ đệm giao dịch bên trong nên không chép quá lớn được **[Thêm]** |
| `Util.arrayCopyNonAtomic`, `arrayFillNonAtomic` | **Không** được hoàn tác dù nằm trong giao dịch |
| Bộ đếm sai của `OwnerPIN` | **Không** bị hoàn tác (chống dùng abort để thử PIN miễn phí) **[Thêm]** |
| Đối tượng tạo trong giao dịch bị hủy | Tham chiếu tới nó bị đặt về `null` **[Thêm]** |

**Nguyên tắc viết**: **kiểm hết rồi mới ghi**. Mọi điều kiện có thể ném lỗi (PIN sai, số tiền sai, không đủ tiền) đặt **trước** `beginTransaction`; trong giao dịch chỉ còn các lệnh ghi.

## 5. Ví dụ thẻ trừ tiền (lệnh PAY của đề tài)

Mã: `transfer` [627–666](../../code/applet/src/sinhvien/StudentCard.java#L627). Hàm này dùng chung cho nạp và trả.

### 5.1 Mã rút gọn

```java
// ---- PHẦN 1: KIỂM (chưa đụng vào dữ liệu ví) ----
requireState(STATE_ACTIVE);                              // thẻ đã phát hành, không bị khóa
if ((short) (p + 14) != end) ...                         // đúng độ dài
if (!checkSecret(pin, ...)) throwWrongSecret(pin);       // đúng PIN
if (amount <= 0 || amount > MAX_BALANCE) ...             // số tiền hợp lệ
if (amount > balance) ...                                // đủ tiền
newBal = (short) (balance - amount);                     // mới TÍNH vào biến RAM, chưa ghi

// ---- PHẦN 2: GHI (tất cả hoặc không) ----
JCSystem.beginTransaction();
balance = newBal;
txCounter = (short) (txCounter + 1);
appendLog(type, amount, buf, (short) (p + 2));
JCSystem.commitTransaction();

// ---- PHẦN 3: BÁO KẾT QUẢ ----
signReceipt(apdu, type, amount, buf, (short) (p + 2));
```

| Kiểm gì | Sai thì thẻ trả |
|---|---|
| Trạng thái thẻ | `69 85` (chưa phát hành) / `64 00` (thẻ bị khóa, chặn ngay ở `process`) |
| Độ dài dữ liệu (sau PIN phải còn đúng 14 byte: tiền 2 + thời gian 4 + nonce 8) | `67 00` |
| PIN (`OwnerPIN` **giảm bộ đếm trước** rồi mới so) | `63 Cx` (còn x lần) / `69 83` (đã khóa) |
| Số tiền trong 1…30000 (đơn vị nghìn đồng) | `6A 83` |
| Nạp vượt trần | `6A 84` |
| Trả quá số dư | `6A 85` |

### 5.2 Bên trong giao dịch, từng bước

Số dư 100, bộ đếm 4, nhật ký có 4 dòng, trả 30:

| Sau lệnh | `balance` | `txCounter` | `logCount` | Sổ nháp đang giữ giá trị cũ của |
|---|---|---|---|---|
| (trước đó) | 100 | 4 | 4 | – |
| `beginTransaction` | 100 | 4 | 4 | (mở, còn trống) |
| `balance = newBal` | **70** | 4 | 4 | số dư = 100 |
| `txCounter + 1` | 70 | **5** | 4 | + bộ đếm = 4 |
| `appendLog` | 70 | 5 | **5** | + ô nhật ký 12 byte, `logHead`, `logCount` |
| `commitTransaction` | 70 | 5 | 5 | **vứt sổ**: không quay lại được nữa |

Rút thẻ ở bất kỳ dòng nào **trước** `commit` → cắm lại là 100 / 4 / 4. Bản thân `commit` cũng nguyên tử: hoặc đã chốt, hoặc coi như chưa **[Thêm]**.

### 5.3 Vì sao ký biên nhận **sau** commit

Biên nhận là chữ ký RSA của thẻ nói "tôi đã trừ 30, còn 70". Chỉ được nói câu đó khi việc trừ đã **chắc chắn**. Nếu ký trước rồi giao dịch bị hủy, sẽ có một biên nhận hợp lệ cho một lần trả tiền không xảy ra. Ngoài ra ký không ghi gì vào bộ nhớ bền (chỉ dùng `tmp` trong RAM), nên đưa vào giao dịch cũng không được gì.

### 5.4 Rút thẻ ở từng thời điểm

```text
kiểm điều kiện → kiểm PIN → kiểm tiền → [ GIAO DỊCH ] → ký → gửi → máy tính ghi CSDL
      A              B                         C               D              E
```

| | Rút thẻ / sự cố lúc | Trên thẻ | Máy tính | Có lệch không |
|---|---|---|---|---|
| **A** | Trước khi kiểm PIN | không đổi gì | không nhận phản hồi → báo lỗi | Không |
| **B** | Đang kiểm PIN | bộ đếm PIN có thể đã giảm 1 (kể cả PIN đúng) | báo lỗi | Không lệch tiền; lần sau nhập đúng thì bộ đếm về 3 |
| **C** | Trong giao dịch (vd đã trừ tiền, chưa ghi nhật ký) | **JCRE hoàn tác** lần cấp điện sau | không có biên nhận | Không: coi như chưa thanh toán |
| **D** | Sau commit, trước khi máy nhận biên nhận | đã trừ tiền, có nhật ký, bộ đếm tăng | **không có biên nhận** | **Có**: thẻ đi trước CSDL |
| **E** | Máy đã nhận biên nhận nhưng ghi CSDL lỗi hoặc phần mềm tắt | như D | biên nhận chỉ nằm trong RAM máy tính, phần mềm **không lưu lại để thử lại** ([CashierPage 119–120](../../code/host/src/sinhvien/ui/CashierPage.java#L119)) | **Có**, như D |

Ở E, nếu máy ghi CSDL bình thường thì việc rút thẻ sau đó không ảnh hưởng gì.

**Phát hiện lệch thế nào**: màn Ví so bộ đếm trên thẻ với bộ đếm cuối trong CSDL ([WalletPage 130](../../code/host/src/sinhvien/ui/WalletPage.java#L130)). Thẻ 5, CSDL 4 → "Thẻ có 1 giao dịch chưa ghi sổ". Chỉ **phát hiện**, không ghi bù được vì nhật ký trên thẻ không có chữ ký (F-08).

**Giới hạn của cách phát hiện** (đọc mã, chưa chạy thử): CSDL nhận mọi biên nhận có bộ đếm **lớn hơn** lần cuối, không đòi liền kề ([CardRepository 357](../../code/host/src/sinhvien/host/CardRepository.java#L357)). Nếu giao dịch số 5 bị mất rồi giao dịch số 6 ghi thành công, CSDL nhảy lên 6, màn Ví lại báo "Khớp CSDL" dù sổ vẫn thiếu giao dịch 5.

> Hàng E trong hình h08 ghi "chưa kịp ghi → ghi lại được": mã phần mềm hiện tại không làm việc ghi lại đó.

### 5.5 Nếu bỏ giao dịch

| Rút thẻ ngay sau lệnh | `balance` | `txCounter` | Nhật ký | Hậu quả |
|---|---|---|---|---|
| `balance = newBal` | 70 | 4 | không có | Mất tiền, không bằng chứng; màn Ví cũng không phát hiện vì bộ đếm không đổi |
| `txCounter + 1` | 70 | 5 | không có hoặc dở dang | Phát hiện được lệch nhưng không biết giao dịch gì |

### 5.6 Hai câu "vì sao" hay bị hỏi

- **Vì sao không trừ tiền rồi mới kiểm PIN?** PIN là điều kiện, trừ tiền là hành động: phải xét điều kiện trước. Đặt việc kiểm PIN vào trong giao dịch cũng không an toàn hơn, vì bộ đếm của `OwnerPIN` không bị hoàn tác.
- **Vì sao không kiểm số dư trong giao dịch rồi `throwIt` nếu thiếu?** Dữ liệu vẫn đúng (JCRE tự hủy), nhưng tốn ghi EEPROM vô ích và khó đọc mã.

## 6. Các chỗ khác trong đề tài và vì sao làm khác nhau

### 6.1 Chọn cách nào

| Tình huống | Cách làm | Ví dụ trong đề tài |
|---|---|---|
| Chỉ ghi 1 trường | Không cần gì, đã nguyên tử | `state = STATE_LOCKED` |
| Vài thứ phải khớp nhau, ít byte, trong 1 lệnh | **Giao dịch** | `transfer`, `checkIn`, đổi PIN |
| Dữ liệu lớn, hoặc trải qua nhiều lệnh | **Sắp thứ tự ghi**, "cờ" ghi sau cùng | `initCard` (`state`), `writeObj` (`objLen`) |
| Đích là RAM / bộ đệm gửi đi | `arrayCopyNonAtomic` (nhanh hơn) | `getLog`, `signReceipt`, `getStatus` |

### 6.2 Bảng tổng hợp

| Chỗ | Cách bảo đảm | Thứ phải khớp |
|---|---|---|
| `transfer` [659–663](../../code/applet/src/sinhvien/StudentCard.java#L659) | Giao dịch | số dư + bộ đếm + nhật ký |
| `checkIn` [680–683](../../code/applet/src/sinhvien/StudentCard.java#L680) | Giao dịch | bộ đếm + nhật ký |
| `rewrapDekWithNewPin` [436–439](../../code/applet/src/sinhvien/StudentCard.java#L436) | Giao dịch | `dekByPin` + băm PIN mới |
| `unblockAdmin` [363–365](../../code/applet/src/sinhvien/StudentCard.java#L363) | Giao dịch quanh `admin.update` | PIN quản trị mới + bộ đếm sai đặt lại |
| `writeObj` [553–583](../../code/applet/src/sinhvien/StudentCard.java#L553) | Thứ tự ghi | dữ liệu rồi mới tới `objLen` |
| `initCard` [447–493](../../code/applet/src/sinhvien/StudentCard.java#L447) | Thứ tự ghi | mọi thứ rồi mới tới `state` |

### 6.3 Đổi PIN: vì sao bắt buộc giao dịch

Dữ liệu cá nhân được mã bằng một khóa gọi là **DEK**. DEK lại được khóa bằng một khóa sinh từ PIN, kết quả là `dekByPin`. Đổi PIN phải đổi **cả hai**: `dekByPin` và giá trị băm PIN trong `OwnerPIN`.

| Nếu không có giao dịch, rút thẻ giữa hai lần ghi | Hậu quả |
|---|---|
| `dekByPin` đã theo PIN **mới**, băm PIN vẫn là **cũ** | PIN cũ được chấp nhận nhưng giải ra DEK sai; PIN mới bị báo sai. Chỉ còn đường PUK |

Chú ý trong mã: phần tính toán nặng (`loadKek`, `wrapDekInto`, `hashSecret`) làm **trước**, kết quả để trong RAM; giao dịch chỉ còn 2 lệnh ghi.

### 6.4 `writeObj`: không dùng giao dịch, và bảo đảm được tới đâu

Ảnh có thể tới 7680 byte, gửi thành nhiều lệnh 240 byte. Một giao dịch **không kéo qua nhiều lệnh** được, nên không thể bọc cả ảnh.

```text
khối 0 :  objLen = 0  →  ghi IV mới  →  arrayCopy 240 byte  →  objLen = 240
khối 1 :                              arrayCopy 240 byte  →  objLen = 480
```

- **Được bảo đảm**: `objLen` chỉ tăng **sau khi** khối đã ghi xong, nên đọc ra không bao giờ gồm phần ghi dở.
- **Không được bảo đảm**: giữ bản cũ. Khối 0 đặt `objLen = 0` ngay đầu, nên rút thẻ giữa chừng thì **bản cũ đã mất**: đối tượng rỗng hoặc bị cụt (chỉ có các khối đã xong). Phải ghi lại từ khối 0.
- Rút thẻ ở khối 1 trở đi: `objLen` giữ độ dài của các khối trước.

### 6.5 `initCard`: dùng `state` làm cờ

Phát hành thẻ ghi rất nhiều thứ (mã SV, khóa bọc, PIN, PUK, cặp khóa RSA, ví). Bọc hết dễ tràn bộ đệm giao dịch. Mã ghi `state = STATE_ACTIVE` **sau cùng** ([dòng 492](../../code/applet/src/sinhvien/StudentCard.java#L492)).

- Rút thẻ giữa chừng → `state` vẫn BLANK → các lệnh đòi thẻ ACTIVE bị từ chối → phát hành lại.
- Lỗ nhỏ đã biết (đọc mã, chưa test): `cardIdLen` ghi trước `state`, nên `SET_LOCK 00` của quản trị có thể bật một thẻ phát hành dở sang ACTIVE. Cách xử lý: phát hành lại bằng `INIT_CARD`, không dùng `SET_LOCK` ([03 mục 4](../../03-thiet-ke.md#4-máy-trạng-thái)).

## 7. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Đổi `arrayCopy` trong `appendLog` thành `arrayCopyNonAtomic` | 4 byte thời gian không được hoàn tác (các byte khác vẫn được). Khi nhật ký đã đầy 10 dòng, dòng cũ nhất sẽ mang nhầm thời gian của giao dịch bị hủy |
| Quên `commitTransaction` ở `transfer` | Thẻ vẫn ký và gửi biên nhận ghi số dư mới (có thể kèm `90 00`), rồi `process` kết thúc và JCRE **hủy**. Máy tính ghi sổ một lần trả tiền mà thẻ không trừ |
| Gọi `beginTransaction` hai lần | `TransactionException` → `6F 00` nếu không bắt |
| Tự viết bộ đếm sai PIN và đặt trong giao dịch | Kẻ gian làm giao dịch bị hủy → bộ đếm được hoàn tác → dò PIN không giới hạn (vì vậy dùng `OwnerPIN`) |
| Đặt số dư vào mảng tạm | Rút thẻ là mất số dư; giao dịch cũng không bảo vệ |

## 8. Câu hỏi vấn đáp

**Cơ bản**
1. **Thao tác nguyên tử là gì?** Một lần cập nhật bộ nhớ bền hoặc xong hẳn, hoặc giữ nguyên giá trị cũ, không có trạng thái dở.
2. **Giao dịch là gì? Ba phương thức?** Gom nhiều cập nhật thành một: được tất cả hoặc không gì. `JCSystem.beginTransaction`, `commitTransaction`, `abortTransaction`.
3. **`Util.arrayCopy` khác `arrayCopyNonAtomic`?** Bản đầu nguyên tử khi đích bền và theo giao dịch; bản sau không, nhanh hơn, hợp với đích là RAM.

**Hiểu**

4. ★ **Cái gì được hoàn tác?** Chỉ dữ liệu bền. Mảng tạm, biến cục bộ, tham số thì không.
5. **Ví dụ 2 vì sao phần tử 5 cũng bị hủy?** Lệnh chép đứng trước `if (i == 5)` nên nó nằm trong giao dịch bị abort.
6. **Mất điện giữa giao dịch thì sao?** Lần cấp điện sau JCRE khôi phục giá trị cũ.
7. **Lồng giao dịch được không?** Không.
8. **Bộ đệm giao dịch có hạn không?** Có, nên giao dịch phải ngắn.

**Đề tài**

9. ★ **Thẻ trừ tiền thế nào cho an toàn?** Kiểm PIN, số tiền, số dư trước; rồi ghi số dư + bộ đếm + nhật ký trong một giao dịch; commit xong mới ký biên nhận (mục 5).
10. ★ **Rút thẻ ngay sau khi trừ tiền, trước khi ghi nhật ký?** Hai việc cùng một giao dịch nên được hoàn tác, như chưa trả tiền.
11. ★ **Rút thẻ sau commit, trước khi máy tính nhận biên nhận?** Thẻ đã trừ; màn Ví phát hiện qua bộ đếm; không tự ghi bù được vì nhật ký không có chữ ký (F-08).
12. **Bỏ `beginTransaction` thì sao?** Có thể trừ tiền mà không có nhật ký và bộ đếm không tăng. [05-58]
13. **Đổi PIN dùng giao dịch ở đâu, vì sao?** `dekByPin` và băm PIN mới phải đổi cùng nhau, lệch thì không PIN nào mở được dữ liệu (chỉ còn PUK).
14. **Vì sao `writeObj` không dùng giao dịch?** Đối tượng lớn trải qua nhiều lệnh; `objLen` cập nhật sau dữ liệu nên không đọc phải phần dở. Nhưng bản cũ không được giữ.
15. **Vì sao `initCard` không dùng giao dịch?** Ghi nhiều và lớn (có khóa RSA); dùng `state` ghi cuối làm cờ.
16. **Vì sao bộ đếm sai PIN không được hoàn tác?** Để không ai thử PIN rồi hủy giao dịch cho bộ đếm quay lại.

**Bẫy**

17. **Ném `ISOException` trong giao dịch thì dữ liệu ra sao?** Nếu không bắt, JCRE hủy giao dịch, dữ liệu về cũ, phản hồi là SW đã ném.
18. **Trong giao dịch dùng `arrayFillNonAtomic` để xóa nhật ký có được hoàn tác không?** Không.
19. **Giao dịch có làm thẻ chậm không?** Có: thường phải ghi thêm bản sao giá trị cũ vào EEPROM.
20. **Sau một giao dịch bị mất biên nhận, trả tiền tiếp thì cảnh báo còn không?** Không: CSDL nhảy lên bộ đếm mới, màn Ví báo khớp dù thiếu một dòng. Muốn bắt được phải kiểm bộ đếm liên tục (đây là giới hạn hiện tại).
