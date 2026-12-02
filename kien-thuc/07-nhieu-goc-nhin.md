# 07 · Mỗi ý, nhiều góc nhìn

> Mười ý cốt lõi của đề tài, mỗi ý được nhìn từ **7 góc**. Mục đích: khi cô hỏi một câu "lạ", bạn xoay được sang góc khác để trả lời, thay vì chỉ thuộc một định nghĩa.
>
> | Góc | Hỏi |
> |---|---|
> | 👤 Sinh viên (người dùng) | Tôi thấy gì, phải làm gì, phiền gì? |
> | 🕵️ Kẻ tấn công | Tôi phá được không, bằng cách nào, chặn ở đâu? |
> | 💻 Lập trình viên | Cài thế nào, dễ sai ở đâu, dòng mã nào? |
> | 🏫 Nhà trường (vận hành) | Tốn gì, quy trình gì, sự cố thì xử lý sao? |
> | 📐 Lý thuyết | Khái niệm học thuật nào đứng sau? |
> | 🔁 Cách làm khác | Còn cách nào, đánh đổi gì? |
> | ❌ Nếu bỏ đi | Chuyện gì xảy ra? |

## 1. PIN và giới hạn số lần nhập sai

| Góc | Phân tích |
|---|---|
| 👤 | Nhập 6 số mỗi lần xem thông tin / thanh toán. Sai thấy "còn x lần". Sai 3 lần bị khóa, dùng PUK (in lúc nhận thẻ) để đặt PIN mới, dữ liệu không mất. |
| 🕵️ | Dò qua đầu đọc: chỉ 3 lần trong 10⁶ khả năng (xác suất trúng 3 / 10⁶). Rút thẻ để né lần đếm: không được, bộ đếm giảm **trước** khi so và nằm EEPROM. Dò offline: phải có bản sao EEPROM (thẻ thật rất khó; giả lập thì dễ, F-11). |
| 💻 | `OwnerPIN(3, 32)` giữ **băm** chứ không giữ PIN; `checkSecret` kiểm "còn lượt?" trước khi băm; `throwWrongSecret` trả `63 Cx`. Dễ sai: tự viết bộ đếm bằng biến thường trong RAM; tăng bộ đếm sau khi so; đặt bộ đếm trong giao dịch (bị hoàn tác). |
| 🏫 | Cần quy trình giao PUK an toàn (in, ký nhận); quầy hỗ trợ khi sinh viên khóa cả PUK (thẻ LOCKED → quản trị `SET_LOCK 00`). |
| 📐 | Xác thực "điều bạn biết" (knowledge factor); giới hạn tốc độ thử (rate limiting) biến vét cạn online thành vô dụng. |
| 🔁 | Vân tay trên thẻ (thẻ có cảm biến, đắt); PIN nhập trên đầu đọc có bàn phím (máy tính không thấy PIN); PIN dài hơn / có chữ (an toàn hơn khi bị dò offline, khó nhớ hơn). |
| ❌ | Ai nhặt được thẻ là đọc thông tin và tiêu tiền; không còn "điều bạn biết", thẻ chỉ còn "vật bạn có". |

## 2. Lưu PIN dạng băm, không lưu PIN, không mã hóa PIN

| Góc | Phân tích |
|---|---|
| 👤 | Không thấy khác biệt; chỉ biết "không ai, kể cả nhà trường, biết PIN của tôi". |
| 🕵️ | Đọc được EEPROM thì thấy 32 byte băm + salt, phải dò từng PIN (nhanh nếu PIN ngắn). Mã hóa PIN thì khóa nằm cạnh trên thẻ → đọc được cả hai là xong, nên băm vẫn hơn. |
| 💻 | `hashSecret('P', …)` = SHA-256('P' ‖ salt ‖ PIN); salt 16 byte riêng từng thẻ; miền `'P'` khác `'K'` (sinh khóa). Dễ sai: quên salt; dùng chung một giá trị cho kiểm PIN và sinh khóa. |
| 🏫 | Quên PIN thì không ai "tra" được, chỉ có PUK đặt lại. |
| 📐 | Hàm một chiều; tách miền (domain separation); salt chống bảng tính sẵn; KDF chậm (PBKDF2) để tăng chi phí dò. |
| 🔁 | Băm lặp nhiều vòng (an toàn hơn, thẻ chậm); lưu PIN rõ (tệ nhất); mã hóa PIN bằng khóa phần cứng của chip (thẻ thương mại có, Java Card 2.2.2 không cung cấp). |
| ❌ | Đọc EEPROM là thấy PIN; mất tiêu chí "mã hóa mã PIN" (0,5 điểm). |

## 3. AES với khóa sinh từ PIN (DEK + KEK)

| Góc | Phân tích |
|---|---|
| 👤 | Đổi PIN tức thì, dữ liệu không mất; quên PIN dùng PUK vẫn còn dữ liệu. |
| 🕵️ | Nhặt thẻ, không PIN: không mở được DEK → không đọc được họ tên, ảnh. Có PIN: đọc được (đúng thiết kế). Đọc EEPROM + dò PIN: được (F-11). Sửa bản mã trên EEPROM: lật được bit vì CBC không MAC (F-13). |
| 💻 | KEK = 16 byte đầu SHA-256('K' ‖ salt ‖ PIN); `dekByPin = AES-ECB(KEK, DEK)`; dữ liệu AES-CBC, IV gốc ngẫu nhiên XOR số khối; đệm ở máy tính (`80 00…`). Dễ sai: mã thẳng bằng KEK; IV cố định; đệm bằng 0 rồi "xóa số 0" làm mất dữ liệu; để DEK bền. |
| 🏫 | Mất thẻ chỉ mất thẻ, không lộ hồ sơ. Hồ sơ gốc vẫn ở CSDL để cấp lại. |
| 📐 | Phân cấp khóa (key hierarchy), bọc khóa (key wrapping), KDF; bí mật khi lưu (data at rest). |
| 🔁 | Mã thẳng bằng KEK (đổi PIN phải mã lại hết); không mã (dễ nhất, không đạt yêu cầu); mã ở máy tính rồi ghi bản mã xuống (khóa phải ở máy tính); AES-GCM (có chống sửa, cần Java Card 3.x). |
| ❌ | Mất tiêu chí "mã hóa được thông tin" (1 điểm); nhặt được thẻ là đọc hết. |

## 4. Chữ ký biên nhận (nạp, trả, điểm danh)

| Góc | Phân tích |
|---|---|
| 👤 | Biên nhận hiện "Chữ ký RSA hợp lệ · đã ghi sổ". Không phải làm gì thêm. |
| 🕵️ | Sửa số tiền → chữ ký sai. Gửi lại biên nhận cũ → `REPLAY`. Ghép chữ ký xác thực làm biên nhận → `BAD_TYPE`. Có khóa bí mật thật (lộ khóa) → làm được thẻ nhân bản tiêu "tiền ảo" (nguy nhất). |
| 💻 | Thẻ ký **sau** `commitTransaction`; thông điệp có loại, mã SV, tiền, số dư, bộ đếm, thời gian, nonce. Phần mềm kiểm: khóa ACTIVE → loại → chữ ký → bộ đếm → ghi trong một giao dịch CSDL. |
| 🏫 | Sổ sách CSDL có bằng chứng không chối được; đối soát với nhật ký thẻ; tranh chấp thì đưa biên nhận ra kiểm. |
| 📐 | Chữ ký số: toàn vẹn, nguồn gốc, chống chối bỏ; tách miền; chống phát lại bằng bộ đếm đơn điệu. |
| 🔁 | MAC đối xứng như thẻ ngân hàng (nhanh, nhưng ngân hàng cũng tạo được → không chống chối bỏ); không ký, chỉ ghi log (thẻ và CSDL có thể lệch mà không biết ai đúng). |
| ❌ | Mất tiêu chí "xác thực được theo chức năng"; CSDL nhận dữ liệu tùy tiện; sinh viên chối được giao dịch. |

## 5. Xác thực thẻ bằng thử thách – phản hồi

| Góc | Phân tích |
|---|---|
| 👤 | Cắm thẻ thấy chip xanh "Thẻ thật". Không phải nhập gì. |
| 🕵️ | Chép mã SV sang thẻ khác: vô dụng. Phát lại chữ ký cũ: vô dụng (challenge mới). Sửa CSDL thay khóa: **qua được** (đã chạy). Chuyển tiếp tới thẻ thật ở xa: qua được (không chặn). |
| 💻 | Challenge 16 byte `SecureRandom`; thẻ ký `'A' ‖ Lid ‖ mã SV ‖ challenge`; khóa kiểm lấy từ CSDL. Dễ sai: lấy khóa từ thẻ đang cắm; challenge cố định / đoán được; quên mã SV trong thông điệp. |
| 🏫 | Phải bảo vệ CSDL (gốc tin cậy): phân quyền, không dùng `sa`, nhật ký thay đổi. Thu hồi bằng `LOCKED`/`REVOKED`. |
| 📐 | Xác thực thực thể, chứng minh sở hữu khóa (proof of possession); tính mới; gốc tin cậy; so sánh FIDO2. |
| 🔁 | So UID/mã SV (rất yếu); thử thách – phản hồi đối xứng như SIM (CSDL giữ khóa bí mật → lộ CSDL là lộ hết); chứng thư số như thẻ ngân hàng (không cần tin CSDL, cần CA). |
| ❌ | Ai làm thẻ có cùng mã SV cũng vào được hệ thống; điểm danh hộ dễ dàng. |

## 6. Giao dịch nguyên tử (TH3)

| Góc | Phân tích |
|---|---|
| 👤 | Rút thẻ vội giữa lúc trả tiền không bị "mất tiền oan"; hoặc đã trả hẳn, hoặc chưa trả. |
| 🕵️ | Cố rút thẻ đúng lúc để được trừ tiền mà không có nhật ký / bộ đếm: không được. Lợi dụng hủy giao dịch để thử PIN: không được (bộ đếm `OwnerPIN` không bị hoàn tác). |
| 💻 | `beginTransaction` → số dư, bộ đếm, nhật ký → `commitTransaction`; mọi kiểm tra trước đó. Dễ sai: dùng `arrayCopyNonAtomic` để ghi nhật ký bền; ném lỗi giữa giao dịch; giao dịch quá dài (tràn bộ đệm giao dịch). |
| 🏫 | Sổ sách nhất quán; trường hợp duy nhất lệch là "thẻ đã trừ, máy chưa nhận biên nhận", phát hiện được ở màn Ví. |
| 📐 | Tính nguyên tử (atomicity) trong ACID; ghi nhật ký hoàn tác (undo log) trong EEPROM. |
| 🔁 | Thứ tự ghi + cờ xác nhận ghi cuối (đề tài dùng cho `INIT_CARD`, `WRITE_OBJ`); ghi đôi (hai bản, cờ chọn bản đúng). |
| ❌ | Rút thẻ có thể làm số dư đổi mà không có nhật ký, bộ đếm lệch → biên nhận và sổ sách không khớp. |

## 7. Đối tượng bền và tạm (TH2)

| Góc | Phân tích |
|---|---|
| 👤 | Rút thẻ ra là "đăng xuất" tự động; số dư, thông tin vẫn còn. |
| 🕵️ | Cờ "đã nhập PIN" nằm RAM → rút thẻ cắm lại phải nhập lại. Nếu để bền: cắm lại vẫn "đã nhập PIN" → ai cầm thẻ cũng đọc được. |
| 💻 | Bền: `state`, bộ đếm, bản mã, số dư; `CLEAR_ON_RESET`: `tmp` (dùng lúc cài); khóa tạm `TRANSIENT_DESELECT`: `dek`, `kek`. Dễ sai: `makeTransient…` trong `process` (rò RAM); để `objLen` tạm; dùng mảng `DESELECT` lúc cài. |
| 🏫 | Không ảnh hưởng vận hành; ảnh hưởng tuổi thọ thẻ (ghi EEPROM nhiều làm mòn). |
| 📐 | Phân loại bộ nhớ theo vòng đời dữ liệu; nguyên tắc "bí mật sống ngắn nhất có thể". |
| 🔁 | Để hết bền rồi tự xóa trong `deselect()` (không chạy khi rút thẻ đột ngột → kém); để hết RAM (mất dữ liệu). |
| ❌ | Chọn sai loại → hoặc mất số dư, hoặc phiên không bao giờ kết thúc. |

## 8. `install`, tham số cài đặt, AID (TH4)

| Góc | Phân tích |
|---|---|
| 👤 | Không thấy; chỉ người quản lý thẻ làm. |
| 🕵️ | Nếu PIN quản trị viết cứng trong mã: ai có mã nguồn / thẻ mẫu đều biết → khởi tạo, sửa học vụ, khóa thẻ tùy ý. Đề tài bắt buộc nạp qua tham số (F-01). Khóa PIN quản trị bằng cách thử sai 5 lần: có PUK quản trị để mở (F-02). |
| 💻 | Kiểm tham số **trước** khi cấp phát; tạo hết đối tượng; `register` **cuối**; đọc `Lc` rồi nhảy qua (đừng giả định 0); không `static` cho dữ liệu thể hiện. |
| 🏫 | Mỗi trường cài với PIN quản trị riêng; giữ PUK quản trị ngoài CSDL; muốn đổi AID/cấu hình phải cài lại (mất dữ liệu). |
| 📐 | Cá nhân hóa (personalization); vòng đời applet; AID = RID + PIX. |
| 🔁 | Phát hành PIN quản trị bằng lệnh APDU sau khi cài (cần kênh an toàn); dùng Security Domain của GlobalPlatform (thẻ thật). |
| ❌ | Thiếu bộ nhớ giữa lúc chạy; applet cài dở; PIN quản trị chung cho mọi thẻ. |

## 9. Một applet, không chia sẻ qua tường lửa (TH5)

| Góc | Phân tích |
|---|---|
| 👤 | Một thẻ, một PIN cho mọi chức năng. |
| 🕵️ | Không có cửa `Shareable` nào để applet lạ gọi vào. Nếu mở cửa: phải kiểm AID mỗi phương thức, chống ép kiểu, `externalAccess`. |
| 💻 | Đơn giản: PIN, DEK, ví cùng bối cảnh. Nếu tách: chọn applet khác = bỏ chọn applet chính → mất phiên PIN; khóa `TRANSIENT_DESELECT` không dùng được qua `Shareable`. |
| 🏫 | Thêm dịch vụ (thư viện, ký túc xá) sau này phải cài applet mới + thiết kế giao diện chia sẻ. |
| 📐 | Bối cảnh theo package, tường lửa, SIO, nguyên tắc tối thiểu quyền. |
| 🔁 | Nhiều applet + SIO (linh hoạt, phức tạp); một applet + nhiều "phân hệ" trong cùng mã (đề tài). |
| ❌ | (Nếu bỏ tường lửa) applet của đơn vị khác đọc được PIN, số dư. |

## 10. APDU thường, chia khối 240 byte

| Góc | Phân tích |
|---|---|
| 👤 | Ghi ảnh mất vài giây (tới 32 lệnh), có thanh tiến trình. |
| 🕵️ | Gửi khối lệch thứ tự → `6B 00`; gửi khối dài bất thường → `67 00`. Rủi ro còn: thẻ có bộ đệm nhỏ hơn 245 byte nhận thiếu (R-02). |
| 💻 | P1 = ô, P2 = số khối; khối 0 đặt lại độ dài + IV mới; độ dài cập nhật **sau** khi ghi. Dễ sai: không so số byte nhận với Lc; nhân `chunk * 240` tràn `short` (F-07). |
| 🏫 | Chạy được với cấu hình T=0 của môn học, không phụ thuộc thẻ hỗ trợ APDU mở rộng. |
| 📐 | Phân mảnh (fragmentation); idempotent theo khối; ghi tăng dần có xác nhận. |
| 🔁 | APDU mở rộng (1 lệnh, cần `ExtendedLength`, T=1); lưu ảnh ở CSDL, thẻ chỉ giữ băm ảnh (nhẹ thẻ, cần máy chủ). |
| ❌ | (Nếu không chia khối) không gửi được ảnh 7,6 KB bằng APDU thường (tối đa 255 byte). |

## Cách dùng khi vấn đáp

1. Nghe câu hỏi → xác định nó thuộc **ý nào** trong 10 ý.
2. Trả lời ngắn theo góc 💻 (cài thế nào) hoặc 📐 (khái niệm).
3. Nếu cô hỏi tiếp "thế nếu…" → chuyển sang 🕵️ hoặc ❌.
4. Nếu cô hỏi "sao không làm khác" → góc 🔁 và nói **đánh đổi**.
5. Luôn có một câu về **giới hạn nói thẳng** (F-xx): cô đánh giá cao biết điểm yếu và biết cách sửa ([05-on-tap mục N](../05-on-tap-van-dap.md#n-câu-hỏi-khó-rút-ra-từ-kiểm-thử-chuyên-sâu-nói-thẳng-điểm-yếu-kèm-hướng-sửa)).
