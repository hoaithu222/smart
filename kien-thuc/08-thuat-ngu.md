# 08 · Thuật ngữ Việt – Anh

> Dùng khi đọc tài liệu tiếng Anh hoặc khi cô hỏi tên gọi chuẩn. Cột "Ở đâu" trỏ tới file giải thích kỹ.

| Tiếng Việt | Tiếng Anh | Nghĩa ngắn | Ở đâu |
|---|---|---|---|
| Thẻ thông minh | smart card | thẻ có chip vi xử lý | [01](01-the-thong-minh-va-java-card.md) |
| Đầu đọc | card reader, terminal | thiết bị nói chuyện với thẻ | 01 |
| Lệnh / phản hồi APDU | command / response APDU | đơn vị trao đổi với thẻ | 01, [TH1](../bao-cao/thuc-hanh/th1-trao-doi-du-lieu.md) |
| Từ trạng thái | status word (SW1 SW2) | 2 byte kết quả, `90 00` = thành công | 01 |
| Bộ đệm APDU | APDU buffer | mảng RAM của JCRE chứa lệnh | TH1 |
| Môi trường chạy Java Card | JCRE (Java Card Runtime Environment) | máy ảo + thư viện + dịch vụ trên thẻ | 01 |
| Định danh ứng dụng | AID (Application Identifier) | 5–16 byte = RID + PIX | [TH4](../bao-cao/thuc-hanh/th4-install-aid.md) |
| Đối tượng bền | persistent object | nằm EEPROM, giữ khi mất điện | [TH2](../bao-cao/thuc-hanh/th2-doi-tuong-ben-tam.md) |
| Đối tượng tạm | transient object | nội dung nằm RAM | TH2 |
| Thao tác nguyên tử | atomic operation | xong hẳn hoặc không | [TH3](../bao-cao/thuc-hanh/th3-nguyen-to-giao-dich.md) |
| Giao dịch | transaction | gom nhiều lần ghi thành một khối nguyên tử | TH3 |
| "Xé thẻ" | card tearing | rút thẻ giữa lúc đang ghi | TH3 |
| Tường lửa applet | applet firewall | chặn truy cập giữa các bối cảnh | [TH5](../bao-cao/thuc-hanh/th5-chia-se-tuong-lua.md) |
| Bối cảnh | context | vùng đối tượng của một package | TH5 |
| Đối tượng giao diện chia sẻ | SIO (Shareable Interface Object) | cửa gọi qua tường lửa | TH5 |
| Hàm băm | hash function | đầu vào bất kỳ → giá trị cố định, một chiều | [02](02-mat-ma-nen-tang.md) |
| Xung đột băm | hash collision | hai đầu vào cùng giá trị băm | 02, [05](05-su-co-va-bai-hoc.md) |
| Muối | salt | giá trị ngẫu nhiên trộn vào khi băm | 02 |
| Hàm dẫn xuất khóa | KDF (Key Derivation Function) | biến PIN / bí mật thành khóa | [AES](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md) |
| Mật mã khóa bí mật / đối xứng | symmetric cryptography | một khóa cho mã và giải | 02 |
| Mã khối | block cipher | mã từng khối cố định (AES: 16 byte) | AES |
| Chế độ mã | mode of operation | ECB, CBC, CTR, GCM | AES |
| Vector khởi tạo | IV (Initialization Vector) | giá trị đầu cho CBC | AES |
| Số dùng một lần | nonce | giá trị không bao giờ lặp | AES, 05 |
| Đệm | padding | thêm byte cho tròn khối | AES |
| Mã xác thực thông điệp | MAC (Message Authentication Code) | chống sửa, khóa chung | 02 |
| Mã có xác thực | AEAD (vd AES-GCM) | vừa bí mật vừa chống sửa | AES |
| Mật mã khóa công khai / bất đối xứng | public-key / asymmetric cryptography | cặp khóa công khai – bí mật | 02 |
| Chữ ký số | digital signature | ký bằng khóa bí mật, kiểm bằng khóa công khai | [chữ ký số](../bao-cao/thuc-hanh/chu-ky-so.md) |
| Chống chối bỏ | non-repudiation | người ký không chối được | chữ ký số |
| Chứng thư số | digital certificate (X.509) | gắn danh tính với khóa công khai, do CA ký | chữ ký số |
| Tổ chức chứng thực | CA (Certificate Authority) | bên cấp chứng thư | chữ ký số |
| Hạ tầng khóa công khai | PKI | CA + chứng thư + thu hồi | chữ ký số |
| Thử thách – phản hồi | challenge–response | chứng minh có khóa mà không lộ khóa | [đăng ký – xác thực](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md) |
| Bọc khóa | key wrapping | mã một khóa bằng khóa khác | AES, [03](03-luong-he-thong.md) |
| Khóa mã dữ liệu / khóa bọc khóa | DEK / KEK | đề tài: DEK ngẫu nhiên, KEK từ PIN | 03 |
| Trao khóa | key transport | gửi khóa bọc bằng khóa công khai người nhận | AES |
| Thỏa thuận khóa | key agreement (Diffie–Hellman) | hai bên tự tính ra khóa chung | AES |
| Bí mật chuyển tiếp | forward secrecy | lộ khóa dài hạn không giải được phiên cũ | AES |
| Mã hóa đầu cuối | end-to-end encryption | chỉ các đầu có khóa | AES, [04](04-ung-dung-thuc-te.md) |
| Kẻ đứng giữa | man-in-the-middle (MITM) | chen vào giữa, tráo khóa / sửa tin | AES, 05 |
| Tấn công phát lại | replay attack | gửi lại thông điệp cũ hợp lệ | 02 |
| Tấn công chuyển tiếp | relay attack | chuyển tin giữa thẻ thật ở xa và đầu đọc | đăng ký – xác thực |
| Tấn công kênh kề | side-channel attack | đo thời gian, điện năng để đoán khóa | 05 |
| Gốc tin cậy | trust anchor | thứ phải tin mà không chứng minh bằng mật mã | 02, 06 |
| Chứng thực thiết bị | attestation | nhà sản xuất ký khóa của thiết bị | đăng ký – xác thực |
| Cá nhân hóa | personalization | nạp dữ liệu riêng cho từng thẻ | TH4 |
| Mô hình đe dọa | threat model | ai tấn công, bằng gì, chặn ở đâu | [06](06-mo-hinh-de-doa.md) |
