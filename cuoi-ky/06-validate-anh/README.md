# 06 – Kiểm dữ liệu và xử lý ảnh

> Tính năng này trả lời yêu cầu **R2** (validate dữ liệu khi tạo thông tin và khi gửi ảnh xuống thẻ: ngày sinh, số điện thoại…) và phần **xử lý ảnh** của **R4** (ảnh phải đưa được xuống thẻ, và lưu cả ở CSDL).
> Đọc xong thư mục này bạn phải: (1) nói được vì sao cần **nhiều lớp** kiểm, mỗi lớp bắt lỗi gì, (2) đọc vanh vách luật của từng trường (ngày sinh, SĐT, email, CCCD…) kèm ví dụ đúng/sai và **câu báo lỗi thật**, (3) kể đường đi của một tấm ảnh từ file người dùng chọn tới ô nhớ 7.680 byte trong thẻ, với kích thước từng bước, (4) nêu các loại ảnh xấu và cổng nào chặn, (5) sửa code khi cô bắt đổi luật (chỉ nhận SĐT nhà mạng, email phải đuôi trường, tuổi tối thiểu 17, đổi cỡ ảnh).

Mục lục: [0. Tóm tắt](#0-tóm-tắt-1-phút) · [1. Cô yêu cầu gì](#1-cô-yêu-cầu-gì--mình-làm-gì) · [2. Nhiều lớp](#2-phòng-thủ-nhiều-lớp) · [3. Luật từng trường](#3-luật-của-từng-trường) · [4. Mọi lỗi một lượt](#4-báo-mọi-lỗi-một-lượt-và-chuẩn-hóa) · [5. Xử lý ảnh](#5-xử-lý-ảnh-từ-file-tới-ô-nhớ-trên-thẻ) · [6. Ảnh xấu](#6-ảnh-xấu-và-cổng-chặn) · [7. Ảnh trong CSDL](#7-ảnh-trong-csdl) · [8. Ô nhớ thẻ](#8-vì-sao-vẫn-cần-lớp-kiểm-theo-ô-nhớ-thẻ) · [9. Demo](#9-kịch-bản-demo-4-phút) · [10. Cô bắt sửa](#10-cô-bắt-sửa-code-ngay-tại-chỗ) · [11. Cô hỏi](#11-câu-hỏi-cô-hay-hỏi--trả-lời-mẫu) · [12. Tự kiểm tra](#12-tự-kiểm-tra) · [13. Bẫy](#13-bẫy-khi-demo--khi-bị-hỏi) · [14. Bản đồ code](#14-bản-đồ-code-và-cách-chạy-test)

---

## 0. Tóm tắt 1 phút

- Có **năm lớp** kiểm, từ ngoài vào trong: giao diện → `ProfileValidator` → `CardIssuer.validate` + `PhotoCheck` → applet trên thẻ → CSDL. **Không tin riêng một lớp nào.**
- **`ProfileValidator`** là nguồn luật duy nhất cho dữ liệu hồ sơ, dùng ở **mọi đường vào**: thêm sinh viên, màn phát hành, sửa thông tin thẻ, cấp hàng loạt. Nó báo **mọi lỗi một lượt** và trả về dữ liệu đã **chuẩn hóa** (SĐT về `0xxxxxxxxx`, email chữ thường, tên gọn khoảng trắng).
- Ngày sinh phải **ngày có thật theo đúng dạng `dd/MM/yyyy`** (`31/02/2004` và `1/2/2004` đều sai), tuổi từ **14 đến 80**. Hạn thẻ: chưa hết hạn, không quá **10 năm** nữa.
- **CCCD** 12 chữ số, mã tỉnh 001–096, rồi **đối chiếu chéo**: số thứ 4 phải khớp giới tính, số 5–6 phải khớp năm sinh. CCCD **chỉ nằm trong CSDL**.
- **Ảnh**: kiểm theo **nội dung file** (byte đầu), không theo đuôi tên; đọc kích thước từ **đầu file trước khi giải mã**; thu về **120×160**, nén JPEG cho vừa **7.600 byte**, đệm rồi ghi **tối đa 32 khối × 240 byte**.
- Mỗi cổng ảnh có **thông báo tiếng Việt nói rõ lý do**; toàn bộ được test trong `FeatureTest` (`validators`: 25 phép kiểm, `photo`: 9 phép kiểm).

---

## 1. Cô yêu cầu gì? → Mình làm gì

| Cô yêu cầu | Mình làm | Ở đâu |
|---|---|---|
| **R2**: validate dữ liệu khi tạo thông tin (ngày sinh, SĐT…) | Ngày sinh/hạn thẻ thật + tuổi; SĐT Việt Nam + chuẩn hóa +84; email; CCCD có đối chiếu chéo; họ tên chỉ chữ | `ProfileValidator.java` |
| **R2**: validate khi gửi ảnh xuống thẻ | `PhotoCheck` (JPEG/PNG đúng chữ ký byte, ≤ 8 MB, ≥ 60×80, ≤ 25 triệu điểm ảnh, giải mã được, JPEG kết thúc `FF D9`) | `PhotoCheck.java`, `ImageUtil.toCardJpeg` |
| Dùng ở mọi đường vào, không để lọt | Form thêm SV, màn phát hành, sửa thông tin thẻ, cấp hàng loạt đều gọi cùng bộ luật | `StudentForm`, `IssueCardPage`, `MyInfoPage`, `CardIssuer.validate` |
| **R4**: xử lý được ảnh, lưu cả thẻ lẫn CSDL | Thu về 120×160, nén ≤ 7.600 byte, ghi thẻ (mã hóa AES-CBC) và CSDL (mã hóa AES-GCM) | `ImageUtil`, `CardClient.writeObject`, `SchoolKey.encryptPhoto` |
| (Kiểm chứng được) | `FeatureTest`: **126/126** đạt (xem lưu ý chạy ở mục 14); phần liên quan: `validators` 25, `photo` 9 phép kiểm | `code/test/src/FeatureTest.java` |

---

## 2. Phòng thủ nhiều lớp

**Kể bằng chuyện đời thường.** Vào tòa nhà có bảo vệ ở cổng, lễ tân, thẻ từ ở thang máy, khóa ở từng phòng. Mỗi chốt nhìn một thứ khác nhau; một chốt lơ là thì các chốt sau còn bắt được.

![Hình 1. Phòng thủ nhiều lớp](hinh/h01-phong-thu-nhieu-lop.svg)

| Lớp | Ở đâu | Kiểm gì | Vì sao không đủ nếu đứng một mình |
|---|---|---|---|
| 1. Giao diện | `StudentForm.validate`, `IssueCardPage.doIssue`, `MyInfoPage` (+ `Validators`) | Gọi `ProfileValidator`, hiện **mọi lỗi** ngay; `Validators.fits` kiểm vừa ô nhớ trước khi gửi | Chỉ kiểm khi người dùng đi qua màn hình; nhập thẳng CSDL, import, API… thì không qua |
| 2. `ProfileValidator` | `host/ProfileValidator.java` | **Nghĩa** của dữ liệu: ngày có thật, tuổi, SĐT, email, CCCD chéo, họ tên | Không biết ô nhớ của thẻ lớn cỡ nào |
| 3. `CardIssuer.validate` + `PhotoCheck` | `host/CardIssuer.java`, `host/PhotoCheck.java` | **Vừa ô nhớ thẻ**: mỗi giá trị ≤ 255 byte UTF-8, INFO ≤ 480, CONTACT ≤ 240, ảnh ≤ 7.680 sau đệm; ảnh là JPEG thật | Chạy ở lúc **cấp thẻ**, dùng lại chính bộ luật lớp 2 cho dữ liệu đọc từ CSDL |
| 4. Applet | `StudentCard.writeObj` | Khối bội 16, ≤ 240 byte, nối tiếp, vừa ô: sai thì trả `6700` / `6B00` | Applet không hiểu nội dung (ảnh chỉ là dữ liệu mờ), chỉ chặn hình dạng |
| 5. CSDL | `schema-*.sql` | Độ dài cột, khóa, kiểu | SQL Server theo chuẩn sẽ từ chối chuỗi dài hơn cột (chưa thử lại trên máy này); **SQLite không ép độ dài** (đã thử: lưu 200 ký tự vào `VARCHAR(16)` vẫn được), nên không thể dựa vào lớp này |

**Điểm nên nói chủ động:** lớp 3 chạy `ProfileValidator` **một lần nữa** trên dữ liệu đọc từ CSDL. Nhờ vậy hồ sơ nhập thẳng vào CSDL (không qua form) mà sai thì **không lọt xuống thẻ**.

Các đường vào và lớp mà chúng đi qua:

| Đường vào | Gọi `ProfileValidator` | Gọi `PhotoCheck` | Gọi `CardIssuer.validate` |
|---|---|---|---|
| Thêm / sửa sinh viên (`StudentForm`) | Có (`validate`, báo mọi lỗi) | `loadChecked` khi chọn ảnh | Có |
| Phát hành một thẻ (`IssueCardPage`) | Có (`doIssue`) | `loadChecked`, `verifyCardJpeg` | Có (cùng `Validators.fits`) |
| Sinh viên sửa liên lạc (`MyInfoPage.saveContact`) | Có, bản `validate(m, today, false)` (không đòi mã SV/họ tên) | – | `Validators.fits(…, 240, …)` |
| Admin sửa học vụ / ảnh (`MyInfoPage`) | Có (đủ) | `loadChecked` | `Validators.fits` |
| Cấp hàng loạt (`BatchIssuePage`) | – (qua lớp 3) | – | Có, **hai lần**: lúc lập hàng đợi và ngay trước khi cấp mỗi thẻ |

---

## 3. Luật của từng trường

Tất cả thông báo dưới đây lấy **nguyên văn** từ `ProfileValidator` (đã chạy thử). Cột "Lưu ở" cho biết nơi ghi và độ rộng cột CSDL (`sinh_vien`).

| Trường (tag TLV) | Luật | Đúng | Sai | Thông báo | Lưu ở |
|---|---|---|---|---|---|
| **Mã sinh viên** (01) | Bắt buộc; `[A-Za-z0-9]{1,16}` | `CT070254` | `CT-07`, để trống | "chỉ gồm chữ không dấu và số, 1–16 ký tự" · "không được để trống" | Thẻ INFO + `ma_sv` 16 |
| **Họ và tên** (02) | Bắt buộc; 2–100 ký tự sau chuẩn hóa; chữ cái (có dấu), khoảng trắng, `.` `'` `’` `-`; bắt đầu bằng chữ | `Nguyễn Văn An`, `O'Brien`, `Trần Thị-Hoa` | `An2`, `=HYPERLINK("http://x")`, `@evil`, `-cmd`, `A` | "chỉ gồm chữ cái, khoảng trắng, dấu chấm, dấu nháy, gạch nối (không có chữ số hay ký hiệu lạ)" · "dài 2–100 ký tự" | Thẻ INFO + `ho_ten` 100 |
| **Ngày sinh** (03) | `dd/MM/yyyy` nghiêm ngặt, không tương lai, tuổi 14–80 | `09/10/2002`, `29/02/2004` | `31/02/2004`, `1/2/2004`, `09-10-2002`, `29/02/2003` | Mục 3.1 | Thẻ INFO + `ngay_sinh` 10 |
| **Giới tính** (04) | Đúng chữ `Nam` hoặc `Nữ` | `Nữ` | `nam`, `Male` | `chỉ nhận "Nam" hoặc "Nữ"` | Thẻ INFO + `gioi_tinh` 5 |
| **Lớp** (05) | Tối đa 20 ký tự; chữ, số, khoảng trắng, `. - _ /`; bắt đầu bằng chữ/số | `AT20A`, `CT7B` | `AT20#A`, 21 ký tự | "tối đa 20 ký tự gồm chữ, số, khoảng trắng và . - _ /" | Thẻ INFO + `lop` 20 |
| **Khoa / ngành** (06) | ≤ 100 ký tự, không ký tự điều khiển | `An toàn thông tin` | có xuống dòng, tab | "dài quá 100 ký tự (hiện N)" · "chứa ký tự điều khiển (xuống dòng, tab…)" | Thẻ INFO + `khoa_nganh` 100 |
| **Khóa học** (07) | ≤ 30 ký tự | `K20` | 31 ký tự | "dài quá 30 ký tự (hiện N)" | Thẻ INFO + `khoa_hoc` 30 |
| **Hạn thẻ** (08) | Ngày thật, chưa hết hạn, không quá 10 năm, sau ngày sinh | `30/06/2027` | `30/06/2026`, `30/06/2040` | Mục 3.1 | Thẻ INFO + `han_the` 10 |
| **Quê quán** (11) | ≤ 200 ký tự | `Hà Nội` | 205 ký tự | "dài quá 200 ký tự (hiện 205)" | Thẻ CONTACT + `que_quan` 200 |
| **SĐT** (12) | Chuẩn hóa rồi khớp di động hoặc cố định | `+84 382 329 310` | `0123456789`, `091234567` | Mục 3.2 | Thẻ CONTACT + `sdt` 15 |
| **Email** (13) | Mục 3.3 | `An@ACTVN.edu.vn` | `an@`, `an..b@x.vn` | "không đúng dạng ten@ten-mien.xx (tối đa 100 ký tự)" | Thẻ CONTACT + `email` 100 |
| **CCCD** (21) | Mục 3.4 | `079204123456` | `07920412345` | Mục 3.4 | **Chỉ CSDL** `so_cccd` 12 |
| **Thường trú** (22) | ≤ 200 ký tự | | | "dài quá 200 ký tự (hiện N)" | **Chỉ CSDL** `dia_chi_thuong_tru` 200 |

Họ tên có thêm một bước **chuẩn hóa trước khi kiểm**: đưa về dạng NFC (dấu tiếng Việt gộp một ký tự), cắt đầu cuối và gộp mọi dãy khoảng trắng (kể cả tab) thành một dấu cách. Vì thế `"  Nguyễn   Văn  An "` hợp lệ và được lưu là `Nguyễn Văn An`. Các tên "công thức" như `=HYPERLINK(…)`, `@evil`, `-cmd` bị chặn ngay vì không bắt đầu bằng chữ.

### 3.1. Ngày sinh và hạn thẻ

![Hình 2. Cây quyết định ngày sinh và hạn thẻ](hinh/h02-cay-quyet-dinh-ngay.svg)

Mốc phụ thuộc **ngày hôm nay** (`LocalDate.now()`). Các số dưới đây chạy với hôm nay = **18/12/2026**:

| Nhập | Kết quả |
|---|---|
| `18/12/2012` | **Hợp lệ** (vừa đủ 14 tuổi) |
| `19/12/2012` | "tuổi 13 quá nhỏ cho sinh viên (tối thiểu 14)" |
| `19/12/1945` | **Hợp lệ** (80 tuổi) |
| `18/12/1945` | "tuổi 81 vượt 80 – kiểm tra lại năm sinh" |
| `01/02/2030` | "không được ở tương lai" |
| `29/02/2004` | **Hợp lệ** (2004 là năm nhuận) |
| `29/02/2003`, `29/02/1900`, `31/04/2002`, `00/10/2002`, `09/13/2002` | "phải là ngày có thật theo dạng dd/MM/yyyy (vd 09/10/2002)" |
| `1/2/2004`, `09-10-2002`, `09/10/02`, `2002/10/09` | cùng câu báo trên (sai dạng) |
| `" 09/10/2002 "` (có khoảng trắng hai đầu) | **Hợp lệ** (được cắt trước khi kiểm) |

Hạn thẻ cùng ngày: `18/12/2026` **hợp lệ** (đúng hôm nay vẫn được); `17/12/2026` → "thẻ đã hết hạn từ 17/12/2026"; `18/12/2036` hợp lệ (đúng 10 năm); `19/12/2036` → "quá 10 năm kể từ hôm nay"; `31/06/2027` → "phải là ngày có thật theo dạng dd/MM/yyyy (vd 30/06/2027)".

Kỹ thuật: dùng `DateTimeFormatter.ofPattern("dd/MM/uuuu")` với `ResolverStyle.STRICT`, nên `dd` bắt đúng **hai chữ số** và `31/02` bị từ chối (chế độ mặc định của `java.time` sẽ tự "sửa" ngày sai thành một ngày hợp lệ, chẳng hạn kéo 31/02 về cuối tháng 2, rồi cho qua, đây là lỗi kinh điển khi kiểm ngày). Chữ `uuuu` thay vì `yyyy` là do chế độ STRICT đòi như vậy. Tuổi tính bằng `Period.between(ngày sinh, hôm nay).getYears()`.

Một chi tiết trung thực: dòng "**phải sau ngày sinh**" của hạn thẻ trong thực tế gần như không bao giờ kích hoạt qua `validate` (hạn thẻ đã phải ≥ hôm nay, còn ngày sinh đã phải ≤ hôm nay − 14 năm). Nó là lớp lót an toàn, test gọi trực tiếp `expiryProblem` với một `today` giả để kiểm.

### 3.2. Số điện thoại

![Hình 3. Chuẩn hóa số điện thoại](hinh/h03-chuan-hoa-sdt.svg)

`normalizePhone` làm ba việc theo thứ tự: (1) xóa khoảng trắng và `. - ( )`; (2) đổi `+84…` và `0084…` thành `0…`, còn `84…` chỉ đổi khi chuỗi có **từ 11 ký tự trở lên** (để `8438232931` không bị hiểu nhầm); (3) so với hai mẫu:

- **Di động:** `^0(3[2-9]|5[25689]|7[06-9]|8[1-9]|9[0-9])\d{7}$` (10 chữ số).
- **Cố định:** `^02\d{9}$` (11 chữ số), **không** kiểm mã vùng cụ thể.

Kết quả đã chạy: `+84 382 329 310`, `0084382329310`, `84382329310`, `038.232.9310`, `(038) 232 9310` đều thành `0382329310`; `0243 765 4321` và `+84 24 3765 4321` thành `02437654321`. Bị từ chối: `0123456789`, `0301234567`, `0571234567`, `0801234567`, `091234567`, `09123abc78`, `843823293100`, `84243765432`.

### 3.3. Email

Mẫu: phần tên bắt đầu và kết thúc bằng chữ/số (giữa được `. _ % + -`), sau `@` là các nhãn tên miền chữ/số/gạch ngang (không bắt đầu hay kết thúc bằng gạch), đuôi tên miền **từ 2 chữ cái**; thêm điều kiện **tối đa 100 ký tự** và **không chứa `..`**. Lưu **chữ thường** (`An@ACTVN.edu.vn` → `an@actvn.edu.vn`).

| Đúng | Sai |
|---|---|
| `an@actvn.edu.vn`, `An@ACTVN.edu.vn`, `thu601925@gmail.com`, `an+tag@x.vn` | `an@`, `an@x`, `an@x.c`, `an..b@x.vn`, `.an@x.vn`, `an.@x.vn`, `a b@x.vn`, `an@-x.vn` |

### 3.4. CCCD: giải phẫu và đối chiếu chéo

![Hình 4. Giải phẫu CCCD](hinh/h04-giai-phau-cccd.svg)

Công thức trong code: `thế kỷ = 1900 + (số thứ 4 / 2) × 100`, số thứ 4 **lẻ là Nữ**, năm sinh = thế kỷ + hai số ở vị trí 5–6. Bốn cổng, **chỉ báo lỗi đầu tiên**:

| Cổng | Ví dụ (đã chạy trong `FeatureTest`) | Thông báo |
|---|---|---|
| 1. Đủ 12 chữ số | `07920412345`, `12345678901a` | "phải đúng 12 chữ số" |
| 2. Mã tỉnh 001–096 | `099204123456`, `000204123456` | "3 số đầu (mã tỉnh) phải từ 001 đến 096" |
| 3. Khớp giới tính (nếu form có) | `079304123456` khi giới tính Nam | "số thứ 4 cho biết giới tính Nữ, không khớp trường Giới tính" |
| 4. Khớp năm sinh (nếu có ngày sinh) | `079205123456` khi sinh 01/02/2004 | "số thứ 4–6 cho biết sinh năm 2005, không khớp ngày sinh (năm 2004)" |

Ví dụ hợp lệ: `001302123456` với giới tính **Nữ**, sinh **09/10/2002** (số 3 = Nữ thế kỷ 21, `02` = 2002). Cùng số đó với giới tính Nam thì cổng 3 chặn.

Giới hạn nói thẳng: chỉ kiểm **khoảng** 001–096, không kiểm tỉnh có thật; không kiểm 6 số cuối; công thức cho phép số thứ 4 từ 4 đến 9 (suy ra thế kỷ 22–23) và chỉ bị loại khi năm không khớp ngày sinh.

---

## 4. Báo MỌI lỗi một lượt và chuẩn hóa

**Vì sao báo một lượt?** Người dùng sửa một lỗi, bấm lưu, lại gặp lỗi khác, rồi lại lỗi khác. Rất bực. `ProfileValidator.validate` đi qua **toàn bộ trường**, gom mọi lỗi vào một danh sách rồi trả về một lần. Ví dụ nhập `Ngày sinh = 31/02/2004`, `SĐT = 0123456789`, `Email = an@`, `CCCD = 07920412345`, màn thêm sinh viên hiện:

```
Dữ liệu chưa hợp lệ, sửa rồi thêm lại:
• Ngày sinh: phải là ngày có thật theo dạng dd/MM/yyyy (vd 09/10/2002)
• Số điện thoại: không đúng số Việt Nam (di động 10 số bắt đầu 03/05/07/08/09, hoặc cố định 02x; cho phép +84, dấu cách, dấu chấm, gạch ngang)
• Email: không đúng dạng ten@ten-mien.xx (tối đa 100 ký tự)
• Số CCCD: phải đúng 12 chữ số
```

Test `FeatureTest` kiểm "Nhiều lỗi báo MỘT LƯỢT (ngày sinh + SĐT + email = 3 lỗi)".

**Chuẩn hóa** (kết quả nằm trong `Result.values`, đây là bản được **ghi lên thẻ và CSDL**):

| Trường | Trước | Sau |
|---|---|---|
| SĐT | `+84 382 329 310` | `0382329310` |
| Email | `An@ACTVN.edu.vn` | `an@actvn.edu.vn` |
| Họ tên | `  Nguyễn   Văn  An ` | `Nguyễn Văn An` |
| Mọi chuỗi | có khoảng trắng đầu cuối | được cắt |

Màn **Phát hành thẻ** (`IssueCardPage.doIssue`) còn ghi **lại** giá trị đã chuẩn hóa vào ô nhập, nên người dùng thấy ngay số điện thoại, email, họ tên được đổi dạng.

**Chống công thức Excel / CSV injection.** Họ tên kiểu `=HYPERLINK(...)` đã bị chặn từ đầu vào. Lớp thứ hai ở **file xuất**: `CsvFile.safe` thêm dấu `'` phía trước ô bắt đầu bằng `=`, `+`, `-`, `@` (kể cả dạng toàn chiều rộng), đổi ký tự điều khiển thành dấu cách, và vô hiệu công thức nấp sau dấu `,` `;`. Ví dụ `=HYPERLINK("x")` ra `'=HYPERLINK("x")`. Ngược lại, số bắt đầu bằng `0`, số 12 chữ số trở lên (CCCD) và ngày `dd/MM/yyyy` được thêm một ký tự Tab đầu ô để Excel **không tự đổi** thành số/ngày (SĐT `0382329310` giữ nguyên số 0).

Tác dụng phụ cần biết: một SĐT còn nguyên `+84…` (không chuẩn hóa) ra file sẽ có dấu `'` đứng trước, vì `+` nằm trong danh sách ký tự công thức. SĐT đã chuẩn hóa bắt đầu bằng `0` nên không dính.

---

## 5. Xử lý ảnh: từ file tới ô nhớ trên thẻ

![Hình 5. Đường đi của một tấm ảnh](hinh/h05-duong-di-cua-anh.svg)

**Kể bằng chuyện đời thường.** Người ta đưa bạn một tấm ảnh bất kỳ. Việc đầu tiên là **mở gói quan sát bề ngoài** (đúng là ảnh không? to cỡ nào?), chưa vội mở ra xem. Rồi cắt cho vừa khung ảnh thẻ, ép gọn, kiểm lại một lần nữa, và đo xem nhét vừa ô ảnh trong thẻ không.

### 5.1. Từng bước (mọi con số đều từ code)

| # | Bước | Hàm | Quy tắc / kích thước |
|---|---|---|---|
| 1 | Chọn file | `choosePhoto` (3 màn) | Hộp chọn lọc `jpg, jpeg, png` nhưng vẫn chọn được "mọi tệp", nên **không tin** bộ lọc |
| 2 | Kiểm file | `PhotoCheck.loadChecked` | Phải là tệp; không rỗng ("File ảnh rỗng"); ≤ **8 MB** = 8.388.608 byte |
| 3 | Kiểm nội dung | `PhotoCheck.decodeChecked` | Byte đầu: JPEG `FF D8 FF`, PNG `89 50 4E 47 0D 0A 1A 0A`. Đọc **rộng × cao từ tiêu đề** (chưa giải mã): ≤ **25.000.000** điểm ảnh rồi ≥ **60×80**. Sau đó mới `ImageIO.read` |
| 4 | Cắt + thu | `ImageUtil.cover` | Kiểu `object-fit: cover`: cắt giữa, thu/phóng về cỡ khung `app.photo.width × app.photo.height` (mặc định **120×160** = 19.200 điểm; dạng thô RGB 57.600 byte) |
| 5 | Nén | `ImageUtil.toCardJpeg` | JPEG, chất lượng 0,85 rồi giảm 0,1 mỗi lần, lấy mức đầu tiên ≤ `app.photo.maxBytes` (mặc định **7.600** byte) |
| 6 | Kiểm ảnh nén | `PhotoCheck.verifyCardJpeg` | Đúng là JPEG, kết thúc `FF D9`, giải mã lại được, không vượt giới hạn |
| 7 | Kiểm vừa ô thẻ | `CardIssuer.validate` | **Đệm** ISO 9797-1 M2 (luôn thêm ≥ 1 byte, tới bội 16) rồi ≤ `PHOTO_CAPACITY` = **7.680** |
| 8 | Ghi | `CardClient.writeObject` → `WRITE_OBJ` P1 = 03 | Cắt khối **240 byte**, P2 = số khối; thẻ mã hóa AES-128-CBC bằng DEK |

Vì sao đọc kích thước **trước** khi giải mã? Một ảnh PNG nhỏ vài chục KB có thể khai báo 30.000×30.000 điểm; giải mã nó sẽ xin hàng GB bộ nhớ ("bom giải nén"). Đọc tiêu đề (rẻ) rồi từ chối nếu quá lớn thì không bao giờ tốn bộ nhớ đó. Đã thử: PNG 6000×5000 bị chặn với "Ảnh 6000×5000 điểm ảnh quá lớn (tối đa 25 triệu)".

Vì sao kiểm **nội dung** chứ không **đuôi**? Đổi `virus.exe` thành `anh.jpg` là chuyện một giây. Phần mềm đọc 3–8 byte đầu để biết định dạng thật.

### 5.2. Vì sao 120×160 và 7.600 byte

| Quyết định | Lý do |
|---|---|
| Ô PHOTO = 7.680 byte (32 × 240) | Hằng `PHOTO_MAX` trong applet; EEPROM thẻ có hạn, ảnh đã chiếm 91% tổng 8.400 byte của ba ô |
| Giới hạn `maxBytes` = 7.600 (nhỏ hơn 7.679) | Chừa biên an toàn: 7.600 đệm thành 7.616, còn 64 byte dư trong ô |
| 120×160, tỉ lệ 3:4 | Đủ nhận diện trên thẻ, nhỏ nên nén vừa; tỉ lệ chân dung chuẩn |
| JPEG, không PNG | Ảnh chụp nén JPEG thường nhỏ hơn PNG nhiều lần |
| Giảm chất lượng dần | Giữ chất lượng cao nhất mà vẫn vừa ô |

Số đo thật (chạy trên máy này, ảnh sau khi thu về 120×160):

| Ảnh nguồn | q = 0,85 | q = 0,55 | q = 0,35 | Mức được chọn |
|---|---|---|---|---|
| Ảnh mẫu vẽ 240×320 (`sampleAvatar`) | 2.442 | 1.680 | 1.482 | q = 0,85: **2.442 byte** |
| Nhiễu ngẫu nhiên 120×160 (**xấu nhất**, mọi điểm khác nhau) | 15.289 | 9.039 | 6.848 | q = 0,35: **6.848 byte** |
| Nhiễu 400×533 | 13.951 | 7.955 | 5.993 | q = 0,45: 7.057 byte |

Hai điều rút ra: (1) vòng nén thực chất chỉ có **7 mức** (0,85 · 0,75 · 0,65 · 0,55 · 0,45 · 0,35 · 0,25), vì trừ liên tiếp 0,1 trên số thực dấu phẩy động khiến mức thứ tám (0,15) không chạy; (2) kể cả **ảnh nhiễu xấu nhất** ở cỡ mặc định vẫn vừa 7.600 byte (ở q = 0,35), nên lỗi "Ảnh vẫn lớn hơn … byte sau khi nén, hãy chọn ảnh khác" gần như không gặp. Ảnh chụp thật thường nằm giữa hai cực này. Mình **chưa đo** một bộ ảnh chân dung thật, nên đừng tuyên bố con số "ảnh chân dung trung bình".

### 5.3. Ô nhớ ảnh: 32 khối × 240 byte

![Hình 7. Bố cục ô nhớ trên thẻ](hinh/h07-bo-cuc-o-nho-anh.svg)

| Ảnh | Sau đệm | Số khối | Ghi chú |
|---|---|---|---|
| Ảnh mẫu 2.442 byte | 2.448 | **11** (10 × 240 + 48) | 11 lần `WRITE_OBJ`, P2 = 0…10 |
| Lớn nhất theo cấu hình 7.600 byte | 7.616 | **32** (31 × 240 + 176) | vẫn vừa |
| 7.679 byte | 7.680 | **32** vừa khít | giới hạn tuyệt đối |
| 7.680 byte | 7.696 | 33 | **vượt** ô: "Ảnh lớn hơn ô nhớ ảnh trên thẻ" |

Vì sao **đệm luôn thêm ít nhất 1 byte**: ISO 9797-1 phương pháp 2 thêm byte `0x80` rồi các byte `00` tới bội của 16. Nên ảnh đúng 7.680 byte (đã là bội 16) vẫn bị thêm một khối 16 byte nữa. Khối 240 byte = 15 khối AES; mỗi khối mã hóa **độc lập** với IV = IV gốc (16 byte ngẫu nhiên, sinh lại ở khối 0) có byte cuối XOR số khối. Chi tiết mã hóa: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md).

---

## 6. Ảnh xấu và cổng chặn

![Hình 6. Các cổng chặn ảnh xấu](hinh/h06-cac-cong-chan-anh.svg)

| Ảnh xấu | Cổng | Thông báo | Test |
|---|---|---|---|
| File 0 byte | A `loadChecked` | "File ảnh rỗng" | |
| File > 8 MB | A | "File ảnh N MB, tối đa 8 MB (hãy chọn ảnh nhỏ hơn)" | |
| Đổi đuôi `.txt` thành `.jpg` | B `decodeChecked` | "Không phải ảnh JPEG hoặc PNG (kiểm tra theo nội dung file, không theo đuôi tên)" | `loadChecked file giả -> từ chối trước khi giải mã` |
| Chỉ 3 byte `FF D8 FF` | B | "Ảnh JPEG hỏng hoặc không đọc được" | |
| PNG 6000×5000 | B | "Ảnh 6000×5000 điểm ảnh quá lớn (tối đa 25 triệu)" | |
| Ảnh 30×30 hoặc 59×80 | B | "Ảnh 30×30 quá nhỏ, tối thiểu 60×80" | `Ảnh quá nhỏ (30×30 < 60×80) bị từ chối` |
| PNG đưa thẳng xuống thẻ | C `verifyCardJpeg` | "Ảnh ghi lên thẻ phải là JPEG" | |
| JPEG mất 2 byte cuối | C | "Ảnh JPEG bị cắt cụt (thiếu dấu kết thúc FF D9)" | `JPEG bị cắt cụt (mất FF D9) bị từ chối` |
| Thân JPEG hỏng nhưng còn `FF D9` | C | "Ảnh JPEG hỏng: Bogus Huffman table definition" | |
| Quá giới hạn ô nhớ | C | "Ảnh N byte, lớn hơn giới hạn M byte của ô nhớ ảnh trên thẻ" | `Ảnh lớn hơn ô nhớ bị từ chối` |
| Ảnh trong CSDL sau đệm > 7.680 | D `CardIssuer.validate` | "Ảnh lớn hơn ô nhớ ảnh trên thẻ" | |
| Ảnh trong CSDL hỏng | D | "Ảnh của CT070254 không hợp lệ: …" | |

Các phép kiểm hợp lệ trong `FeatureTest.photo()`: nhận dạng JPEG theo byte đầu; JPEG hợp lệ qua `verifyCardJpeg`; ảnh đủ cỡ giải mã được; PNG hợp lệ nhận dạng đúng và giải mã được. Tổng cộng 9 phép kiểm. Các dòng ở cột Test để trống là những ca mình đã **chạy thử bằng tay** (số liệu ở trên) nhưng test chính thức chưa có một dòng riêng.

**Hai điều nên nói thẳng nếu bị hỏi:**

1. Một JPEG **bị cắt nửa** vẫn **qua cổng B** (thư viện ảnh của Java giải mã được phần còn nguyên). Nhưng nó đi tiếp vào `toCardJpeg`, được **vẽ lại và nén lại** thành một JPEG đầy đủ, nên ảnh xuống thẻ luôn nguyên vẹn. Cổng C (`FF D9`) bắt ảnh cụt đến từ **CSDL hoặc cấp hàng loạt**, nơi ảnh không đi qua bước nén lại.
2. Cổng B kiểm **kích thước lớn trước, nhỏ sau**, nên ảnh bị "bom" được báo là "quá lớn" chứ không phải "không đọc được".

---

## 7. Ảnh trong CSDL

CSDL lưu **chính tấm JPEG đó** (đã thu 120×160) nhưng **mã hóa** bằng AES-128-GCM bằng khóa dẫn xuất từ khóa trường (`SchoolKey.photoKey = HMAC(K, "PHOTO1")` cắt 16 byte):

`"SBC1" (4 byte) ‖ nonce 12 byte ‖ bản mã ‖ thẻ xác thực 16 byte`, tức **+32 byte** so với ảnh gốc; mã sinh viên được gài làm **AAD** nên bản mã của người này không giải được nếu gắn sang người khác.

- Ảnh **cũ** không có nhãn `SBC1` vẫn đọc được (`decryptPhoto` trả nguyên dữ liệu khi thiếu nhãn), nên CSDL nâng cấp không mất ảnh.
- Sai khóa hoặc bị sửa 1 bit thì giải mã báo lỗi toàn vẹn (test `Sửa 1 bit bản mã bị phát hiện`).
- Kiểm: `FeatureTest` mục "Trường chỉ lưu CSDL và ảnh mã hóa trong CSDL" (11 phép kiểm).

Chi tiết khóa và vì sao dùng GCM: [../03-khoa-ma-hoa-kdf/README.md](../03-khoa-ma-hoa-kdf/README.md). Vì sao CCCD, thường trú không xuống thẻ: [../02-du-lieu-the-va-csdl/README.md](../02-du-lieu-the-va-csdl/README.md).

---

## 8. Vì sao vẫn cần lớp kiểm theo ô nhớ thẻ

`ProfileValidator` cho phép Quê quán tới 200 ký tự và Email tới 100 ký tự; nhưng ô CONTACT trên thẻ chỉ có **240 byte** cho cả ba trường. Hai lớp luật khác nhau, nên có thể qua lớp 2 mà rớt lớp 3. Hai ví dụ đã chạy thật:

| Hồ sơ | Lớp 2 (`ProfileValidator`) | Lớp 3 (`CardIssuer.validate`) |
|---|---|---|
| Quê quán 200 ký tự + SĐT `0382329310` + email 60 ký tự | **Đạt** | CONTACT mã hóa thành 276 byte, đệm 288 > 240: "Thông tin liên lạc quá dài so với ô nhớ trên thẻ" |
| Họ tên 100 chữ "ẫ" (mỗi chữ 3 byte UTF-8) | **Đạt** (100 ký tự ≤ 100) | Giá trị 300 byte > 255: "Có trường thông tin dài quá 255 byte" |

Bài học: **ký tự ≠ byte**. Tiếng Việt có dấu chiếm 2–3 byte mỗi chữ (`Nguyễn Thị Hoàng Phương Thảo` dài 28 ký tự nhưng 37 byte UTF-8), mà thẻ đếm theo **byte**; mỗi giá trị TLV còn bị giới hạn **255 byte** vì trường độ dài chỉ có 1 byte. Phía giao diện, `Validators.fits` báo trước: "X quá dài: N byte sau đệm, thẻ chỉ có M byte".

Ô INFO: 8 trường × 2 byte tiêu đề + giá trị; ví dụ hồ sơ mẫu của nhóm chỉ ~94 byte, đệm 96, còn rất rộng (480). Ô CONTACT mới là ô dễ đầy.

---

## 9. Kịch bản demo 4 phút

| Phút | Làm gì | Nói gì |
|---|---|---|
| 0:00 | Đăng nhập `admin`, mở **Phát hành thẻ** (hoặc Sinh viên & thẻ → Thêm sinh viên), nhập Ngày sinh `31/02/2004`, bấm lưu/phát hành | "Ngày không có thật nên bị chặn, và nó báo **mọi** lỗi một lượt" |
| 0:40 | Sửa ngày sinh thành `1/2/2004` | "Đúng ngày nhưng sai dạng: phần mềm đòi hai chữ số, không đoán ý người nhập" |
| 1:10 | Sửa lại đúng, nhập SĐT `+84 382 329 310` | "Cho phép +84, dấu cách; phần mềm **chuẩn hóa** thành `0382329310` rồi mới ghi" |
| 1:50 | Nhập CCCD `079304123456` với giới tính Nam | "Số thứ 4 là 3, tức Nữ, **không khớp** giới tính: đối chiếu chéo" |
| 2:30 | Chọn một file `.txt` đã đổi tên thành `anh.jpg` | "Kiểm theo **nội dung** file, không theo đuôi: 'Không phải ảnh JPEG hoặc PNG'" |
| 3:00 | Chọn một ảnh thật; chỉ dòng "JPEG N byte · ghi K khối APDU" | "Ảnh thu về 120×160, nén còn N byte, ghi bằng K lần lệnh, mỗi lần ≤ 240 byte" |
| 3:30 | Phát hành xong; nói về ô nhớ 7.680 byte | "Ảnh tối đa 32 khối; vượt thì phần mềm chặn **trước** khi đụng thẻ" |

**Kế hoạch B:** nếu hộp chọn file khó dùng, chuẩn bị sẵn 3 file ở Desktop: `anh-that.jpg`, `anh-gia.jpg` (thực chất là chữ), `anh-lon.png` (khổng lồ, nếu có).

---

## 10. Cô bắt sửa code ngay tại chỗ

Quy trình chung: **sửa → chạy test → sửa dữ liệu mẫu trong test cho khớp luật mới**. Lưu ý quan trọng: vì lớp 3 chạy lại `ProfileValidator` trên hồ sơ **đã có trong CSDL**, **đổi luật chặt hơn có thể làm hồ sơ cũ không cấp thẻ được nữa**. Nói rõ điều này với cô.

| Yêu cầu của cô | Sửa ở đâu | Phải sửa thêm | Test chạy lại |
|---|---|---|---|
| **Chỉ nhận SĐT nhà mạng (bỏ số cố định)** | `ProfileValidator.normalizePhone`: bỏ `|| LANDLINE.matcher(s).matches()`; có thể xóa hằng `LANDLINE` | Câu báo lỗi trong `validate` (nhắc "hoặc cố định 02x"); dữ liệu mẫu dùng `02437654321` | `FeatureTest.validators()` (phép "SĐT cố định … được chấp nhận" phải đổi thành bị từ chối) |
| **Email phải đuôi `@actvn.edu.vn`** | `ProfileValidator.isEmail`: thêm `&& v.toLowerCase().endsWith("@actvn.edu.vn")` | Câu báo lỗi "không đúng dạng ten@ten-mien.xx"; **mọi email mẫu** `gmail.com` trong test/seed sẽ thành lỗi | `FeatureTest`, `BatchLockTest`, `SimTest` (đều có sinh viên mẫu) |
| **Tuổi tối thiểu 17** | Hằng `ProfileValidator.MIN_AGE = 14` → `17` | Câu báo tự đổi theo hằng; các ngày sinh mẫu tuổi 14–16 | `FeatureTest.validators()` (ca "Ngày sinh khiến tuổi < 14 bị từ chối") |
| **Hạn thẻ tối đa 5 năm** | `MAX_CARD_YEARS = 10` → `5` | Hạn mẫu `…/2036` trong test | `FeatureTest.validators()` ("Hạn thẻ quá 10 năm") |
| **Đổi cỡ ảnh thẻ (vd 90×120)** | `host/app.properties`: `app.photo.width`, `app.photo.height` | Giữ `maxBytes` ≤ 7.679; xem lại khung hiển thị ảnh trên giao diện | `FeatureTest.photo()` |
| **Cho phép ảnh nhỏ hơn/lớn hơn khi chọn file** | `PhotoCheck.MAX_FILE_BYTES`, `MIN_WIDTH/MIN_HEIGHT`, `MAX_PIXELS` | Thông báo tự lấy từ hằng | `FeatureTest.photo()` |
| **Tăng chất lượng ảnh bằng ô nhớ lớn hơn** | Applet `PHOTO_MAX` (bội của 240); `CardIssuer.PHOTO_CAPACITY`; `app.photo.maxBytes` | **Build lại CAP và cấp lại mọi thẻ** (thẻ cũ có ô cũ). Chỉ số khối P2 là 1 byte nên tối đa 255 khối | Toàn bộ `FeatureTest`, `SimTest`, `BatchLockTest` |
| **Thêm một trường vào hồ sơ** | Tag mới trong `ProfileTlv`; luật trong `ProfileValidator.validate`; `CardIssuer.INFO_TAGS` hoặc `CONTACT_TAGS`; cột CSDL + nâng cấp (`DatabaseBootstrap`); form | Kiểm lại INFO ≤ 480 / CONTACT ≤ 240 | `FeatureTest.validators()` + các test CSDL |

Ghi chú cụ thể cho từng ca:

- **`MIN_AGE`/`MAX_AGE`/`MAX_CARD_YEARS` là hằng `public static final`** trong `ProfileValidator`, câu báo lỗi dựng từ hằng nên không phải sửa chữ.
- Đổi `app.photo.maxBytes` lên quá 7.679 **không** giúp: `toCardJpeg` sẽ chấp nhận ảnh to hơn nhưng `CardIssuer.validate` vẫn từ chối vì ô thẻ chỉ có 7.680 byte. Muốn ảnh to hơn phải đổi **applet**.
- Đổi cỡ ảnh (`width × height`) **không** cần sửa applet vì thẻ không biết ảnh rộng cao bao nhiêu, chỉ đếm byte.

---

## 11. Câu hỏi cô hay hỏi → trả lời mẫu

| Câu hỏi | Trả lời ngắn |
|---|---|
| Vì sao kiểm ở nhiều chỗ? | Mỗi lớp thấy một thứ: form thấy ô nhập, `ProfileValidator` thấy nghĩa, `CardIssuer.validate` thấy dung lượng thẻ, applet thấy hình dạng khối, CSDL thấy độ dài cột. Có đường vào không qua form (nhập thẳng CSDL) nên không thể tin một lớp |
| `31/02/2004` bị chặn thế nào? | `DateTimeFormatter` chế độ **STRICT**: ngày không tồn tại thì ném lỗi thay vì "làm tròn" |
| Vì sao `1/2/2004` cũng sai? | Mẫu `dd` đòi 2 chữ số, tránh nhập nhằng `1/2` là ngày 1 tháng 2 hay tháng 1 ngày 2 |
| SĐT `+84…` xử lý ra sao? | Chuẩn hóa về `0…` rồi mới kiểm đầu số, và **lưu bản chuẩn hóa** |
| CCCD kiểm những gì? | 12 số, mã tỉnh 001–096, số thứ 4 khớp giới tính, số 5–6 khớp năm sinh. Không kiểm 6 số cuối |
| Sao không tin đuôi `.jpg`? | Đổi đuôi dễ. Đọc byte đầu: JPEG `FF D8 FF`, PNG `89 50 4E 47…` |
| "Bom ảnh" là gì? | File nhỏ nhưng khai báo hàng chục nghìn điểm ảnh, giải mã sẽ ăn hết RAM. Đọc kích thước từ tiêu đề trước, > 25 triệu điểm thì từ chối |
| Ảnh vừa thẻ thế nào? | Thu 120×160, JPEG ≤ 7.600 byte, đệm ≤ 7.680, ghi 32 khối × 240 byte |
| Ảnh có mã hóa không? | Có: trên thẻ AES-CBC bằng DEK; trong CSDL AES-GCM (nhãn `SBC1`) |
| Ảnh quá to thì sao? | Giảm chất lượng JPEG 7 mức; vẫn quá thì báo "Ảnh vẫn lớn hơn … byte sau khi nén, hãy chọn ảnh khác" |

---

## 12. Tự kiểm tra

1. **Kể năm lớp kiểm và cho mỗi lớp một ví dụ lỗi nó bắt.** *Đáp:* giao diện (hiện mọi lỗi), `ProfileValidator` (31/02), `CardIssuer.validate` (CONTACT quá dài), applet (khối 241 byte → `6700`), CSDL (chuỗi dài hơn cột).
2. **Vì sao `29/02/2004` hợp lệ còn `29/02/2003` thì không?** *Đáp:* 2004 là năm nhuận, 2003 thì không; chế độ STRICT kiểm lịch thật.
3. **Với hôm nay = 18/12/2026, ngày sinh `19/12/2012` có hợp lệ không?** *Đáp:* Không: chưa đủ 14 tuổi (còn một ngày), báo "tuổi 13 quá nhỏ cho sinh viên (tối thiểu 14)".
4. **`84382329310` có phải số điện thoại hợp lệ không?** *Đáp:* Có, 11 ký tự bắt đầu `84` nên đổi thành `0382329310`. Còn `8438232931` (10 ký tự) thì **không** (không đổi, không khớp mẫu).
5. **Ảnh 2.442 byte ghi bao nhiêu lệnh `WRITE_OBJ`?** *Đáp:* đệm thành 2.448 byte, 11 khối (10 × 240 + 48).
6. **Vì sao ảnh 7.680 byte không vừa ô PHOTO 7.680 byte?** *Đáp:* đệm luôn thêm ≥ 1 byte nên thành 7.696 byte, cần 33 khối.

---

## 13. Bẫy khi demo / khi bị hỏi

| Bẫy | Cách tránh |
|---|---|
| Nhập ngày sinh dạng `1/2/2004` rồi ngạc nhiên vì báo sai | Dùng `01/02/2004` (đủ 2 chữ số) |
| Quên rằng mốc tuổi tính theo **ngày máy** | Hôm nay của máy khác thì ranh giới 14 tuổi dịch theo; đừng hứa "sinh năm X luôn hợp lệ" |
| Nhập SĐT cố định có dấu cách vì tưởng bị chặn | `0243 765 4321` hợp lệ (cố định 02x + 9 số) |
| Tưởng CCCD kiểm cả tỉnh có thật | Chỉ kiểm khoảng 001–096 |
| Nói "lớp CSDL chặn chuỗi dài" | Đúng với SQL Server; **SQLite không ép độ dài**. Đừng dựa vào lớp này |
| Nói "JPEG cụt bị chặn ở mọi đường" | Ảnh người dùng chọn được nén lại nên không còn cụt; cổng `FF D9` bắt ảnh đến từ CSDL/hàng loạt |
| Thông báo "File ảnh 8 MB, tối đa 8 MB" nghe vô lý | `PhotoCheck` làm tròn **xuống** MB bằng phép chia nguyên: file 8,5 MB hiện "8 MB". Đúng giới hạn, chỉ là câu chữ làm tròn |
| Nhập tên có chữ số, ký hiệu | `An2`, `@evil` bị chặn; tên có `'` hoặc `-` thì được |
| Dùng email gmail sau khi đã đổi luật đuôi trường | Hồ sơ mẫu cũ sẽ không cấp được thẻ (lớp 3 chạy lại luật) |

---

## 14. Bản đồ code và cách chạy test

| Việc | File (trong `code/`) | Hàm / hằng |
|---|---|---|
| Luật hồ sơ | `host/src/sinhvien/host/ProfileValidator.java` | `validate`, `birthProblem`, `expiryProblem`, `normalizePhone`, `isEmail`, `cccdProblem`, `nameProblem`, `parseDate`; `MIN_AGE`, `MAX_AGE`, `MAX_CARD_YEARS` |
| Kiểm ảnh | `host/src/sinhvien/host/PhotoCheck.java` | `sniff`, `loadChecked`, `decodeChecked`, `verifyCardJpeg`, `dimensions`; `MAX_FILE_BYTES`, `MIN_WIDTH`, `MIN_HEIGHT`, `MAX_PIXELS` |
| Thu + nén ảnh | `host/src/sinhvien/ui/ImageUtil.java` | `toCardJpeg`, `cover`, `jpeg` |
| Vừa ô nhớ thẻ | `host/src/sinhvien/host/CardIssuer.java` | `validate`; `INFO_CAPACITY` 480, `CONTACT_CAPACITY` 240, `PHOTO_CAPACITY` 7680 |
| Mã hóa TLV, đệm | `host/src/sinhvien/host/ProfileTlv.java`, `CardCrypto.java` | `encode` (mỗi giá trị ≤ 255), `pad` |
| Mã hóa ảnh CSDL | `host/src/sinhvien/host/SchoolKey.java` | `encryptPhoto`, `decryptPhoto` |
| Form | `host/src/sinhvien/ui/StudentForm.java`, `IssueCardPage.java`, `MyInfoPage.java`, `Validators.java` | `validate`, `doIssue`, `saveContact`, `fits` |
| Xuất CSV an toàn | `host/src/sinhvien/host/CsvFile.java` | `safe`, `cell` |
| Cấu hình ảnh | `host/app.properties` | `app.photo.width` 120, `app.photo.height` 160, `app.photo.maxBytes` 7600 |
| Applet | `applet/src/sinhvien/StudentCard.java` | `writeObj`, `makeIv`; `INFO_MAX` 480, `CONTACT_MAX` 240, `PHOTO_MAX` 7680, `CHUNK` 240 |
| Test | `test/src/FeatureTest.java` | `validators()`, `photo()`, `dbOnlyAndPhotoEncryption()` |

**Chạy test:** `code\run-feature-test.cmd` (biên dịch vào thư mục tạm, không đụng `code\build`) → `TẤT CẢ 126 KIỂM TRA TÍNH NĂNG MỚI ĐỀU ĐÚNG`. (Bản đầu của script thiếu `SimTest.java` trong lệnh `javac`; đã sửa 18/12/2026.)


Tiếp theo: [../07-demo-va-van-dap/README.md](../07-demo-va-van-dap/README.md) (kịch bản demo và vấn đáp) · trước đó: [../05-phat-hanh-xac-thuc/README.md](../05-phat-hanh-xac-thuc/README.md) (phát hành và xác thực). Kiến thức nền: [../../kien-thuc/README.md](../../kien-thuc/README.md) · thiết kế: [../../03-thiet-ke.md](../../03-thiet-ke.md).
