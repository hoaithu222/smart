# 05 · Sự cố có thật và bài học cho đề tài

> Các vụ dưới đây đều đã công bố công khai (bài báo khoa học, mã lỗ hổng CVE). File chỉ nêu ở mức nguyên lý để rút bài học; muốn trích vào báo cáo thì tìm bài gốc theo tên / mã CVE ghi kèm. Toàn bộ là **[Thêm]** (ngoài tài liệu của cô).
> Cách đọc mỗi mục: **chuyện gì** → **gốc rễ** → **bài học** → **đề tài liên hệ ra sao**.

## Bảng tóm tắt

| # | Sự cố | Năm | Gốc rễ | Đề tài liên hệ |
|---|---|---|---|---|
| 1 | Thẻ MIFARE Classic bị phá | 2008 | Thuật toán bí mật tự chế, khóa 48 bit | Dùng AES, RSA chuẩn |
| 2 | ROCA: khóa RSA sinh trên chip bị yếu | 2017 | Thư viện sinh khóa có cấu trúc đặc biệt | Sinh RSA trên thẻ; cần thu hồi được |
| 3 | Debian OpenSSL sinh số "ngẫu nhiên" đoán được | 2008 | Nguồn ngẫu nhiên bị cắt | jCardSim cho mọi thẻ cùng dãy (SIM-01) |
| 4 | Sony PS3 lộ khóa ký | 2010 | Dùng lại số ngẫu nhiên trong ECDSA | IV / nonce / challenge không được lặp |
| 5 | SHAttered: hai PDF cùng SHA-1 | 2017 | SHA-1 đã yếu về xung đột | Chữ ký đề tài dùng SHA-1 (giới hạn 2.2.2) |
| 6 | Giả mạo chữ ký RSA khi kiểm lỏng (`e = 3`) | 2006 | Bên kiểm không so toàn bộ khuôn | Dùng `Signature.verify` chuẩn |
| 7 | Tấn công "padding oracle" CBC | 2002 → 2014 | Báo lỗi đệm làm lộ thông tin | Giải mã cần PIN, không có oracle |
| 8 | Heartbleed | 2014 | Thiếu kiểm độ dài → đọc lố bộ nhớ, lộ khóa | Applet kiểm độ dài; F-14 ở phần mềm |
| 9 | "Chip and PIN is broken" | 2010 | Kẻ đứng giữa thẻ và máy POS; kết quả PIN không được ràng buộc mật mã | Chưa có kênh bảo mật sau xác thực |
| 10 | Tấn công kênh kề / gây lỗi lên thẻ | 1996 → nay | Đo điện năng, thời gian; làm chip tính sai | Giả lập không có chống; thẻ thật có |

## 1. MIFARE Classic (2008)

**Chuyện gì**: loại thẻ không tiếp xúc phổ biến nhất thế giới cho thẻ xe buýt, thẻ ra vào, thẻ gửi xe. Năm 2008, các nhà nghiên cứu (nhóm của Karsten Nohl, và nhóm Đại học Radboud Nijmegen, Hà Lan) giải ngược được thuật toán bí mật **Crypto-1** và tìm cách lấy khóa trong thời gian ngắn; thẻ vé tàu điện London và thẻ giao thông Hà Lan dùng loại này.

**Gốc rễ**: thuật toán **giữ bí mật** thay vì công khai cho giới mật mã thẩm định; khóa chỉ 48 bit; bộ sinh số ngẫu nhiên trên thẻ yếu.

**Bài học**: nguyên lý **Kerckhoffs**: an toàn phải đến từ khóa, không từ việc giấu thuật toán. Dùng thuật toán chuẩn, đã được thẩm định.

**Đề tài**: dùng AES-128, RSA, SHA-256 chuẩn từ thư viện Java Card; không tự chế mật mã. Khi cô hỏi "khác thẻ gửi xe ở đâu": thẻ gửi xe thường chỉ đọc số hiệu UID hoặc dùng MIFARE Classic; thẻ đề tài chứng minh bằng chữ ký trên challenge ([04 mục 6](04-ung-dung-thuc-te.md#6-thẻ-ra-vào-thẻ-gửi-xe-thẻ-xe-buýt)).

## 2. ROCA (2017, CVE-2017-15361)

**Chuyện gì**: thư viện sinh khóa RSA trên chip của một hãng lớn (Infineon) sinh ra khóa có **cấu trúc toán học đặc biệt**, khiến có thể suy ra khóa bí mật từ khóa công khai với chi phí tính toán thực hiện được. Ảnh hưởng thẻ căn cước điện tử của Estonia (khoảng 750 nghìn thẻ), một số khóa bảo mật USB, chip TPM trong máy tính.

**Gốc rễ**: sinh khóa "nhanh" bằng cách chọn số nguyên tố theo một khuôn, làm mất tính ngẫu nhiên. Lỗi nằm trong chip, không phải trong ứng dụng.

**Bài học**:
- Sinh khóa trên chip là đúng (khóa không rời chip), nhưng chất lượng còn phụ thuộc **cài đặt của nhà sản xuất**.
- Phải có **khả năng thu hồi và cấp lại khóa hàng loạt** (Estonia đã phải cập nhật chứng thư cho hàng trăm nghìn người).
- Có công cụ kiểm tra khóa công khai có bị ROCA không: bên nhận khóa nên kiểm.

**Đề tài**: `genKeyPair()` trên thẻ (đúng hướng). Có thu hồi (`REVOKED`) và phát hành lại. Hướng thêm: khi phát hành, phần mềm kiểm khóa công khai nhận được (độ dài, số mũ, không trùng khóa thẻ khác).

## 3. Debian OpenSSL (2006–2008, CVE-2008-0166)

**Chuyện gì**: một chỉnh sửa trong bản OpenSSL của Debian vô tình bỏ gần hết nguồn ngẫu nhiên; mọi khóa sinh ra trong khoảng hai năm chỉ thuộc vài chục nghìn khả năng (phụ thuộc số hiệu tiến trình), đoán được hết.

**Gốc rễ**: **bộ sinh số ngẫu nhiên** hỏng thì mọi khóa, salt, IV, challenge đều hỏng theo, dù thuật toán vẫn đúng.

**Bài học**: số ngẫu nhiên là nền móng; kiểm tra rằng hai lần sinh không trùng.

**Đề tài**: thẻ dùng `RandomData.ALG_SECURE_RANDOM`, phần mềm dùng `SecureRandom`. Chính bộ kiểm thử của nhóm đã phát hiện **jCardSim 2.2.2 cho mọi thẻ mới cùng một dãy ngẫu nhiên** (SIM-01): hai thẻ giả lập có salt và DEK trùng nhau. Đây là giới hạn của trình giả lập (thẻ thật và JCIDE không bị), nhưng là ví dụ sống cho bài học này.

## 4. Sony PlayStation 3 (2010)

**Chuyện gì**: Sony ký phần mềm bằng ECDSA nhưng dùng **cùng một số ngẫu nhiên k** cho mọi chữ ký. Với hai chữ ký cùng k, giải hệ phương trình là ra **khóa bí mật** ký phần mềm.

**Gốc rễ**: giá trị "dùng một lần" (nonce) bị dùng lại.

**Bài học**: mọi thứ gọi là nonce, IV, challenge **không được lặp**. Hậu quả của lặp tùy thuật toán: ECDSA lộ khóa bí mật; AES-CTR/GCM lộ bản rõ; CBC lộ phần đầu trùng nhau ([aes-va-trao-doi-khoa mục 4.4](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#44-so-sánh-tổng-hợp)).

**Đề tài**: IV gốc sinh mới mỗi lần ghi lại đối tượng; challenge 16 byte mới mỗi lần cắm thẻ; nonce 8 byte mới mỗi biên nhận. Thực nghiệm "challenge cố định" cho thấy hệ thống bị vượt qua ngay ([dang-ky-xac-thuc mục 5](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md#5-thực-nghiệm-chạy-02122026)).

## 5. SHAttered (2017)

**Chuyện gì**: Google và viện CWI (Hà Lan) công bố hai file PDF **khác nội dung nhưng cùng giá trị SHA-1** đầu tiên trong thực tế.

**Gốc rễ**: SHA-1 (160 bit) đã yếu về chống xung đột; chi phí tìm xung đột giảm dần theo thời gian.

**Bài học**: chữ ký trên SHA-1 không còn đáng tin cho văn bản mới: ai đó có thể soạn trước hai văn bản cùng băm (một vô hại, một có hại). Chuyển sang SHA-256.

**Đề tài**: chữ ký của thẻ dùng `ALG_RSA_SHA_PKCS1` (SHA-1) vì Java Card 2.2.2 không có RSA + SHA-256. Rủi ro thực tế thấp vì thông điệp do **máy tính tạo theo khuôn cố định** (loại, mã SV, số tiền, bộ đếm, nonce ngẫu nhiên), kẻ gian không tự soạn được cặp xung đột; nhưng vẫn phải nêu là giới hạn và hướng nâng cấp (Java Card 3.x).

## 6. Giả mạo chữ ký RSA khi kiểm lỏng (Bleichenbacher, 2006)

**Chuyện gì**: một số thư viện khi kiểm chữ ký PKCS#1 v1.5 chỉ tìm bản băm trong khuôn mà không kiểm phần còn lại; với khóa có số mũ `e = 3`, kẻ gian tính được "chữ ký" giả qua được bước kiểm đó.

**Bài học**: bên **kiểm** cũng có thể là điểm yếu. Phải so **toàn bộ** khuôn `00 01 FF…FF 00 DigestInfo băm`; dùng hàm kiểm của thư viện chuẩn, không tự viết. Khuôn đúng đã được "mở" và xem tận mắt ở [chu-ky-so mục 3.3](../bao-cao/thuc-hanh/chu-ky-so.md#33-biểu-diễn-chuẩn-pkcs1-v15-rfc-8017-thêm).

**Đề tài**: `CardCrypto.verify` dùng `Signature.getInstance("SHA1withRSA").verify` của Java; số mũ của thẻ là 65537.

## 7. Padding oracle (Vaudenay 2002; POODLE 2014)

**Chuyện gì**: khi bên giải mã CBC **báo lỗi đệm khác với lỗi khác**, kẻ gian sửa bản mã từng byte, gửi lặp lại và nhìn thông báo để suy ra bản rõ. Biến thể POODLE (2014) đã tấn công được SSL 3.0.

**Bài học**: mã hóa không có xác thực + thông báo lỗi chi tiết = rò rỉ. Dùng chế độ có xác thực (GCM) hoặc kiểm MAC **trước** khi giải mã.

**Đề tài**: không bị kiểu này vì thẻ chỉ giải mã sau khi có PIN và trả bản rõ cho chính chủ thẻ; phần mềm bỏ đệm ở phía chủ thẻ. Nhưng CBC không MAC vẫn là điểm yếu F-13 (sửa được bản mã nếu ghi được EEPROM).

## 8. Heartbleed (2014, CVE-2014-0160)

**Chuyện gì**: OpenSSL tin vào **độ dài do bên kia khai** trong một gói tin, đọc lố bộ nhớ và gửi trả tới 64 KB mỗi lần; trong đó có thể có khóa bí mật của máy chủ, mật khẩu người dùng.

**Gốc rễ**: không kiểm độ dài dữ liệu đầu vào so với dữ liệu thực có.

**Bài học**: mọi trường độ dài đến từ bên ngoài đều phải kiểm biên.

**Đề tài**:
- Applet kiểm biên ở mọi chỗ đọc độ dài: `lvValue` ([827](../code/applet/src/sinhvien/StudentCard.java#L827)) kiểm `off + 1 + l ≤ end`; `checkLen`; tham số cài đặt kiểm `p + la ≤ end`. DeepTest gửi **4 400 APDU ngẫu nhiên** không làm lộ dữ liệu.
- Còn yếu: `writeObj` tin số byte của một lần `setIncomingAndReceive` mà không so với Lc (R-02); `READ_OBJ` khối P2 ≥ 137 bị tràn `short` → `6F 00` (F-07); phần mềm không kiểm độ dài phản hồi (F-14). Không lộ dữ liệu, nhưng cùng họ lỗi.

## 9. "Chip and PIN is broken" (Murdoch và cộng sự, Đại học Cambridge, 2010)

**Chuyện gì**: đặt thiết bị **giữa thẻ ngân hàng bị đánh cắp và máy POS**. Khi máy POS gửi lệnh kiểm PIN, thiết bị trả luôn "PIN đúng" mà không chuyển lệnh tới thẻ; thẻ thì không biết có bước kiểm PIN. Giao dịch thành công với **PIN bất kỳ** ở một số cấu hình.

**Gốc rễ**: kết quả "đã kiểm PIN" **không được ràng buộc bằng mật mã** vào phần thẻ ký / MAC gửi ngân hàng; hai bên tin hai câu chuyện khác nhau.

**Bài học**: mọi kết luận an toàn phải **nằm trong phần được ký**, hoặc đi qua kênh có xác thực.

**Đề tài**: thanh toán của đề tài **không** bị đúng kiểu này vì PIN nằm **ngay trong lệnh PAY** và thẻ tự kiểm trước khi ký biên nhận: không có thẻ thật + PIN đúng thì không có chữ ký. Nhưng phần **"đã nhập PIN" trên giao diện** (để xem thông tin) chỉ là trạng thái trong phần mềm; kẻ chiếm máy tính có thể chen lệnh sau khi sinh viên nhập PIN vì chưa có kênh bảo mật ([dang-ky-xac-thuc mục 6](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md#6-tấn-công-và-giới-hạn-phân-tích-sâu)).

## 10. Tấn công kênh kề và gây lỗi

**Chuyện gì**: từ 1996 (Kocher, tấn công thời gian) và 1999 (phân tích điện năng vi sai), người ta chứng minh có thể **đo thời gian tính hoặc điện năng tiêu thụ** của con chip khi nó tính RSA/AES để suy ra khóa. Tấn công **gây lỗi** (xung điện, laser) làm chip tính sai một bước, so kết quả đúng/sai để lộ khóa hoặc nhảy qua một phép kiểm (ví dụ bỏ qua kiểm PIN).

**Bài học**: thẻ thật được thiết kế chống (tính toán thời gian không đổi, nhiễu điện năng, cảm biến ánh sáng/điện áp, kiểm tra hai lần). Phần mềm applet cũng nên kiểm lại các điều kiện quan trọng.

**Đề tài**: chạy trên **giả lập** nên không có các lớp chống này; đó là lý do các notes luôn ghi "kẻ đọc được toàn bộ EEPROM thì dò PIN offline được" (F-11). Trên thẻ thật, rủi ro này nhỏ hơn nhiều.

## Tổng hợp bài học → quyết định của đề tài

| Bài học | Đề tài đã làm | Còn thiếu |
|---|---|---|
| Thuật toán chuẩn, công khai | AES, RSA, SHA-256 của Java Card | — |
| Số ngẫu nhiên tốt, không lặp | `ALG_SECURE_RANDOM`, `SecureRandom`; challenge, nonce, IV mới | Kiểm trên JCIDE / thẻ thật (giả lập lặp, SIM-01) |
| Khóa bí mật không rời chip | `genKeyPair()` trên thẻ, không lệnh đọc | Kiểm khóa nhận được khi phát hành |
| Thu hồi được | `LOCKED`, `REVOKED` | — |
| Băm mạnh cho chữ ký | — | SHA-1 (giới hạn 2.2.2) |
| Kiểm đầy đủ ở bên kiểm | thư viện chuẩn | — |
| Mã hóa có xác thực | — | CBC không MAC (F-13) |
| Kiểm biên mọi độ dài | `lvValue`, `checkLen`, fuzz 4 400 APDU | R-02, F-07, F-14 |
| Ràng buộc kết luận vào phần được ký | PIN nằm trong lệnh PAY, thẻ ký sau khi kiểm | Kênh bảo mật cho các lệnh khác |
| Chống kênh kề | (phần cứng thẻ thật) | Giả lập không có |

## Tự kiểm tra

1. Vì sao MIFARE Classic bị phá dù "thuật toán bí mật"? Đề tài tránh thế nào?
2. ROCA dạy gì về việc sinh khóa trên chip?
3. Vì sao bộ sinh số ngẫu nhiên hỏng thì mọi thứ hỏng? Ví dụ trong chính bộ test của nhóm?
4. Dùng lại nonce gây hậu quả gì với ECDSA, với AES-CTR?
5. SHA-1 bị xung đột thì chữ ký của đề tài có nguy không? Vì sao rủi ro thấp mà vẫn phải nêu?
6. "Chip and PIN is broken" dạy gì? Lệnh PAY của đề tài có bị kiểu này không?
