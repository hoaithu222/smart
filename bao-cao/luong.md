# Luồng chi tiết: từ nút bấm tới dòng mã trong thẻ

> Soạn 02/12/2026 từ mã hiện tại. Mục tiêu: ai trong nhóm cũng kể lại được **một lệnh đi đâu, qua lớp nào, thẻ làm gì, trả gì**. Số dòng trỏ vào [StudentCard.java](../code/applet/src/sinhvien/StudentCard.java); lớp phần mềm ở [code/host/src/sinhvien/](../code/host/src/sinhvien/).

## 1. Đường đi của một APDU

```text
[Nút trên màn hình, vd "Đổi PIN"]                          sinhvien.ui.PinPage
   │ Validators kiểm dữ liệu ở biên (PIN đúng 6 số…)
   ▼
Task.run(…)  ── SwingWorker: chạy ngoài luồng giao diện, lỗi → hộp thoại tiếng Việt
   ▼
CardClient.changePin(cũ, mới)                               mỗi lệnh APDU = 1 hàm
   │ ghép: CLA B0, INS 22, data = LV(cũ) LV(mới)
   ▼
LoggingChannel  ── in ">> B0 22 00 00 0E ** (đã che 14 byte có PIN)" vào khung Nhật ký APDU
   ▼
PcscChannel (card.mode=pcsc)  hoặc  SimCardChannel (card.mode=jcardsim, chạy StudentCard trong phần mềm)
   ▼
javax.smartcardio → dịch vụ Windows "Smart Card" (SCardSvr) → đầu đọc ảo "JAVACOS Virtual Contact Reader 0", T=0
   ▼
JCIDE: máy ảo Java Card (JCVM) + JCRE
   │ JCRE nhận APDU, thấy applet StudentCard đang được chọn, gọi process(apdu)
   ▼
StudentCard.process  (dòng 259)
   │ 1. selectingApplet()? → thẻ LOCKED thì 64 00
   │ 2. CLA ≠ B0 → 6E 00
   │ 3. thẻ LOCKED và INS không thuộc {10, 20, 24, 33} → 64 00
   │ 4. switch(INS) → changePin(apdu)  (dòng 387)
   ▼
Thẻ trả: [dữ liệu] SW1 SW2  ── đi ngược lại các lớp ──▶ CardClient: SW ≠ 9000 → CardSwException(describe(SW))
   ▼
Task: thành công → callback cập nhật giao diện; lỗi → Dialogs.error("Sai mã, còn 2 lần thử")
   ▼
CardSession.refreshQuietly() → GET_STATUS + AUTH_CARD → chip trạng thái thẻ trên header cập nhật
```

Ở T=0, lệnh có cả dữ liệu gửi và nhận (`CommandAPDU` có Ne = 256) được thư viện `javax.smartcardio` tự xử lý bằng GET RESPONSE (`61 xx`); mã của nhóm không phải viết.

## 2. Bộ nhớ trên thẻ: cái gì nằm ở đâu

| Vùng | Trường | Sống tới khi | Ghi chú |
|---|---|---|---|
| EEPROM (bền) | `state`, `cardId`, `salt`, `pin`/`puk`/`admin` (`OwnerPIN`, giá trị băm), `adminPukHash`, `dekByPin`, `dekByPuk`, `rsaPair`, `infoData`/`contactData`/`photoData` (bản mã), `objLen`, `objIv`, `balance`, `txCounter`, `log`, `logHead`, `logCount` | Gỡ applet | Cấp phát hết trong hàm tạo |
| RAM `CLEAR_ON_RESET` | `tmp` 240 byte (đầu vào băm, KEK, IV, dữ liệu cần ký) | Reset thẻ | Applet tự ghi 0 sau thao tác nhạy cảm |
| RAM khóa tạm `TRANSIENT_DESELECT` | `dek`, `kek` | Bỏ chọn applet / reset | Thẻ không hỗ trợ: khóa bền + `clearKey()` trong `deselect()` |
| RAM do JCRE giữ | cờ "đã xác thực" của 3 `OwnerPIN` | Reset; applet tự `reset()` trong `deselect()` | |

## 3. Máy trạng thái và điều kiện từng lệnh

```text
BLANK ──INIT_CARD (cần QT)──▶ ACTIVE ◀──SET_LOCK 00 / 01 (cần QT)──▶ LOCKED
                                 │                                      ▲
                                 └──── PUK sai lần thứ 5 ───────────────┘
```

| INS | Lệnh | Trạng thái | Cần QT | Cần phiên PIN | PIN trong dữ liệu | Ghi EEPROM | Giao dịch |
|---|---|---|---|---|---|---|---|
| `10` | GET_STATUS | mọi | | | | | |
| `20` | VERIFY_ADMIN | mọi | | | PIN QT | bộ đếm | |
| `24` | UNBLOCK_ADMIN | mọi | | | PUK QT + PIN QT mới | băm PIN QT | có |
| `21` | VERIFY_PIN | ACTIVE | | | PIN | bộ đếm | |
| `22` | CHANGE_PIN | ACTIVE | | | PIN cũ + mới | `dekByPin`, băm PIN | có |
| `23` | UNBLOCK_PIN | ACTIVE | | | PUK + PIN mới | `dekByPin`, băm PIN, (state) | có |
| `30` | INIT_CARD | BLANK | ✔ | | PIN + PUK | gần hết | không (state ghi cuối) |
| `31` | GET_PUBKEY | ACTIVE | | | | | |
| `32` | AUTH_CARD | ACTIVE | | | | | |
| `33` | SET_LOCK | đã phát hành | ✔ | | | `state`, bộ đếm PUK | |
| `40` | WRITE_OBJ | ACTIVE | ✔ với INFO, PHOTO | ✔ | | ô dữ liệu, `objLen`, `objIv` | không (arrayCopy nguyên tử) |
| `41` | READ_OBJ | ACTIVE | | ✔ | | | |
| `50` | GET_BALANCE | ACTIVE | | ✔ | | | |
| `51`/`52` | TOPUP / PAY | ACTIVE | | | PIN | số dư, bộ đếm, nhật ký | có |
| `53` | GET_LOG | ACTIVE | | ✔ | | | |
| `60` | CHECK_IN | ACTIVE | | | | bộ đếm, nhật ký | có |

"Phiên PIN" = cờ `pin.isValidated()` **và** `dek.isInitialized()` (`requireSession`, [856](../code/applet/src/sinhvien/StudentCard.java#L856)).

## 4. Từng luồng

### 4.1 Khởi động phần mềm và đăng nhập

```text
App.main → AppConfig đọc app.properties (+ app.local.properties nếu có)
        → Theme/FlatLaf → DatabaseBootstrap (nối DB; chưa có → CREATE DATABASE; chạy schema; tắt AUTO_CLOSE)
        → CardSession (chọn PcscChannel hoặc SimCardChannel theo card.mode)
        → LoginDialog: repo.login(tên, mật khẩu) so SHA-256(salt + mật khẩu)
        → MainView: thanh bên theo vai trò (ADMIN 10 màn, THU_NGAN 3, GIANG_VIEN 2, sinh viên 4)
```

### 4.2 Cắm thẻ (nút "Kết nối thẻ")

| # | Phần mềm | APDU | Thẻ | Kết quả |
|---|---|---|---|---|
| 1 | `PcscChannel.connect`: tìm đầu đọc có tên chứa `card.reader` và có thẻ | — | — | không có đầu đọc → "JCIDE đã bật PC/SC chưa?" |
| 2 | SELECT applet | `00 A4 04 00 07 4B…01 01` | `select()` mặc định; `process` thấy `selectingApplet()`, LOCKED thì ném `64 00` | `90 00` / `64 00` / `6A 82` (AID sai) |
| 3 | `refresh` → `GET_STATUS` | `B0 10 00 00 00` | trả 11 byte + mã SV | state, lượt PIN/PUK, cờ, độ dài 3 ô, mã SV |
| 4 | state = 01: tra CSDL `the` lấy trạng thái + khóa công khai ACTIVE của mã SV | — | — | không có khóa → không xác thực |
| 5 | `AUTH_CARD` với challenge 16 byte | `B0 32 00 00 10 …` | ký `'A'‖Lid‖mã SV‖challenge` | 128 byte chữ ký |
| 6 | `SHA1withRSA.verify` bằng khóa CSDL | — | — | chip: vàng "Thẻ trắng", xanh "Thẻ thật", đỏ "Thẻ bị khóa" / "Đã báo mất" / "Không xác thực được" |

Mọi màn cần thẻ thật gọi `requireGenuine()`; thẻ trắng, khóa, báo mất, sai chữ ký đều bị chặn trước khi gửi lệnh nghiệp vụ.

### 4.3 Phát hành thẻ (màn Phát hành thẻ, vai trò ADMIN)

| Bước tick | Phần mềm | APDU | Bên trong thẻ |
|---|---|---|---|
| — | Kiểm form: mã SV, họ tên, ngày, PIN 6 số, PUK 8 số, PIN QT; TLV vừa 480 / 240 byte | — | — |
| 0 | `status()`: phải BLANK | `B0 10` | |
| 1 | `verifyAdmin` | `B0 20 … PIN QT` | `checkSecret(admin)` |
| 2 | `initCard` + `publicKeyParts` | `B0 30 …`, `B0 31` ×2 | mục 4.4 |
| 3 | CSDL: `upsertStudent` (hồ sơ + ảnh), `saveIssuedCard` (khóa; thẻ cũ → REVOKED) | — | |
| 4 | `verifyPin(PIN ban đầu)` | `B0 21` | mở DEK |
| 5 | `writeObject` INFO, CONTACT, (PHOTO) | `B0 40 01 …`, `B0 40 02 …`, `B0 40 03 00..1F` | mã AES từng khối |
| 6 | `session.refresh()` | `B0 10`, `B0 32` | phải xác thực được |
| 7 | Hộp thoại: PUK (đưa sinh viên giữ) + modulus | — | |

### 4.4 Bên trong `INIT_CARD` ([447–493](../code/applet/src/sinhvien/StudentCard.java#L447))

```text
requireState(BLANK) → requireAdmin()
tách LV: mã SV (1–16), PIN (4–16), PUK (4–16)
cardId ← mã SV
DEK ← RandomData 16 byte ; dek.setKey
KEK(PIN) → dekByPin = AES-ECB(KEK, DEK) ; KEK(PUK) → dekByPuk
pin.update(SHA-256('P'‖salt‖PIN)) ; puk.update(SHA-256('P'‖salt‖PUK))
rsaPair.genKeyPair()
balance = txCounter = logHead = logCount = 0 ; objLen[1..3] = 0
dek.clearKey() ; xóa tmp
state = ACTIVE            ← sau cùng
```

### 4.5 Nhập PIN (hộp thoại trước mọi thao tác cần PIN)

```text
Page.withPin(next)
  requireGenuine()                         thẻ phải thật (mục 4.2)
  đã nhập PIN trong phiên? → chạy next
  hỏi PIN ("còn x lần thử" lấy từ GET_STATUS)
  CardSession.verifyPin → B0 21 <PIN>
     thẻ: checkSecret → OwnerPIN.check (giảm bộ đếm trước) → đúng: loadKek + unwrapDek
     90 00 → pinVerified = true → refresh → next
     63 Cx → "Sai mã, còn x lần thử" ; 69 83 → "Mã đã bị khóa…"
```

### 4.6 Đọc thông tin (màn Thông tin thẻ → Đọc thẻ)

```text
withPin → GET_STATUS (lấy infoLen, contactLen, photoLen)
        → READ_OBJ 01 khối 0..n ; READ_OBJ 02 ; READ_OBJ 03 khối 0..31 (nếu có ảnh)
           thẻ: requireSession → IV_k → AES-CBC giải → trả bản rõ (còn đệm)
        → CardCrypto.unpad (bỏ 80 00…) → ProfileTlv.decode → điền ô, hiện ảnh
```

### 4.7 Sửa thông tin

| Ai | Ô | Phần mềm | Thẻ |
|---|---|---|---|
| Sinh viên | CONTACT (quê quán, SĐT, email) | `withPin` → `writeObject(02)` → CSDL `updateContact` | phiên PIN đủ |
| Quản trị | INFO, PHOTO | `withPin` + hỏi PIN QT → `verifyAdmin` → `writeObject(01/03)` → CSDL `upsertStudent` | phiên PIN **và** QT |

Khối 0 của mỗi lần ghi sinh IV gốc mới và đặt lại độ dài; khối sau phải nối tiếp (`6B 00` nếu lệch).

### 4.8 Đổi PIN ([387–404](../code/applet/src/sinhvien/StudentCard.java#L387))

```text
Phần mềm: requireGenuine, PIN mới 6 số, nhập lại khớp → B0 22 00 00 0E 06 <cũ> 06 <mới>
Thẻ:  requireState(ACTIVE)
      tách LV cũ, mới (4–16 ký tự)
      checkSecret(pin, cũ)              sai → 63 Cx / 69 83
      KEK(cũ) → DEK
      KEK(mới) → bọc DEK → tmp ; SHA-256('P'‖salt‖mới) → tmp
      ┌ beginTransaction
      │ dekByPin ← bản bọc mới ; pin.update(băm mới)
      └ commitTransaction
      xóa tmp ; checkSecret(pin, mới)   phiên tiếp tục bằng PIN mới
```

### 4.9 Quên PIN ([409–429](../code/applet/src/sinhvien/StudentCard.java#L409))

```text
B0 23 00 00 Lc 08 <PUK> 06 <PIN mới>
Thẻ:  checkSecret(puk) sai → nếu PUK còn 0 lượt: state = LOCKED ; trả 63 Cx / 69 83
      đúng → KEK(PUK) → giải dekByPuk → DEK → bọc bằng KEK(PIN mới) + băm PIN mới (1 giao dịch)
      puk.reset() ; dek.clearKey()      phải VERIFY_PIN bằng PIN mới mới đọc được
Phần mềm: markPinLost → chip bỏ "Đã nhập PIN"
```

### 4.10 Nạp tiền / thanh toán (màn Thu ngân)

```text
Phần mềm: requireGenuine → số tiền, dịch vụ, PIN sinh viên
          B0 51|52 00 00 15 06 <PIN> <tiền 2> <thời gian 4> <nonce 8>
Thẻ:      checkSecret(pin) → kiểm số tiền / trần / số dư  (mọi lỗi trước giao dịch)
          beginTransaction: số dư, bộ đếm+1, nhật ký → commit
          ký [loại][Lid][mã SV][tiền][số dư][bộ đếm][thời gian][nonce] → [số dư][bộ đếm][chữ ký]
Phần mềm: recordReceipt: khóa ACTIVE? loại ∈ {1,2,3}? chữ ký đúng? bộ đếm > bo_dem_cuoi?
          → INSERT giao_dich + UPDATE the.bo_dem_cuoi (1 giao dịch CSDL) → in biên nhận
```

### 4.11 Điểm danh (màn Điểm danh)

```text
B0 60 00 00 0E <mã phòng 2> <thời gian 4> <nonce 8>      không PIN
Thẻ: giao dịch {bộ đếm+1, nhật ký loại 03 giá trị = mã phòng} → ký
Phần mềm: recordReceipt(…, tên phòng) → hiện ảnh + tên từ CSDL, "Đã điểm danh · chữ ký hợp lệ"
```

### 4.12 Khóa / mở khóa thẻ (màn Sinh viên & thẻ)

```text
Báo mất (thẻ không có mặt): CSDL the.trang_thai = LOCKED + lý do → mọi máy chặn (chip "Đã báo mất")
Khóa thẻ đang cắm: hỏi PIN QT → B0 20 → B0 33 01 00 → state = LOCKED → SELECT lần sau trả 64 00
Mở khóa:           B0 20 → B0 33 00 00 → puk.resetAndUnblock(), state = ACTIVE (dữ liệu nguyên vẹn)
```

### 4.13 Đối soát (màn Ví & lịch sử)

```text
withPin → B0 50 (số dư, bộ đếm, số bản ghi) → B0 53 (≤ 10 bản ghi, mới nhất trước)
        → CSDL history + lastCounter(mã SV)
        bộ đếm thẻ = bo_dem_cuoi → "Khớp CSDL" ; lớn hơn → "Thẻ có N giao dịch chưa ghi sổ"
```

## 5. Status word và thông báo trên giao diện

| SW | Nghĩa | Thông báo (`CardClient.describe`) | Ném ở |
|---|---|---|---|
| `90 00` | Thành công | — | |
| `63 Cx` | Sai mã, còn x lần | "Sai mã, còn x lần thử" | `throwWrongSecret` |
| `63 00` | Sai PUK quản trị | "Sai PUK quản trị" | `unblockAdmin` |
| `69 83` | Đã khóa do sai quá số lần | "Mã đã bị khóa do nhập sai quá số lần" | `checkSecret`, `throwWrongSecret` |
| `69 82` | Chưa xác thực | "Chưa xác thực (cần nhập PIN / PIN quản trị)" | `requireAdmin`, `requireSession` |
| `69 85` | Sai trạng thái | "Trạng thái thẻ không cho phép thao tác này" | `requireState`, `setLock`, `unblockAdmin` |
| `64 00` | Thẻ bị khóa | "Thẻ đã bị khóa" | `process` |
| `6A 83` / `6A 84` / `6A 85` | Số tiền sai / vượt trần / không đủ | | `transfer` |
| `6A 80` | Dữ liệu sai định dạng | | `lvValue`, `initCard`, hàm tạo |
| `67 00` | Sai độ dài / vượt dung lượng | | `checkLen`, `writeObj`, `transfer`, `checkIn` |
| `6B 00` | Khối không nối tiếp / hết dữ liệu | | `writeObj`, `readObj` |
| `6A 86` | P1/P2 sai (ô không tồn tại, P1 của SET_LOCK) | | `storage`, `setLock` |
| `6D 00` / `6E 00` | Sai INS / CLA | | `process` |
| `6F 00` | Ngoại lệ không bắt | | F-07: `READ_OBJ` với P2 ≥ 137 |
