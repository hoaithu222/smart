# TH1 – Trao đổi dữ liệu với thẻ: gửi xuống, nhận về

> Cốt lõi, quy tắc, áp vào đề tài, câu hỏi. Phân tích mã từng dòng của bài: [thuc-hanh/phan-tich/th1.md](../../thuc-hanh/phan-tich/th1.md). Đề: [th1-bai-tap.md](../../smart/docs/th1-bai-tap.md).
> **[Thêm]** = ngoài tài liệu của cô (đặc tả Java Card / ISO 7816), để trả lời khi bị hỏi sâu.

## 1. Cốt lõi của bài

Thẻ **không tự chạy**: nó chỉ trả lời. Mọi việc bắt đầu bằng một **APDU lệnh** từ máy tính và kết thúc bằng một **APDU phản hồi** từ thẻ. Hiểu TH1 là hiểu 4 việc:

1. Một lệnh gồm những byte nào, mỗi byte để làm gì (CLA, INS, P1, P2, Lc, Data, Le).
2. Dữ liệu gửi xuống nằm ở đâu trong thẻ (**bộ đệm APDU**, RAM) và applet lấy ra thế nào.
3. Applet trả dữ liệu lên thế nào (3 cách gửi) và báo lỗi thế nào (status word).
4. Thẻ chỉ có `byte`, `short`: phải ép kiểu, phải `& 0xFF` khi đọc số không dấu.

## 2. Đường đi của dữ liệu

```text
MÁY TÍNH                                   THẺ (JCRE + applet)
CommandAPDU(CLA,INS,P1,P2,data,Le)
  │  javax.smartcardio → PC/SC → đầu đọc
  ▼
  ════════ 5 byte đầu + dữ liệu ═════════▶  JCRE chép vào BỘ ĐỆM APDU (mảng byte trong RAM, của JCRE)
                                            process(apdu):
                                              buf = apdu.getBuffer()
                                              buf[0..4] = CLA INS P1 P2 P3   (đọc ngay được)
                                              n = apdu.setIncomingAndReceive()  ← lấy phần Data vào buf[5..]
                                              (Data dài hơn bộ đệm: lặp apdu.receiveBytes(5))
                                              … xử lý, ghi kết quả vào buf hoặc mảng riêng …
                                              apdu.setOutgoingAndSend(0, len)    ← gửi lên
  ◀═════════ dữ liệu + SW1 SW2 ══════════   ISOException.throwIt(sw) → chỉ có SW
ResponseAPDU: getData(), getSW()            ngoại lệ khác không bắt → JCRE trả 6F 00
```

### 2.1 Bốn trường hợp lệnh (bài 1 slide 36)

| Case | Byte | Ví dụ trong bài | Ví dụ trong đề tài |
|---|---|---|---|
| 1 | `CLA INS P1 P2` | `00 00 00 00` | `B0 33 01 00` (khóa thẻ) |
| 2 | `… Le` (xin dữ liệu) | `00 00 00 00 0D` | `B0 10 00 00 00` (GET_STATUS) |
| 3 | `… Lc Data` (gửi dữ liệu) | Applet4 nhập thông tin | `B0 21 00 00 06 <PIN>` (VERIFY_PIN) |
| 4 | `… Lc Data Le` (gửi và nhận) | — | `B0 51 … 15 <…> 00` (nạp tiền, nhận biên nhận) |

**[Thêm] Ở T=0** chỉ có 5 byte tiêu đề (byte thứ 5 là P3 = Lc *hoặc* Le). Lệnh case 4 được chia hai: gửi dữ liệu, thẻ báo `61 xx` ("còn xx byte chờ lấy"), đầu đọc gửi tiếp `GET RESPONSE 00 C0 00 00 xx`. Le sai thì thẻ báo `6C xx` (độ dài đúng), đầu đọc gửi lại. Thư viện `javax.smartcardio` tự làm hai việc này; trong Debug Shell của JCIDE bạn có thể thấy các dòng `61 xx`.

### 2.2 Bộ đệm APDU

| Điều | Giá trị / ý nghĩa |
|---|---|
| Ai sở hữu | JCRE; là **mảng toàn cục**: applet nào đang chạy cũng dùng được, nhưng **không được lưu tham chiếu** vào trường |
| Kích thước | Tối thiểu 133 byte (5 + 128) theo đặc tả; thẻ JCOP trong tài liệu 261 byte (5 + 256) |
| Sống bao lâu | Một lệnh. Lệnh sau ghi đè. Nằm trong RAM |
| Dùng làm gì | Nhận lệnh, làm **vùng nháp** (đề tài mã AES ngay trên buf), chứa kết quả trước khi gửi |

### 2.3 Nhận dữ liệu

| Hàm | Làm gì | Khi nào |
|---|---|---|
| `setIncomingAndReceive()` | Chuyển sang chế độ nhận, đọc **đợt đầu** Data vào `buf[5..]`, trả số byte đọc được | Luôn gọi đúng một lần khi lệnh có Data |
| `receiveBytes(off)` | Đọc đợt tiếp vào `buf[off..]`, trả số byte | Khi Lc lớn hơn phần đã nhận (bộ đệm nhỏ, hoặc APDU mở rộng) |
| `getIncomingLength()`, `getOffsetCdata()` | Tổng Lc, vị trí Data (5 hoặc 7) | Java Card ≥ 2.2.2, cần cho APDU mở rộng |
| `buf[ISO7816.OFFSET_LC] & 0x00FF` | Lc dạng 0..255 | Kiểm độ dài trước khi nhận |

Mẫu nhận đủ (TH1 Applet4 dòng 65):

```java
short lc = (short) (buf[ISO7816.OFFSET_LC] & 0x00FF);
short got = apdu.setIncomingAndReceive();
while (got < lc) {
    got += apdu.receiveBytes((short) (ISO7816.OFFSET_CDATA + got));
}
```

### 2.4 Gửi dữ liệu lên (bài 4 slide 13)

| Cách | Nguồn | Dùng khi |
|---|---|---|
| `setOutgoingAndSend(off, len)` | bộ đệm APDU | Kết quả ngắn đã ghi vào buf (đề tài dùng ở mọi lệnh) |
| `setOutgoing()` → `setOutgoingLength(len)` → `sendBytes(off, len)` | bộ đệm APDU | Gửi nhiều đợt |
| `setOutgoing()` → `setOutgoingLength(len)` → `sendBytesLong(mảng, off, len)` | **mảng bất kỳ** | Dữ liệu nằm sẵn trong mảng của applet (TH1 Applet1, TH2) |

Thứ tự bắt buộc: `setOutgoing` → `setOutgoingLength` → `send…`. Gọi sai thứ tự: `APDUException`.

### 2.5 Báo lỗi

`ISOException.throwIt((short) 0x6A80)` → JCRE dừng `process`, gửi đúng 2 byte SW. Mọi ngoại lệ **khác** không bắt (`ArrayIndexOutOfBounds`, `NullPointer`, `SecurityException`…) → `6F 00`. Vì vậy thấy `6F 00` là **lỗi lập trình**, không phải lỗi người dùng.

## 3. Các dạng bài trong TH1 và ý nghĩa

| Dạng | Bài | Kỹ năng | Đề tài dùng ở |
|---|---|---|---|
| Trả hằng số | Bài 1 "Xin chao, KMA" | `static final byte[]`, `sendBytesLong` | — |
| Chọn chức năng bằng INS | Bài 2 (họ tên / ngày sinh / cả hai) | `switch (buf[OFFSET_INS])`, `6D 00` khi lạ | `process` có 17 INS ([279–299](../../code/applet/src/sinhvien/StudentCard.java#L279)) |
| Tham số trong P1/P2 | Bài 3 (diện tích), máy tính | `& 0x00FF`, `Util.setShort` (big-endian), ép `(short)` | `WRITE_OBJ`: P1 = ô, P2 = số khối; `SET_LOCK`: P1 = khóa/mở |
| Dữ liệu trong Data + lưu bền | Bài 4 (nhập SV) | nhận đủ Lc, kiểm định dạng, **kiểm rồi mới ghi**, ghi nguyên tử | `INIT_CARD`, `WRITE_OBJ`, mọi lệnh PIN |
| Xuất có chọn | Bài 4 in trường thứ P1 | tìm ranh giới, `sendBytesLong` một đoạn | `READ_OBJ` khối P2 |

## 4. Định dạng dữ liệu: từ bài 4 tới đề tài

| Cách | Ví dụ | Ưu | Nhược | Dùng ở |
|---|---|---|---|---|
| Dấu ngăn | `CT01\|An\|1/1/2004\|Hue` | Dễ đọc | Dữ liệu không được chứa `\|`; phải duyệt tìm | TH1 bài 4 |
| Vị trí cố định | `[tiền 2][thời gian 4][nonce 8]` | Thẻ đọc thẳng theo vị trí | Không đổi độ dài được | `TOPUP`, `CHECK_IN` |
| LV `[độ dài][giá trị]` | `06 31 32 33 34 35 36` | Độ dài thay đổi, kiểm biên dễ | Một trường mỗi LV | PIN/PUK/mã SV trong `INIT_CARD`, `CHANGE_PIN` (`lvValue`, [827](../../code/applet/src/sinhvien/StudentCard.java#L827)) |
| TLV `[tag][độ dài][giá trị]` | `02 0F "Vu Thi Hoai Thu"` | Thêm trường không đổi applet; thứ tự tùy ý | Tốn 2 byte/trường | INFO, CONTACT (`ProfileTlv`) |

Đề tài chọn TLV cho thông tin vì **thẻ không cần hiểu từng trường** (chỉ mã/giải cả khối), máy tính đóng/mở; muốn thêm "nơi sinh" chỉ sửa phần mềm.

## 5. Áp vào đề tài: một lệnh đi trọn vòng

Ví dụ `VERIFY_PIN` với PIN `123456`:

| Bước | Ở đâu | Chuyện gì xảy ra |
|---|---|---|
| 1 | `CardClient.verifyPin` | `new CommandAPDU(0xB0, 0x21, 0, 0, "123456".getBytes(US_ASCII))` → `B0 21 00 00 06 31 32 33 34 35 36` (case 3) |
| 2 | `LoggingChannel` | In `>> B0 21 00 00 06 ** (đã che 6 byte có PIN)` |
| 3 | PC/SC → JCIDE | JCRE đưa 11 byte vào bộ đệm APDU, gọi `process` |
| 4 | `process` [259](../../code/applet/src/sinhvien/StudentCard.java#L259) | không phải SELECT; CLA = `B0`; không LOCKED; INS `21` → `verifyPin` |
| 5 | `verifyPin` [371](../../code/applet/src/sinhvien/StudentCard.java#L371) | `setIncomingAndReceive()` → 6; kiểm 4..16; băm, so với `OwnerPIN` |
| 6 | sai | `ISOException.throwIt(0x63C2)` → phản hồi chỉ `63 C2` |
| 7 | đúng | hàm trả về bình thường, không gửi gì → JCRE trả `90 00` |
| 8 | `CardClient.send` | SW ≠ `9000` → `CardSwException` → giao diện "Sai mã, còn 2 lần thử" |

## 6. "Nếu… thì…" (hiểu sâu)

| Nếu | Thì | Vì sao |
|---|---|---|
| Bỏ `if (selectingApplet()) return;` | SELECT nhận SW lỗi: `6D 00` ở applet bài 1 (INS `A4` rơi vào `default`), `6E 00` ở applet đề tài (SELECT có CLA `00`, bị chặn ở bước kiểm CLA) | Lệnh SELECT cũng đi vào `process` |
| Đọc P1 = `80` mà quên `& 0xFF` | Ra −128 | `byte` Java có dấu |
| Viết `short c = a + b;` | Bộ chuyển đổi báo lỗi | Phép cộng ra `int`, thẻ không có `int` |
| Gửi Lc = 10 mà thực tế chỉ 8 byte | Đầu đọc/JCRE báo lỗi độ dài | Lc phải đúng số byte |
| Lc > bộ đệm, chỉ gọi `setIncomingAndReceive` một lần | Mất phần sau | Phải lặp `receiveBytes` (đây là rủi ro R-02 của đề tài với khối 240 byte, xem [kiem-tra mục 4](../kiem-tra-02-12.md#4-rủi-ro-mới-tìm-hôm-nay)) |
| Lưu `buf` vào trường để dùng lệnh sau | `SecurityException` | Mảng toàn cục không được lưu tham chiếu |
| Gửi dữ liệu > 256 byte bằng APDU thường | Không được | Le tối đa 256; phải chia khối hoặc APDU mở rộng |
| Gửi lệnh CLA `00` tới applet đề tài | `6E 00` | Applet chỉ nhận `B0` |

## 7. APDU thường và APDU mở rộng (liên quan trực tiếp)

| | Thường (đề tài dùng) | Mở rộng (bài thực hành 7) |
|---|---|---|
| Lc | 1 byte, ≤ 255 | 3 byte `00 hh ll`, ≤ 65 535 |
| Le | 1 byte, `00` = 256 | 2–3 byte, ≤ 65 536 |
| Data bắt đầu | byte 5 | byte 7 (`getOffsetCdata`) |
| Applet | không cần gì | `implements javacardx.apdu.ExtendedLength` |
| Giao thức | T=0 hoặc T=1 | nên T=1 |
| Nhận | `setIncomingAndReceive` (thường đủ) | bắt buộc vòng `receiveBytes` |
| Đề tài | ảnh 7,6 KB = 32 lệnh khối 240 byte | 1 lệnh |

Vì sao đề tài chọn thường: chạy T=0 như cấu hình của cô; khối đã ghi vẫn đúng nếu rút thẻ; không phụ thuộc thẻ có hỗ trợ mở rộng; dùng chung lệnh 40/41 cho chữ và ảnh.

## 8. Câu hỏi vấn đáp

**Cơ bản**
1. APDU lệnh/phản hồi gồm gì? `CLA INS P1 P2 [Lc Data] [Le]` / `[Data] SW1 SW2`.
2. Lc khác Le? Lc = số byte gửi xuống; Le = số byte muốn nhận; `Le 00` = 256.
3. CLA, INS dùng để làm gì? CLA = lớp lệnh (đề tài `B0`, chuẩn ISO `00`); INS = mã chức năng.
4. Bốn case APDU? Bảng mục 2.1.
5. `90 00`, `6A 82`, `6D 00`, `6E 00`, `67 00`, `6A 80`, `6A 86`, `6F 00`?

**Hiểu**
6. ★ **Làm sao gửi dữ liệu xuống thẻ?** Máy tính tạo APDU có Lc + Data → PC/SC → JCRE chép vào bộ đệm APDU → applet gọi `setIncomingAndReceive()` (và `receiveBytes` nếu dài) → đọc từ `buf[5..]` → chép vào mảng của applet (bền thì dùng `arrayCopy`).
7. ★ **Thẻ trả dữ liệu lên thế nào?** Ghi vào buf rồi `setOutgoingAndSend`, hoặc `setOutgoing`/`setOutgoingLength`/`sendBytesLong` từ mảng riêng. SW `90 00` do JCRE thêm khi `process` kết thúc bình thường.
8. Bộ đệm APDU là gì, lớn bao nhiêu, sống bao lâu? Mục 2.2.
9. `sendBytes` khác `sendBytesLong`? Từ buf / từ mảng bất kỳ.
10. Vì sao `return` khi `selectingApplet()`? SELECT cũng vào `process`.
11. Vì sao `& 0x00FF`, vì sao ép `(short)`? `byte` có dấu; phép tính ra `int`.
12. `6F 00` nghĩa là gì? Ngoại lệ không bắt: lỗi lập trình.

**Vận dụng (đề tài)**
13. Lệnh nào của đề tài là case 1/2/3/4? Mục 2.1.
14. Đề tài truyền PIN xuống thế nào? ASCII, trong Data; đổi PIN dùng LV `06 <cũ> 06 <mới>`.
15. Vì sao dùng TLV cho thông tin? Mục 4.
16. ★ Đề tài dùng APDU thường hay mở rộng? Thường; mục 7.
17. Ảnh 7,6 KB gửi thế nào? 32 lệnh `B0 40 03 <khối>` mỗi lệnh 240 byte.
18. Thẻ báo "còn x lần" bằng byte nào? SW2 = `C0 | x`.

**Bẫy**
19. Applet TH1 bài 1 có kiểm CLA không? Không (gửi `80 00 00 00` vẫn trả chuỗi); applet đề tài thì có (`6E 00`).
20. Gửi lệnh không có Le mà applet vẫn gửi dữ liệu thì sao? Ở T=0 thẻ có thể báo `61 xx`/`6C xx`, thư viện tự lấy; ở Debug Shell nên ghi Le `00`.
21. Có lưu được bộ đệm APDU để dùng lệnh sau không? Không (mảng toàn cục).
