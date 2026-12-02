# Kiến thức nền: thẻ thông minh, mật mã, luồng hệ thống, ứng dụng thực tế

> Soạn 02/12/2026. Thư mục này xây kiến thức **từ gốc**: con chip → Java Card → mật mã → luồng của chính hệ thống thẻ sinh viên → người ta dùng ngoài đời thế nào → sự cố có thật → mô hình đe dọa → nhìn mỗi ý từ nhiều góc.
> Khác với [bao-cao/](../bao-cao/README.md) (chuẩn bị từng đợt báo cáo, phân tích từng bài thực hành, có thực nghiệm), ở đây là **bản đồ kiến thức**; chỗ nào cần chi tiết thì trỏ sang `bao-cao/`.
> Nguồn: tài liệu của cô ([smart/docs/](../smart/docs/README.md)); phần ngoài tài liệu ghi **[Thêm]**. Số liệu trong hình và bài viết là kết quả **chạy thật** trên máy soạn (thẻ giả lập jCardSim, Java 21, OpenSSL 3.5.9).

## Đọc theo thứ tự

| # | File | Nội dung | Thời gian đọc |
|---|---|---|---|
| 01 | [01-the-thong-minh-va-java-card.md](01-the-thong-minh-va-java-card.md) | Chip có gì, Java Card, JCRE, vòng đời applet, APDU, PC/SC, một lệnh đi trọn vòng (hình 1, 2) | 20 phút |
| 02 | [02-mat-ma-nen-tang.md](02-mat-ma-nen-tang.md) | Mục tiêu bảo mật, công cụ nào cho mục tiêu nào, cây chọn công cụ, đối xứng/bất đối xứng, quản lý khóa, gốc tin cậy, tên các kiểu tấn công (hình 5, 6, 9) | 25 phút |
| 03 | [03-luong-he-thong.md](03-luong-he-thong.md) | Vòng đời thẻ sinh viên từ cài applet tới mất thẻ, dữ liệu nằm đâu dạng gì, bài thực hành nằm ở bước nào (hình 3, 4, 7, 8, 10) | 25 phút |
| 04 | [04-ung-dung-thuc-te.md](04-ung-dung-thuc-te.md) | Thẻ ngân hàng EMV, SIM, hộ chiếu / căn cước gắn chip, token chữ ký số, FIDO2, thẻ gửi xe, HTTPS, chat mã hóa đầu cuối, thẻ bệnh nhân — đối chiếu với đề tài | 25 phút |
| 05 | [05-su-co-va-bai-hoc.md](05-su-co-va-bai-hoc.md) | 10 sự cố có thật (MIFARE Classic, ROCA, Debian RNG, PS3, SHAttered, Heartbleed, padding oracle, "Chip and PIN is broken"…) và bài học cho đề tài | 20 phút |
| 06 | [06-mo-hinh-de-doa.md](06-mo-hinh-de-doa.md) | Tài sản, kẻ tấn công, 20 đe dọa với biện pháp và rủi ro còn lại, STRIDE, thứ tự ưu tiên sửa | 15 phút |
| 07 | [07-nhieu-goc-nhin.md](07-nhieu-goc-nhin.md) | **10 ý cốt lõi × 7 góc nhìn** (sinh viên, kẻ tấn công, lập trình viên, nhà trường, lý thuyết, cách khác, nếu bỏ đi) | 30 phút |
| 08 | [08-thuat-ngu.md](08-thuat-ngu.md) | Thuật ngữ Việt – Anh | tra cứu |
| — | [hinh-minh-hoa.md](hinh-minh-hoa.md) | **10 hình** kèm chú thích chi tiết: đọc hình thế nào, ý chính, hiểu sai thường gặp, câu hỏi | 30 phút |

## Bản đồ 10 hình

| Hình | Nội dung | Trong file |
|---|---|---|
| [1](hinh/h01-cau-truc-chip.svg) | Bên trong thẻ thông minh | 01 |
| [2](hinh/h02-duong-di-apdu.svg) | Đường đi một lệnh APDU | 01 |
| [3](hinh/h03-vong-doi-the.svg) | Máy trạng thái thẻ và PIN | 03 |
| [4](hinh/h04-cay-khoa-dek-kek.svg) | Cây khóa PIN → KEK → DEK → dữ liệu | 03 |
| [5](hinh/h05-che-do-cbc-ecb.svg) | ECB và CBC | 02 |
| [6](hinh/h06-chu-ky-so.svg) | Chữ ký số: tạo và thẩm định | 02 |
| [7](hinh/h07-dang-ky-xac-thuc.svg) | Đăng ký và thử thách – phản hồi | 03 |
| [8](hinh/h08-giao-dich-tru-tien.svg) | Thẻ trừ tiền, rút thẻ giữa chừng | 03 |
| [9](hinh/h09-trao-doi-khoa-nhom.svg) | Chat nhóm mã hóa đầu cuối, kẻ đứng giữa | 02 |
| [10](hinh/h10-bo-nho-ben-tam.svg) | Bộ nhớ bền / tạm của applet | 03 |

**Xem hình**: trong VS Code mở file `.md` rồi bấm `Ctrl+Shift+V` (xem trước Markdown); hoặc mở thẳng file `.svg` bằng trình duyệt. Hình là SVG (chữ, không phải ảnh chụp), phóng to không vỡ; sửa được bằng trình soạn thảo văn bản.

## Ba câu hỏi "xương sống" (đọc xong phải trả lời được)

1. **Một lệnh đi đâu?** Nút bấm → `CardClient` → PC/SC → JCRE → `process` → trả SW (hình 2).
2. **Bí mật nằm đâu, bảo vệ bằng gì?** PIN: băm + giới hạn 3 lần; thông tin: AES bằng DEK, DEK bọc bằng khóa từ PIN; khóa RSA: không rời chip; sổ sách: chữ ký + bộ đếm; phiên: RAM (hình 4, 10).
3. **Còn yếu ở đâu?** Đọc được EEPROM thì dò PIN; CSDL là gốc tin cậy; đường APDU chưa mã hóa; thẻ chưa phân biệt thu ngân; CBC không MAC (06, 05).

## Liên kết sang phần khác

| Muốn | Xem |
|---|---|
| Chuẩn bị từng đợt báo cáo, câu hỏi theo đợt | [bao-cao/README.md](../bao-cao/README.md) |
| Phân tích sâu từng bài thực hành + thực nghiệm | [bao-cao/thuc-hanh/](../bao-cao/thuc-hanh/README.md) |
| Luồng tới từng byte, từng dòng mã | [bao-cao/luong.md](../bao-cao/luong.md) |
| Thiết kế gốc của đề tài | [03-thiet-ke.md](../03-thiet-ke.md) |
| Ngân hàng 74 câu vấn đáp | [05-on-tap-van-dap.md](../05-on-tap-van-dap.md) |

## Kiểm tra đã làm khi soạn

| Kiểm | Kết quả |
|---|---|
| 10 hình chụp lại bằng Chrome chạy ẩn, xem từng ảnh | chữ không đè, không tràn khung (đã sửa 4 hình sau lần chụp đầu) |
| Số liệu trong hình (khối mã ECB/CBC, cấu trúc chữ ký, vân tay khóa, khóa nhóm) | lấy từ lần chạy thật ngày 02/12/2026 |
| Số dòng mã trích trong hình và bài | đối chiếu với `StudentCard.java` hiện tại (861 dòng) |
| Liên kết và ảnh trong các file `.md` | kiểm bằng script: mọi file, tiêu đề, số dòng đều tồn tại |
| Sự cố thực tế (mục 05) | chỉ nêu các vụ đã công bố rộng rãi, có tên / mã CVE để tự tra |
