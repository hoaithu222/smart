# 04 · Ứng dụng thực tế: người ta dùng cùng những viên gạch này ở đâu

> Mỗi hệ thống dưới đây giải một bài toán thật bằng đúng các công cụ của môn học (PIN, băm, AES, RSA/ECC, chữ ký, thử thách – phản hồi, bộ đếm, giao dịch nguyên tử). Đọc để **đối chiếu với đề tài** và trả lời câu "ngoài đời người ta làm thế nào".
> Toàn bộ file là kiến thức **ngoài tài liệu của cô** (**[Thêm]**), mô tả ở mức nguyên lý theo các chuẩn công khai (EMV, 3GPP, ICAO 9303, FIDO, TLS). Muốn trích vào báo cáo thì dẫn nguồn chuẩn gốc; không dùng số liệu chi tiết của từng nhà cung cấp.

## Bản đồ nhanh

| Hệ thống | Bài toán chính | Xác thực thẻ / thiết bị | Bí mật dữ liệu | Chống lặp | Gốc tin cậy |
|---|---|---|---|---|---|
| Thẻ ngân hàng chip (EMV) | Thanh toán không giả được thẻ | RSA (DDA/CDA) + mật mã đối xứng với ngân hàng | — | Bộ đếm giao dịch ATC, số ngẫu nhiên của máy POS | CA của tổ chức thẻ |
| SIM / USIM | Thuê bao thật mới vào mạng | Thử thách – phản hồi **đối xứng** (khóa Ki chung với nhà mạng), **hai chiều** | khóa phiên cho cuộc gọi | số thứ tự trong AUTN | nhà mạng giữ Ki |
| Hộ chiếu điện tử / căn cước gắn chip | Dữ liệu cá nhân thật, chip không nhân bản | Chữ ký của cơ quan cấp lên dữ liệu + thử thách – phản hồi của chip | kênh bảo mật (BAC/PACE) | challenge | CA quốc gia |
| Token chữ ký số | Ký văn bản có giá trị pháp lý | Khóa bí mật trong token, PIN | — | dấu thời gian | CA được cấp phép |
| FIDO2 / passkey | Đăng nhập web không mật khẩu | Thử thách – phản hồi bất đối xứng | — | challenge, bộ đếm | khóa công khai đăng ký ở trang web |
| Thẻ ra vào / gửi xe / xe buýt | Cho vào, trừ tiền | Từ "chỉ đọc số hiệu" (yếu) tới xác thực AES hai chiều | tùy loại | bộ đếm | hệ thống bãi xe / nhà vận hành |
| HTTPS (TLS 1.3) | Duyệt web an toàn | Chứng thư máy chủ | AES-GCM | số thứ tự bản ghi | CA trong trình duyệt |
| Chat mã hóa đầu cuối | Chỉ người trong cuộc đọc được | khóa danh tính, so vân tay | AES với khóa đổi liên tục | số thứ tự tin | người dùng tự so vân tay |
| **Đề tài: thẻ sinh viên** | Định danh + ví + điểm danh | RSA thử thách – phản hồi (một chiều) | AES-CBC trên thẻ | bộ đếm giao dịch, nonce, challenge | bảng `the` trong CSDL |

## 1. Thẻ ngân hàng gắn chip (chuẩn EMV)

**Bài toán**: thẻ từ cũ bị chép dải từ ở máy ATM giả (skimming). Chip phải làm cho thẻ chép **không dùng được**.

**Cơ chế chính (nguyên lý)**:

| Thành phần | Làm gì | Giống phần nào của đề tài |
|---|---|---|
| Xác thực dữ liệu ngoại tuyến (SDA / DDA / CDA) | SDA: ngân hàng ký sẵn dữ liệu thẻ (chép được). **DDA/CDA**: chip **ký số ngẫu nhiên của máy POS** bằng khóa bí mật riêng của thẻ → thẻ chép dữ liệu không có khóa bí mật thì không qua | `AUTH_CARD`: thẻ ký challenge của máy tính |
| Chuỗi chứng thư | CA của tổ chức thẻ → chứng thư ngân hàng phát hành → khóa công khai của thẻ; máy POS cài sẵn khóa CA | Đề tài thay chuỗi này bằng **bảng `the`** trong CSDL |
| Mật mã ứng dụng (ARQC) | Chip tính một **MAC đối xứng** trên số tiền, ngày, số ngẫu nhiên, **bộ đếm ATC** bằng khóa chỉ chip và ngân hàng biết; ngân hàng kiểm khi duyệt trực tuyến | Biên nhận có chữ ký (đề tài dùng **chữ ký**, không phải MAC, nên còn chống chối bỏ) |
| Bộ đếm giao dịch ATC | Tăng mỗi giao dịch, nằm trong phần được bảo vệ | `txCounter`, `bo_dem_cuoi`, `UNIQUE(the_id, bo_dem)` |
| Xác minh chủ thẻ (CVM) | PIN kiểm **ngoại tuyến trong chip** (có bộ đếm số lần sai) hoặc trực tuyến ở ngân hàng | `OwnerPIN`, sai 3 lần khóa |

**Bài học cho đề tài**: (1) "thẻ ký số ngẫu nhiên do máy đưa" là đúng thứ chống chép thẻ; (2) **bộ đếm** trong phần được ký là cách chuẩn chống phát lại; (3) EMV dùng chuỗi chứng thư thay cho tin CSDL; (4) Việt Nam đã chuyển thẻ ngân hàng sang thẻ chip, thẻ nội địa theo chuẩn VCCS dựa trên EMV.

## 2. SIM / USIM điện thoại

**Bài toán**: chỉ thuê bao thật vào được mạng; cuộc gọi không bị nghe lén trên sóng.

```text
SIM giữ khóa bí mật Ki (nhà mạng cũng có bản sao trong trung tâm xác thực)
Mạng ── RAND (ngẫu nhiên) + AUTN (chứng minh MẠNG là thật, có số thứ tự) ──▶ SIM
SIM: kiểm AUTN (xác thực MẠNG) → tính RES = f(Ki, RAND), khóa phiên CK, IK
SIM ── RES ──▶ Mạng so với giá trị mong đợi (xác thực THUÊ BAO)
Cuộc gọi / dữ liệu mã bằng khóa phiên
```

| Điểm | So với đề tài |
|---|---|
| Thử thách – phản hồi **đối xứng** (Ki chung) | Đề tài **bất đối xứng**: CSDL chỉ giữ khóa công khai, lộ CSDL không giả được thẻ |
| **Xác thực hai chiều** (SIM kiểm mạng bằng AUTN) | Đề tài **một chiều**: thẻ không kiểm máy tính (hướng mở rộng) |
| Sinh **khóa phiên** sau xác thực | Đề tài chưa có kênh bảo mật sau xác thực |
| PIN SIM (3 lần), PUK in trên vỏ SIM | Giống hệt PIN / PUK của đề tài |
| SIM là thẻ Java Card, chạy được applet (SIM Toolkit) | Cùng công nghệ môn học |

## 3. Hộ chiếu điện tử, căn cước gắn chip (chuẩn ICAO 9303)

**Bài toán**: dữ liệu trong chip (họ tên, ảnh, vân tay) phải **thật** (do cơ quan cấp), **chip không nhân bản được**, và người lạ **không đọc trộm** khi đi ngang qua.

| Cơ chế | Làm gì | Giống / khác đề tài |
|---|---|---|
| **Xác thực thụ động** (Passive Authentication) | Cơ quan cấp băm từng nhóm dữ liệu, **ký** danh sách bản băm (đối tượng SOD); đầu đọc kiểm chữ ký bằng chứng thư quốc gia → dữ liệu không bị sửa | Đề tài **chưa** ký dữ liệu hồ sơ. Ý mở rộng: phòng Đào tạo ký lên INFO; lúc đọc phần mềm kiểm |
| Xác thực chủ động / xác thực chip (Active / Chip Authentication) | Chip chứng minh có khóa bí mật bằng thử thách – phản hồi → chép dữ liệu sang chip khác không qua | = `AUTH_CARD` |
| Kiểm soát truy cập BAC / PACE | Khóa truy cập **suy ra từ dữ liệu in trên trang hộ chiếu** (số hộ chiếu, ngày sinh, hạn) → phải cầm tận tay mới đọc chip; sau đó mọi lệnh đi qua **kênh bảo mật** | Giống "khóa sinh từ PIN": dữ liệu ngắn → ít khả năng (BAC bị chê vì điểm này, PACE ra đời để khắc phục). Đề tài chưa có kênh bảo mật |
| Vân tay được bảo vệ thêm (Extended Access Control) | Chỉ đầu đọc có chứng thư đặc biệt mới đọc được | Giống ý "xác thực hai chiều" |

Căn cước gắn chip của Việt Nam được công bố là theo chuẩn ICAO (cùng chuẩn hộ chiếu điện tử); ứng dụng VNeID đọc chip qua NFC. Trích cụ thể thì tra nguồn chính thức.

## 4. Token chữ ký số (khai thuế, hóa đơn điện tử, ngân hàng)

**Bài toán**: ký văn bản điện tử có giá trị như chữ ký tay.

```text
Token USB = một thẻ thông minh: khóa bí mật sinh trong chip, KHÔNG xuất ra được
Đăng ký : tổ chức chứng thực xác minh danh tính → cấp chứng thư số (họ tên + khóa công khai + hạn)
Ký      : phần mềm băm văn bản → gửi bản băm vào token → nhập PIN → token ký → gắn chữ ký + chứng thư
Kiểm    : ai cũng kiểm bằng khóa công khai trong chứng thư; kiểm chuỗi tới CA gốc, hạn, thu hồi
```

Đây gần như **đúng mô hình đề tài**: khóa sinh trong chip, PIN trước khi ký, khóa công khai lưu ở nơi tin cậy. Khác: có CA và chứng thư thay cho bảng CSDL; có dấu thời gian; có giá trị pháp lý (Luật Giao dịch điện tử 2023). Phân tích chối bỏ: [chu-ky-so.md mục 7](../bao-cao/thuc-hanh/chu-ky-so.md#7-cô-có-chối-bỏ-được-không). Hiện còn hình thức **ký số từ xa**: khóa bí mật nằm trong thiết bị bảo mật phần cứng (HSM) của nhà cung cấp, người dùng xác nhận bằng điện thoại.

## 5. FIDO2 / passkey (đăng nhập web không mật khẩu)

Đăng ký: thiết bị (khóa USB, điện thoại) sinh cặp khóa **riêng cho từng trang web**, trang web lưu ID + khóa công khai. Đăng nhập: trang gửi challenge, thiết bị ký (kèm tên miền trang, bộ đếm, cờ "người dùng đã xác minh bằng PIN/vân tay"), trang kiểm. Lộ CSDL trang web không lộ gì để đăng nhập; trang giả mạo tên miền khác thì chữ ký không khớp (chống lừa đảo).

Bảng đối chiếu chi tiết với đề tài: [dang-ky-xac-thuc.md mục 7](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md#7-so-sánh-với-các-cách-xác-thực-khác).

## 6. Thẻ ra vào, thẻ gửi xe, thẻ xe buýt

Đây là loại thẻ sinh viên gặp nhiều nhất, và có đủ mức an toàn từ rất yếu tới mạnh:

| Mức | Cách làm | Tấn công | Ghi chú |
|---|---|---|---|
| 1. Chỉ đọc **số hiệu (UID)** của thẻ | Hệ thống so UID với danh sách | Chép UID sang thẻ "chép được" giá rẻ | **UID không phải xác thực**: ai đọc được UID cũng làm thẻ giả. Nhiều hệ thống gửi xe, ra vào tòa nhà vẫn ở mức này |
| 2. MIFARE Classic | Xác thực bằng thuật toán **bí mật tự chế** Crypto-1, khóa 48 bit | Bị phá năm 2008, lấy được khóa trong vài phút | Bài học Kerckhoffs ([05](05-su-co-va-bai-hoc.md)) |
| 3. Thẻ dùng AES chuẩn (vd MIFARE DESFire EV2/EV3) | Xác thực **hai chiều** bằng AES, kênh có MAC/mã hóa | — | Mức nên dùng |
| 4. Thẻ Java Card + khóa công khai | Như đề tài | — | Đắt hơn, linh hoạt |

Ví tiền trên thẻ xe buýt kiểu "giá trị lưu trên thẻ" (stored value) giống ví đề tài: số dư nằm trên thẻ, mỗi lần trừ tiền tăng bộ đếm; nhà vận hành đối soát giao dịch về sau. Khác: nhiều hệ thống mới chuyển sang "tài khoản trên máy chủ", thẻ chỉ còn là định danh.

**Bài học cho đề tài**: thẻ sinh viên của nhóm **không** dùng UID hay mã SV làm bằng chứng; mã SV chỉ để tự xưng, bằng chứng là chữ ký trên challenge. Đây là câu trả lời tốt khi cô hỏi "khác gì thẻ gửi xe".

## 7. HTTPS (TLS 1.3)

```text
Trình duyệt ── ClientHello (khóa DH tạm của trình duyệt) ──▶ Máy chủ
            ◀─ ServerHello (khóa DH tạm của máy chủ) + chứng thư + CHỮ KÝ trên toàn bộ bắt tay ──
Hai bên: khóa chung (Diffie–Hellman) → KDF → khóa AES-GCM cho dữ liệu
Trình duyệt kiểm chứng thư tới CA gốc, kiểm chữ ký → chống kẻ đứng giữa
```

Gói đủ mọi viên gạch: **thỏa thuận khóa** (DH tạm thời → bí mật chuyển tiếp), **chữ ký** (xác thực máy chủ), **KDF**, **mã có xác thực** (AES-GCM), **số thứ tự** (chống lặp). Thí nghiệm DH và kẻ đứng giữa: [aes-va-trao-doi-khoa mục 6](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#6-trao-đổi-khóa-khóa-công-khai-giải-bài-toán-chia-sẻ-khóa).

## 8. Chat mã hóa đầu cuối

Ví dụ giao thức Signal (Signal, WhatsApp dùng): mỗi người có khóa danh tính dài hạn; tin nhắn mã bằng khóa đối xứng **đổi sau mỗi tin** nhờ chuỗi DH và KDF ("bánh cóc kép") → lộ khóa hôm nay không đọc được tin hôm qua, và sau một lúc cũng không đọc được tin ngày mai. Máy chủ chỉ chuyển bản mã. Người dùng so **mã an toàn** để chống kẻ đứng giữa. Nhóm chat: khóa nhóm phải đổi khi có người rời nhóm. Thí nghiệm chat nhóm 4 người: [aes-va-trao-doi-khoa mục 6.2](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#62-cách-1-bọc-khóa-key-transport--ví-dụ-chat-nhóm-của-cô-đã-chạy).

## 9. Thẻ bệnh nhân, thẻ sinh viên (đề mẫu của cô)

Đề mẫu "thẻ bệnh nhân" và đề tài "thẻ sinh viên" là dạng **thẻ đa năng của một tổ chức**: định danh + dữ liệu cá nhân nhạy cảm + ví. Ngoài đời, các tổ chức hay chọn một trong hai hướng:

| Hướng | Thẻ chứa | Ưu | Nhược |
|---|---|---|---|
| Dữ liệu trên thẻ (như đề tài) | Hồ sơ mã hóa, số dư | Dùng được khi mất mạng; chủ thẻ giữ dữ liệu của mình | Đồng bộ khó; mất thẻ phải cấp lại dữ liệu |
| Thẻ chỉ là "chìa khóa" | Khóa để xác thực; dữ liệu trên máy chủ | Dễ cập nhật, dễ thu hồi | Cần mạng; máy chủ là điểm tập trung rủi ro |

Ở Việt Nam, nhiều nơi khám bệnh đã cho dùng căn cước gắn chip / ứng dụng định danh thay thẻ bảo hiểm y tế giấy để tra cứu: nghiêng về hướng "thẻ là chìa khóa".

## 10. Tự kiểm tra

1. Thẻ ngân hàng chip chống chép thẻ bằng cơ chế nào, giống lệnh nào của đề tài?
2. SIM xác thực đối xứng, đề tài xác thực bất đối xứng: mỗi cách lợi gì, hại gì?
3. Hộ chiếu điện tử có những cơ chế nào mà đề tài chưa có?
4. Vì sao thẻ gửi xe chỉ đọc UID là không an toàn? Thẻ sinh viên của nhóm khác ở đâu?
5. HTTPS dùng những viên gạch mật mã nào, theo thứ tự nào?
6. Token chữ ký số giống đề tài ở đâu, khác ở đâu?
7. "Dữ liệu trên thẻ" và "thẻ là chìa khóa": đề tài chọn hướng nào, vì sao?
