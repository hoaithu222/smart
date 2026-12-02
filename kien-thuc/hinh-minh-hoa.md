# Hình minh họa và chú thích chi tiết

> 10 hình vẽ bằng SVG trong thư mục [hinh/](hinh/), mở được trong VS Code (Ctrl+Shift+V để xem trước Markdown) và trên GitHub. Mọi số liệu trong hình là **kết quả chạy thật** ngày 02/12/2026 (thẻ giả lập, Java 21, OpenSSL 3.5.9); số dòng mã trỏ vào [StudentCard.java](../code/applet/src/sinhvien/StudentCard.java) bản hiện tại. Mỗi hình đã được chụp lại bằng trình duyệt chạy ẩn để kiểm chữ không đè, không tràn khung.
> Mỗi chú thích gồm: **đọc hình thế nào**, **ý chính phải nhớ**, **hiểu sai thường gặp**, **câu hỏi có thể bị hỏi**.

## Hình 1. Bên trong một thẻ thông minh

![Hình 1. Cấu trúc chip](hinh/h01-cau-truc-chip.svg)

**Đọc hình**: khung xám lớn là con chip. Sáu khối đánh số: ① CPU chạy máy ảo và applet; ② bộ đồng xử lý mật mã làm phép tính số lớn; ③ ROM chứa hệ điều hành, máy ảo, thư viện (ghi lúc sản xuất); ④ EEPROM chứa dữ liệu **bền**; ⑤ RAM chứa dữ liệu **tạm**; ⑥ cổng I/O nối với đầu đọc. Danh sách trong ④ và ⑤ là dữ liệu của **đề tài** nằm ở đâu.

**Ý chính**:
- Đầu đọc **không đọc thẳng bộ nhớ**; nó gửi lệnh, chip tự quyết trả gì. Đây là gốc của mọi tính năng bảo mật: PIN so trong chip, khóa không ra ngoài.
- Thẻ **không có pin, không có đồng hồ** → rút thẻ là mất điện giữa chừng (cần giao dịch, TH3); thời gian phải do máy tính gửi.
- EEPROM giữ khi mất điện nhưng ghi chậm, có giới hạn số lần ghi; RAM nhanh nhưng mất khi rút thẻ → nền tảng của TH2.

**Hiểu sai thường gặp**: "thẻ lưu dữ liệu như USB nên ai cũng đọc được". Sai: không có lệnh nào đọc thẳng EEPROM; muốn lấy phải mổ chip (phần cứng thẻ thật có chống).

**Câu hỏi**: Ba loại bộ nhớ chứa gì? Vì sao thẻ cần bộ đồng xử lý mật mã? Vì sao thời gian biên nhận do máy tính gửi?

## Hình 2. Một lệnh APDU đi từ nút bấm tới dòng mã trong thẻ

![Hình 2. Đường đi APDU](hinh/h02-duong-di-apdu.svg)

**Đọc hình**: đọc từ trên xuống theo mũi tên xanh dương bên trái (lệnh), rồi từ dưới lên theo mũi tên xanh lá bên phải (phản hồi). Ba vùng màu: máy tính (①–④), hệ điều hành + đầu đọc (⑤), thẻ (⑥–⑦). Ô trái là lệnh thật dạng byte; ô phải là trạng thái thẻ trả về và chữ hiện trên giao diện.

**Ý chính**:
- Mỗi lớp làm **một việc**: ① không đơ giao diện; ② ghép byte; ③ ghi nhật ký nhưng **che PIN**; ④ chọn kênh thật hay giả lập; ⑤ PC/SC của Windows; ⑥ JCRE đưa lệnh vào **bộ đệm APDU**; ⑦ applet xử lý.
- Thẻ trả lỗi bằng **SW** (`63 C2`), không bằng chữ; phần mềm dịch SW thành tiếng Việt.
- PIN được **băm và so trong chip**; máy tính không bao giờ biết PIN đúng là gì.

**Hiểu sai thường gặp**: "phần mềm kiểm PIN rồi báo cho thẻ". Ngược lại: thẻ kiểm, phần mềm chỉ hiển thị.

**Câu hỏi**: Kể các lớp một APDU đi qua. Vì sao Nhật ký APDU phải che PIN? `90 00` do ai thêm vào?

## Hình 3. Máy trạng thái của thẻ và của PIN

![Hình 3. Máy trạng thái](hinh/h03-vong-doi-the.svg)

**Đọc hình**: ba trạng thái lớn của thẻ (BLANK vàng, ACTIVE xanh, LOCKED đỏ) nối bằng mũi tên ghi tên lệnh. Bên trong ACTIVE có ba trạng thái của PIN. Mũi tên đỏ = đi tới trạng thái xấu hơn; xanh = khôi phục. Khung trái: giới hạn số lần sai và lý do bộ đếm phải bền.

**Ý chính**:
- Thẻ trắng (BLANK) chỉ thành ACTIVE qua `INIT_CARD`, và lệnh này **cần PIN quản trị**.
- `state = ACTIVE` được ghi **sau cùng** khi phát hành: rút thẻ giữa chừng thì vẫn BLANK, làm lại được.
- PIN có vòng riêng: sai 3 lần → khóa (`69 83`, kể cả nhập đúng sau đó); PUK mở lại **không mất dữ liệu**.
- PUK sai 5 lần → **cả thẻ** LOCKED; chỉ quản trị mở (`SET_LOCK 00`).
- Rút thẻ / bỏ chọn → về "chưa xác thực" (phiên nằm trong RAM).

**Hiểu sai thường gặp**: "khóa PIN thì phải phát hành lại thẻ". Sai: PUK mở lại, dữ liệu còn nguyên (đã chạy: lệnh 25–34 của kịch bản Lần 1).

**Câu hỏi**: Thẻ ở trạng thái nào thì lệnh nào bị chặn? Vì sao bộ đếm phải giảm trước khi so? Khác nhau giữa "PIN khóa" và "thẻ LOCKED"?

## Hình 4. Cây khóa của thẻ: PIN → KEK → DEK → dữ liệu

![Hình 4. Cây khóa DEK/KEK](hinh/h04-cay-khoa-dek-kek.svg)

**Đọc hình**: trái → phải. Đầu vào vàng (PIN, PUK) và tím (salt) đi qua hai hộp KDF miền `'K'` thành hai KEK (khóa tạm trong RAM). DEK (đỏ, ngẫu nhiên thật) được **bọc** hai lần thành `dekByPin`, `dekByPuk` (xanh, lưu EEPROM). DEK đi xuống mã dữ liệu (xanh dương). Khung xám trái dưới là nhánh **kiểm PIN** riêng (miền `'P'`).

**Ý chính**:
- "Khóa sinh từ PIN" = **KEK**; khóa thật sự mã dữ liệu = **DEK** ngẫu nhiên 128 bit.
- Đổi PIN: chỉ bọc lại DEK + đổi băm (một giao dịch), **không** mã lại 8 KB dữ liệu.
- Quên PIN: PUK mở bản bọc thứ hai.
- Miền `'P'` (kiểm PIN) khác miền `'K'` (KEK): biết giá trị kiểm PIN không suy ra được khóa.
- Không có PIN/PUK thì không có KEK → không mở được DEK → không đọc được dữ liệu.

**Hiểu sai thường gặp**: "PIN 6 số thành khóa 16 byte thì mạnh như khóa 16 byte". Sai: chỉ có 10⁶ khả năng; bảo vệ thật nằm ở giới hạn 3 lần thử và việc thẻ không cho đọc dữ liệu ([aes-va-trao-doi-khoa mục 3](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#3-khóa-sinh-từ-pin-pin-6-số-làm-sao-thành-khóa-16-byte)).

**Câu hỏi**: Vì sao không mã thẳng bằng KEK? Vì sao bọc DEK bằng ECB mà dữ liệu bằng CBC? Vì sao hai miền `'P'`, `'K'`?

## Hình 5. Chế độ ECB và CBC

![Hình 5. ECB và CBC](hinh/h05-che-do-cbc-ecb.svg)

**Đọc hình**: cùng bản rõ 3 khối `AAAA…`, cùng khóa. Hàng trên ECB: mỗi khối đi thẳng qua AES → 3 khối mã **giống hệt** (đỏ). Hàng dưới CBC: mỗi khối rõ được XOR (⊕) với khối mã **trước đó** (khối đầu XOR với IV) rồi mới qua AES → 3 khối mã **khác nhau** (xanh). Các giá trị hex là kết quả chạy thật.

**Ý chính**:
- ECB lộ cấu trúc (khối rõ giống → khối mã giống). Chỉ dùng cho dữ liệu đúng 1 khối ngẫu nhiên (bọc DEK).
- CBC giấu cấu trúc nhờ chuỗi XOR; cần IV ngẫu nhiên, không lặp.
- Cả hai đều **không chống sửa**: lật 1 bit khối mã CBC → khối đó thành rác, khối sau lật đúng bit đó, không ai biết (đã chạy).

**Hiểu sai thường gặp**: "đã mã hóa thì không ai sửa được". Sai: cần MAC hoặc GCM (Java Card 2.2.2 không có GCM; đề tài ghi là điểm yếu F-13).

**Câu hỏi**: Viết công thức CBC. IV có bí mật không? Vì sao đề tài chọn CBC cho ảnh?

## Hình 6. Chữ ký số: tạo và thẩm định

![Hình 6. Chữ ký số](hinh/h06-chu-ky-so.svg)

**Đọc hình**: dải cam = **tạo** chữ ký (chỉ người có khóa bí mật làm được): thông điệp → băm → đóng khuôn PKCS#1 v1.5 → lũy thừa với `d` → σ. Dải xanh = **thẩm định** (ai có khóa công khai cũng làm được): băm lại thông điệp nhận được, mở σ bằng `e`, so hai khuôn. Dòng nâu dưới dải cam: cấu trúc thật thấy được khi mở chữ ký của thẻ.

**Ý chính**:
- Bảo đảm **toàn vẹn, nguồn gốc, chống chối bỏ**; **không** bảo đảm bí mật và tính mới.
- Băm trước vì RSA chỉ ký số nhỏ hơn n và chậm; RSA "trần" còn bị giả mạo (đã chạy ví dụ số nhỏ).
- Thêm 1 chữ "d" vào văn bản → băm đổi 131/256 bit → không hợp lệ.
- Ký 2 lần cùng thông điệp ra cùng chữ ký → chống phát lại phải nhờ nonce / bộ đếm / challenge.

**Hiểu sai thường gặp**: "chữ ký số = mã hóa bằng khóa bí mật nên giữ được bí mật". Sai: ai có khóa công khai cũng "mở" được; chữ ký không che nội dung.

**Câu hỏi**: Quy trình tạo và kiểm? Vì sao băm trước? Chữ ký có chống chối bỏ được không? ([chu-ky-so.md](../bao-cao/thuc-hanh/chu-ky-so.md))

## Hình 7. Đăng ký và xác thực bằng thử thách – phản hồi

![Hình 7. Đăng ký và xác thực](hinh/h07-dang-ky-xac-thuc.svg)

**Đọc hình**: ba cột dọc (thẻ, phần mềm, CSDL), thời gian chạy từ trên xuống. Pha 1 (cam): đăng ký một lần, thẻ sinh cặp khóa, CSDL lưu khóa công khai. Pha 2 (xanh): mỗi lần cắm thẻ, thẻ xưng mã SV → phần mềm lấy khóa **từ CSDL** → gửi challenge ngẫu nhiên → thẻ ký → phần mềm kiểm.

**Ý chính**:
- Khóa bí mật **không bao giờ** đi qua đường truyền; CSDL chỉ có khóa công khai (lộ CSDL không giả được thẻ).
- Mã SV là danh tính **tự xưng**; bằng chứng là chữ ký trên challenge **mới**.
- Khóa kiểm lấy từ CSDL, không từ thẻ (thẻ giả cũng tự đưa được khóa).
- Hai chỗ bị vượt qua khi chạy thử: challenge cố định; CSDL bị sửa.

**Hiểu sai thường gặp**: "đọc mã SV trên thẻ khớp CSDL là thẻ thật". Sai: chép mã SV rất dễ (giống thẻ gửi xe chỉ đọc UID).

**Câu hỏi**: Đăng ký lưu gì? Vì sao challenge phải ngẫu nhiên? Gốc tin cậy là gì? ([dang-ky-xac-thuc.md](../bao-cao/thuc-hanh/dang-ky-xac-thuc.md))

## Hình 8. Thẻ trừ tiền và rút thẻ giữa chừng

![Hình 8. Giao dịch trừ tiền](hinh/h08-giao-dich-tru-tien.svg)

**Đọc hình**: hàng trên là 5 bước của lệnh PAY trên thẻ. Dải vàng dưới ①–③: kiểm hết điều kiện trước khi đụng vào dữ liệu ví. Khối xanh ④: giao dịch nguyên tử. Năm tia sét A–E là thời điểm rút thẻ; bảng dưới cho biết thẻ và CSDL ra sao ở từng thời điểm. Khung đỏ cuối: chuyện gì xảy ra nếu bỏ giao dịch.

**Ý chính**:
- **Kiểm rồi mới ghi**: mọi lỗi (PIN, số tiền, số dư) nằm trước `beginTransaction`.
- Rút thẻ **giữa** giao dịch (C): JCRE hoàn tác, như chưa trả.
- Rút thẻ **sau commit, trước biên nhận** (D): thẻ đã trừ, CSDL chưa có → màn Ví phát hiện, không tự ghi bù (F-08).
- Bộ đếm PIN (B) **không** bị giao dịch hoàn tác → không lợi dụng hủy giao dịch để thử PIN.

**Hiểu sai thường gặp**: "giao dịch bảo vệ cả biến cục bộ và mảng tạm". Sai: chỉ bộ nhớ bền được hoàn tác.

**Câu hỏi**: Rút thẻ ở từng thời điểm thì sao? Bỏ giao dịch thì sao? Vì sao ký biên nhận sau commit? ([th3-nguyen-to-giao-dich.md](../bao-cao/thuc-hanh/th3-nguyen-to-giao-dich.md))

## Hình 9. Chat nhóm mã hóa đầu cuối và trao đổi khóa

![Hình 9. Trao đổi khóa nhóm chat](hinh/h09-trao-doi-khoa-nhom.svg)

**Đọc hình**: trái → phải. Cô sinh khóa nhóm K, bọc K bằng khóa công khai của **từng** bạn, gửi qua máy chủ chat (giữa, chỉ chuyển tiếp). Mỗi bạn mở gói của mình bằng khóa bí mật. Khung đỏ dưới: kẻ đứng giữa tráo khóa công khai. Khung xám cuối: các lưu ý thêm.

**Ý chính**:
- Khóa công khai dùng để **trao** khóa AES; AES mã tin nhắn (nhanh hơn ≈ 2 500 lần).
- Kẻ nghe trộm **thụ động** (kể cả máy chủ) thấy hết gói và bản mã vẫn không mở được.
- Kẻ **chủ động** tráo khóa công khai thì đọc được → phải so vân tay khóa / dùng chứng thư.
- Xóa thành viên phải đổi khóa nhóm; bọc bằng RSA không có bí mật chuyển tiếp (DH tạm thời thì có).

**Hiểu sai thường gặp**: "mã hóa đầu cuối thì không ai tấn công được". Sai: kẻ đứng giữa lúc trao khóa công khai, hoặc chiếm thiết bị đầu cuối.

**Câu hỏi**: Vì sao không dùng RSA mã luôn tin nhắn? Bắt được gói trao khóa có làm gì được không? ([aes-va-trao-doi-khoa mục 6](../bao-cao/thuc-hanh/aes-va-trao-doi-khoa.md#6-trao-đổi-khóa-khóa-công-khai-giải-bài-toán-chia-sẻ-khóa))

## Hình 10. Dữ liệu của applet nằm ở đâu, sống tới khi nào

![Hình 10. Bộ nhớ bền và tạm](hinh/h10-bo-nho-ben-tam.svg)

**Đọc hình**: ba cột trên: bền (EEPROM), tạm `CLEAR_ON_RESET`, tạm `TRANSIENT_DESELECT`; mỗi cột liệt kê đúng trường của `StudentCard` và **vì sao** chọn loại đó. Khung xanh: những thứ ở RAM nhưng không phải "đối tượng tạm". Bảng cuối: sự kiện nào xóa loại nào.

**Ý chính**:
- Câu hỏi quyết định: "rút thẻ / chuyển applet thì dữ liệu này còn hay mất?".
- Bộ đếm sai PIN, `objLen` **phải bền**; khóa phiên DEK, cờ đã nhập PIN **phải tạm**.
- `tmp` là `CLEAR_ON_RESET` vì hàm tạo dùng nó **lúc cài** (applet chưa được chọn).
- Giao dịch chỉ hoàn tác bộ nhớ bền.

**Hiểu sai thường gặp**: "biến `byte x` khai báo trong applet là tạm". Sai: chỉ mảng mới tạm được; trường đơn luôn bền.

**Câu hỏi**: Có mấy loại đối tượng? Chọn loại nào cho bộ đếm sai PIN, khóa phiên, bộ đệm nhập? ([th2-doi-tuong-ben-tam.md](../bao-cao/thuc-hanh/th2-doi-tuong-ben-tam.md))
