# TH3 – Thao tác nguyên tử và giao dịch: ví dụ thẻ trừ tiền

> Phân tích mã của bài: [thuc-hanh/phan-tich/th3.md](../../thuc-hanh/phan-tich/th3.md). Đề: [th3-thao-tac-nguyen-to-va-giao-dich.md](../../smart/docs/th3-thao-tac-nguyen-to-va-giao-dich.md).
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Cốt lõi của bài

Người dùng có thể **rút thẻ bất cứ lúc nào** ("xé thẻ"). Thẻ không có pin: rút ra là mất điện giữa chừng. Câu hỏi của bài: khi mất điện đúng lúc đang ghi, dữ liệu bền ở trạng thái nào?

| Cấp | Bảo đảm | Ai lo |
|---|---|---|
| **Nguyên tử** | Ghi **một** trường bền (hoặc một phần tử mảng bền, hoặc một lần `Util.arrayCopy` vào mảng bền): xong hẳn hoặc giữ giá trị cũ | JCRE tự làm |
| **Giao dịch** | **Nhiều** lần ghi bền: tất cả hoặc không gì | Applet gọi `JCSystem.beginTransaction()` … `commitTransaction()` (hủy: `abortTransaction()`) |

Chỉ **bộ nhớ bền** được bảo vệ. Mảng tạm, biến cục bộ, tham số **không** được hoàn tác.

## 2. Các dạng bài trong TH3

| Dạng | Applet | Kết quả | Rút ra |
|---|---|---|---|
| Chép mảng trong giao dịch, commit / abort | Applet3 (ví dụ 1) | commit: đủ 8 byte; abort: giữ giá trị **trước giao dịch** | Tất cả hoặc không |
| Abort giữa vòng lặp rồi mở giao dịch mới | Applet1 (ví dụ 2) | `00 00 00 00 00 00 06 07 08 09` | Phần trước abort (kể cả phần tử 5, vì phép chép đứng trước `if`) bị hủy; phần sau commit giữ |
| Cái gì được hoàn tác | Applet2 (mục 3.3) | bền `00 00 00`; tạm `02 04 06`; cục bộ `01` | Chỉ bền bị hoàn tác |

## 3. Quy tắc của giao dịch

| Quy tắc | Chi tiết |
|---|---|
| Mất điện giữa giao dịch | Lần cấp điện sau, JCRE khôi phục giá trị cũ |
| `process` kết thúc khi giao dịch còn mở (kể cả vì `ISOException`) | JCRE tự **hủy** giao dịch **[Thêm]** |
| Lồng giao dịch | Không được: `TransactionException.IN_PROGRESS` **[Thêm]** |
| `commit`/`abort` khi chưa mở | `TransactionException.NOT_IN_PROGRESS` **[Thêm]** |
| Ghi quá nhiều | Bộ đệm giao dịch đầy: `TransactionException.BUFFER_FULL`; xem `JCSystem.getMaxCommitCapacity()` **[Thêm]** |
| `Util.arrayCopyNonAtomic`, `arrayFillNonAtomic` | **Không** được hoàn tác dù nằm trong giao dịch |
| Bộ đếm sai của `OwnerPIN` | **Không** bị hoàn tác (chống dùng abort để thử PIN miễn phí) **[Thêm]** |
| Đối tượng tạo trong giao dịch bị hủy | Tham chiếu tới nó bị đặt về `null` **[Thêm]** |

**Nguyên tắc viết**: **kiểm hết rồi mới ghi**. Mọi điều kiện có thể ném lỗi (PIN sai, số tiền sai, không đủ tiền) đặt **trước** `beginTransaction`; trong giao dịch chỉ còn các lệnh ghi. Giao dịch ngắn thì ít tốn bộ đệm giao dịch và dễ chứng minh đúng.

## 4. Ví dụ thẻ trừ tiền (lệnh PAY của đề tài)

Mã: `transfer` [627–666](../../code/applet/src/sinhvien/StudentCard.java#L627).

```text
1. requireState(ACTIVE)
2. tách LV PIN, kiểm độ dài phần còn lại = 14 byte              (sai: 67 00)
3. checkSecret(pin)  — OwnerPIN giảm bộ đếm TRƯỚC khi so          (sai: 63 Cx / 69 83)
4. số tiền 1..30000 ; tiền ≤ số dư                                (sai: 6A 83 / 6A 85)
   ───────────── tới đây chưa ghi gì vào dữ liệu ví ─────────────
5. JCSystem.beginTransaction()
6.    balance   = balance − tiền
7.    txCounter = txCounter + 1
8.    appendLog(...)   — ghi 12 byte vào nhật ký vòng + logHead, logCount
9. JCSystem.commitTransaction()
   ───────────── từ đây thay đổi là vĩnh viễn ─────────────
10. signReceipt: ký [loại][mã SV][tiền][số dư][bộ đếm][thời gian][nonce] (dùng tmp trong RAM)
11. gửi [số dư][bộ đếm][chữ ký] + 90 00
```

### 4.1 Rút thẻ ở từng thời điểm

| Rút thẻ lúc | Trên thẻ | Máy tính | Có lệch không |
|---|---|---|---|
| Trước bước 3 | không đổi gì | không nhận phản hồi → báo lỗi | Không |
| Giữa bước 3 | bộ đếm PIN có thể đã giảm 1 (kể cả PIN đúng) | báo lỗi | Không lệch tiền; lần sau nhập đúng thì bộ đếm về 3 |
| Giữa 5 và 9 (đã trừ tiền, chưa ghi nhật ký) | **JCRE hoàn tác** lần cấp điện sau: số dư, bộ đếm, nhật ký như cũ | không có biên nhận | Không: coi như chưa thanh toán |
| Sau 9, trước 11 | đã trừ tiền, có nhật ký, bộ đếm tăng | **không có biên nhận** | Có: thẻ đi trước CSDL. Màn Ví phát hiện "Thẻ có 1 giao dịch chưa ghi sổ" (chỉ phát hiện, không ghi bù được vì nhật ký thẻ không có chữ ký, F-08) |
| Sau 11, phần mềm chưa ghi CSDL | như trên | có biên nhận nhưng chưa lưu | Ghi lại biên nhận được (bộ đếm mới hơn) |

Nếu **bỏ giao dịch** ở bước 5–9: rút thẻ sau bước 6 → tiền đã trừ, bộ đếm chưa tăng, không có nhật ký → không có bằng chứng nào cho lần trừ tiền đó.

Nếu **đặt kiểm số dư vào trong giao dịch** rồi `throwIt`: JCRE vẫn hủy giao dịch nên dữ liệu đúng, nhưng tốn ghi EEPROM vô ích và khó đọc mã.

### 4.2 Vì sao không trừ tiền rồi mới kiểm PIN

PIN là điều kiện; trừ tiền là ghi. "Kiểm rồi mới ghi". Còn một lý do: `OwnerPIN` không bị giao dịch hoàn tác, đặt việc kiểm PIN trong giao dịch cũng không làm nó "an toàn hơn".

## 5. Các chỗ khác trong đề tài và vì sao làm khác nhau

| Chỗ | Cách bảo đảm | Vì sao chọn cách đó |
|---|---|---|
| `transfer` (nạp/trả) [659–663](../../code/applet/src/sinhvien/StudentCard.java#L659) | **Giao dịch**: số dư + bộ đếm + nhật ký | Ba thứ phải khớp nhau |
| `checkIn` [680–683](../../code/applet/src/sinhvien/StudentCard.java#L680) | **Giao dịch**: bộ đếm + nhật ký | Hai thứ phải khớp |
| `rewrapDekWithNewPin` (đổi PIN, mở bằng PUK) [436–439](../../code/applet/src/sinhvien/StudentCard.java#L436) | **Giao dịch**: `dekByPin` + băm PIN mới | Lệch nhau thì không PIN nào mở được dữ liệu |
| `unblockAdmin` [363–365](../../code/applet/src/sinhvien/StudentCard.java#L363) | Giao dịch quanh `admin.update` | |
| `writeObj` [553–583](../../code/applet/src/sinhvien/StudentCard.java#L553) | **Không** giao dịch; `Util.arrayCopy` (nguyên tử) chép khối, **rồi** mới cập nhật `objLen` | Khối 240 byte ghi trong giao dịch tốn bộ đệm giao dịch; thứ tự ghi đủ an toàn: rút thẻ giữa chừng thì `objLen` vẫn là độ dài cũ |
| `initCard` [447–493](../../code/applet/src/sinhvien/StudentCard.java#L447) | **Không** giao dịch; ghi `state = ACTIVE` **sau cùng** | Có `genKeyPair` (ghi khóa RSA lớn) và nhiều trường; bọc hết dễ tràn bộ đệm giao dịch. Rút thẻ giữa chừng thì thẻ vẫn BLANK, phát hành lại được. Lỗ nhỏ đã biết: `cardIdLen` ghi trước `state` ([03 mục 4](../../03-thiet-ke.md#4-máy-trạng-thái)) |
| `getLog`, `signReceipt`, `getStatus` | dùng `arrayCopyNonAtomic` | Đích là bộ đệm APDU / `tmp` (RAM), không cần nguyên tử |

Hai cách bảo đảm "tất cả hoặc không" dùng trong đề tài:

1. **Giao dịch** (JCRE ghi nhớ giá trị cũ) – khi ít dữ liệu, nhiều trường.
2. **Thứ tự ghi + một "cờ xác nhận" ghi cuối** (`state`, `objLen`) – khi dữ liệu lớn.

## 6. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Dùng `arrayCopyNonAtomic` để ghi nhật ký trong `transfer` | Nhật ký không được hoàn tác → mất điện có thể còn bản ghi mà số dư cũ |
| Quên `commitTransaction` | `process` kết thúc → JCRE hủy → giao dịch không có tác dụng (nhưng phản hồi vẫn có thể là `90 00` nếu không ném lỗi) |
| Gọi `beginTransaction` hai lần | `TransactionException` → `6F 00` nếu không bắt |
| Lưu bộ đếm sai PIN tự viết trong giao dịch | Kẻ gian làm giao dịch bị hủy → bộ đếm được hoàn tác → dò PIN không giới hạn (vì vậy dùng `OwnerPIN`) |
| Đặt số dư vào mảng tạm | Giao dịch không bảo vệ, rút thẻ mất tiền |

## 7. Câu hỏi vấn đáp

**Cơ bản**
1. Thao tác nguyên tử là gì? Một cập nhật bền hoặc xong hẳn, hoặc giữ giá trị cũ.
2. Giao dịch là gì? Ba phương thức? Gom nhiều cập nhật; `beginTransaction`, `commitTransaction`, `abortTransaction` (lớp `JCSystem`).
3. `Util.arrayCopy` khác `arrayCopyNonAtomic`? Bản đầu nguyên tử khi đích bền; bản sau không, nhanh, cho RAM.

**Hiểu**
4. ★ Cái gì được hoàn tác? Chỉ đối tượng bền. Mảng tạm, biến cục bộ không.
5. Kết quả ví dụ 2 vì sao phần tử 5 cũng bị hủy? Phép chép đứng trước `if (i == 5)`.
6. Mất điện giữa giao dịch thì sao? Lần sau JCRE khôi phục giá trị cũ.
7. Lồng giao dịch được không? Không.
8. Bộ đệm giao dịch có hạn không? Có; giao dịch nên ngắn.

**Đề tài**
9. ★ **Thẻ trừ tiền thế nào cho an toàn?** Kiểm PIN, số tiền, số dư trước; rồi số dư + bộ đếm + nhật ký trong một giao dịch; ký biên nhận sau commit (mục 4).
10. ★ **Rút thẻ ngay sau khi trừ tiền, trước khi ghi nhật ký?** Cùng giao dịch nên được hoàn tác, như chưa trả tiền.
11. ★ **Rút thẻ sau commit, trước khi máy tính nhận biên nhận?** Thẻ đã trừ; máy tính phát hiện qua đối soát; không tự ghi bù được (F-08).
12. Bỏ `beginTransaction` thì sao? Có thể trừ tiền mà không có nhật ký/bộ đếm. [05-58]
13. Đổi PIN dùng giao dịch ở đâu, vì sao? `dekByPin` + băm PIN mới phải đổi cùng.
14. Vì sao `writeObj` không dùng giao dịch mà vẫn an toàn? `arrayCopy` nguyên tử + `objLen` cập nhật sau.
15. Vì sao `initCard` không dùng giao dịch? Dữ liệu lớn (khóa RSA); dùng `state` ghi cuối làm cờ.
16. Vì sao bộ đếm sai PIN không được hoàn tác? Chống thử PIN rồi hủy giao dịch.

**Bẫy**
17. Ném `ISOException` trong giao dịch thì dữ liệu ra sao? JCRE hủy giao dịch, dữ liệu về cũ, phản hồi là SW đã ném.
18. Trong giao dịch dùng `arrayFillNonAtomic` để xóa nhật ký có được hoàn tác không? Không.
19. Giao dịch có làm thẻ chậm không? Có: JCRE phải ghi thêm bản sao giá trị cũ vào EEPROM.
