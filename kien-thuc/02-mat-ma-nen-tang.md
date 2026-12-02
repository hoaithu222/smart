# 02 · Mật mã nền tảng: mục tiêu, công cụ, chọn công cụ nào

> Nguồn: bài thực hành 6 của cô (băm, khóa công khai, chữ ký số, xác thực, khóa bí mật, AES), bài 4 slide 24. Phân tích sâu có thực nghiệm đã có ở [bao-cao/thuc-hanh/](../bao-cao/thuc-hanh/README.md); file này là **bản đồ** để không lẫn các khái niệm.
> **[Thêm]** = ngoài tài liệu của cô.

## 1. Bảo mật muốn đạt điều gì

| Mục tiêu | Câu hỏi | Ví dụ trong đề tài |
|---|---|---|
| **Bí mật** (confidentiality) | Người không được phép có đọc được không? | Họ tên, ảnh trên thẻ chỉ đọc được khi có PIN |
| **Toàn vẹn** (integrity) | Dữ liệu có bị sửa mà không ai biết không? | Sửa số tiền trên biên nhận → phát hiện |
| **Xác thực nguồn gốc** | Dữ liệu này do ai tạo? | Biên nhận do đúng thẻ của sinh viên đó ký |
| **Xác thực thực thể** | Bên kia **lúc này** có đúng là X? | Thẻ đang cắm là thẻ thật đã đăng ký |
| **Chống chối bỏ** | Người làm có chối được không? | Sinh viên khó chối đã thanh toán (thẻ + PIN) |
| **Kiểm soát truy cập** | Ai được làm gì? | Sinh viên sửa liên lạc; chỉ phòng Đào tạo sửa học vụ |
| **Tính mới** (chống phát lại) **[Thêm]** | Có phải bản cũ bị gửi lại không? | Challenge ngẫu nhiên, bộ đếm giao dịch |

**[Thêm] Nguyên lý Kerckhoffs**: hệ thống phải an toàn **kể cả khi kẻ địch biết hết thuật toán**; chỉ **khóa** là bí mật. Vì vậy dùng thuật toán chuẩn, công khai (AES, RSA, SHA-256), không tự chế. Bài học có thật: thẻ MIFARE Classic dùng thuật toán bí mật tự chế và bị phá năm 2008 ([05-su-co-va-bai-hoc.md](05-su-co-va-bai-hoc.md)).

## 2. Các công cụ (primitive) và mỗi cái cho mục tiêu nào

| Công cụ | Khóa | Bí mật | Toàn vẹn | Nguồn gốc | Chống chối bỏ | Ví dụ |
|---|---|---|---|---|---|---|
| **Hàm băm** | không | ✘ | chỉ chống hỏng ngẫu nhiên | ✘ | ✘ | SHA-256 |
| **Mã khối / mã đối xứng** | 1 khóa chung | ✔ | ✘ (trừ chế độ có xác thực) | ✘ | ✘ | AES-CBC |
| **Mã có xác thực** **[Thêm]** | 1 khóa chung | ✔ | ✔ | ✔ (giữa hai bên có khóa) | ✘ | AES-GCM |
| **MAC** | 1 khóa chung | ✘ | ✔ | ✔ (giữa hai bên) | **✘** (bên kia cũng tạo được) | HMAC, AES-MAC |
| **Mã khóa công khai** | cặp khóa | ✔ (cho người nhận) | ✘ | ✘ | ✘ | RSA-OAEP |
| **Chữ ký số** | cặp khóa | ✘ | ✔ | ✔ | **✔** | RSA-PKCS#1, ECDSA |
| **Thỏa thuận khóa** | cặp khóa tạm | (sinh khóa chung) | | | | Diffie–Hellman, X25519 |
| **Hàm dẫn xuất khóa (KDF)** | từ mật khẩu / bí mật | (sinh khóa) | | | | `SHA-256('K'‖salt‖PIN)`, PBKDF2 |
| **Số ngẫu nhiên an toàn** | — | (nền móng cho tất cả) | | | | `RandomData.ALG_SECURE_RANDOM`, `SecureRandom` |

Đọc bảng theo cột: **chỉ chữ ký số cho chống chối bỏ**; **chỉ mã hóa cho bí mật**; **mã hóa thường không cho toàn vẹn** (đã chứng minh: lật 1 bit bản mã CBC không bị phát hiện, [aes-va-trao-doi-khoa mục 4.3](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#43-thực-nghiệm-kẻ-gian-lật-1-bit-bản-mã-bit-đầu-khối-0)).

## 3. Chọn công cụ nào: cây quyết định

```text
Bạn muốn gì?
├─ Lưu mật khẩu / PIN để KIỂM, không cần lấy lại ──────────▶ BĂM có salt (+ chậm nếu được); không mã hóa
├─ Giữ BÍ MẬT dữ liệu
│   ├─ hai bên đã có khóa chung ─────────────────────────▶ AES (chế độ có xác thực nếu được, GCM)
│   └─ chưa có khóa chung ───────────────────────────────▶ khóa công khai để CHUYỂN / THỎA THUẬN khóa AES, rồi AES
├─ Phát hiện SỬA dữ liệu
│   ├─ chỉ giữa hai bên tin nhau ────────────────────────▶ MAC (hoặc GCM)
│   └─ cần bên thứ ba phân xử / chống chối bỏ ─────────────▶ CHỮ KÝ SỐ
├─ Chứng minh "tôi là X" (thiết bị, người)
│   └─ ───────────────────────────────────────────────────▶ THỬ THÁCH – PHẢN HỒI bằng chữ ký (hoặc MAC nếu server giữ khóa chung)
└─ Biến PIN / mật khẩu thành khóa ────────────────────────▶ KDF (băm có salt, lặp nhiều vòng nếu được)
```

Đề tài áp từng nhánh: [bao-cao/thuc-hanh/th6-mat-ma.md mục 6](../bao-cao/thuc-hanh/th6-mat-ma.md#6-bản-đồ-mật-mã-của-đề-tài).

## 4. Đối xứng và bất đối xứng: so sánh gốc

| | Đối xứng (AES) | Bất đối xứng (RSA, ECC) |
|---|---|---|
| Khóa | Một khóa cho mã và giải | Cặp: công khai (mã / kiểm chữ ký), bí mật (giải / ký) |
| Dựa trên | Thiết kế vòng lặp trộn – thay (không có bài toán toán học "đẹp") | Bài toán khó: phân tích thừa số (RSA), logarit rời rạc trên đường cong (ECC) |
| Tốc độ (đo trên máy này) | ≈ 729 MB/giây | ≈ 0,29 MB/giây khi giải mã RSA-2048 (chậm hơn ≈ 2 500 lần) |
| Độ dài khóa cho mức an toàn tương đương **[Thêm]** | 128 bit | RSA ≈ 3 072 bit; ECC ≈ 256 bit |
| Khó khăn | **Phân phối khóa**: phải có chung khóa trước | **Tin khóa công khai**: khóa đó có đúng của người đó không |
| Lời giải khó khăn | dùng bất đối xứng để trao khóa | chứng thư số / CA, vân tay, đăng ký tại chỗ |

![Hình 5. ECB và CBC](hinh/h05-che-do-cbc-ecb.svg)

*Hình 5. Cùng bản rõ lặp: ECB lộ cấu trúc, CBC thì không. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-5-chế-độ-ecb-và-cbc).*

![Hình 6. Chữ ký số](hinh/h06-chu-ky-so.svg)

*Hình 6. Tạo chữ ký cần khóa bí mật, thẩm định chỉ cần khóa công khai. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-6-chữ-ký-số-tạo-và-thẩm-định).*

![Hình 9. Trao đổi khóa trong chat nhóm](hinh/h09-trao-doi-khoa-nhom.svg)

*Hình 9. Khóa công khai để trao khóa AES, AES để mã tin nhắn; kẻ đứng giữa. Chú thích: [hinh-minh-hoa.md](hinh-minh-hoa.md#hình-9-chat-nhóm-mã-hóa-đầu-cuối-và-trao-đổi-khóa).*

Thực tế luôn **kết hợp**: bất đối xứng để thiết lập, đối xứng để chạy (mã lai). Chi tiết và thí nghiệm chat nhóm: [aes-va-trao-doi-khoa mục 6](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#6-trao-đổi-khóa-khóa-công-khai-giải-bài-toán-chia-sẻ-khóa).

## 5. Quản lý khóa: phần khó nhất

Thuật toán đã chuẩn hóa; hầu hết sự cố thực tế đến từ **khóa**: sinh yếu, lưu lộ, không thu hồi được.

| Giai đoạn | Câu hỏi | Đề tài |
|---|---|---|
| **Sinh** | Đủ ngẫu nhiên? Sinh ở đâu? | DEK, salt, IV: `ALG_SECURE_RANDOM` trên thẻ; RSA: `genKeyPair()` **trên thẻ** |
| **Lưu** | Ai đọc được? | Khóa bí mật RSA, DEK chỉ trong thẻ; DEK lưu ở dạng **đã bọc**; khóa phiên trong RAM |
| **Phân phối** | Làm sao bên kia có khóa đúng? | Khóa công khai đọc lúc phát hành, lưu CSDL |
| **Dùng** | Ai được dùng, khi nào? | DEK chỉ mở khi PIN đúng; khóa bí mật ký khi có lệnh (thanh toán cần PIN) |
| **Thay / xoay vòng** | Đổi khóa thế nào? | Đổi PIN = bọc lại DEK; phát hành lại = cặp RSA mới |
| **Thu hồi** | Khóa lộ thì sao? | Báo mất (`LOCKED`), phát hành lại (`REVOKED`) |
| **Hủy** | Xóa khóa thế nào? | Khóa phiên tự xóa khi bỏ chọn / rút thẻ; `clearKey()` |

## 6. Niềm tin: ai tin ai

Mọi hệ thống mật mã đều có **gốc tin cậy** (trust anchor): một thứ phải tin mà không chứng minh được bằng mật mã.

| Hệ thống | Gốc tin cậy |
|---|---|
| HTTPS | Danh sách CA gốc cài sẵn trong trình duyệt / hệ điều hành |
| Thẻ ngân hàng EMV **[Thêm]** | Khóa công khai CA của tổ chức thẻ (Visa, Mastercard, NAPAS…) nạp sẵn trong máy POS |
| Chữ ký số ở Việt Nam **[Thêm]** | Chứng thư của tổ chức cung cấp dịch vụ chứng thực được cấp phép, nối lên CA gốc quốc gia |
| **Đề tài** | **Bảng `the` trong CSDL** + quy trình phát hành tại chỗ. Ai sửa được bảng này thì làm thẻ giả qua được (đã chạy: [dang-ky-xac-thuc mục 5](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md#5-thực-nghiệm-chạy-02122026)) |

## 7. Các kiểu tấn công cần biết tên

| Tấn công | Ý | Chống |
|---|---|---|
| Vét cạn (brute force) | Thử hết khả năng | Khóa đủ dài; giới hạn số lần (PIN 3 lần) |
| Dò offline | Có dữ liệu băm/mã, thử ở máy riêng không giới hạn | KDF chậm, bí mật dài; không cho lấy dữ liệu |
| Phát lại (replay) | Gửi lại thông điệp cũ hợp lệ | Challenge, nonce, bộ đếm, thời gian |
| Kẻ đứng giữa (MITM) | Chen vào, tráo khóa / sửa tin | Xác thực khóa công khai; chữ ký; kênh có xác thực |
| Chuyển tiếp (relay) | Chuyển tin giữa thẻ thật ở xa và đầu đọc | Đo thời gian khứ hồi |
| Nhân bản (cloning) | Chép thẻ | Bí mật không xuất ra được; thử thách – phản hồi (chép số hiệu thẻ là vô dụng) |
| Kênh kề (side channel) **[Thêm]** | Đo điện năng, thời gian, bức xạ khi chip tính toán để đoán khóa | Phần cứng thẻ thật có chống; giả lập thì không |
| Gây lỗi (fault injection) **[Thêm]** | Làm chip tính sai (xung điện, laser) để lộ khóa / bỏ qua kiểm tra | Phần cứng + kiểm tra hai lần trong mã |
| Lạm dụng giao thức | Dùng chữ ký mục đích này cho mục đích khác | Tách miền (`'A'` vs `01/02/03`) |

## 8. Kích thước khuyến nghị (tham khảo) **[Thêm]**

| | Tối thiểu hiện nay | Đề tài | Ghi chú |
|---|---|---|---|
| AES | 128 bit | 128 bit | đủ |
| RSA | 2 048 bit | 1 024 bit | giới hạn giả lập / tốc độ; đổi một hằng |
| Băm cho chữ ký | SHA-256 | SHA-1 | Java Card 2.2.2 chỉ có RSA + SHA-1 |
| Băm lưu PIN | SHA-256 + salt + chậm | SHA-256 + salt, 1 vòng | thẻ chậm; bù bằng giới hạn lần thử |

## 9. Tự kiểm tra

1. Mã hóa có bảo đảm toàn vẹn không? Vì sao?
2. MAC và chữ ký số khác nhau ở mục tiêu nào?
3. Vì sao lưu PIN bằng băm chứ không mã hóa?
4. Vì sao thực tế luôn dùng mã lai?
5. Nguyên lý Kerckhoffs nói gì, bài học MIFARE Classic là gì?
6. Gốc tin cậy của đề tài là gì, điểm yếu của nó?
7. Phân biệt dò offline và vét cạn qua đầu đọc; đề tài chặn cái nào bằng gì?
