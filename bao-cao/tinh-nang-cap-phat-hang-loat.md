# Tính năng mới: cấp thẻ hàng loạt, thêm sinh viên, xuất file và cảnh báo thẻ bị khóa

> Viết ngày 05/12/2026. Chỉ sửa **phần mềm máy tính**: applet trên thẻ **không đổi** (không phải build lại dự án JCIDE), **bảng CSDL không đổi**.
> Đã kiểm trên thẻ giả lập jCardSim + SQLite. **Chưa chạy thử trên JCIDE (PC/SC) + SQL Server và chưa bấm tay trên cửa sổ thật** (xem [mục 10](#10-giới-hạn-và-những-gì-chưa-kiểm)).

## 0. Đưa bản mới vào chạy

Lối tắt trong menu Start chạy bản **đã biên dịch sẵn**. Muốn thấy tính năng mới: đóng phần mềm, bấm đúp `code\host\chay-phan-mem.cmd` một lần (nó biên dịch lại rồi mở). Dữ liệu trong SQL Server giữ nguyên.

Nếu sắp demo theo kịch bản cũ: chạy thử bản mới trước ít nhất một lần. Có thêm một mục menu **Cấp thẻ hàng loạt**, và khi thẻ bị khóa / PIN bị khóa / thẻ không hợp lệ sẽ **tự bật hộp thoại** phải bấm đóng.

## 1. Phân tích yêu cầu

| Yêu cầu | Hiểu là | Đáp ứng bằng |
|---|---|---|
| Cấp thẻ cho **tất cả** sinh viên trong danh sách | Lần lượt từng người, không bỏ sót, biết ai xong / lỗi | Nút **Cấp cho tất cả sinh viên**; **Cấp cho mọi người chưa có thẻ** |
| Cấp thẻ cho **một vài** sinh viên | Chọn tùy ý | Ô tích ở màn **Cấp thẻ hàng loạt**; chọn nhiều dòng ở **Sinh viên & thẻ** |
| **Thêm sinh viên** | Đưa vào danh sách mà chưa cần có thẻ | Nút **Thêm sinh viên…** (ở cả hai màn) |
| **Xuất file thông tin** | Mở được bằng Excel, đúng tiếng Việt, không lộ mã bí mật | CSV danh sách sinh viên; CSV kết quả đợt cấp; phiếu bàn giao PIN/PUK (tùy chọn riêng) |
| Thẻ khóa: **header báo rõ** | Thấy ở mọi màn hình | Chip trạng thái + **dải đỏ** ngay dưới header |
| **Hộp thoại chi tiết, báo liên hệ admin** | Nói thẻ nào, của ai, vì sao, làm gì | Hộp thoại có khung **LIÊN HỆ PHÒNG ĐÀO TẠO / QUẢN TRỊ VIÊN** |

### Ràng buộc quyết định thiết kế

1. Đầu đọc mỗi lúc chỉ có **một thẻ**.
2. Applet chỉ nhận `INIT_CARD` khi thẻ **trắng** và đã xác thực PIN quản trị. Thẻ đã phát hành trả `69 85`.
3. Với thẻ ảo JCIDE, muốn có thẻ trắng khác phải **Stop rồi Run lại** applet. Phần mềm không làm thay được.
4. `INIT_CARD` sinh cặp khóa RSA mới trên thẻ, nên cấp lại cho một sinh viên làm **thẻ cũ mất hiệu lực** (CSDL ghi `REVOKED`).

Vì vậy "cấp hàng loạt" không phải bấm một nút là xong cả danh sách, mà là **hàng đợi có hướng dẫn**: chờ thẻ trắng → cấp → ghi nhận → rút thẻ → người kế.

### Ai dùng được

| Chức năng | Quản trị | Thu ngân | Giảng viên | Sinh viên (thẻ + PIN) |
|---|---|---|---|---|
| Thêm sinh viên, cấp hàng loạt, xuất file | có | không | không | không |
| Thấy dải cảnh báo và hộp thoại thẻ khóa | có | có | có | có |

## 2. Phân tích các tình trạng khóa / không hợp lệ

Đọc từ `StudentCard.java` (hàm `process`) và `CardRepository`.

### Thẻ bị khóa trả lời gì

| Lệnh | Thẻ khóa trả |
|---|---|
| `SELECT` applet | `64 00` (applet vẫn được chọn, nên các lệnh sau vẫn tới applet) |
| `B0 10` GET_STATUS | `90 00`, byte trạng thái = `02`, kèm lượt PIN / PUK còn và mã sinh viên |
| `B0 20` VERIFY_ADMIN, `B0 24` UNBLOCK_ADMIN, `B0 33` SET_LOCK | chạy bình thường (đường để quản trị mở khóa) |
| Mọi lệnh khác của applet | `64 00` |

Hệ quả: thẻ khóa **không ký được** `AUTH_CARD`, nên phần mềm không xác thực được nó là thật hay giả; mã sinh viên và họ tên hiện trên cảnh báo là theo mã thẻ tự khai.

### Bảng phân loại (lớp `CardCheck`)

| Tình trạng | Xảy ra khi | Phần mềm nhận ra bằng | Chip header | Dải dưới header | Gỡ bằng |
|---|---|---|---|---|---|
| Khóa trên chip | Quản trị **Khóa thẻ đang cắm** | trạng thái = 2, PUK còn > 0 | đỏ "Thẻ bị khóa" | đỏ **THẺ BỊ KHÓA** | Mở khóa thẻ đang cắm (PIN quản trị) |
| Khóa trên chip | Nhập sai PUK 5 lần | trạng thái = 2, PUK còn = 0 | như trên | như trên | như trên (mở khóa đặt lại bộ đếm PUK) |
| Báo mất | **Báo mất (khóa trong CSDL)** | khóa RSA khớp dòng `LOCKED` | đỏ "Đã báo mất" | đỏ **THẺ BỊ KHÓA – ĐÃ BÁO MẤT**, hiện lý do đã ghi | Mở khóa trong CSDL |
| Thẻ cũ đã thu hồi | Sinh viên đã được cấp thẻ mới | khóa RSA khớp dòng `REVOKED` | đỏ "Thẻ cũ đã thu hồi" | đỏ **THẺ ĐÃ BỊ THU HỒI** | không gỡ; dùng thẻ mới |
| Chưa đăng ký | Thẻ phát hành ngoài hệ thống | CSDL không có dòng nào của mã | đỏ "Không xác thực được" | đỏ **THẺ CHƯA ĐĂNG KÝ** | cấp lại |
| Không hợp lệ | Thẻ giả, thẻ cấp dở dang | có dòng nhưng không khóa nào khớp | đỏ "Không xác thực được" | đỏ **THẺ KHÔNG HỢP LỆ** | kiểm tra, cấp lại |
| PIN bị khóa | Sai PIN 3 lần | PIN còn = 0, thẻ vẫn thật | **vàng** "PIN bị khóa" | **vàng** **MÃ PIN BỊ KHÓA** | PUK ở màn Mã PIN |

Ghi chú:

- Thẻ cũ / thẻ giả được phân biệt bằng **chữ ký**: chỉ coi thẻ là "thẻ của dòng CSDL đó" khi nó ký được challenge bằng khóa lưu ở dòng đó. Chép khóa công khai sang thẻ khác không qua được.
- Thẻ bình thường **không phát sinh thêm APDU** nào so với trước. Chỉ thẻ không xác thực được mới có thêm `B0 31` (và `B0 32`) để phân loại.
- Khóa trên chip và khóa trong CSDL là **hai việc độc lập**. Nếu cả hai cùng khóa thì phải mở cả hai.
- Mở khóa chip không đặt lại bộ đếm **PIN**. Nếu PIN cũng đang khóa thì sau khi mở sẽ hiện cảnh báo vàng, sinh viên dùng PUK.
- **PIN quản trị** bị khóa (sai 5 lần) là chuyện của quản trị, không phải thẻ sinh viên bị khóa: không hiện dải cảnh báo.

### Quy tắc hiện hộp thoại

- Tự bật **một lần** cho mỗi lần cắm thẻ và mỗi tình trạng. Làm mới, đổi màn hình không bật lại; rút ra cắm lại thì bật.
- Nếu tình trạng xuất hiện khi thẻ đang cắm (vừa sai PIN lần 3, vừa khóa thẻ) cũng bật một lần, **sau khi** hộp thoại đang mở (báo lỗi, "Xong") được đóng.
- Mở lại bất cứ lúc nào: nút **Xem chi tiết** trên dải, hoặc bấm vào chip.
- Nội dung: mã sinh viên, họ tên và lớp (nếu CSDL có), trạng thái thẻ, lý do, hệ quả, việc cần làm theo vai trò, khung liên hệ quản trị. Chỉ quản trị mới thấy hướng dẫn thao tác mở khóa và nút **Mở màn Sinh viên & thẻ**.
- Muốn thêm địa điểm / giờ làm việc vào khung liên hệ: đặt `app.contact=...` trong file cấu hình đang dùng.

## 3. Thiết kế

### 3.1 Các lớp

```text
host (không phụ thuộc giao diện)
  CardIssuer      chuỗi lệnh cấp MỘT thẻ; đọc + kiểm hồ sơ; sinh PIN/PUK
  IssueQueue      máy trạng thái hàng đợi (không APDU, không giao diện)
  CardCheck       phân loại tình trạng thẻ
  CsvFile         ghi CSV UTF-8 BOM, chống CSV injection
  Exports         nội dung file danh sách / kết quả / phiếu bàn giao
ui
  BatchIssuePage  màn "Cấp thẻ hàng loạt"
  StudentForm     thêm sinh viên
  CardNotice      dải cảnh báo + hộp thoại chi tiết
  ExportUi        chọn nơi lưu file
```

### 3.2 Hàng đợi

```text
            ┌────────────── Bỏ qua ──────────────┐
            ▼                                    │
Lập hàng đợi ──► CHỜ THẺ TRẮNG ──bấm "Cấp thẻ"──► ĐANG CẤP
                     ▲   ▲                         │
                     │   └── thẻ không trắng / mất kết nối / sai PIN quản trị (chưa ghi gì)
                     │                             │
                     │                             ├─ xong ──────────────► CHỜ RÚT THẺ ──► người kế
                     │                             │
                     └──── thử lại cùng người ◄── CHỜ RÚT THẺ ◄── lỗi khi thẻ đã bị ghi
Hết người ► ĐÃ XONG        Hủy ► ĐÃ HỦY (thẻ đã cấp giữ nguyên)        Tạm dừng / Tiếp tục: giữa hai thẻ
```

Trạng thái từng sinh viên: **Chờ cấp · Đang cấp · Đã cấp · Lỗi · Bỏ qua · Đã hủy**.

Mỗi mã sinh viên chỉ vào hàng đợi một lần. Hồ sơ không ghi được lên thẻ (mã có ký tự lạ, thiếu họ tên, quá dài, ảnh quá lớn) bị đánh dấu **Lỗi ngay khi lập hàng đợi**, không tốn thẻ trắng.

**Sinh viên đang có thẻ** (`ACTIVE` hoặc `LOCKED`): khi bấm Bắt đầu, phần mềm liệt kê và bắt chọn **Bỏ qua những người này** hoặc **Cấp lại (thu hồi thẻ cũ)**. Không chọn cấp lại thì họ không bao giờ được cấp, kể cả khi bấm "Làm lại".

### 3.3 Cấp một thẻ (`CardIssuer`)

| Bước | Việc | Lỗi ở bước này |
|---|---|---|
| 0 | Kiểm lại CSDL: đang có thẻ mà chưa đồng ý cấp lại thì dừng | không đụng thẻ |
| 1 | Kết nối lại, `GET_STATUS`: thẻ phải **trắng** | không đụng thẻ |
| 2 | `VERIFY_ADMIN` | không đụng thẻ; **không tự thử lại** |
| 3 | `INIT_CARD` (PIN, PUK ngẫu nhiên), đọc khóa công khai | phải bỏ thẻ nếu không còn trắng |
| 4 | `VERIFY_PIN`, ghi INFO, CONTACT, ảnh (thẻ mã hóa AES) | bỏ thẻ, CSDL không đổi |
| 5 | `AUTH_CARD` bằng khóa vừa sinh | bỏ thẻ, CSDL không đổi |
| 6 | Ghi bảng `the` (thẻ cũ thành `REVOKED`) trong một transaction | rollback; bỏ thẻ |
| 7 | Chọn lại applet để **đóng phiên quản trị và phiên PIN** trên thẻ | |

Hai điểm **cố ý khác** màn "Phát hành thẻ" (cấp lẻ, giữ nguyên như cũ):

- Không ghi đè hồ sơ `sinh_vien`: hồ sơ và ảnh chỉ đọc ra từ CSDL.
- Ghi CSDL **sau cùng**. Lỗi giữa chừng thì thẻ cũ của sinh viên vẫn còn hiệu lực.

Không bao giờ hai sinh viên lên một thẻ: applet từ chối `INIT_CARD` lần hai, phần mềm kiểm `state = 0` trước mỗi lần cấp, và hàng đợi bắt xác nhận đã rút thẻ.

### 3.4 Giao PIN / PUK

Mỗi thẻ có PIN (6 số) và PUK (8 số) ngẫu nhiên riêng, chữ số đầu khác 0. CSDL **không lưu** hai mã này, nên phải giao cho sinh viên ngay. Chọn một trong hai khi bắt đầu đợt:

| Cách | Mô tả | Khi nào dùng |
|---|---|---|
| **Hiện trên màn hình** (mặc định) | Sau mỗi thẻ bật hộp thoại PIN/PUK; xem lại được tới khi bấm rút thẻ | Sinh viên đứng tại quầy |
| **Phiếu bàn giao CSV** | Phải chọn rõ + tích ô xác nhận + tự chọn nơi lưu; ghi thêm ngay sau mỗi thẻ | Cấp trước, phát sau |

Nếu ghi phiếu lỗi (ví dụ đang mở bằng Excel), phần mềm hiện PIN/PUK lên màn hình để chép lại.

### 3.5 File xuất ra

| File | Tên gợi ý | Cột | Có PIN/PUK |
|---|---|---|---|
| Danh sách sinh viên | `danh-sach-sinh-vien-<ngày giờ>.csv` | STT, mã, họ tên, ngày sinh, giới tính, lớp, khoa, khóa, hạn thẻ, quê quán, SĐT, email, có ảnh, trạng thái thẻ, lý do khóa, ngày phát hành, số lần phát hành, số dư (nghìn đồng) | **Không** |
| Kết quả đợt cấp | `ket-qua-cap-the-<ngày giờ>.csv` | STT, mã, họ tên, lớp, thẻ trước đợt, kết quả, ghi chú, thời gian | **Không** |
| Phiếu bàn giao | `phieu-ban-giao-PIN-PUK-<ngày giờ>.csv` | mã, họ tên, lớp, PIN, PUK, thời gian | **Có** |

- UTF-8 **có BOM** để Excel hiện đúng tiếng Việt; mọi ô trong ngoặc kép; xuống dòng CRLF.
- Ô bắt đầu bằng `=` `+` `-` `@` được thêm dấu `'` (chống CSV injection); tab, xuống dòng trong ô đổi thành dấu cách.
- Số bắt đầu bằng 0 và ngày `dd/MM/yyyy` được chèn một ký tự tab ở đầu để Excel không tự đổi kiểu.
- Dấu phân cách chọn được (`,` hoặc `;`). Excel dồn hết vào một cột thì xuất lại với dấu kia.

## 4. Hướng dẫn sử dụng

Đăng nhập tài khoản **quản trị**.

### Thêm sinh viên

1. **Cấp thẻ hàng loạt** (hoặc **Sinh viên & thẻ**) → **Thêm sinh viên…**
2. Nhập mã (chữ không dấu và số, tối đa 16) và họ tên; các ô khác và ảnh không bắt buộc.
3. **Thêm vào danh sách**. Mã đã có thì bị từ chối, hồ sơ cũ giữ nguyên.

### Cấp thẻ

1. Chọn người: tích ô, hoặc **Chọn tất cả** / **Chọn chưa có thẻ**; hoặc ở **Sinh viên & thẻ** giữ Ctrl / Shift chọn nhiều dòng → **Cấp thẻ cho người đã chọn**.
2. **Bắt đầu cấp** (hoặc **Cấp cho tất cả sinh viên**).
3. Trả lời lần lượt: người đang có thẻ (nếu có) → cách giao PIN/PUK → PIN quản trị thẻ (tham số cài đặt applet).
4. Đưa thẻ trắng vào → **Cấp thẻ cho &lt;mã&gt;**. Đợi xong, giao thẻ và PIN/PUK.
5. **Đã rút thẻ – tiếp tục** → lặp lại bước 4 cho người kế.
6. Xong: **Xuất kết quả đợt cấp (CSV)**.

Giữa chừng có thể **Bỏ qua người này**, **Tạm dừng**, **Làm lại mục lỗi / bỏ qua**, **Hủy hàng đợi**.

**Lấy thẻ trắng khác:**

| Chế độ | Cách làm |
|---|---|
| Thẻ ảo JCIDE (`card.mode=pcsc`) | Bấm **Đã rút thẻ – tiếp tục** → JCIDE: nút vuông đỏ (Stop) → Run lại → đợi dòng `You can send apdu with PC/SC interface now` → quay lại bấm **Cấp thẻ cho …** |
| Giả lập (`card.mode=jcardsim`) | Phần mềm tự thay thẻ trắng khi bấm **Đã rút thẻ – tiếp tục**. Nếu thẻ đang cắm không trắng, phần mềm hỏi trước khi thay |

Lưu ý với JCIDE: Run lại là **mất dữ liệu trên thẻ cũ** (CSDL còn nguyên). Chỉ thẻ cấp cuối cùng còn nằm trong thẻ ảo để demo tiếp.

### Xuất file thông tin

**Sinh viên & thẻ** → **Xuất file thông tin (CSV)** → chọn "Đang chọn" hoặc "Tất cả sinh viên" → chọn nơi lưu. Nên lưu ngoài thư mục dự án; phần mềm sẽ hỏi lại nếu thư mục thuộc kho git.

## 5. Kịch bản demo (khoảng 6 phút, JCIDE + SQL Server)

Chuẩn bị: JCIDE đã Run và bật PC/SC; phần mềm bản mới; đăng nhập quản trị. Dùng dữ liệu giả.

| # | Thao tác | Nói / chỉ vào |
|---|---|---|
| 1 | Thêm 2 sinh viên `DEMO0001`, `DEMO0002` | "Thêm vào CSDL trước, chưa cần thẻ" |
| 2 | **Cấp thẻ hàng loạt**, tích 2 người, **Bắt đầu cấp**, chọn "Hiện trên màn hình" | Hàng đợi, người đang tới lượt |
| 3 | **Cấp thẻ cho DEMO0001**, ghi lại PIN/PUK | Chip xanh "Thẻ thật" |
| 4 | Thử bấm tiếp mà chưa Run lại: **Đã rút thẻ – tiếp tục** → **Cấp thẻ cho DEMO0002** ngay | Bị từ chối "thẻ không trắng": không ghi đè được |
| 5 | JCIDE Stop → Run → **Cấp thẻ cho DEMO0002** | Cấp xong, hàng đợi hoàn tất; ghi lại PIN/PUK |
| 6 | **Xuất kết quả đợt cấp**, mở file | Đúng tiếng Việt, không có PIN/PUK |
| 7 | **Sinh viên & thẻ** → chọn `DEMO0002` → **Khóa thẻ đang cắm** → nhập PIN quản trị → đóng "Xong" | Hộp thoại **THẺ BỊ KHÓA** tự bật |
| 8 | Đóng hộp thoại, chuyển vài màn hình | Dải đỏ còn ở mọi màn |
| 9 | **Rút thẻ** → **Kết nối thẻ**; mở nhật ký APDU | `SELECT` trả `64 00`, hộp thoại bật lại |
| 10 | **Mở khóa thẻ đang cắm** | Dải đỏ biến mất |
| 11 | **Báo mất (khóa trong CSDL)**, ghi lý do | Dải **ĐÃ BÁO MẤT**, hộp thoại hiện đúng lý do; sau đó **Mở khóa trong CSDL** |
| 12 | Đăng xuất → **Sinh viên – dùng thẻ và mã PIN** → Kết nối → **Đọc thẻ**, nhập sai PIN 3 lần | Cảnh báo vàng, hướng dẫn mở bằng PUK; mở bằng PUK đã ghi ở bước 5 |

Bước 4 là phần chứng minh "không cấp hai người lên một thẻ".

## 6. Tình huống lỗi

| Tình huống | Phần mềm làm gì | Quản trị làm gì |
|---|---|---|
| Chưa Run JCIDE / chưa bật PC/SC | "Chưa kết nối được thẻ", người đó vẫn chờ | Run, bật PC/SC, bấm lại |
| Thẻ trong đầu đọc đã phát hành hoặc bị khóa | Từ chối "thẻ không trắng", không ghi gì | Đổi thẻ trắng |
| Sai PIN quản trị | Dừng, xóa PIN đã nhớ, báo số lần còn | Nhập lại cẩn thận (thẻ chỉ cho sai 5 lần; Run lại JCIDE thì bộ đếm mới) |
| Rút thẻ / Stop JCIDE khi đang cấp | **Lỗi**, bắt rút thẻ; CSDL không đổi | Run lại, **Đã rút thẻ – tiếp tục**, **Thử lại** |
| SQL Server lỗi ở bước ghi sổ | Rollback, thẻ cũ vẫn hiệu lực; thẻ vừa ghi phải bỏ | Sửa CSDL, thử lại với thẻ trắng |
| Cấp lỗi, thẻ ghi dở còn trong đầu đọc | Có thể hiện cảnh báo "THẺ KHÔNG HỢP LỆ" / "CHƯA ĐĂNG KÝ" (đúng: thẻ đó không dùng được) | Đóng, bỏ thẻ |
| Hồ sơ không hợp lệ | **Lỗi** ngay khi lập hàng đợi | Sửa dữ liệu, lập đợt mới |
| Không ghi được phiếu bàn giao | Vẫn tính đã cấp, hiện PIN/PUK lên màn hình | Chép lại; đóng Excel |
| Đóng phần mềm / đăng xuất giữa đợt | Mất hàng đợi; thẻ đã cấp và phiếu đã ghi còn nguyên | Lập đợt mới bằng **Chọn chưa có thẻ** |
| Lỡ đóng hộp thoại PIN/PUK | Còn nút **Xem lại PIN/PUK vừa cấp** tới khi rút thẻ | Nếu đã rút: cấp lại thẻ |

## 7. Bảo mật

- File danh sách và file kết quả **không có** PIN, PUK, khóa RSA, mật khẩu băm, salt (có kiểm thử dò các chuỗi này).
- PIN/PUK không lưu CSDL, không vào nhật ký APDU (lệnh `INIT_CARD`, `VERIFY_PIN`, `VERIFY_ADMIN` bị che; có kiểm thử).
- PIN quản trị chỉ giữ trong bộ nhớ trong một đợt, xóa khi xong / hủy.
- Phiếu bàn giao là **điểm yếu có chủ ý**: PIN/PUK dạng rõ, không mã hóa. Giao tận tay rồi xóa, không gửi qua nhóm chat, không để trong thư mục dự án (kho GitHub công khai). `.gitignore` đã chặn các tên file mặc định; đổi tên file thì `.gitignore` không chặn được.
- File danh sách chứa thông tin cá nhân (SĐT, email, quê quán): coi là tài liệu hạn chế.
- Sinh viên nên đổi PIN sau khi nhận thẻ (màn **Mã PIN**). Phần mềm chưa bắt buộc.
- Quyền "chỉ quản trị" được chặn ở giao diện (menu và kiểm vai trò). Lớp chặn thật trên thẻ vẫn là **PIN quản trị**.

## 8. File thay đổi

**Mới** (`code\host\src\sinhvien\`): `host\CardCheck.java`, `host\CardIssuer.java`, `host\IssueQueue.java`, `host\CsvFile.java`, `host\Exports.java`, `ui\BatchIssuePage.java`, `ui\StudentForm.java`, `ui\CardNotice.java`, `ui\ExportUi.java`.

**Mới (kiểm thử):** `code\test\src\sinhvien\ui\BatchLockTest.java`, `code\run-batch-test.cmd`.

**Sửa:**

| File | Sửa gì |
|---|---|
| `host\CardRepository.java` | thêm `insertStudent`, `studentExists`, `cardsOf`, `allCards` |
| `host\SimCardChannel.java` | thêm `replaceWithBlankCard` (chỉ chế độ giả lập) |
| `host\AppConfig.java`, `code\host\app.properties` | khóa tùy chọn `app.contact` |
| `ui\CardSession.java` | phân loại tình trạng thẻ, đếm lần cắm, câu "liên hệ quản trị" |
| `ui\MainView.java` | mục menu mới, dải cảnh báo, tự bật hộp thoại, bấm chip |
| `ui\StudentsPage.java` | chọn nhiều dòng; 4 nút: thêm, xuất, cấp người chọn, cấp người chưa có thẻ |
| `ui\Task.java`, `ui\Dialogs.java`, `ui\PinPage.java` | câu liên hệ khi gặp `64 00`; hộp chọn nhiều phương án; không hiện số âm |
| `.gitignore` | chặn các file CSV xuất ra |

## 9. Kiểm thử

Chạy ngày 05/12/2026, JDK 8, jCardSim 2.2.2 + SQLite (không đụng SQL Server, không gửi lệnh tới đầu đọc).

| Bộ | Kết quả |
|---|---|
| `BatchLockTest` (mới; `code\run-batch-test.cmd`) | **92/92**: hàng đợi, CSV, phân loại, thêm sinh viên, cấp hàng loạt, lỗi giữa chừng, file không lộ mã bí mật, các tình trạng khóa |
| `SimTest` | 49/49 |
| `DeepTest` | 167 đúng / 0 sai (11 điểm yếu đã biết từ trước) |
| `DeepTest2` | 31 đúng / 0 sai (5 điểm yếu đã biết từ trước) |
| `LedgerTest` (SQLite) | 18/18 |
| `UiShots` | 8/8 |

Không chạy: `run-test-sqlserver.cmd` và `run-ledger-test.cmd sqlserver` (đụng SQL Server đang giữ dữ liệu demo).

## 10. Giới hạn và những gì chưa kiểm

**Chưa kiểm:**

- Chưa bấm tay trên cửa sổ thật: các hộp thoại hỏi (cấp lại, giao PIN/PUK, chọn file, thêm sinh viên) và việc **tự bật** hộp thoại cảnh báo. Logic và giao diện chính đã kiểm bằng cách gọi hàm và vẽ ngoài màn hình.
- Chưa chạy trên JCIDE qua PC/SC. Riêng việc thẻ khóa vẫn trả `GET_STATUS` sau `SELECT 64 00` mới kiểm trên jCardSim. Phần mềm có đường dự phòng: nếu bị từ chối vẫn báo "Thẻ bị khóa" nhưng không đọc được mã sinh viên.
- Chưa chạy trên SQL Server.
- Chưa mở CSV bằng Excel (máy không cài).

**Giới hạn:**

- Mỗi thẻ trắng với JCIDE phải Stop / Run bằng tay.
- Hàng đợi không lưu lại khi đóng phần mềm.
- Chưa có nhập danh sách sinh viên từ file; chưa sửa / xóa hồ sơ ở màn quản lý.
- Hạn thẻ chỉ lưu để hiển thị, chưa chặn thẻ hết hạn.
- Thẻ đã khóa trên chip không xác thực RSA được (applet từ chối).

**Điều thấy trong mã cũ, chưa sửa:**

- Màn **Phát hành thẻ** → "Lấy từ CSDL": nếu sinh viên đó không có ảnh thì ảnh của người trước vẫn còn trên form. Bấm Phát hành sẽ ghi nhầm ảnh.
- Cũng màn đó, phát hành khi ô để trống sẽ ghi trống đè lên hồ sơ trong CSDL.
- Màn **Mã PIN** ghi sai PUK 5 lần thì "phải phát hành lại", nhưng applet cho quản trị mở khóa.
- **Khóa thẻ đang cắm** chỉ khóa chip, không ghi CSDL.
