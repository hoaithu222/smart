# 04 – Vòng đời mã PIN: mặc định, đổi lần đầu, khóa 3 lần, PUK, escrow

> Tính năng này trả lời các yêu cầu **R3** và **R9** của cô (ghi chú tay và buổi học 16/12/2026). **R3:** PIN mặc định, bắt đổi PIN ở lần dùng đầu; lúc khởi tạo thẻ **không cần** sinh viên có mặt để đặt mật khẩu (nếu cần thì không phát hành hàng loạt được). **R9:** sai PIN 3 lần là khóa. Phần "quên PIN thì sao" nối sang **R5** (escrow), xem [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md).
> Đọc xong thư mục này bạn phải: (1) vẽ lại **máy trạng thái PIN** không nhìn tài liệu, (2) kể được 3 cách cấp PIN ban đầu và ưu nhược điểm, (3) giải thích **cổng `6986`**: chức năng nào chạy, chức năng nào bị chặn, vì sao admin vẫn ghi được lúc phát hành, (4) kể luồng đổi PIN lần đầu từ cái hộp thoại tới từng APDU, (5) trả lời "quên PIN thì sao, quên cả PUK thì sao" bằng một bảng, (6) chạy được 3 kịch bản demo, (7) sửa được "3 lần" thành 5 lần và biết đụng những chỗ nào.

Mục lục: [0. Tóm tắt](#0-tóm-tắt-1-phút) · [1. Yêu cầu](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. Khóa phòng khách sạn](#2-câu-chuyện-chìa-phòng-khách-sạn) · [3. Máy trạng thái](#3-máy-trạng-thái-của-pin-và-của-thẻ) · [4. Ba cách cấp PIN](#4-ba-cách-cấp-pin-ban-đầu) · [5. Đổi PIN lần đầu](#5-đổi-pin-lần-đầu-trong-phần-mềm) · [6. Cổng 6986](#6-cổng-6986-thẻ-chưa-đổi-pin) · [7. CHANGE_PIN](#7-change_pin-trong-thẻ) · [8. Chính sách PIN](#8-chính-sách-pin-pinpolicy) · [9. Khóa 3 lần](#9-sai-3-lần-là-khóa) · [10. Quên PIN, có PUK](#10-quên-pin-còn-puk) · [11. Quên cả hai, escrow](#11-quên-cả-pin-lẫn-puk-admin-cấp-lại-bằng-escrow) · [12. Bảng quyết định](#12-bảng-quyết-định-quên-gì-làm-gì) · [13. Mã SW](#13-bảng-mã-sw-và-thông-báo) · [14. Demo](#14-kịch-bản-demo) · [15. Cô bắt sửa](#15-cô-bắt-sửa-code-ngay-tại-chỗ) · [16. Cô hỏi](#16-nếu-cô-hỏi) · [17. Tự kiểm tra](#17-tự-kiểm-tra) · [18. Bẫy](#18-bẫy-khi-demo--khi-bị-hỏi) · [19. Bản đồ code](#19-bản-đồ-code-và-cách-chạy-test)

---

## 0. Tóm tắt 1 phút

- Thẻ ra đời với **PIN ban đầu** (mặc định `111111`, hoặc ngẫu nhiên từng thẻ, hoặc sinh viên tự đặt tại quầy). Hai kiểu đầu **bắt đổi PIN ở lần dùng đầu**: thẻ giữ cờ `pinMustChange` và trả **SW `6986`** cho mọi chức năng thường (đọc hồ sơ, xem số dư, nạp, trả, điểm danh) cho tới khi `CHANGE_PIN` hoặc `UNBLOCK_PIN`.
- Cổng `6986` **không chặn** `VERIFY_PIN`, `CHANGE_PIN`, `UNBLOCK_PIN`, `AUTH_CARD`, `GET_STATUS`. Admin đã `VERIFY_ADMIN` vẫn **ghi được dữ liệu** lúc phát hành (nếu không thì không phát hành được), nhưng nạp/trả/điểm danh thì **ai cũng** phải đợi sinh viên đổi PIN.
- Trong phần mềm: `Page.withPin` → `verifyPin` → thấy `mustChangePin` → `forceFirstPinChange` → hộp thoại `FirstPinDialog` (hỏi 2 lần, kiểm **7 luật PIN**) → `CHANGE_PIN` → `markActivated` (CSDL ghi `ngay_kich_hoat`).
- PIN **sai 3 lần là khóa**: `OwnerPIN(3)`, thẻ trả `63C2` → `63C1` → `6983`; sau đó **PIN đúng cũng bị `6983`**. Bộ đếm nằm ở **EEPROM**, rút thẻ không xóa được.
- Quên PIN: **PUK** (8 số, 5 lần sai thì thẻ **LOCKED**) mở hộp `dekByPuk`, đặt PIN mới, dữ liệu còn nguyên. Quên cả PUK: **admin** cấp lại bằng **khóa khôi phục (escrow)**, thẻ kiểm khóa **trước** khi mở DEK (sai thì `6984`), PIN tạm bắt đổi lại. Thẻ LOCKED thì admin phải `SET_LOCK 00` trước.
- Tất cả các đường phục hồi **giữ nguyên DEK** nên ảnh và hồ sơ cũ vẫn đọc được (có test chứng minh).

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu | Mình làm | Ở đâu |
|---|---|---|
| **R3**: PIN mặc định; bắt đổi PIN ở lần dùng đầu | `INIT_CARD P1=01` đặt cờ `pinMustChange`; thẻ trả `6986` cho chức năng thường; đổi lần đầu phải **khác** PIN ban đầu (`6A80`) | `StudentCard.initCard`, `requireSession`, `requireActivated`, `changePin` |
| **R3**: lúc khởi tạo không cần mật khẩu riêng của sinh viên (nếu không sẽ lỗi lúc phát hành) | Cấp **hàng loạt** không có sinh viên đứng cạnh: dùng PIN mặc định hoặc ngẫu nhiên, sinh viên tự đổi sau. Chế độ `own` bị xử như `random` ở màn hàng loạt | `PinPolicy.Mode`, `BatchIssuePage` (dòng 551), `CardIssuer.issue` |
| **R3**: phần mềm bắt đổi | `Page.withPin` → `forceFirstPinChange` → `FirstPinDialog` | `ui/Page.java`, `ui/FirstPinDialog.java`, `ui/CardSession.java` |
| **R9**: sai PIN 3 lần là khóa | `OwnerPIN(PIN_TRY_LIMIT = 3)`; `63C2`, `63C1`, `6983`; PIN đúng cũng `6983` khi đã khóa | `StudentCard.checkSecret`, `throwWrongSecret` |
| Mở khóa: PUK (5 lần), hết PUK thì thẻ LOCKED, admin mở | `UNBLOCK_PIN`, `SET_LOCK` | `unblockPin`, `setLock` |
| Quên cả PIN lẫn PUK (nối với R5) | Admin `RESET_PIN_ESCROW` bằng khóa khôi phục | `resetPinEscrow`, `ui/PinPage.escrowReset` |
| (Kiểm chứng được) | `FeatureTest` **126/126** (mục "PIN mặc định, bắt đổi PIN ở lần dùng đầu", "KDF… khóa PIN sau 3 lần", "Quên cả PIN lẫn PUK", "Chính sách PIN mới"); `DeepTest` **170/0**; `DeepTest2` **32/0** (chạy lại 18/12/2026) | `code/test/src/` |

---

## 2. Câu chuyện: chìa phòng khách sạn

Bạn nhận phòng khách sạn. Lễ tân đưa **thẻ phòng kèm mã khóa số tạm** (`111111`) in sẵn trên phiếu, vì họ làm cho cả đoàn 40 người cùng lúc, không thể hỏi từng người "bạn muốn đặt mã nào". Họ dặn: *"Vào phòng hãy đổi mã ngay."* Quy tắc trong tòa nhà: **chưa đổi mã thì chưa được gọi dịch vụ phòng, chưa được mở minibar** (cổng `6986`), chỉ được làm đúng một việc là **đổi mã**.

- **Bấm sai mã 3 lần**, khóa số kêu bíp rồi khóa lại (khóa 3 lần). Bấm đúng cũng không mở nữa.
- **Quên mã**: lễ tân đưa bạn **phiếu mở khóa (PUK)** từ lúc nhận phòng; có phiếu thì tự đặt mã mới.
- **Mất cả phiếu**: quản lý khách sạn (admin) có **chìa tổng niêm phong (escrow)**; xin phép, trình giấy tờ, ông ấy đặt lại mã tạm, bạn lại phải đổi mã. **Đồ trong phòng** (dữ liệu trên thẻ) **không bị dọn**.
- Phiếu PUK sai 5 lần thì **cả phòng khóa** (LOCKED): quản lý phải mở bằng chìa riêng của quản lý (PIN quản trị).

Cái hay: mọi cách lấy lại phòng đều **mở cùng một két** (DEK). Không cách nào "dọn phòng" cả.

---

## 3. Máy trạng thái của PIN và của thẻ

![Hình 1. Máy trạng thái PIN và thẻ](hinh/h01-may-trang-thai-pin.svg)

Thẻ có **hai lớp trạng thái** độc lập:

- **`state` của thẻ** (3 giá trị): `BLANK` (0, vừa cài applet), `ACTIVE` (1, đã phát hành), `LOCKED` (2, bị khóa).
- **Của PIN trong `ACTIVE`:** cờ `pinMustChange` (chưa đổi PIN đầu) và bộ đếm `pin.getTriesRemaining()` (0 nghĩa là PIN bị khóa).

| Trạng thái | Cách nhận biết (`GET_STATUS`) | Làm được gì |
|---|---|---|
| **BLANK** | `state = 0` | `INIT_CARD` (cần `VERIFY_ADMIN`) |
| **ACTIVE, chưa đổi PIN** | `state = 1`, cờ `04` bật | chỉ đổi PIN / mở bằng PUK; admin ghi dữ liệu lúc phát hành |
| **ACTIVE, đã kích hoạt** | `state = 1`, cờ `04` tắt | mọi chức năng sau `VERIFY_PIN` |
| **PIN bị khóa** (con của ACTIVE) | `pinTries = 0` | mọi lệnh cần PIN trả `6983`, kể cả PIN đúng; mở bằng PUK / escrow |
| **LOCKED** | `state = 2` | chỉ `GET_STATUS`, `VERIFY_ADMIN`, `UNBLOCK_ADMIN`, `SET_LOCK`; lệnh khác `6400`. `SELECT` trả `6400` |

| Chuyển trạng thái | Lệnh (INS) | Điều kiện / kết quả |
|---|---|---|
| BLANK → ACTIVE chưa đổi | `INIT_CARD` (0x30) **P1=01** | sau đó `pinMustChange = true`; `INIT_CARD` kết thúc bằng `dek.clearKey()` |
| BLANK → ACTIVE đã kích hoạt | `INIT_CARD` **P1=00** | chế độ `own`: sinh viên tự đặt PIN tại quầy, không bắt đổi |
| chưa đổi → đã kích hoạt | `CHANGE_PIN` (0x22) | PIN mới **khác** PIN ban đầu; xóa cờ; giữ phiên PIN |
| chưa đổi / đã đổi → PIN khóa | 3 lần `VERIFY_PIN`/`CHANGE_PIN`/`TOPUP`/`PAY` sai (`TOPUP`/`PAY` chỉ tới được bước kiểm PIN khi thẻ đã kích hoạt) | dùng **chung** một bộ đếm |
| PIN khóa → đã kích hoạt | `UNBLOCK_PIN` (0x23) | đúng PUK; đặt PIN mới; **xóa cờ** `pinMustChange`; lượt PIN về 3; `puk.reset()`; phải `VERIFY_PIN` lại |
| bất kỳ ACTIVE → chưa đổi | `RESET_PIN_ESCROW` (0x25) | admin + RK đúng; PIN tạm; lượt về 3; **đặt cờ** `pinMustChange = true` |
| ACTIVE → LOCKED | PUK sai lần 5, hoặc `SET_LOCK` P1=01 (báo mất) | `state = LOCKED` |
| LOCKED → ACTIVE | `SET_LOCK` P1=00 (admin) | `puk.resetAndUnblock()`: PUK về 5 lượt; **PIN vẫn khóa nếu đang khóa** |
| ACTIVE → BLANK | **không có lệnh nào** | chỉ cài lại applet (thẻ giả lập: mở lại chương trình) |

---

## 4. Ba cách cấp PIN ban đầu

Chọn bằng `app.pin.initial` trong `host/app.properties` (mặc định `default`), hoặc ô **"Cách cấp PIN ban đầu"** ở màn **Phát hành thẻ**. Lưu vào cột `the.che_do_pin` (`DEFAULT`, `RANDOM`, `OWN`).

| | **default** | **random** | **own** |
|---|---|---|---|
| Tên trong ô chọn | "Mặc định – bắt đổi PIN lần đầu" | "Ngẫu nhiên – bắt đổi PIN lần đầu" | "Sinh viên tự đặt tại quầy" |
| PIN ban đầu | `app.pin.default` (`111111`), **mọi thẻ giống nhau** | 6 số ngẫu nhiên mỗi thẻ (`CardIssuer.randomCode`, chữ số đầu khác 0) | sinh viên gõ tại quầy |
| `INIT_CARD` P1 | `01` | `01` | `00` |
| Bắt đổi lần đầu | **có** | **có** | **không** |
| Cần sinh viên đứng cạnh lúc phát hành | không | không | **có** |
| Cấp hàng loạt | được | được | **không** (`BatchIssuePage` xử `own` như `random`) |
| Ưu | nhanh, không phải in PIN riêng từng thẻ | biết PIN thẻ này không dùng được thẻ khác | PIN chưa từng lộ cho ai |
| Nhược | ai biết `111111` và cầm thẻ **chưa kích hoạt** có thể **đổi PIN trước chủ thẻ** (chiếm kích hoạt) | phải trao phiếu PIN/PUK riêng từng người (màn hàng loạt ghi CSV); mất phiếu là mất PIN ban đầu | không làm hàng loạt; PIN có thể yếu (đã có `PinPolicy` chặn ở phần mềm) |
| Nên dùng khi | demo, phát tại quầy tận tay | phát cho cả lớp | quầy từng người |

**Rủi ro của PIN mặc định, nói thật:** thẻ chưa kích hoạt **không cho đọc, ghi, nạp, trả** (cổng `6986`), nên người nhặt được thẻ và biết `111111` **không lấy được dữ liệu hay tiền**. Nhưng `CHANGE_PIN` **không** bị cổng chặn, nên họ **đổi được PIN** và kích hoạt thẻ cho chính họ, khiến chủ thẻ thật không vào được. Cách xử lý: chủ thẻ dùng **PUK** để đặt lại PIN (mục 10) hoặc nhờ admin escrow. Giảm nhẹ: phát thẻ **tận tay**, đổi PIN ngay tại quầy (cửa sổ rủi ro ngắn), dùng `random` khi phát ngoài quầy.

**Lúc phát hành** `CardIssuer.issue` làm theo thứ tự: `status` phải **BLANK** → `verifyAdmin` → xin số thẻ + nonce, tính RK → `initCard(cardId, pin, puk, cardNo, rk, mustChange)` → `publicKeyParts` → **`verifyPin(pin)`** → `writeObject` INFO, CONTACT, PHOTO → `authenticate` → đọc `kdfIter` → ghi sổ CSDL **cuối cùng**. Hộp "Phát hành thành công" hiện **PIN ban đầu** (trừ chế độ `own`), **PUK** và dòng "Khóa khôi phục (escrow): có".

---

## 5. Đổi PIN lần đầu trong phần mềm

Thẻ chặn bằng `6986` (mục 6); mục này là **phía phần mềm**: làm sao sinh viên bị dẫn tới chỗ đổi PIN, và từng APDU đi qua đâu.

![Hình 2. Luồng đổi PIN lần đầu](hinh/h02-doi-pin-lan-dau.svg)

Kể bằng lời, theo hình 2 (APDU thật, CLA `B0`):

| # | Ai | Việc | Hàm / lệnh |
|---|---|---|---|
| ① | sinh viên | bấm một chức năng cần PIN (**Thông tin thẻ** → "Đọc thẻ (nhập PIN)", **Ví & lịch sử** → "Đọc số dư (nhập PIN)") | `Page.withPin(next)` |
| ② | phần mềm | kiểm thẻ thật (`requireGenuine`); đã có phiên PIN **và** không phải thẻ chưa đổi thì chạy luôn `next`; ngược lại hỏi PIN: *"Nhập PIN của thẻ … (còn N lần thử)"* | `Dialogs.askSecret` |
| ③ | phần mềm → thẻ | `VERIFY_PIN` | `B0 21 00 00 06 31 31 31 31 31 31` (PIN `111111`) → `9000`, PBKDF2 1 lần, mở DEK |
| ④ | phần mềm → thẻ | đọc lại trạng thái | `GET_STATUS B0 10 00 00` → cờ `04` bật → `CardSession.mustChangePin()` = true |
| ⑤ | phần mềm | lấy ngày sinh từ CSDL (để cấm PIN trùng ngày sinh), mở hộp **"Đổi PIN lần đầu"**: hỏi 2 lần, kiểm 7 luật, lặp tới khi hợp lệ | `forceFirstPinChange` → `FirstPinDialog.ask(…, forced = true)` |
| ⑥ | phần mềm → thẻ | `CHANGE_PIN` | `B0 22 00 00 0E 06 ‹PIN cũ› 06 ‹PIN mới›` (Lc = 14) |
| ⑦ | thẻ | xem mục 7 | `StudentCard.changePin` |
| ⑧ | phần mềm → CSDL | `repo.markActivated(maSV)`: `UPDATE the SET ngay_kich_hoat = ? WHERE … AND ngay_kich_hoat IS NULL` (chỉ ghi **lần đầu**) | `CardSession.changePin` (đường PUK: `CardSession.unblockPin`) |
| ⑨ | phần mềm | hộp **"Đã kích hoạt thẻ"**, chạy tiếp việc sinh viên đang làm | `next.run()`; `refreshQuietly` |

Sinh viên **bấm Hủy** ở hộp đổi PIN: `FirstPinDialog` trả `null`, phần mềm báo *"Chưa đổi PIN: thẻ đang dùng PIN ban đầu nên chưa dùng được chức năng nào"* và **không** gửi lệnh nào. Thẻ vẫn ở trạng thái chưa đổi.

Màn **Mã PIN** cũng đổi PIN được ngoài luồng này (thẻ "Đổi mã PIN"); nếu thẻ đang chưa đổi thì tự hiện **banner** "đang ở trạng thái CHƯA ĐỔI PIN". Hai đường cùng gọi `CardSession.changePin` nên **cùng** ghi `ngay_kich_hoat`.

---

## 6. Cổng `6986`: thẻ chưa đổi PIN

![Hình 3. Cổng 6986](hinh/h03-cong-6986.svg)

Trong applet có **hai hàm cổng**, đặt ở đầu các lệnh:

```java
private void requireSession() {                      // READ_OBJ, WRITE_OBJ, GET_BALANCE, GET_LOG
    if (!pin.isValidated() || !dek.isInitialized()) ISOException.throwIt(SW_SECURITY_STATUS_NOT_SATISFIED); // 6982
    if (pinMustChange && !admin.isValidated())      ISOException.throwIt(SW_PIN_MUST_CHANGE);              // 6986
}
private void requireActivated() {                    // TOPUP, PAY, CHECK_IN
    if (pinMustChange) ISOException.throwIt(SW_PIN_MUST_CHANGE);                                           // 6986, KỂ CẢ admin
}
```

| Lệnh | Chưa đổi PIN, sinh viên | Chưa đổi PIN, admin đã `VERIFY_ADMIN` | Đã đổi PIN |
|---|---|---|---|
| `GET_STATUS`, `GET_PUBKEY`, `AUTH_CARD`, `VERIFY_PIN`, `CHANGE_PIN`, `UNBLOCK_PIN`, các lệnh admin | chạy | chạy | chạy |
| `READ_OBJ`, `WRITE_OBJ` CONTACT, `GET_BALANCE`, `GET_LOG` | **`6986`** (sau `VERIFY_PIN`; chưa xác thực thì `6982`) | chạy | chạy |
| `WRITE_OBJ` INFO / PHOTO | **`6986`** | chạy (INFO, PHOTO còn đòi admin) | chỉ admin |
| `TOPUP`, `PAY`, `CHECK_IN` | **`6986`** | **`6986`** (admin cũng không qua) | chạy |

**Điểm hay hỏi:**

- **Vì sao admin vẫn ghi dữ liệu được lúc phát hành?** `INIT_CARD` kết thúc bằng `dek.clearKey()` nên người phát hành phải `VERIFY_PIN` bằng PIN ban đầu để mở lại DEK. Lúc đó thẻ vẫn `pinMustChange = true`, nhưng `requireSession` có ngoại lệ `admin.isValidated()` nên cổng mở. Không có ngoại lệ này thì **không bao giờ ghi được dữ liệu vào thẻ mới**. Ngược lại, nạp/trả/điểm danh **không** có ngoại lệ: chưa kích hoạt thì chưa dùng.
- **`6986` có trừ lượt PIN không?** **Không.** `requireActivated()` chạy **trước** `checkSecret` trong `transfer`, nên gửi nhầm PIN vào thẻ chưa kích hoạt không làm mất lượt (suy ra từ thứ tự gọi hàm trong code; FeatureTest kiểm `6986` cho `TOPUP`, `PAY`, `CHECK_IN` nhưng không đếm lượt).
- **Sinh viên có thấy `6986` không?** Thường là **không**: `Page.withPin` chặn từ phần mềm và bật hộp đổi PIN. Chỉ thấy khi màn hình gửi lệnh mà không qua `withPin`, ví dụ **Thu ngân** nạp tiền, **Điểm danh**, hoặc test gọi thẳng `CardClient`. Thông báo: *"Thẻ chưa kích hoạt: sinh viên phải đổi PIN ban đầu trước khi dùng (màn "Mã PIN")"*.
- `UNBLOCK_PIN` cũng **xóa** cờ (PUK là thứ chính sinh viên giữ, PIN do họ chọn nên không còn là PIN ban đầu). `RESET_PIN_ESCROW` thì **đặt lại** cờ (PIN tạm do admin chọn).

---

## 7. `CHANGE_PIN` trong thẻ

Hàm `changePin` (`StudentCard.java`, dòng 495). Phần mật mã (PBKDF2, bọc DEK) đã giải thích ở [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) mục 9. Ở đây chỉ nhớ **thứ tự kiểm tra**:

1. `requireState(ACTIVE)`: thẻ LOCKED thì đã bị `6400` từ `process()`; thẻ trắng `6985`.
2. `checkSecret(pin, 'N', PIN cũ)`: PIN đang khóa thì `6983` (**trước** khi chạy PBKDF2); sai thì `63Cx`.
3. Mở DEK bằng KEK từ PIN cũ.
4. **Chỉ khi `pinMustChange`:** PIN mới giống PIN cũ → `dek.clearKey()` và **`6A80`**. Lý do: "bắt đổi" mà đổi thành chính nó là vô nghĩa. (FeatureTest: `changePin(default, default)` → `6A80`.)
5. `rewrapDekWithNewPin(…, reopen = true, mustChange = false)`: bọc lại, ghi trong **một giao dịch**, `pinMustChange = false`, mở lại phiên bằng PIN mới.

Sau lệnh: cờ `04` tắt, **phiên vẫn mở**, ảnh và hồ sơ **vẫn đọc được**, PIN mặc định cũ **không dùng được nữa** (FeatureTest kiểm cả ba).

Thẻ chỉ kiểm hai điều về PIN mới: độ dài **4..16** (`SECRET_MIN`, `SECRET_MAX`) và "khác PIN cũ ở lần đổi đầu". Mọi luật còn lại nằm ở phần mềm (mục 8).

---

## 8. Chính sách PIN (`PinPolicy`)

`PinPolicy.problem(pin, length, current, defaultPin, birth)` trả `null` nếu hợp lệ, ngược lại là **lý do bằng tiếng Việt**. Kiểm **theo thứ tự**, cái nào vi phạm trước thì báo cái đó:

| # | Luật | Từ chối | Thông báo |
|---|---|---|---|
| 1 | đúng `app.pin.length` chữ số, chỉ chữ số | `48291` (thiếu), `12a456`, `1234567` | "PIN phải đúng 6 chữ số" |
| 2 | khác PIN hiện tại | `111111` khi đang dùng `111111` | "PIN mới phải khác PIN hiện tại" |
| 3 | khác PIN mặc định | `111111` khi `app.pin.default=111111` | "PIN mới không được là PIN mặc định của hệ thống" |
| 4 | không lặp một chữ số | `333333`, `000000` | "PIN không được lặp một chữ số" |
| 5 | không dãy liên tiếp (tăng hoặc giảm từng đơn vị) | `123456`, `654321`, `345678` | "PIN không được là dãy liên tiếp" |
| 6 | không nằm trong **20 PIN hay gặp** | `696969`, `010203`, `520520`, `121212`, `159753` | "PIN quá phổ biến, dễ đoán" |
| 7 | không trùng ngày/năm sinh của chính chủ | `ddMMyy`; PIN bắt đầu hoặc kết thúc bằng 4 chữ số năm sinh | "PIN không nên trùng ngày / năm sinh của chính bạn" |

Ví dụ với sinh viên sinh **15/03/2004** (đã chạy thật): `482915`, `246810`, `135790`, `147147`, `111112` **hợp lệ**; `150304` (ddMMyy), `200412` (bắt đầu `2004`), `122004` (kết thúc `2004`) **bị chặn** vì luật 7. Danh sách 20 PIN phổ biến: `000000 111111 123456 654321 123123 112233 121212 696969 159753 147258 123321 456789 987654 010203 102030 202020 666666 888888 999999 520520`.

> **Đây là danh sách đen, không phải thước đo độ mạnh.** `147147` hay `135790` vẫn qua. Nói đúng như vậy khi bị hỏi.

**Vì sao nằm ở phần mềm, không ở thẻ?** Thẻ Java Card 2.2.2 không có ngày sinh của sinh viên và nhồi danh sách vào EEPROM thì tốn chỗ; luật cũng đổi thường (kiểu bàn phím, sinh nhật). Hệ quả phải nói thẳng: **thẻ nhận cả PIN yếu và PIN = PUK** (điểm yếu **F-12** do DeepTest2 phát hiện), ai gửi APDU thẳng vào thẻ lách được `PinPolicy`. Giảm nhẹ: mọi đường vào phần mềm (`FirstPinDialog`, thẻ "Đổi mã PIN", thẻ "Quên PIN", phát hành chế độ `own`) đều qua `PinPolicy.problem`.

`Validators.newPin` gọi `PinPolicy.problem` rồi kiểm nhập lại khớp. Màn "Quên PIN" truyền `current = null` (vì quên rồi), nên luật 2 không áp, luật 3 vẫn áp.

---

## 9. Sai 3 lần là khóa

![Hình 4. Khóa sau 3 lần sai](hinh/h04-khoa-3-lan-sai.svg)

Thẻ dùng `OwnerPIN(PIN_TRY_LIMIT = 3, 32)`. Ba chi tiết quan trọng:

| Chi tiết | Giải thích |
|---|---|
| **Bộ đếm sai nằm ở EEPROM** (bền), còn cờ "đã xác thực" nằm ở RAM | rút thẻ, cắm lại, `deselect` đều **không** trả lượt; chỉ đúng PIN (hoặc `update`) mới trả về 3. Theo đặc tả Java Card, bộ đếm `OwnerPIN` không bị hoàn tác khi giao dịch hủy (chưa thử trên thẻ thật) |
| **Dãy trả về `63C2` → `63C1` → `6983`** | lần sai thứ 3 đã trả `6983` (hết lượt), không phải `63C0`. `throwWrongSecret` đọc `getTriesRemaining()` sau khi trừ |
| **PIN đúng cũng bị `6983`** khi đã khóa | `checkSecret` kiểm `getTriesRemaining() == 0` **trước** PBKDF2 và trả `6983`; không thể "thử vận may" sau khi khóa |

Bộ đếm này dùng **chung** cho `VERIFY_PIN`, `CHANGE_PIN` (PIN cũ), `TOPUP`, `PAY` (cùng gọi `checkSecret(pin, …)`), nên không né khóa bằng cách đổi lệnh. DeepTest kiểm: "PIN sai ở PAY, TOPUP, VERIFY dùng chung bộ đếm: `63C2`, `63C1`, `6983`".

Phần mềm hiện **x / 3** trên màn **Mã PIN** (chấm `Dots(3)`), và nhắc "Sai 3 lần → khóa PIN (thẻ trả 69 83), mở bằng PUK". Màn cắm thẻ báo "Nhập sai PIN 3 lần liên tiếp" (trạng thái `PIN_BLOCKED` của `CardCheck`).

**Thoát khóa:** PUK (mục 10) hoặc admin escrow (mục 11). Cả hai gọi `pin.update(...)` nên **bộ đếm về 3**.

---

## 10. Quên PIN, còn PUK

![Hình 5. Quên PIN (PUK) và quên cả PUK (escrow)](hinh/h05-quen-pin-quen-puk.svg)

**Lệnh `UNBLOCK_PIN`** (INS 0x23): `B0 23 00 00 | L PUK | L PIN mới`, ví dụ PUK 8 số + PIN 6 số thì Lc = 16 (`0x10`). Thứ tự trong `unblockPin`:

1. `requireState(ACTIVE)`.
2. `checkSecret(puk, 'U', …)`. **Sai:** nếu PUK hết lượt thì **`state = LOCKED`**; trả `63C4`, `63C3`, `63C2`, `63C1`, rồi lần thứ 5 là `6983` và thẻ LOCKED.
3. Mở DEK bằng `dekByPuk`.
4. `rewrapDekWithNewPin(…, reopen = false, mustChange = false)`: ghi `dekByPin` mới + `pin.update` (lượt về 3) + **xóa cờ** "chưa đổi PIN".
5. `puk.reset()`; **`dek.clearKey()`**: bắt `VERIFY_PIN` lại bằng PIN mới.

**Trên phần mềm:** màn **Mã PIN**, thẻ **"Quên PIN – mở khóa bằng PUK"**: nhập PUK, PIN mới (2 lần), bấm **"Mở khóa và đặt PIN mới"** → hộp **"Đã mở khóa"** ("bộ đếm sai về 3. Dữ liệu trên thẻ còn nguyên"). Hàm `PinPage.unblock` gọi `CardSession.unblockPin` = `client.unblockPin` + `markPinLost` + (nếu thẻ còn cờ "chưa đổi PIN") `repo.markActivated` + `refreshQuietly`.

> **Đã sửa 18/12/2026:** trước đây đường PUK không ghi `the.ngay_kich_hoat` dù thẻ đã xóa cờ "chưa đổi PIN". Nay `CardSession.unblockPin` ghi giống `changePin`; có kiểm tra trong `BatchLockTest` (mục "Cảnh báo thẻ khóa": "Mở bằng PUK cũng kích hoạt thẻ").

PUK **không** lấy lại được nếu quên. Nó chỉ có trên phiếu (hộp "Phát hành thành công" hiện **PUK** để đưa sinh viên). Cấp hàng loạt thì PUK ngẫu nhiên và ghi vào phiếu bàn giao CSV.

---

## 11. Quên cả PIN lẫn PUK: admin cấp lại bằng escrow

![Hình 6. Luồng escrow](hinh/h06-luong-escrow.svg)

**Điều kiện** (phần mềm kiểm trước, từng điều có thông báo riêng): thẻ `state = 1`; thẻ có cờ escrow `08`; máy có khóa trường (`escrow.key`); CSDL có dòng thẻ `ACTIVE` của mã SV có `escrow_nonce` và **`so_the` khớp số thẻ trên thẻ**; admin đăng nhập trên **máy tính** (ADMIN bị từ chối ở `Platform.MOBILE`); admin xác nhận và nhập **PIN quản trị thẻ**.

**Lệnh `RESET_PIN_ESCROW`** (INS 0x25): `B0 25 00 00 | 10 ‹RK 16 B› | L ‹PIN tạm›` (Lc = 24 nếu PIN tạm 6 số). Thứ tự kiểm tra trong `resetPinEscrow`, **đây là chỗ cô hay hỏi**:

| Bước | Kiểm | Sai thì | Vì sao đặt ở đây |
|---|---|---|---|
| 1 | `requireState(ACTIVE)` | `6985` (trắng) / `6400` (LOCKED) | |
| 2 | `requireAdmin()` | `6982` | không có admin thì không ai gọi được |
| 3 | `escrowSet` | `6985` | thẻ phát hành không kèm escrow |
| 4 | RK đúng **16 byte** (trường LV) | `6A80` | sai độ dài trường LV luôn là `6A80` (`lvValueRange`) |
| 5 | `H('E' ‖ RK) == escCheck` | **`6984`** | **kiểm trước khi giải mã**: giải mã bằng khóa sai vẫn "thành công" ra DEK rác; ghi đè `dekByPin` bằng nó là **mất dữ liệu vĩnh viễn**. Sai thì chưa đụng gì, PIN cũ vẫn khóa nguyên |
| 6 | mở `dekByEsc` bằng RK (dùng thẳng làm KEK, không qua KDF) | | |
| 7 | `rewrapDekWithNewPin(…, reopen = false, mustChange = true)` + `dek.clearKey()` | | **DEK giữ nguyên**; bộ đếm PIN về 3; **đặt cờ** bắt đổi PIN |

**Phía phần mềm** (`PinPage.escrowReset`): chọn PIN tạm theo `app.pin.initial` (`default` → `app.pin.default`; `random` và `own` → ngẫu nhiên), tính `rk = key.escrowKey(cardNo, nonce)`, rồi trong một tác vụ: `verifyAdmin` → `resetPinEscrow(rk, tạm)` → `repo.markDeactivated` (đưa `ngay_kich_hoat` về `NULL`) → `markPinLost` → `refreshQuietly`. Hộp **"Đã cấp lại PIN"** hiện PIN tạm: đưa sinh viên; họ vào lần sau bị buộc đổi (mục 5).

**Bằng chứng dữ liệu còn nguyên** (`FeatureTest`, mục "Quên cả PIN lẫn PUK"): không admin → `6982`; RK sai **1 bit** → `6984` và `pinTries` vẫn 0; RK đúng → `pinTries = 3`, cờ "chưa đổi PIN" bật; PIN cũ hết dùng được; `6986` cho tới khi `changePin("777777", "864209")`; **họ tên và ảnh vẫn giải mã ra đúng**; thẻ phát hành không escrow → `6985`.

**Thẻ LOCKED** (PUK sai 5 lần hoặc báo mất): `process()` chặn lệnh với `6400`. Admin phải **`SET_LOCK` P1=00** trước (màn **Sinh viên & thẻ** → chọn sinh viên → **Mở khóa thẻ đang cắm**, cần PIN quản trị thẻ; nếu trong CSDL thẻ cũng đang "báo mất" thì bấm thêm **Mở khóa trong CSDL**), rồi mới `RESET_PIN_ESCROW`. `SET_LOCK 00` trả PUK về 5 lượt nhưng **không** mở PIN đang khóa.

Rủi ro và cách bảo vệ `escrow.key`: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) mục 10 và 13.

---

## 12. Bảng quyết định: quên gì, làm gì

![Hình 7. Cây quyết định](hinh/h07-bang-quyet-dinh-cay.svg)

| Thẻ báo / sinh viên nói | Làm gì | Ai | Cần có | Dữ liệu còn? |
|---|---|---|---|---|
| `6986` "Thẻ chưa kích hoạt" | Đổi PIN lần đầu | sinh viên | PIN ban đầu (phiếu, hoặc `111111`) + PIN mới hợp lệ | **còn** |
| `63Cx` "Sai mã, còn x lần" | Nhập lại cho đúng | sinh viên | PIN đúng | **còn** |
| `6983` PIN khóa, **còn nhớ PUK** | **Mở khóa và đặt PIN mới** (`UNBLOCK_PIN`) | sinh viên | PUK 8 số + PIN mới | **còn** |
| Quên cả PIN lẫn PUK | **Cấp lại PIN bằng escrow** (`RESET_PIN_ESCROW`) | **admin**, máy tính | PIN quản trị thẻ + `escrow.key` + nonce trong CSDL | **còn** (DEK giữ nguyên) |
| `6400` "Thẻ đã bị khóa" (PUK sai 5 lần / báo mất) | **Mở khóa thẻ** (`SET_LOCK 00`), rồi làm tiếp một trong hai dòng trên | admin | PIN quản trị thẻ | **còn** |
| `6983` ở `VERIFY_ADMIN` (PIN quản trị sai 5 lần) | **Mở PIN quản trị** (`UNBLOCK_ADMIN`, INS 0x24) | admin | PUK quản trị nạp lúc cài applet (thẻ cài không có PUK quản trị trả `6985`) | **còn** (không đụng DEK) |
| Quên cả hai và thẻ **không có escrow** (cờ `08` tắt) | Phát hành thẻ mới | quầy phát hành | | **mất** dữ liệu mã hóa trên thẻ cũ (DEK chỉ có trong `dekByPin` và `dekByPuk`) |

Thẻ phát hành bằng `CardIssuer` luôn kèm escrow; dòng cuối chỉ xảy ra với thẻ cũ / thẻ thử nghiệm ghi bằng đường cũ (`CardClient.initCard` không có RK).

---

## 13. Bảng mã SW và thông báo

Thông báo lấy nguyên từ `CardClient.describe`. `x` là số lượt còn lại.

| SW | Thông báo tiếng Việt | Xảy ra khi | Trừ lượt? |
|---|---|---|---|
| `9000` | (thành công) | | |
| `63Cx` | "Sai mã, còn x lần thử" | PIN sai (x = 2, 1); PUK sai (x = 4, 3, 2, 1); PIN quản trị sai | **có** |
| `6300` | "Sai PUK quản trị" | `UNBLOCK_ADMIN` sai PUK quản trị | không (PUK quản trị không có bộ đếm) |
| `6983` | "Mã đã bị khóa do nhập sai quá số lần" | lần sai cuối; hoặc đã khóa mà gửi PIN đúng | |
| `6982` | "Chưa xác thực (cần nhập PIN / PIN quản trị)" | chưa `VERIFY_PIN` / `VERIFY_ADMIN`; `RESET_PIN_ESCROW` khi chưa admin | không |
| `6986` | "Thẻ chưa kích hoạt: sinh viên phải đổi PIN ban đầu trước khi dùng (màn "Mã PIN")" | thẻ còn `pinMustChange` | **không** |
| `6984` | "Khóa khôi phục không đúng với thẻ này" | RK sai ở `RESET_PIN_ESCROW` | không |
| `6985` | "Trạng thái thẻ không cho phép thao tác này" | thẻ trắng; thẻ không có escrow; `UNBLOCK_ADMIN` khi không có PUK quản trị | không |
| `6400` | "Thẻ đã bị khóa" | thẻ LOCKED, kể cả `SELECT` | không |
| `6A80` | "Dữ liệu gửi xuống sai định dạng" | PIN mới = PIN cũ ở lần đổi đầu; trường LV sai độ dài (PIN, PUK ngoài 4..16; RK khác 16 B); tham số cài đặt sai | không |
| `6700` | "Sai độ dài dữ liệu (hoặc vượt dung lượng ô nhớ trên thẻ)" | `VERIFY_PIN` / `VERIFY_ADMIN` gửi PIN ngoài 4..16 byte; `TOPUP`/`PAY` thừa hoặc thiếu byte (**không** trừ lượt) | không |

Nếu mã khác thì hiện "Thẻ trả lỗi SW=XXXX".

---

## 14. Kịch bản demo

Chạy phần mềm: `code\host\chay-phan-mem.cmd` (đọc `app.local.properties` nếu có, nếu không thì `app.properties`; muốn thẻ giả lập cần `card.mode=jcardsim`, trong `app.properties` mặc định là `pcsc`). Đăng nhập: **admin / admin@123**; nút **"Sinh viên – dùng thẻ và mã PIN"** vào chế độ sinh viên (không đăng nhập). Góc phải thanh trên có nút **Kết nối thẻ** (đổi thành **Rút thẻ** khi đã cắm). **Đăng xuất** là biểu tượng ở chân thanh bên và **tự rút thẻ**: đăng nhập xong phải bấm **Kết nối thẻ** lại (thẻ giả lập vẫn giữ dữ liệu khi chương trình còn mở). **Mỗi lần mở chương trình, thẻ giả lập là thẻ trắng.** Màn sinh viên có 4 mục: Thông tin thẻ, Mã PIN, Ví & lịch sử, Bảo mật thẻ. Nên **tập trước** ít nhất một lần.

### Kịch bản A: PIN mặc định → chưa dùng được → đổi PIN → dùng được (4–5 phút)

| # | Bấm | Thấy gì / nói gì |
|---|---|---|
| 1 | Đăng nhập **admin / admin@123**, bấm **Kết nối thẻ** | thẻ trắng; nói "thẻ vừa cài applet, `state` = BLANK" |
| 2 | **Phát hành thẻ**; điền hồ sơ; "Cách cấp PIN ban đầu" = **Mặc định – bắt đổi PIN lần đầu**; nhập PUK 8 số và PIN quản trị thẻ `87654321`; **Phát hành** | hộp "Phát hành thành công" ghi **PIN ban đầu `111111`**, **PUK**, "Khóa khôi phục: có". Nói: "không cần sinh viên có mặt, đúng R3" |
| 3 | **Rút thẻ** rồi **Kết nối thẻ** lại | phiên PIN/admin **mất** (`deselect`); chứng minh thẻ "khóa lại" |
| 4 | (tùy chọn) đăng xuất, đăng nhập **thungan / thungan@123**, **Kết nối thẻ**, màn **Thu ngân**, nạp tiền với PIN `111111` | thông báo **"Thẻ chưa kích hoạt…"** (`6986`); theo code thì **lượt PIN không giảm** (vào **Mã PIN** xem vẫn 3 / 3). Tập trước để chắc. Nói: "cổng `6986` chặn cả nạp tiền" |
| 5 | Chế độ **Sinh viên**, **Kết nối thẻ**, **Thông tin thẻ** → **Đọc thẻ (nhập PIN)**, PIN `111111` | hiện hộp **Đổi PIN lần đầu**. Thử nhập `123456`, rồi `111111`, rồi PIN trùng ngày sinh của sinh viên (ddMMyy): thấy từng lý do bị từ chối. Đặt `482915` (gõ 2 lần) |
| 6 | | hộp "Đã kích hoạt thẻ", rồi hiện hồ sơ và ảnh. Nói: "chỉ bọc lại DEK, dữ liệu không mã lại" |
| 7 | Mở **Mã PIN** | banner "CHƯA ĐỔI PIN" **đã biến mất**; "PIN còn 3 / 3" |

### Kịch bản B: sai 3 lần → khóa → mở bằng PUK (3 phút)

| # | Bấm | Thấy gì |
|---|---|---|
| 1 | Chế độ **Sinh viên**, **Thông tin thẻ** → **Đọc thẻ (nhập PIN)**, nhập sai `000000` | hộp hỏi PIN ghi "còn 3 lần", rồi báo **"Sai mã, còn 2 lần thử"** (`63C2`) |
| 2 | Sai lần 2, lần 3 | `63C1`, rồi **"Mã đã bị khóa do nhập sai quá số lần"** (`6983`) |
| 3 | Nhập **đúng** PIN | **vẫn `6983`**. Nói: "bộ đếm ở EEPROM, đúng cũng không mở" |
| 4 | **Mã PIN**: thấy "0 / 3" | chấm đỏ; nói "khóa chỉ cho PIN, thẻ chưa LOCKED" |
| 5 | Thẻ **Quên PIN – mở khóa bằng PUK**: PUK, PIN mới (2 lần), **Mở khóa và đặt PIN mới** | hộp "Đã mở khóa"; "3 / 3"; đọc hồ sơ bằng PIN mới thấy **dữ liệu còn nguyên** |
| 6 | (ngoài kịch bản, nếu còn thời gian) gõ PUK sai 5 lần | `63C4` … `6983`, thẻ **LOCKED** (`6400`): đừng làm trong buổi báo cáo nếu không cần |

### Kịch bản C: quên cả PUK → admin escrow (3–4 phút)

| # | Bấm | Thấy gì |
|---|---|---|
| 1 | Chuẩn bị: thẻ đã kích hoạt như kịch bản A | |
| 2 | Đăng nhập **admin**; **Kết nối thẻ**; màn **Mã PIN** | có **thẻ thứ ba "Quản trị: cấp lại PIN (escrow)"** (sinh viên không thấy thẻ này) |
| 3 | **Cấp lại PIN bằng khóa khôi phục**, xác nhận, nhập PIN quản trị thẻ `87654321` | hộp **"Đã cấp lại PIN"** ghi PIN tạm (`111111` nếu `app.pin.initial=default`) |
| 4 | Đăng xuất, vào chế độ **Sinh viên**, **Kết nối thẻ**, đọc hồ sơ bằng PIN tạm | bị ép **đổi PIN lần đầu** lại; sau khi đổi, **họ tên và ảnh vẫn đúng** |
| 5 | Nói | "DEK không đổi, escrow là cửa hậu có kiểm soát, cần `escrow.key` và PIN quản trị thẻ" |

**Mẹo:** nếu hộp thoại che mất, dùng **Alt+Tab**. Nếu thẻ báo LOCKED bất ngờ, xem `CardNotice` (hộp thông báo tự bật khi cắm thẻ) và làm theo "Việc cần làm". Nếu quên PIN đang đặt, mở lại chương trình để có **thẻ trắng mới** (thẻ giả lập mất khi tắt).

---

## 15. Cô bắt sửa code ngay tại chỗ

| Cô bảo | Sửa ở đâu | Hậu quả / nhớ làm |
|---|---|---|
| **3 lần → 5 lần** | **Thẻ:** `StudentCard.java` dòng 74 `PIN_TRY_LIMIT = (byte) 5`. **Phần mềm** (chữ "3" cứng): `PinPage.java` dòng 37 `new Dots(3)`, dòng 47 chữ "Sai 3 lần", dòng 133 `" / 3"`; `Page.java` dòng 97 giá trị mặc định `3`; `DashboardPage.java` dòng 110 `" / 3 lần"`; `SecurityPage.java` dòng 66 chữ "sai 3 lần"; `CardNotice.java` dòng 102 "Nhập sai PIN 3 lần liên tiếp" | `63Cx` **tự đúng** (`0x63C0 \| còn`: `63C4`, `63C3`…) và thông báo "còn x lần" cũng tự đúng. Thẻ đã phát hành **giữ 3** vì `OwnerPIN` tạo lúc cài applet: phải cài lại / cấp lại thẻ. **Test cứng "3":** `FeatureTest` dòng 185–191 (dãy `63C2`, `63C1`, `6983` và `pinTries == 3` ở dòng 191, 299); `DeepTest` dòng 380, 445 (`{0x63C2, 0x63C1, 0x6983}`), 471, 488–495; `DeepTest2` dòng 426, 452, 579 (mô hình `tries = 3`) |
| **PUK 5 → 3 lần** | `PUK_TRY_LIMIT` dòng 75; `PinPage` dòng 38 `Dots(5)`, 134 `" / 5"` | test `DeepTest` dòng 411, 455 (`{0x63C4, …}`) và `DeepTest2` dòng 426 `pukTries = 5` |
| **Đổi độ dài PIN** (6 → 4 hoặc 8) | `host/app.properties`: `app.pin.length=8`; `app.pin.default` phải **đúng độ dài đó** | thẻ chấp nhận 4..16 (`SECRET_MIN`, `SECRET_MAX`, dòng 77–78) nên **không cần sửa applet**. Chỗ còn "6": ô nhập `Ui.password("6 chữ số", 10)` ở `IssueCardPage`; 20 PIN phổ biến trong `PinPolicy` là 6 số (chỉ lọc được PIN 6 số); `FeatureTest.pinPolicy` dùng PIN 6 số |
| **Đổi PIN mặc định** | `host/app.properties`: `app.pin.default=` | phải đúng `app.pin.length` chữ số và **không** trùng thứ `PinPolicy` cấm đặt (nó cấm PIN mới = PIN mặc định). Thẻ đã phát hành giữ PIN cũ |
| **Tắt "bắt đổi PIN lần đầu"** | Cách 1 (không sửa code): `app.pin.initial=own` (`INIT_CARD P1=00`, sinh viên tự đặt tại quầy). Cách 2 (sửa thẻ): dòng 677 `pinMustChange = mustChange == 1;` thành `= false;` | cách 2 làm hỏng mọi test kỳ vọng `6986` (`FeatureTest` mục "PIN mặc định…", `DeepTest`) và phải cài lại applet. Nói rõ với cô: tắt cổng thì PIN mặc định dùng được ngay, **ai biết `111111` dùng được thẻ** |
| **Cho phép đổi PIN lần đầu thành chính nó** | `changePin` dòng 511: bỏ điều kiện `pinMustChange && oldLen == newLen …` | bỏ rồi thì `FeatureTest` ("changePin(default, default) → `6A80`") sẽ SAI. Vô nghĩa về an toàn, chỉ nên để minh họa |
| **Thêm một luật PIN** (ví dụ cấm đối xứng `123321`) | `PinPolicy.problem` (trước `return null`): `if (pin.charAt(0) == pin.charAt(5) && pin.charAt(1) == pin.charAt(4) && pin.charAt(2) == pin.charAt(3)) return "PIN không được đối xứng";` | thông báo **tự hiện** ở `FirstPinDialog` và các màn đổi PIN. Thêm kiểm vào `FeatureTest.pinPolicy` (dòng 544). Nhớ: chỉ lọc ở phần mềm (F-12) |
| **Thêm PIN vào danh sách phổ biến** | tập `COMMON` trong `PinPolicy` | thêm chuỗi đúng 6 số, chạy `FeatureTest.pinPolicy` |
| **Đổi chữ trong hộp thoại** | `Page.withPin` ("Nhập mã PIN", "còn N lần thử"), `FirstPinDialog`, `CardClient.describe` | chỉ đụng chữ |
| **Escrow: PIN tạm luôn ngẫu nhiên** | `PinPage.escrowReset`: bỏ nhánh `mode == DEFAULT` | hiện `default` dùng `app.pin.default`, `random` và `own` ngẫu nhiên |

**Sau khi sửa luôn chạy lại:** `FeatureTest`, `DeepTest`, `DeepTest2` (xem mục 19), và build lại CAP (`applet\build-cap.cmd`) nếu sửa `StudentCard.java`.

---

## 16. Nếu cô hỏi…

| # | Câu hỏi | Trả lời ngắn |
|---|---|---|
| 1 | PIN mặc định là gì? Vì sao dùng? | Mọi thẻ phát hành cùng một PIN ban đầu (`111111`); dùng để phát **hàng loạt**, không cần sinh viên có mặt. Thẻ bắt đổi ở lần dùng đầu (R3) |
| 2 | Chưa đổi PIN thì dùng được gì? | Chỉ đổi PIN / mở khóa PUK / xác thực thẻ. Đọc hồ sơ, số dư, nạp, trả, điểm danh đều bị `6986`. Admin lúc phát hành vẫn ghi được dữ liệu |
| 3 | Vì sao admin ghi được dữ liệu khi chưa đổi PIN? | `requireSession` có ngoại lệ `admin.isValidated()`. Nếu không thì không ghi hồ sơ vào thẻ mới được. Nạp/trả/điểm danh **không** có ngoại lệ |
| 4 | Bắt đổi PIN lúc nào, ở đâu? | Lần đầu dùng một chức năng cần PIN: `Page.withPin` → `forceFirstPinChange` → hộp "Đổi PIN lần đầu". Thẻ cũng tự chặn bằng `6986` nên không né được |
| 5 | Đổi PIN lần đầu thành chính PIN cũ được không? | Không, thẻ trả `6A80` (và `PinPolicy` cấm trùng PIN mặc định) |
| 6 | PIN mặc định có rủi ro gì? | Ai biết `111111` cầm thẻ chưa kích hoạt không đọc/tiêu được gì, nhưng **đổi PIN được** (chiếm kích hoạt). Chủ thẻ lấy lại bằng PUK. Giảm nhẹ: phát tận tay, dùng `random` |
| 7 | Sai PIN mấy lần thì khóa? Dãy mã? | 3 lần: `63C2`, `63C1`, `6983`. PIN đúng sau đó vẫn `6983` |
| 8 | Bộ đếm sai lưu ở đâu, rút thẻ có reset không? | EEPROM, **không** reset. Cờ "đã xác thực" ở RAM, mất khi rút |
| 9 | Quên PIN thì làm gì? | Dùng PUK 8 số: `UNBLOCK_PIN` đặt PIN mới. Dữ liệu còn vì PUK mở hộp `dekByPuk` |
| 10 | PUK sai nhiều lần thì sao? | 5 lần sai thì **thẻ LOCKED** (`6400`). Admin `SET_LOCK 00` rồi cấp lại bằng PUK/escrow |
| 11 | Quên cả PIN lẫn PUK? | Admin dùng escrow: `RESET_PIN_ESCROW` với RK tính từ `escrow.key` + số thẻ + nonce. Cấp PIN tạm, buộc đổi lại |
| 12 | Vì sao thẻ kiểm RK trước khi giải mã? | Khóa sai vẫn giải mã ra DEK rác, ghi đè là mất dữ liệu. Kiểm trước, sai thì `6984` và chưa đụng gì |
| 13 | Cấp lại PIN rồi, dữ liệu cũ còn không? | Còn. DEK không đổi, chỉ bọc lại. Test: họ tên và ảnh giải mã đúng sau escrow |
| 14 | Ai được cấp lại PIN bằng escrow? | Chỉ **admin**, chỉ trên **máy tính** (`Platform.MOBILE` từ chối ADMIN), cần PIN quản trị thẻ |
| 15 | `PinPolicy` có những luật nào? Sao không ở thẻ? | 7 luật (độ dài, khác PIN hiện tại, khác PIN mặc định, không lặp, không dãy, không PIN phổ biến, không ngày sinh). Thẻ không biết ngày sinh và danh sách đổi thường; hệ quả: thẻ nhận cả PIN yếu (F-12) |
| 16 | PIN lưu ở đâu? | Không lưu. Thẻ chỉ giữ `H('P'‖DK)` trong `OwnerPIN` và `dekByPin` ([mục 4 của 03](../03-khoa-ma-hoa-kdf/README.md#4-cây-khóa-đầy-đủ)) |
| 17 | Rút thẻ ra cắm vào thì phải nhập PIN lại? | Có: `deselect()` xóa cờ PIN và khóa phiên. Mô phỏng jCardSim `reset()` không xóa (SIM-02), nhưng `deselect` đã test |
| 18 | Thẻ giả lập có chứng minh được "mất điện thì mất phiên" không? | Không (SIM-02). Phải thử trên JCIDE/thẻ thật |

---

## 17. Tự kiểm tra

1. **Vẽ máy trạng thái: ít nhất 5 trạng thái và lệnh chuyển.** *Đáp:* BLANK → (INIT_CARD P1=01) ACTIVE chưa đổi → (CHANGE_PIN) ACTIVE đã kích hoạt → (sai 3) PIN khóa → (UNBLOCK_PIN) đã kích hoạt / (RESET_PIN_ESCROW) chưa đổi; PUK sai 5 → LOCKED → (SET_LOCK 00) ACTIVE.
2. **Thẻ chưa đổi PIN: lệnh nào chạy, lệnh nào `6986`, và admin khác gì?** *Đáp:* chạy `GET_STATUS`, `VERIFY_PIN`, `CHANGE_PIN`, `UNBLOCK_PIN`, `AUTH_CARD`. `6986`: đọc/ghi, số dư, nhật ký, nạp, trả, điểm danh. Admin đã xác thực ghi/đọc được qua `requireSession`, nhưng nạp/trả/điểm danh vẫn `6986`.
3. **Sai PIN lần 3 thì SW là gì? Sau đó PIN đúng thì sao?** *Đáp:* `6983` ngay lần sai thứ 3; PIN đúng vẫn `6983` (kiểm `getTriesRemaining()` trước PBKDF2).
4. **Vì sao RK sai không làm mất dữ liệu?** *Đáp:* thẻ kiểm `H('E'‖RK) == escCheck` **trước** khi mở `dekByEsc`; sai thì `6984`, chưa ghi gì.
5. **Quên PIN và PUK mà thẻ LOCKED, các bước admin?** *Đáp:* `VERIFY_ADMIN` → `SET_LOCK 00` (mở thẻ, PUK về 5, PIN vẫn khóa) → `RESET_PIN_ESCROW` (PIN tạm, cờ bắt đổi) → giao PIN tạm, sinh viên đổi lại.
6. **Cho `PinPolicy`, PIN nào hợp lệ với sinh viên sinh 15/03/2004: `246810`, `150304`, `345678`, `696969`?** *Đáp:* chỉ `246810` hợp lệ (`150304` là ngày sinh, `345678` dãy liên tiếp, `696969` nằm trong danh sách phổ biến).

---

## 18. Bẫy khi demo / khi bị hỏi

| Bẫy | Cách tránh |
|---|---|
| Nói "chưa đổi PIN thì thẻ khóa hoàn toàn" | Chỉ **chức năng thường** bị `6986`. Đổi PIN, mở bằng PUK, xác thực thẻ vẫn chạy |
| Nói "admin qua được cổng 6986 hoàn toàn" | Admin qua `requireSession` (đọc/ghi), **không** qua `requireActivated` (nạp/trả/điểm danh) |
| Nói "sai PIN 3 lần thì lần 3 trả `63C0`" | Lần 3 trả **`6983`**. Dãy: `63C2`, `63C1`, `6983` |
| Nói "PUK sai thì chỉ khóa PUK" | PUK hết 5 lượt thì **cả thẻ LOCKED** (`6400`), chỉ admin mở |
| Nói "escrow mở khóa được thẻ LOCKED" | `RESET_PIN_ESCROW` trên thẻ LOCKED trả `6400`: phải `SET_LOCK 00` trước |
| Nói "RK nằm trong thẻ" | Không. Thẻ chỉ giữ `dekByEsc` và `escCheck` |
| Nói "PinPolicy nằm trong thẻ" | Ở phần mềm. Thẻ chỉ kiểm 4..16 và "mới ≠ cũ" ở lần đổi đầu (F-12) |
| Demo `6986` bằng chế độ Sinh viên rồi không thấy `6986` | Đúng: `withPin` chặn từ trước và hiện hộp đổi PIN. Muốn thấy `6986` thật dùng **Thu ngân** nạp tiền hoặc **Điểm danh** |
| Dùng sai tên nút | Các nút thật: **Kết nối thẻ**, **Rút thẻ**, **Phát hành thẻ**, **Mở khóa và đặt PIN mới**, **Cấp lại PIN bằng khóa khôi phục**, **Mở khóa thẻ đang cắm**, **Mở khóa trong CSDL**. Không có nút "Thẻ trắng mới" ở màn phát hành lẻ; thẻ giả lập trắng sẵn mỗi lần mở chương trình, màn **Cấp thẻ hàng loạt** thì tự đổi thẻ trắng giữa hai sinh viên (có hộp "Thay bằng thẻ trắng mới?") |
| Gõ sai PIN quản trị liên tục để thử | PIN quản trị chỉ có **5** lần; nhớ `87654321` |
| Tưởng `jCardSim reset()` xóa phiên | Không (SIM-02). Dùng **Rút thẻ** (đi qua `deselect`) |
| Chạy `run-deep-test*.cmd` khi người khác đang chạy | Hai file xóa thư mục `build\`; chạy tuần tự |

---

## 19. Bản đồ code và cách chạy test

| Việc | File (trong `code/`) | Hàm / hằng |
|---|---|---|
| Hằng PIN/PUK | `applet/src/sinhvien/StudentCard.java` | `PIN_TRY_LIMIT` 74, `PUK_TRY_LIMIT` 75, `ADMIN_TRY_LIMIT` 76, `SECRET_MIN/MAX` 77–78, `SW_PIN_MUST_CHANGE` 64, `SW_ESCROW_WRONG` 66, `STATE_*` 69–71, cờ `FLAG_*` 120–123 |
| Lệnh PIN | cùng file | `verifyPin` (477), `changePin` (495), `unblockPin` (521), `resetPinEscrow` (552), `rewrapDekWithNewPin` (581), `initCard` (603; `pinMustChange` dòng 677), `setLock` (732) |
| Cổng và kiểm PIN | cùng file | `requireState` (1124), `requireAdmin` (1130), `requireSession` (1136), `requireActivated` (1147), `checkSecret` (1043), `throwWrongSecret` (1057); `process` (345), `deselect` (336), `getStatus` (395) |
| Phát hành | `host/src/sinhvien/host/CardIssuer.java`, `ui/IssueCardPage.java`, `ui/BatchIssuePage.java` | `issue`, `randomCode`, `Options.full`; `updatePinMode`; dòng 551 (`own` → `random`) |
| Chính sách PIN | `host/src/sinhvien/host/PinPolicy.java`, `ui/Validators.java` | `problem`, `Mode`, `initialPin`, `COMMON`; `Validators.newPin` |
| Luồng đổi PIN lần đầu | `ui/Page.java`, `ui/FirstPinDialog.java`, `ui/CardSession.java` | `withPin` (86), `forceFirstPinChange` (116), `FirstPinDialog.ask`, `CardSession.verifyPin`, `changePin` (207), `mustChangePin` (223), `markPinLost` |
| Màn Mã PIN | `ui/PinPage.java` | `changePin`, `unblock`, `escrowReset` (199), `Dots` |
| Ghi sổ CSDL | `host/src/sinhvien/host/CardRepository.java` | `activeCard` (452), `markActivated` (461), `markDeactivated` (472) |
| Mã SW | `host/src/sinhvien/host/CardClient.java` | `describe` (343), `verifyPin`, `changePin`, `unblockPin`, `resetPinEscrow`, `setLocked` |
| Thông báo khi cắm thẻ | `host/src/sinhvien/host/CardCheck.java`, `ui/CardNotice.java` | `classify`, `PIN_BLOCKED`, `LOCKED_ON_CARD`, `todo` |
| Cấu hình | `host/app.properties` | `app.pin.initial`, `app.pin.default`, `app.pin.length`, `app.puk.length`, `app.escrow.keyFile`, `card.mode` |
| Test | `test/src/FeatureTest.java` (`kdfAndPinLock` 170, `defaultPinFlow` 197, `escrowFlow` 264, `pinPolicy` 544); `DeepTest.java` (`secPin` 429); `DeepTest2.java` (`secReset` 92, `secWeakSecrets` 197, `secModel` 603) | |

**Kết quả chạy lại 18/12/2026** (bằng bản biên dịch riêng, không dùng `.cmd`): `FeatureTest` **126/126**; `DeepTest` **170 đúng / 0 sai / 11 điểm yếu**; `DeepTest2` **32 đúng / 0 sai / 5 điểm yếu** (SIM-02, F-11, F-12, F-13, F-14). Lưu ý: `run-feature-test.cmd` chỉ biên dịch `FeatureTest.java` nên **báo lỗi biên dịch** (`FeatureTest` gọi `SimTest`): thêm `test\src\SimTest.java` vào lệnh `javac` ([xem 05, mục 17](../05-phat-hanh-xac-thuc/README.md)). `run-deep-test.cmd` và `run-deep-test2.cmd` **xóa `build\`** trước khi chạy.

Tiếp theo: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md) (DEK, KEK, PBKDF2, escrow) · [../05-phat-hanh-xac-thuc/README.md](../05-phat-hanh-xac-thuc/README.md) (11 bước phát hành). Hình nền tảng: [../../kien-thuc/hinh/h03-vong-doi-the.svg](../../kien-thuc/hinh/h03-vong-doi-the.svg), [../../kien-thuc/hinh/h02-duong-di-apdu.svg](../../kien-thuc/hinh/h02-duong-di-apdu.svg). Thiết kế: [../../03-thiet-ke.md](../../03-thiet-ke.md).
