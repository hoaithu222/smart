# 07 – Demo và vấn đáp: chuẩn bị cho buổi báo cáo 04/01/2027

> Thư mục này trả lời yêu cầu **R10** của cô (ghi chú tay và buổi học 16/12/2026): **báo cáo 15–20 phút, không slide, chỉ demo phần mềm**, rồi **vấn đáp khoảng 45 câu**, có thể bị **bảo sửa code ngay**; trước đó còn một buổi **quiz khoảng 40 câu, 30 phút**. Thư mục cũng đáp lại ý "**demo nhiều trường hợp**" (nhiều thẻ, nhiều vai trò, nhiều kiểu lỗi).
>
> Ba file con là ba "bài tập": **kịch bản demo** (làm), **45 câu vấn đáp** (nói), **40 câu quiz** (chọn). Bài sửa code nằm ở [../08-huong-dan-sua-code/README.md](../08-huong-dan-sua-code/README.md). Bản đồ cả bộ tài liệu: [../README.md](../README.md).

## 1. Sáng 04/01/2027, chuyện sẽ diễn ra thế nào

Bạn bước vào phòng. Máy chiếu đã nối, phần mềm đã mở ở màn đăng nhập từ 5 phút trước. Cô nói: "Em bắt đầu đi, không slide." Một bạn giữ giờ bấm đồng hồ.

Bạn đăng nhập `admin`, cắm thẻ trắng, và **trong 17 phút** đi hết một vòng đời của một chiếc thẻ: thẻ ra đời với PIN mặc định, bị chặn vì chưa đổi PIN, được sinh viên đổi PIN, bị khóa vì gõ sai ba lần, được mở bằng PUK; rồi sinh viên mất cả PUK và quản trị cấp lại PIN mà ảnh vẫn còn nguyên; thẻ bị thử làm giả và phần mềm nhận ra; hai thẻ nữa được cấp liên tiếp; cuối cùng bạn mở CSDL cho cô xem ảnh nằm đó dưới dạng mã hóa, và nhật ký APDU với PIN bị che. Khoảng 3 phút còn lại để cô ngắt lời.

Sau đó cô **hỏi lần lượt** (khoảng 45 câu, người này hỏi người kia), có khi hỏi dồn, có khi bảo: "Đổi cho cô số lần sai PIN từ 3 lên 5." Bạn mở code, sửa đúng một dòng, chạy test, và giải thích vì sao có nhiều dòng test đỏ.

Còn trước đó, **một buổi sáng quiz** (28 hoặc 30/12, chờ cô chốt) 40 câu 4 đáp án trên wifi trường: ai thuộc bảng mã SW và con số của đồ án thì làm trong 20 phút.

Ba chuyện đó tương ứng ba file:

| File | Là gì | Dùng khi | Dài |
|---|---|---|---|
| [kich-ban-demo.md](kich-ban-demo.md) | Kịch bản **17 phút 15 giây** bấm giờ, 12 bước (B0–B11) bao trọn 10 nội dung cô yêu cầu; có câu nói gợi ý, chỗ cô hay ngắt, **kế hoạch B**, danh sách chuẩn bị trước giờ, chia vai, bộ SQL | Tập demo D1–D4 (xem lịch ở mục 3) | ~440 dòng |
| [van-dap-45-cau.md](van-dap-45-cau.md) | **45 câu** chia 5 nhóm × 9, mỗi câu có đáp án 20–30 giây, độ khó ★ đến ★★★ và "chứng minh bằng"; thêm **10 bài sửa code ngay** (S1–S10) | Luyện chéo, trả lời miệng | ~360 dòng |
| [quiz-on-tap.md](quiz-on-tap.md) | **40 câu** 4 đáp án có giải thích, mẹo làm quiz 30 phút, **bảng một trang cần thuộc** (chuỗi khóa, INS, SW, con số) | Trước buổi quiz | ~410 dòng |

![Hình 1. Đồng hồ demo](hinh/h01-dong-ho-demo-20-phut.svg)

## 2. Mười nội dung cô yêu cầu và bước demo tương ứng

![Hình 2. Yêu cầu của cô và bước demo](hinh/h02-yeu-cau-co-sang-buoc-demo.svg)

| # | Nội dung cô muốn thấy | Bước | Phút | Học sâu hơn ở |
|---|---|---|---|---|
| 1 | Phân quyền: 3 vai trò + chế độ sinh viên; ma trận "Bảo mật thẻ" | B1 (và B4, B6) | 0:45 | [01-phan-quyen](../01-phan-quyen/README.md) |
| 2 | Kiểm dữ liệu: sai ngày sinh, SĐT, CCCD, ảnh giả bị chặn, báo **mọi lỗi một lượt** | B2 | 2:30 | [06-validate-anh](../06-validate-anh/README.md) |
| 3 | Phát hành thẻ bằng PIN mặc định; số thẻ `KMA-…`; CCCD chỉ ở CSDL | B3, B9 | 4:15 | [05-phat-hanh-xac-thuc](../05-phat-hanh-xac-thuc/README.md), [02-du-lieu-the-va-csdl](../02-du-lieu-the-va-csdl/README.md) |
| 4 | Dùng thẻ khi chưa đổi PIN: bị chặn `6986`; đổi PIN lần đầu rồi dùng được | B4 | 6:00 | [04-pin-vong-doi](../04-pin-vong-doi/README.md) |
| 5 | Sai PIN 3 lần là khóa; mở bằng PUK | B5 | 8:15 | [04-pin-vong-doi](../04-pin-vong-doi/README.md) |
| 6 | Quên cả PUK: admin cấp lại PIN bằng khóa khôi phục; dữ liệu và ảnh còn nguyên | B6 | 10:00 | [03-khoa-ma-hoa-kdf](../03-khoa-ma-hoa-kdf/README.md) |
| 7 | Xác thực RSA challenge–response; thẻ giả bị từ chối | B7 | 11:45 | [05-phat-hanh-xac-thuc](../05-phat-hanh-xac-thuc/README.md) |
| 8 | Nhiều thẻ (cấp hàng loạt 2–3 thẻ) | B8 | 13:15 | [05-phat-hanh-xac-thuc](../05-phat-hanh-xac-thuc/README.md) |
| 9 | Mở CSDL: cột mới, ảnh mã hóa (SQL chạy được trên SQLite lẫn SQL Server) | B9 | 14:45 | [02-du-lieu-the-va-csdl](../02-du-lieu-the-va-csdl/README.md) |
| 10 | Nhật ký APDU với PIN bị che | B10 | 16:00 | [kich-ban-demo.md](kich-ban-demo.md) mục B10 |

Năm nhóm câu vấn đáp trỏ về các thư mục học như sau:

| Nhóm | Chủ đề | Thư mục học trước |
|---|---|---|
| 1 (câu 1–9) | Kiến trúc, phân quyền | [01](../01-phan-quyen/README.md), [08](../08-huong-dan-sua-code/README.md) (bản đồ ba lớp) |
| 2 (câu 10–18) | Mật mã: PBKDF2, DEK/KEK, escrow, AES, RSA | [03](../03-khoa-ma-hoa-kdf/README.md), [05](../05-phat-hanh-xac-thuc/README.md) |
| 3 (câu 19–27) | PIN, khóa 3 lần, PUK, quên PIN | [04](../04-pin-vong-doi/README.md) |
| 4 (câu 28–36) | Dữ liệu, ảnh, CSDL, kiểm dữ liệu, số thẻ | [02](../02-du-lieu-the-va-csdl/README.md), [06](../06-validate-anh/README.md) |
| 5 (câu 37–45) | Kiểm thử, điểm yếu, nếu làm tiếp | [../README.md](../README.md) mục 6, `DeepTest`/`DeepTest2` |

## 3. Tập như thế nào (khớp lịch trong [../README.md](../README.md) mục 2.2)

| Ngày | Việc của thư mục 07 |
|---|---|
| 18–19/12 | Đọc kịch bản demo một lượt. **Sao lưu `escrow.key`.** Quiz câu 1–10 |
| 20/12 | JC1: chạy applet mới trên JCIDE lần đầu (quyết định có dùng `pcsc` hay ở lại `jcardsim`) |
| 21/12 (D1) | Tập demo lần 1, **có người bấm giờ**. Vấn đáp nhóm 1–2 |
| 22/12 (D2) | Tập demo lần 2 **cùng kế hoạch B**; vấn đáp nhóm 3–4 |
| 24–27/12 | Quiz 1–20 rồi 21–40 (bấm giờ 30 phút). Bài sửa S1–S10 (3–4 bài mỗi ngày) |
| 28 hoặc 30/12 | **Quiz** |
| 29/12 | Luyện chéo 45 câu: đổi người hỏi nhau |
| 01/01 (D3), 03/01 (D4) | Tổng duyệt: đúng giờ, đúng máy chiếu, thẻ và đầu đọc dự phòng |
| **04/01** | **Báo cáo cuối kỳ** |

Mốc phải đạt: (1) cả nhóm chạy demo **dưới 17 phút 15 giây** hai lần liền; (2) mỗi người trả lời được **cả 45 câu** (không chỉ nhóm câu của phần mình làm); (3) mỗi người làm được ít nhất **hai bài sửa** trong mười bài và nói được vì sao test đỏ.

## 4. Những gì đã được kiểm và những gì chưa

**Đã kiểm (ngày 18/12/2026):**
* Em chạy **toàn bộ luồng demo** (kiểm dữ liệu, phát hành, 6986, đổi PIN lần đầu, sai PIN ×3, PUK, escrow, RSA + thẻ giả, 2 thẻ hàng loạt, truy vấn SQL) bằng một chương trình thử đi qua đúng các lớp của phần mềm trên thẻ giả lập jCardSim, trên **SQLite** và trên **SQL Server 2022 Express** (CSDL tạm, đã xóa). Hai bên cho kết quả như nhau.
* Mọi thông báo, số thẻ, mã SW và tên nút trong kịch bản đều lấy từ code hoặc từ kết quả chạy.
* Mọi hằng số, hàm, file trong 45 câu và quiz đã được `grep` lại trong `code\`.
* Hai bài sửa mới chạy thử trên **bản sao** (S6 ẩn màn hình, S7 tuổi tối thiểu); các bài S1–S5, S9, S10 lấy kết quả chạy thật từ [../08-huong-dan-sua-code/README.md](../08-huong-dan-sua-code/README.md).

**Chưa kiểm (đừng nói là đã làm):**
* **Applet mới trên JCIDE hoặc thẻ thật**: chưa. Bản applet **cũ** từng chạy JCIDE ngày 02/12; bản 18/12 mới đạt CAP + verifier.
* Thời gian xử lý **trên thẻ thật**: chưa đo. Các số 0,27–0,32 ms là của máy tính.
* Bài S2 và S8 (chỉ đổi cấu hình): chưa mở phần mềm thật để xem kết quả; nhận định "`FeatureTest` không đỏ" dựa trên việc đọc code (bộ test tự dựng cấu hình tạm). Nhóm nên tự thử khi tập.

## 5. Chỗ phần mềm khác với mô tả cũ (đã gặp khi kiểm, cần biết trước khi demo)

| # | Chỗ khác | Hệ quả khi demo |
|---|---|---|
| 1 | Không có nút "Thẻ trắng mới". Cấp hàng loạt có nút **"Đã rút thẻ – tiếp tục"** (jCardSim tự đổi sang thẻ trắng); cấp từng thẻ thì muốn thẻ trắng khác phải **đóng và mở lại** phần mềm (hoặc Stop/Run trong JCIDE) | Sau B8 thẻ của B3 **mất** (thẻ giả lập bị thay), đừng quay lại thao tác trên nó |
| 2 | Nút **"Điền dữ liệu mẫu"** chọn **ngẫu nhiên** một trong ba sinh viên mẫu, điền PUK ngẫu nhiên và **không** điền PIN quản trị thẻ (phải gõ `87654321`). CSDL mới **không có sinh viên nào** | Tự gõ PUK `55667788` để nhớ; thêm sẵn hai sinh viên cho B8 |
| 3 | *(Đã sửa 18/12)* Màn đăng nhập từng ghi "PIN băm SHA-256"; nay ghi "PIN dẫn xuất PBKDF2" (`ui\LoginDialog.java`) | Không còn lệch |
| 4 | `run-feature-test.cmd` chỉ chạy **SQLite** (126 dòng). Bản SQL Server (127 dòng) phải gọi tay hoặc qua `run-test-sqlserver.cmd` | Đừng nói "chạy được trên SQL Server" nếu chưa chạy bản đó |
| 5 | Chú thích trong `app.properties` và `StudentCard.java` (khoảng dòng 117) còn mô tả định dạng số thẻ cũ nếu đã áp Bài 3 | Chỉ lệch khi bạn tự sửa theo bài mẫu |
| 6 | Trên màn sinh viên, phần mềm chặn trước bằng hộp **"Đổi PIN lần đầu"**, nên mã `6986` thô chỉ thấy ở **Thu ngân/Điểm danh** hoặc trong nhật ký APDU | B4 làm đúng cách đó |
| 7 | Tên nhãn đếm trong `DeepTest` ("13 lệnh", "240 mã INS") là chữ ghi cứng, không tự cập nhật | Nếu thêm lệnh APDU, `KNOWN` trong `DeepTest` phải sửa |

## 6. Bẫy khi demo / khi bị hỏi (tóm tắt, bảng đầy đủ ở hai file con)

* **Đừng nói "đã chạy trên thẻ thật"**; nói "jCardSim, CAP đạt verifier, JCIDE sẽ làm ở JC1/JC2".
* **Gõ PIN quản trị sai 5 lần là khóa PIN quản trị**: đọc kỹ `87654321`.
* **Muốn demo "sai PIN" sau khi đã đổi PIN thì phải Rút thẻ rồi Kết nối thẻ**, nếu không phiên PIN còn và phần mềm không hỏi lại.
* **Sau SQL "giả mạo" ở B7 phải chạy câu trả lại**, kẻo mọi bước sau coi thẻ là giả.
* **Khóa công khai tin ở CSDL, không tin ở thẻ**; **RK không lưu ở đâu cả**; **đổi PIN chỉ bọc lại DEK**. Ba câu này cô hỏi nhiều nhất.
* Test đỏ sau khi sửa code là **bình thường** nếu test ghi cứng luật cũ; điều cần làm là đọc tên dòng đỏ và giải thích.

## 7. Tự kiểm tra

1. Cô cho 15–20 phút; kịch bản chạy bao lâu và chừa bao nhiêu phút dự phòng? *(17 phút 15 giây, dự phòng 2 phút 45 giây; mục 1 và Hình 1.)*
2. Khi trễ giờ, bước nào **không bao giờ được cắt** và bước nào cắt trước? *(Không cắt B2, B3, B5, B6, B7; cắt trước B10, rồi B8, rồi phần thu ngân của B4.)*
3. Vì sao phải sao lưu `escrow.key` trước buổi demo? *(Mất file là không cấp lại PIN được cho thẻ cũ, và mất cả khóa giải mã ảnh trong CSDL.)*
4. Quiz 40 câu trong 30 phút là bao nhiêu giây một câu? *(45 giây; thuộc bảng ở [quiz-on-tap.md](quiz-on-tap.md) mục 4.)*
5. Muốn mở lại màn đăng nhập sau khi vào ứng dụng thì bấm gì, và sau đó phải bấm gì để thẻ nối lại? *(Biểu tượng đăng xuất ở cuối thanh bên; rồi "Kết nối thẻ" vì đăng xuất đã rút thẻ.)*
6. Khác biệt giữa `kich-ban-demo.md` và `van-dap-45-cau.md`? *(Một bên là thao tác bấm gì nói gì theo từng phút; một bên là câu hỏi và đáp án có chứng minh bằng code hoặc test.)*
