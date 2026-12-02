# TH2 – Đối tượng bền và tạm thời: có mấy loại, chọn loại nào

> Phân tích mã của bài: [thuc-hanh/phan-tich/th2.md](../../thuc-hanh/phan-tich/th2.md). Đề: [th2-cac-doi-tuong-trong-java-card.md](../../smart/docs/th2-cac-doi-tuong-trong-java-card.md), [bai-tap-2.md](../../smart/docs/bai-tap-2.md).
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Cốt lõi của bài

Thẻ có hai loại bộ nhớ ghi được với tính chất trái ngược:

| | EEPROM | RAM |
|---|---|---|
| Mất điện | **Giữ** | **Mất** |
| Tốc độ ghi | Chậm (cỡ mili giây mỗi lần ghi) | Nhanh |
| Số lần ghi | Có giới hạn (cỡ 10⁵–10⁶ lần mỗi ô) **[Thêm]** | Không giới hạn |
| Dung lượng | Hàng chục KB (JCOP trong bài: 40 KB) | Vài KB |

Mỗi dữ liệu trong applet phải trả lời một câu: **"rút thẻ (mất điện) hoặc chuyển sang applet khác thì nó còn hay mất?"** Câu trả lời quyết định nó là đối tượng **bền** (EEPROM) hay **tạm** (RAM), và tạm thì xóa lúc nào. Chọn sai thì: hoặc mất dữ liệu cần giữ (số dư), hoặc giữ thứ phải mất (khóa phiên, cờ đã nhập PIN) → lỗ hổng bảo mật.

## 2. Có mấy loại

Tài liệu chia **2 loại lớn**, loại tạm có **2 kiểu**. Trong mã thật còn vài thứ nằm ở RAM mà không phải "đối tượng tạm" – vấn đáp hay hỏi xen.

| # | Loại | Tạo bằng | Nằm ở | Xóa khi | Tham gia giao dịch |
|---|---|---|---|---|---|
| 1 | **Đối tượng bền** (persistent) | `new` (đối tượng, mảng), trường của applet | EEPROM | Không bao giờ (tới khi gỡ applet) | Có |
| 2a | **Mảng tạm `CLEAR_ON_RESET`** | `JCSystem.makeTransientByteArray(n, JCSystem.CLEAR_ON_RESET)` | RAM (nội dung) | Reset thẻ / mất điện | Không |
| 2b | **Mảng tạm `CLEAR_ON_DESELECT`** | `… JCSystem.CLEAR_ON_DESELECT` | RAM (nội dung) | Applet bị bỏ chọn (kể cả chọn lại chính nó) **và** reset | Không |
| — | Khóa tạm **[Thêm]** | `KeyBuilder.buildKey(TYPE_AES_TRANSIENT_DESELECT / _RESET, …)` | RAM | Như 2b / 2a | Không |
| — | Biến cục bộ, tham số | khai báo trong hàm | Ngăn xếp (RAM) | Hàm kết thúc | Không |
| — | Bộ đệm APDU | JCRE | RAM, mảng toàn cục | Lệnh sau ghi đè | Không |
| — | Trường `static` | khai báo `static` | EEPROM | Không | Có; **dùng chung** mọi thể hiện, tường lửa không kiểm |
| — | `OwnerPIN` **[Thêm]** | `new OwnerPIN(lần, độ dài)` | giá trị + bộ đếm: **EEPROM**; cờ "đã xác thực": **RAM** | cờ mất khi reset (applet tự `reset()` khi bỏ chọn) | bộ đếm **không** bị hoàn tác |

Hai điều hay bị hỏi:

- **Chỉ mảng** mới là tạm: `boolean[]`, `byte[]`, `short[]`, `Object[]`. Trường đơn `byte x` không thể tạm.
- "Tạm" là **nội dung**. Tham chiếu tới mảng tạm vẫn nằm trong trường **bền**, tạo **một lần** lúc cài. Gọi `makeTransient…` trong `process` thì mỗi lệnh chiếm thêm RAM, không trả lại → cạn RAM.

### 2.1 `CLEAR_ON_RESET` khác `CLEAR_ON_DESELECT`

| | `CLEAR_ON_RESET` | `CLEAR_ON_DESELECT` |
|---|---|---|
| Bỏ chọn applet | **giữ** | xóa |
| Reset / rút thẻ | xóa | xóa |
| Ai truy cập được **[Thêm]** | applet sở hữu, lúc nào cũng được (kể cả trong hàm tạo lúc cài) | chỉ khi applet thuộc bối cảnh đó **đang được chọn**; lúc cài (chưa được chọn) hoặc khi applet khác gọi qua `Shareable` → `SecurityException` |
| Hợp với | dữ liệu cần sống qua lần chuyển applet trong một phiên cắm thẻ; vùng nháp dùng cả lúc cài | dữ liệu phiên của **riêng applet**: bộ đệm nhập, khóa phiên, cờ đăng nhập |

## 3. Quy tắc chọn

```text
Dữ liệu có phải còn sau khi rút thẻ (mất điện)?
├─ CÓ → BỀN (trường / new trong hàm tạo)
│        ví dụ: số dư, PIN (băm), bộ đếm sai, thông tin SV, khóa RSA
│        nhiều trường phải đổi cùng nhau → bọc giao dịch (TH3)
└─ KHÔNG → chỉ cần trong một lệnh?
          ├─ CÓ → biến cục bộ hoặc bộ đệm APDU
          └─ KHÔNG (cần qua nhiều lệnh) → phải mất khi chuyển sang applet khác?
                    ├─ CÓ  → CLEAR_ON_DESELECT (bí mật của phiên, bộ đệm nhập của applet)
                    └─ KHÔNG, hoặc cần dùng lúc cài / qua Shareable → CLEAR_ON_RESET
```

Kiểm thêm bằng 3 câu:

1. **Nếu kẻ gian rút thẻ đúng lúc** thì có lợi gì không? (bộ đếm sai PIN để RAM → rút thẻ là reset bộ đếm → dò vô hạn ⇒ phải bền)
2. **Nếu dữ liệu còn sau khi rút thẻ** thì có nguy hiểm không? (khóa giải mã còn sau khi rút thẻ ⇒ ai cắm lại là đọc được ⇒ phải tạm)
3. Có ghi **rất nhiều lần** không? (vùng nháp, bộ đếm vòng lặp ⇒ RAM để không mòn EEPROM)

## 4. Bài tập 2: trả lời theo quy tắc

**Bài 1 – `wrongTryCounter` (bộ đếm số lần nhập sai PIN) nên là loại nào?**
→ **Bền**. Câu 1 ở mục 3: để RAM thì rút thẻ là bộ đếm về 0, dò PIN vô hạn.
**Reset giữa chừng có mất không?** → **Không**: EEPROM giữ khi mất điện; cập nhật **một trường** là nguyên tử nên không có giá trị "nửa vời".
Thêm: tăng bộ đếm **trước** khi so PIN, để rút thẻ ngay lúc biết sai cũng đã bị đếm (`OwnerPIN` làm sẵn).

**Bài 2 – `tempBuffer` (lưu tạm thông tin nhập, in xong thì giải phóng) nên là loại nào?**
→ **Mảng tạm `CLEAR_ON_DESELECT`**: chỉ cần khi applet đang được chọn; tự xóa khi bỏ chọn/reset; applet khác không đọc được; không mòn EEPROM.
Điểm hay bị hỏi: biến **độ dài** cũng phải ở RAM (`short[1]` tạm). Để độ dài bền thì sau khi bỏ chọn, độ dài vẫn khác 0 nhưng nội dung đã về 0.
"Giải phóng" trên Java Card = ghi 0 và đặt độ dài 0; không có `delete`/`free`.

**Thí nghiệm TH2 (Applet1)**: `x` (bền), `buffer` (bền), `buffer1` (DESELECT), `buffer2` (RESET):

| Sau | x, buffer, buffer1, buffer2 |
|---|---|
| Cập nhật | `09 01 02 03 04 05 06` |
| Bỏ chọn rồi chọn lại | `09 01 02 00 00 05 06` |
| Reset | `09 01 02 00 00 00 00` |

## 5. Áp vào đề tài: từng trường của `StudentCard` là loại gì, vì sao

| Trường ([103–132](../../code/applet/src/sinhvien/StudentCard.java#L103)) | Loại | Vì sao (theo quy tắc mục 3) | Nếu chọn sai thì |
|---|---|---|---|
| `state` | bền | Thẻ đã phát hành / bị khóa phải nhớ qua mọi lần cắm | Rút thẻ là thẻ "trắng" lại |
| `cardId`, `cardIdLen` | bền | Mã SV | |
| `salt` | bền | Phải giống nhau mỗi lần băm, nếu không PIN đúng cũng sai | |
| `pin`, `puk`, `admin` (`OwnerPIN`) | giá trị + bộ đếm bền; cờ xác thực RAM | Bộ đếm phải sống qua rút thẻ (mục 3 câu 1); cờ phải mất khi rút thẻ (câu 2) | Bộ đếm RAM → dò PIN vô hạn; cờ bền → rút thẻ cắm lại vẫn "đã nhập PIN" |
| `adminPukHash` | bền | | |
| `dekByPin`, `dekByPuk` | bền | DEK **đã bọc** an toàn để lưu lâu | |
| `rsaPair` | bền | Khóa của thẻ suốt đời | Mất khóa → phần mềm coi là thẻ giả |
| `infoData`, `contactData`, `photoData` | bền | Bản mã thông tin | |
| `objLen` (short[4]) | **bền** | Phải khớp với dữ liệu bền | Để tạm → chọn lại applet thì độ dài về 0, dữ liệu còn mà không đọc được (lỗi giống bài tập 2 nhưng ngược chiều) |
| `objIv` | bền | IV gốc cần để giải mã về sau | |
| `balance`, `txCounter`, `log`, `logHead`, `logCount` | bền | Ví, nhật ký | Để tạm → rút thẻ mất tiền |
| `tmp` byte[240] | **tạm `CLEAR_ON_RESET`** | Vùng nháp ghi rất nhiều (câu 3); **hàm tạo dùng nó lúc cài để băm PIN quản trị**, khi đó applet chưa được chọn | `CLEAR_ON_DESELECT` → hàm tạo bị `SecurityException`, không cài được (vì thế applet tự ghi 0 `tmp` sau mỗi thao tác nhạy cảm) |
| `dek` (khóa AES phiên) | **khóa tạm `TRANSIENT_DESELECT`** | Bí mật của phiên: phải mất khi bỏ chọn/rút thẻ (câu 2) | Khóa bền → nằm trong EEPROM sau khi rút thẻ, kẻ đọc EEPROM lấy được, mã hóa vô nghĩa |
| `kek` | khóa tạm `TRANSIENT_DESELECT` | Chỉ dùng trong một lệnh, xóa ngay | |
| `md`, `aesCbc`, `aesEcb`, `rsaSig`, `rng` | đối tượng bền (tạo một lần) | Tạo trong `process` mỗi lần sẽ cạn bộ nhớ (TH4) | |
| `len`, `off`, `p`, `ok`… | biến cục bộ | Chỉ trong một lệnh | |
| bộ đệm APDU | JCRE | Nhận lệnh, vùng mã/giải AES tại chỗ, chứa kết quả | |

Đường lùi: thẻ không có khóa AES tạm thì `buildSessionKey` dùng khóa bền và `deselect()` tự `clearKey()` ([240–257](../../code/applet/src/sinhvien/StudentCard.java#L240)). Vẫn kém hơn khóa tạm: rút thẻ đột ngột thì `deselect()` không chạy, khóa nằm lại trong EEPROM tới lần dùng sau.

### 5.1 Phiên đăng nhập của đề tài = áp dụng trực tiếp TH2

```text
"Đã nhập PIN" = cờ của OwnerPIN (RAM)  +  DEK trong khóa TRANSIENT_DESELECT (RAM)
Bỏ chọn applet → deselect(): pin.reset(), dek.clearKey()            → phiên mất
Reset / rút thẻ → JCRE xóa cờ OwnerPIN và khóa tạm                   → phiên mất
Bộ đếm sai PIN → EEPROM, giảm trước khi so                           → rút thẻ không né được
```

Kiểm trên giả lập: chọn lại applet rồi đọc → `69 82` ([kịch bản Lần 1](../kich-ban/lan1-jcide.apdu) lệnh 35–36). Đường reset nguồn **chưa chứng minh được trên jCardSim** (SIM-02), phải thử trên JCIDE.

## 6. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Tạo `makeTransientByteArray` trong `process` | Mỗi lệnh chiếm thêm RAM, không có trình gom rác → sau vài lệnh hết RAM |
| Ghi số dư vào mảng tạm | Rút thẻ mất tiền |
| Để mã PIN rõ trong mảng tạm | Vẫn phải có bản bền để so; bản tạm chỉ làm lộ thêm |
| Dùng `Util.arrayCopyNonAtomic` để ghi vào mảng **bền** | Ghi được nhưng không nguyên tử, không bị hoàn tác trong giao dịch |
| Applet khác (khác package) gọi qua `Shareable` vào phương thức dùng mảng `CLEAR_ON_DESELECT` của chủ | `SecurityException` (TH5) |
| Dùng trường `static` để giữ dữ liệu từng thẻ | Mọi thể hiện dùng chung; cài 2 thể hiện thì đè nhau |

## 7. Câu hỏi vấn đáp

**Cơ bản**
1. ★ Có mấy loại đối tượng? Bền và tạm; tạm có 2 kiểu `CLEAR_ON_RESET`, `CLEAR_ON_DESELECT`.
2. Đối tượng bền tạo thế nào, nằm đâu? `new`, EEPROM, giữ khi mất điện.
3. Đối tượng tạm tạo thế nào? `JCSystem.makeTransient{Boolean,Byte,Short,Object}Array(n, kiểu)`.
4. ★ Hai kiểu tạm khác nhau? Thời điểm xóa và quyền truy cập (mục 2.1).
5. Kiểm một mảng có phải tạm không? `JCSystem.isTransient(mảng)` trả `CLEAR_ON_RESET`, `CLEAR_ON_DESELECT` hoặc `NOT_A_TRANSIENT_OBJECT`.

**Hiểu**
6. `byte x` làm tạm được không? Không, chỉ mảng.
7. Tham chiếu tới mảng tạm nằm đâu? Trong trường bền.
8. Vì sao không để hết vào EEPROM? Chậm, mòn, bí mật sống lâu.
9. Vì sao không để hết vào RAM? Mất điện mất hết; RAM ít.
10. ★ Bỏ chọn gồm những trường hợp nào? Chọn applet khác **và** chọn lại chính applet đó.
11. Cập nhật một trường bền có nguyên tử không? Có; nhiều trường cần giao dịch (TH3).

**Bài tập 2**
12. ★ `wrongTryCounter` loại nào, reset có mất không? Bền; không mất (mục 4).
13. ★ `tempBuffer` loại nào? `CLEAR_ON_DESELECT`; độ dài cũng ở RAM.
14. Vì sao tăng bộ đếm trước khi so? Rút thẻ không né được lần đếm.
15. "Giải phóng bộ đệm" trên thẻ là gì? Ghi 0, đặt độ dài 0.

**Đề tài**
16. ★ Chỉ ra trường bền, trường tạm trong applet và lý do. Bảng mục 5.
17. ★ Vì sao `tmp` là `CLEAR_ON_RESET` chứ không `CLEAR_ON_DESELECT`? Hàm tạo dùng `tmp` lúc cài, applet chưa được chọn.
18. Vì sao khóa AES phiên là tạm? Rút thẻ phải mất quyền đọc dữ liệu.
19. Cờ "đã nhập PIN" nằm đâu, mất khi nào? `OwnerPIN` giữ trong RAM; mất khi reset; applet gọi `pin.reset()` trong `deselect()`.
20. `objLen` để tạm được không? Không: dữ liệu bền còn mà độ dài về 0.

**Bẫy**
21. `CLEAR_ON_RESET` có bị xóa khi chọn applet khác không? Không.
22. Biến cục bộ có bị hoàn tác khi `abortTransaction` không? Không (TH3).
23. Mảng tạm tạo trong hàm tạo có tốn RAM mãi không? Có, cố định suốt đời applet; vì vậy chỉ tạo đúng cỡ cần (đề tài 240 byte).
