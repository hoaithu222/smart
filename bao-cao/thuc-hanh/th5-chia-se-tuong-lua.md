# TH5 – Chia sẻ đối tượng giữa các applet, tường lửa

> Hỏi đáp 7 câu lý thuyết: [thuc-hanh/TH5-cau-hoi-chia-se.md](../../thuc-hanh/TH5-cau-hoi-chia-se.md). Phân tích mã: [thuc-hanh/phan-tich/th5.md](../../thuc-hanh/phan-tich/th5.md). Đề: [th5-chia-se-doi-tuong-giua-cac-applet.md](../../smart/docs/th5-chia-se-doi-tuong-giua-cac-applet.md). Quyết định đề tài: [th/th5](../../th/th5-chia-se-applet.md).
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Cốt lõi của bài

Một thẻ chứa **nhiều applet của nhiều đơn vị** (ví ngân hàng, thẻ sinh viên, thư viện). Chúng không được đọc dữ liệu của nhau (**tường lửa**), nhưng đôi khi cần hợp tác có kiểm soát (**chia sẻ qua giao diện `Shareable`**). Bài 5 dạy: ranh giới nằm ở đâu, cái gì đi qua được, đi qua bằng cách nào, và chủ applet giữ quyền kiểm soát ra sao.

## 2. Bối cảnh và tường lửa

| Khái niệm | Nghĩa |
|---|---|
| **Bối cảnh** (context) | Vùng đối tượng được tường lửa bảo vệ. **Mỗi package có applet = một bối cảnh nhóm**; JCRE có bối cảnh riêng |
| Chủ sở hữu đối tượng | Thể hiện applet đang hoạt động lúc đối tượng được `new` |
| **Tường lửa** | Máy ảo kiểm **lúc chạy**: truy cập (đọc/ghi trường, gọi phương thức, phần tử mảng, ép kiểu, `instanceof`) đối tượng thuộc bối cảnh khác → `SecurityException` (→ `6F 00`) |
| Bối cảnh đang hoạt động | Không phải lúc nào cũng là applet đang được chọn: khi khách gọi SIO, bối cảnh chuyển sang chủ trong lúc phương thức chạy |

### 2.1 Nhiều package, nhiều applet: ai thấy ai

Ví dụ thẻ có 3 package:

```text
┌─ package A (bối cảnh A) ────────┐   ┌─ package B (bối cảnh B) ─┐   ┌─ package L (thư viện, không applet) ─┐
│ applet Ví học phí  (A1)         │   │ applet Thư viện (B1)     │   │ lớp tiện ích, hằng static             │
│ applet Ví căng tin (A2)         │   └──────────────────────────┘   └───────────────────────────────────────┘
└─────────────────────────────────┘
```

| Truy cập | Được không | Vì sao |
|---|---|---|
| A1 → đối tượng của A2 | **Được** (nếu có tham chiếu, và Java `private` vẫn áp) | Cùng package = cùng bối cảnh, **không có tường lửa** |
| A1 → đối tượng của B1 | **Không**, trừ qua SIO của B1 | Khác bối cảnh |
| B1 gọi phương thức trong giao diện `Shareable` của A1 | Được, nếu A1 đồng ý trả SIO | Cửa chia sẻ |
| Ai cũng → bộ đệm APDU | Được, không lưu tham chiếu | Mảng toàn cục |
| Ai cũng → đối tượng điểm nhập JCRE (`APDU`, `AID`) | Gọi phương thức được | JCRE cho phép |
| Ai cũng → trường `static` | Tường lửa không kiểm trường static; **đối tượng** nó trỏ tới vẫn bị kiểm | |
| Package khác → `static public` của package **applet** | Không liên kết được (package applet chỉ xuất giao diện Shareable) | Muốn dùng chung hằng/tiện ích → đặt ở package **thư viện** (L) |
| JCRE → mọi bối cảnh | Được | Đặc quyền hệ thống |

Hệ quả thiết kế: **đặt hai applet cùng package là tin nhau hoàn toàn**. Applet của đơn vị khác phải ở package khác.

## 3. Cơ chế chia sẻ (3 bên)

```text
KHÁCH (bối cảnh B)                         JCRE                          CHỦ (bối cảnh A)
aid = JCSystem.lookupAID(AID chủ)      ─▶  tìm applet đã cài
sio = JCSystem.getAppletShareable…(aid, p) ─▶ chuyển sang A ──────────▶  getShareableInterfaceObject(AID khách, p)
                                                                            kiểm AID, p → trả SIO hoặc null
(IChu) sio  ép về giao diện
sio.phuongThuc(apduBuffer, …)          ─▶  chuyển sang A ──────────▶  chạy trong bối cảnh A
                                                                            getPreviousContextAID() = AID khách
                                       ◀── trả kiểu cơ bản / ghi vào bộ đệm APDU ◀──
```

| Bên | Việc phải làm |
|---|---|
| Chủ | Giao diện `public interface IChu extends Shareable` chỉ gồm phương thức muốn chia sẻ; lớp cài đặt; ghi đè `getShareableInterfaceObject` (mặc định trả `null`); **cài trước** |
| Khách | `import` giao diện của package chủ (cần file export khi build); `lookupAID`, kiểm `null`; xin SIO, kiểm `null`; ép đúng giao diện |
| JCRE | Chuyển bối cảnh khi gọi và khi trả về |

Đi qua tường lửa được: **kiểu cơ bản** (`byte`, `short`, `boolean`), **bộ đệm APDU**, tham chiếu **SIO**, đối tượng điểm nhập JCRE. **Không** được: mảng/đối tượng riêng của bên kia (truyền tham chiếu được, đụng vào là `SecurityException`).

## 4. Các dạng bài trong TH5 và ý nghĩa

| Applet khách | Kết quả | Bài học |
|---|---|---|
| `slaveApp` truyền **bộ đệm APDU** | `01 02 03 04 05` | Mảng toàn cục đi qua được |
| `slaveAppDiem` truyền `byte` | `08` | Kiểu cơ bản đi qua được |
| `slaveApp1` trường `static` | `08` | Trường static không thuộc bối cảnh |
| `slaveAppNonStatic` | `6F 00` | **Không phải tường lửa**: đối tượng chưa `new` (NullPointer) |
| `slaveAppMang` truyền **mảng riêng** của khách | `6F 00` **chỉ trên JCIDE** | Tường lửa chặn chủ ghi vào mảng của khách; thẻ giả lập không có tường lửa |
| Chưa cài chủ | `6A 82` | `lookupAID` trả `null`; thứ tự cài: chủ trước |
| Mở rộng `chiaSeAnToan` | đúng quy trình: `"CT000001"`; sai: `63 00` / `69 82` / `69 85` | Chủ kiểm AID ở **mỗi** phương thức + thử thách AES, quyền dùng một lần |

Lỗi chỉ JCIDE lộ ra (29/11): bộ mã AES của chủ tạo với `externalAccess = false` → dùng trong phương thức chia sẻ (lúc applet được chọn là khách) bị `SecurityException`. Sửa: `Cipher.getInstance(…, true)`.

## 5. Bảo mật khi chia sẻ: chủ phải tự bảo vệ

| Lớp | Cách | Chống |
|---|---|---|
| 1 | `getShareableInterfaceObject` chỉ trả SIO cho **đúng AID** (`equals`, không `partialEquals`) và đúng tham số | applet lạ xin |
| 2 | **Mỗi phương thức** kiểm `JCSystem.getPreviousContextAID()` | khách hợp lệ chuyển tham chiếu SIO cho applet khác |
| 3 | Mỗi loại khách **một đối tượng SIO riêng**, cài đúng giao diện của nó | khách ép SIO sang giao diện có quyền cao hơn |
| 4 | Thử thách – phản hồi bằng khóa chung | applet giả mang đúng AID (nếu thẻ cho nạp applet tùy ý) |
| 5 | Chỉ trả kiểu cơ bản / ghi vào bộ đệm APDU | lộ tham chiếu mảng riêng |

## 6. Áp vào đề tài

### 6.1 Vì sao chỉ **một** applet

| | 1 applet `StudentCard` (chọn) | Tách 2 applet: Định danh (PIN, thông tin) + Ví |
|---|---|---|
| "Đã nhập PIN" | Một trạng thái trong cùng bối cảnh | Ví phải hỏi Định danh qua SIO |
| Phiên | Không chuyển applet | Chọn Ví = **bỏ chọn** Định danh → `deselect()` chạy `pin.reset()`, `dek.clearKey()` → Định danh luôn báo "chưa nhập PIN" |
| Khóa AES phiên | `TRANSIENT_DESELECT` dùng thoải mái | Dùng trong phương thức chia sẻ (khi Ví được chọn) bị chặn, giống lỗi `CLEAR_ON_DESELECT` (TH2) |
| Bộ băm, bộ mã | `externalAccess = false` đủ | Phải tạo lại với `true` (lỗi đã gặp ở bài 5) |
| Demo trên JCIDE | Cài 1 package | Cài 2 package, đúng thứ tự |

Câu trả lời khi bị hỏi: yêu cầu là **PIN bảo vệ cả thông tin lẫn giao dịch**; chung một applet thì không phải mở cửa qua tường lửa, ít bề mặt tấn công, ít lỗi.

### 6.2 Nếu phải mở rộng: applet Thư viện (package khác) hỏi thẻ sinh viên

Thiết kế an toàn (phát triển từ [th/th5 mục 3](../../th/th5-chia-se-applet.md#3-phương-án-mở-rộng-nếu-cô-yêu-cầu-hoặc-dư-thời-gian)), sửa hai chỗ chưa đúng của bản nháp đó:

```java
// package sinhvien
public interface StudentShare extends Shareable {
    short getCardId(byte[] apduBuf, short off);          // trả mã SV (vốn lưu rõ)
    boolean verifyPinFor(byte[] apduBuf, short off, byte len); // Thư viện chuyển PIN sinh viên vừa nhập
}
class StudentShareImpl implements StudentShare {            // đối tượng RIÊNG, không trả `this`
    public short getCardId(byte[] buf, short off) {
        requireCaller(LIBRARY_AID);                         // lớp 2: kiểm mỗi phương thức
        ...
    }
    public boolean verifyPinFor(byte[] buf, short off, byte len) {
        requireCaller(LIBRARY_AID);
        return app.checkPinForShare(buf, off, len);        // dùng OwnerPIN, md (externalAccess = true), tmp (CLEAR_ON_RESET)
    }
}
```

| Chỗ | Vì sao |
|---|---|
| Không chia sẻ "đã nhập PIN chưa" (`isPinValidated`) | Khi Thư viện được chọn, `StudentCard` đã bị bỏ chọn → cờ PIN đã bị xóa → luôn `false` |
| Thay bằng `verifyPinFor`: Thư viện chuyển PIN qua **bộ đệm APDU**, thẻ sinh viên tự kiểm | PIN vẫn chỉ `StudentCard` biết; bộ đếm sai vẫn áp dụng |
| `md` tạo với `externalAccess = true` | Dùng khi `StudentCard` không được chọn |
| `tmp` là `CLEAR_ON_RESET` | Truy cập được trong lời gọi chia sẻ (DESELECT thì không) |
| Không chia sẻ DEK, thông tin, ví | Thư viện chỉ cần biết "đúng sinh viên, đúng PIN" |
| Trả đối tượng riêng `StudentShareImpl` | Khách không ép sang giao diện khác của applet |

Chưa viết vào mã; chỉ để trả lời khi cô hỏi "muốn applet khác dùng thì sao".

## 7. "Nếu… thì…"

| Nếu | Thì |
|---|---|
| Hai applet của hai đơn vị đặt cùng package | Không có tường lửa giữa chúng |
| Khách truyền mảng riêng vào phương thức chia sẻ | Chủ đụng vào → `SecurityException` → `6F 00` |
| Chủ trả `this` cho mọi khách | Khách ép sang giao diện Shareable khác chủ cài |
| Chỉ kiểm AID trong `getShareableInterfaceObject` | Khách chuyển tham chiếu cho applet khác dùng |
| Cài khách trước chủ | Cài/chuyển đổi khách lỗi, hoặc `lookupAID` trả `null` |
| Chủ dùng mảng `CLEAR_ON_DESELECT` trong phương thức chia sẻ | `SecurityException` |
| Dùng `partialEquals` để kiểm AID | AID dài hơn cùng tiền tố cũng lọt |
| Dùng tham số `p` làm mật khẩu | Chỉ 256 giá trị, khách tự đưa |

## 8. Câu hỏi vấn đáp

**Cơ bản**
1. ★ Bối cảnh là gì? Tính theo gì? Vùng đối tượng được tường lửa bảo vệ; theo **package**.
2. ★ Tường lửa là gì? Kiểm lúc chạy, chặn truy cập đối tượng khác bối cảnh, ném `SecurityException`.
3. Cùng package có tường lửa không? Không.
4. SIO là gì? Đối tượng cài giao diện kế thừa `Shareable`; bên ngoài chỉ thấy phương thức của giao diện.
5. Các bước chia sẻ? Mục 3.

**Hiểu**
6. Cái gì đi qua tường lửa? Kiểu cơ bản, bộ đệm APDU, SIO, đối tượng điểm nhập JCRE; static (đối tượng nó trỏ thì không).
7. Lớp có 5 phương thức, giao diện khai 3 → bên ngoài gọi được mấy? 3.
8. "2 phương thức cho a, 3 cho b, 1 cho c" làm sao? Mỗi khách một giao diện + một đối tượng riêng + kiểm AID; lưu ý 2+3+1 = 6 > 5 nên có phương thức dùng chung.
9. Vì sao `slaveAppNonStatic` ra `6F 00`? Đối tượng chưa `new`, không phải tường lửa.
10. Vì sao `slaveAppMang` chỉ lỗi trên JCIDE? Thẻ giả lập không có tường lửa.
11. Có phải cứ chia sẻ là nhận được không? Không: thứ tự cài, AID, chủ đồng ý, đúng giao diện, tường lửa.
12. Bối cảnh đang hoạt động có phải applet đang chọn? Không nhất thiết.

**Đề tài**
13. ★ Vì sao đề tài chỉ một applet? Mục 6.1.
14. ★ Muốn applet thư viện dùng thông tin thẻ sinh viên? Mục 6.2.
15. Vì sao không chia sẻ cờ "đã nhập PIN"? Bỏ chọn đã xóa cờ.
16. Đề tài có chỗ nào giống lỗi bài 5 mở rộng không? Nếu chia sẻ, `md`, `aesCbc`, `aesEcb`, `rsaSig` đang tạo với `externalAccess = false` phải đổi thành `true`.

**Bẫy**
17. Trường `static` có bị tường lửa chặn không? Trường thì không; đối tượng nó trỏ tới thì có.
18. Package khác đọc `static public` của package applet được không? Không liên kết được; dùng package thư viện.
19. Kiểm AID đã đủ an toàn chưa? Chưa nếu ai cũng nạp được applet; cần quản lý nạp applet + thử thách.
