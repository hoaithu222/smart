# Bài thực hành → đề tài: cốt lõi, quy tắc chọn, câu hỏi

> Soạn 02/12/2026. Mỗi file trả lời 5 câu: **bài này dạy điều cốt lõi gì**, **có những loại/khái niệm nào**, **chọn cái nào trong tình huống nào**, **đề tài áp vào ở dòng mã nào**, **cô hỏi gì**.
> Không lặp lại phân tích từng dòng mã của bài thực hành (đã có ở [thuc-hanh/phan-tich/](../../thuc-hanh/phan-tich/README.md)) và hỏi đáp TH4, TH5 ([TH4](../../thuc-hanh/TH4-cau-hoi-install.md), [TH5](../../thuc-hanh/TH5-cau-hoi-chia-se.md)); file ở đây trỏ về các chỗ đó.

| Bài | File | Câu hỏi trọng tâm |
|---|---|---|
| TH1 | [th1-trao-doi-du-lieu.md](th1-trao-doi-du-lieu.md) | Gửi dữ liệu xuống thẻ và nhận về thế nào? Bộ đệm APDU, 4 case, `setIncomingAndReceive`/`receiveBytes`, 3 cách gửi, SW. APDU thường và mở rộng |
| TH2 | [th2-doi-tuong-ben-tam.md](th2-doi-tuong-ben-tam.md) | Có mấy loại đối tượng? Tạm có 2 kiểu. **Chọn bền hay tạm, RESET hay DESELECT**; từng trường của `StudentCard` thuộc loại nào |
| TH3 | [th3-nguyen-to-giao-dich.md](th3-nguyen-to-giao-dich.md) | Nguyên tử khác giao dịch; cái gì được hoàn tác; **thẻ trừ tiền**: rút thẻ ở từng thời điểm thì sao |
| TH4 | [th4-install-aid.md](th4-install-aid.md) | Vì sao tạo đối tượng lúc cài; tham số cài đặt; 3 loại AID; **bán applet cho nhiều đơn vị**, cài lại AID |
| TH5 | [th5-chia-se-tuong-lua.md](th5-chia-se-tuong-lua.md) | Bối cảnh, tường lửa; **nhiều package nhiều applet** ai thấy ai; Shareable; vì sao đề tài một applet |
| TH6 | [th6-mat-ma.md](th6-mat-ma.md) | Băm / AES / RSA / chữ ký / xác thực / số ngẫu nhiên; **lưu băm PIN chứ không mã hóa**; bất đối xứng, lộ khóa bí mật; bản đồ mật mã của đề tài |
| TH6 (sâu) | [aes-va-trao-doi-khoa.md](aes-va-trao-doi-khoa.md) | **AES và trao đổi khóa**: vì sao RSA chậm (đo ≈ 2 500 lần), PIN 6 số thành khóa 16 byte (KDF, dò 0,25 giây vs 4,7 giờ), ECB/CBC/CTR/GCM và sửa 1 bit, **đệm và "xóa số 0"**, chat nhóm mã hóa đầu cuối, Diffie–Hellman, kẻ đứng giữa |
| TH6 (sâu) | [dang-ky-xac-thuc.md](dang-ky-xac-thuc.md) | **Đăng ký lưu mã thẻ + khóa công khai, đăng nhập bằng thử thách – phản hồi**: từng bước theo mã thật, vì sao an toàn, 8 tình huống tấn công đã chạy, giới hạn (sửa CSDL, chuyển tiếp, chưa có kênh bảo mật), so với mật khẩu / MAC / FIDO2 |
| TH6 (sâu) | [chu-ky-so.md](chu-ky-so.md) | **Chữ ký số theo hướng học thuật**: mô hình `(Gen, Sign, Vrfy)`, toán RSA + ví dụ số nhỏ, vì sao băm và đệm, cô ký văn bản gửi anh Dũng, **người khác thêm "d"**, **có chối bỏ được không**; đã chạy thật bằng Node, Java, OpenSSL |

## Một sợi chỉ nối 6 bài trong đề tài

```text
TH4  cài applet: tham số = PIN quản trị; tạo HẾT đối tượng; register cuối
TH1  phần mềm gửi APDU (CLA B0, LV/TLV) → bộ đệm APDU → process → switch INS
TH2  phiên PIN = cờ OwnerPIN (RAM) + khóa DEK tạm (RAM); số dư, băm PIN, bản mã: bền (EEPROM)
TH6  PIN lưu băm có salt; thông tin mã AES bằng DEK; DEK bọc bằng khóa sinh từ PIN; RSA sinh trên thẻ, ký
TH3  trừ tiền: kiểm trước, rồi số dư + bộ đếm + nhật ký trong một giao dịch; đổi PIN: bọc DEK + băm PIN trong một giao dịch
TH5  một applet, không mở cửa qua tường lửa; nếu mở rộng thì SIO riêng + kiểm AID + externalAccess
```

Trình tự ôn đề xuất: TH1 → TH2 → TH3 (đủ cho Lần 1) → TH4 → TH6 (Lần 2) → TH5. Mỗi file có mục "Nếu… thì…" để tự kiểm hiểu thật hay học thuộc.
