# Cài đặt và cấu hình để chạy báo cáo

> Soạn 02/12/2026, **đã làm thật từ đầu đến cuối** trên một máy Windows 11: build applet trên JCIDE 7.3, chạy kịch bản APDU 38/38, chạy phần mềm với `card.mode=pcsc` và SQL Server, quay video ([video/](video/)). Mọi con số phiên bản, đường dẫn, kết quả bên dưới là của lần chạy đó. Video cấu hình: [video/cau-hinh.mp4](video/cau-hinh.mp4).
> Mật khẩu `sa` không ghi trong file này; nó nằm ở `code\host\app.local.properties` (đã `.gitignore`).

## 1. Cần những gì

| Phần mềm | Dùng để | Bản đã chạy được | Bắt buộc |
|---|---|---|---|
| **JavaCardKit (JCIDE)** | Build applet, thẻ ảo, đầu đọc ảo PC/SC | JCKit **7.3.0.0**, JCIDE `7.3.0.0` (build 2021-07-07), kèm JDK 11.0.9 riêng và PyApduTool 1.23.1122.0 | có |
| **JDK 8** | Biên dịch và chạy phần mềm máy tính (`chay-phan-mem.cmd`) | Temurin/OpenJDK `1.8.0_514` | có |
| **SQL Server** | CSDL `the_sinh_vien` | SQL Server 2022 **Express** `16.0.1000.6`, instance `SQLEXPRESS`, SQL Browser chạy | có (hoặc SQLite để thử) |
| Dịch vụ **Smart Card** (`SCardSvr`) | PC/SC của Windows | có sẵn trong Windows, đặt tự khởi động | có |
| `sqlcmd` | Chạy `SELECT` ở Lần 3 khi không dùng SSMS | ODBC 17 tools | không |
| SSMS | Xem bảng `the`, `giao_dich` bằng giao diện | SSMS 22 | không |
| NetBeans | Mở project theo cách của cô | Apache NetBeans 32 | không (`chay-phan-mem.cmd` chạy được không cần) |
| Thư viện jar | FlatLaf, jCardSim, JDBC | do `code\host\tai-thu-vien.cmd` tải | có |

## 2. Link tải (đã kiểm ngày 02/12/2026)

| Phần mềm | Link | Kết quả kiểm |
|---|---|---|
| **JavaCardKit 7.3.0.0** | <https://www.javacardos.com/tools> (mục Smart Card Development Kit → JCKit Release 7.3.0.0). Bài thông báo trên diễn đàn: <https://javacardos.com/javacardforum/viewtopic.php?t=3309> | **Không vào được lúc kiểm** (trả HTTP 522 từ máy chủ của trang). Đây là nơi phát hành chính thức theo [07 mục 5.1](../07-cai-dat-chay-that.md#51-lấy-bộ-cài-chọn-1-trong-2); nếu vẫn lỗi thì xin đúng bộ cô phát hoặc chép từ máy bạn nhóm. Cài xong kiểm tra phiên bản ở mục 3.3 |
| JDK 8 (Temurin) | <https://adoptium.net/temurin/releases/?version=8> (Windows x64, `.msi`). Hoặc `winget install -e --id EclipseAdoptium.Temurin.8.JDK` | trang mở được (200) |
| SQL Server 2022 Express | <https://download.microsoft.com/download/29654887-7cde-4397-bba3-d7f087970845/SQL2022-SSEI-Expr.exe> | tải được (200) |
| SSMS (tùy chọn) | <https://aka.ms/ssmsfullsetup>, hướng dẫn <https://learn.microsoft.com/sql/ssms/download-sql-server-management-studio-ssms>. Hoặc `winget install -e --id Microsoft.SQLServerManagementStudio.22` | cả hai mở được (200) |
| NetBeans 32 (tùy chọn) | <https://dlcdn.apache.org/netbeans/netbeans/32/netbeans-32-bin.zip>, bản lưu <https://archive.apache.org/dist/netbeans/netbeans/32/netbeans-32-bin.zip> | cả hai tải được (200) |
| FlatLaf 3.5.4, mssql-jdbc 12.8.1 | <https://repo1.maven.org/maven2/com/formdev/flatlaf/3.5.4/flatlaf-3.5.4.jar>, <https://repo1.maven.org/maven2/com/microsoft/sqlserver/mssql-jdbc/12.8.1.jre8/mssql-jdbc-12.8.1.jre8.jar> | tải được (200); `tai-thu-vien.cmd` tự tải cả 4 jar |

Không tải JCIDE từ trang bên thứ ba hoặc bản "crack": file không kiểm được và hay kèm mã độc.

## 3. Cài đặt từng bước

### 3.1 JDK 8

Cài `.msi` (đặt `JAVA_HOME` và thêm vào `PATH` khi bộ cài hỏi). Kiểm tra trong cửa sổ PowerShell **mới**:

```powershell
java -version
javac -version
```

Cần thấy `1.8.0_…` cho cả hai. Phần mềm biên dịch được từ JDK 8 trở lên; applet trong JCIDE dùng JDK 11 đi kèm bộ kit, không phụ thuộc cái này.

### 3.2 SQL Server Express

1. Chạy bộ cài, chọn **Custom** → cài tính năng *Database Engine* (instance `SQLEXPRESS`).
2. **Mixed Mode** (đăng nhập SQL + Windows), đặt mật khẩu cho `sa` (≥ 8 ký tự có hoa, thường, số, ký hiệu) và **nhớ nó**.
3. Bật **TCP/IP** cho instance (SQL Server Configuration Manager → *SQL Server Network Configuration* → *Protocols for SQLEXPRESS* → TCP/IP = Enabled), rồi khởi động lại dịch vụ `MSSQL$SQLEXPRESS`.
4. Bật dịch vụ **SQL Server Browser** (tự khởi động): `db.url` kiểu `localhost\SQLEXPRESS` cần nó để tìm cổng.

```powershell
Set-Service SQLBrowser -StartupType Automatic; Start-Service SQLBrowser
Get-Service 'MSSQL$SQLEXPRESS', SQLBrowser | Format-Table Status, Name, StartType
```

Lệnh cài không cần bấm (đã dùng ở [07 mục 4](../07-cai-dat-chay-that.md#4-cài-nhanh-cho-máy-mới-powershell-chạy-bằng-quyền-administrator), kèm cổng cố định 1433) hoặc cả bộ: [cai-dat-may-moi.ps1](../cai-dat-may-moi.ps1).

**Hai cách nối** (chọn một, ghi ở `db.url`, mục 4.2):

| Cách | `db.url` | Ghi chú |
|---|---|---|
| Tên instance (máy đã kiểm) | `jdbc:sqlserver://localhost\\SQLEXPRESS;databaseName=the_sinh_vien;encrypt=false` | cần SQL Browser; cổng động, không phải nhớ cổng |
| Cổng cố định 1433 | `jdbc:sqlserver://localhost:1433;databaseName=the_sinh_vien;encrypt=false` (mặc định trong `app.properties`) | cần đặt `TcpPort=1433` cho instance, [07 mục 4](../07-cai-dat-chay-that.md#4-cài-nhanh-cho-máy-mới-powershell-chạy-bằng-quyền-administrator) |

Database `the_sinh_vien` **không phải tạo tay**: phần mềm tự tạo 5 bảng (`sinh_vien`, `the`, `giao_dich`, `nguoi_dung`, `phong`) và 3 tài khoản mẫu ở lần chạy đầu (`db.autoCreate=true`).

### 3.3 JavaCardKit 7.3.0.0

1. Chạy bộ cài hoặc giải nén vào **`C:\JavaCardKit`** (không để thành `C:\JavaCardKit\JavaCardKit`).
2. Kiểm tra cấu trúc đúng bản 7.3.0.0 (khác bản Classic 1.0.5.x mà [07 mục 5](../07-cai-dat-chay-that.md#5-cài-jcide-trọn-bộ-javacardkit) mô tả):

| Thành phần | Đường dẫn |
|---|---|
| JCIDE | `C:\JavaCardKit\SDK\Tools\JCIDE\JCIDE.exe` (phiên bản `7.3.0.0`, build 2021-07-07) |
| Bảng điều khiển thẻ ảo | `C:\JavaCardKit\SDK\Tools\jcpanel\JCOSPanel.exe` |
| JDK của bộ kit | `C:\JavaCardKit\SDK\Tools\jdk\bin\javac.exe` (`javac 11.0.9`) |
| API Java Card 2.2.2 | `C:\JavaCardKit\SDK\Tools\ChipPack\JAVACOS\lib\java_card_kit\2_2_2\lib\api.jar` và `…\export_files\api_export_files\` |
| PyApduTool | `C:\JavaCardKit\SDK\Tools\PyApduTool\pyApdutool.exe` |

3. Hai **đầu đọc ảo** phải hiện trong Windows: `JAVACOS Virtual Contact Reader 0` và `JAVACOS Virtual Contactless Reader 1`. Không thấy thì cài lại driver (`SdtPcsc_Install` trong Start Menu).

```powershell
Get-Service SCardSvr | Format-Table Status, Name, StartType
Get-PnpDevice -Class SmartCardReader | Where-Object FriendlyName -like '*JAVACOS*'
```

JCIDE có hộp **"JCIDE Register"** nhắc đăng ký kèm số ngày đếm ngược (vào 02/12/2026 ghi 27 ngày; hộp nói bản *express* đăng ký miễn phí). Nhóm **chưa đăng ký**; đóng hộp bằng X. Đăng ký hay không là quyết định của người dùng; chưa biết hết hạn có chặn build/Run không ([kiem-tra-02-12.md](kiem-tra-02-12.md), R-07).

### 3.4 Mã nguồn và thư viện

```powershell
git clone https://github.com/hoaithu222/smart D:\sbc\smart
cd D:\sbc\smart\code\host
.\tai-thu-vien.cmd
```

(Đã có thư mục thì bỏ `git clone`.) `tai-thu-vien.cmd` tải 4 jar vào `code\host\lib`. Cần mạng lần đầu.

## 4. Cấu hình

### 4.1 Dự án JCIDE `TheSinhVien` (applet `StudentCard`)

Tạo bằng một lệnh (sinh đúng cấu hình bên dưới, chép `StudentCard.java` vào, mở JCIDE):

```powershell
cd D:\sbc\smart
.\bao-cao\cong-cu\jcide-thesinhvien.ps1 -Mo
```

| Mục | Giá trị | Vì sao |
|---|---|---|
| Thư mục dự án | `C:\workspace\TheSinhVien` | đường dẫn không dấu, không khoảng trắng |
| Package / AID | `sinhvien` / `4B 4D 41 53 56 01` | "KMASV" + 01 |
| Applet / AID, Instance AID | `StudentCard` / `4B 4D 41 53 56 01 01` | phải trùng `card.aid` của phần mềm |
| Tham số cài đặt | `38 37 36 35 34 33 32 31` (= `87654321`, PIN quản trị) | để trống thì applet từ chối cài |
| Chip Pack / Converter | `JAVACOS` / `ft222` (Java Card 2.2.2) | mặc định của bộ kit |
| Java compile | ECJ, source/target **1.7** | |
| **Encoding** | **UTF-8** | mã có chú thích tiếng Việt có dấu; để `windows-1252` thì ra 46 cảnh báo `unmappable character` và chú thích vỡ chữ. Script đã đặt UTF-8: build ra **0 lỗi, 0 cảnh báo** |

Muốn thêm PUK quản trị vào tham số cài đặt: thêm `-CoPuk` (xem [lan-1 mục 3.1](lan-1.md#31-jcide-applet-đề-tài) dòng "có PUK quản trị"). Làm tay trong JCIDE thay cho script: [lan-1 mục 3.1](lan-1.md#31-jcide-applet-đề-tài).

**Mỗi lần mở JCIDE** làm lại:

1. `Tool → IDE Options → Run/Debug → Configuration`: đánh dấu **Enable PCSC Interface** → OK. Bản 7.3 **tự bỏ dấu mỗi lần mở lại**; không có mục Server IP / Used Port / "JCVM Started by IDE".
2. **F7** (Build): Output phải có `conversion completed with 0 errors and 0 warnings` và `Task done`.
3. **Ctrl+F8** (Run): đợi Debug Shell in `You can send apdu with PC/SC interface now` (các dòng `6A 82`, `6A 86` ở giữa là bình thường).
4. Thẻ mới sau mỗi lần Run là **thẻ trắng**: chạy lại = cài lại applet = mất hết dữ liệu và khóa RSA trên thẻ.
5. Dừng: **Shift+F5**. Không bấm X cửa sổ `solution:TheSinhVien`. Đóng JCIDE (hộp "Do you need to save the solution?": chọn **No**) sẽ mở một cửa sổ JCIDE *Start Page* mới: đóng nốt bằng X (hộp tutorial thì Cancel rồi X lần nữa).

### 4.2 Phần mềm máy tính

Chép `code\host\app.properties` thành `code\host\app.local.properties` (file này không vào git) rồi sửa:

```properties
card.mode=pcsc
card.reader=JAVACOS Virtual
card.protocol=T=0
card.aid=4B 4D 41 53 56 01 01
db.url=jdbc:sqlserver://localhost\\SQLEXPRESS;databaseName=the_sinh_vien;encrypt=false
db.user=sa
db.password=<mật khẩu sa của bạn>
log.apdu=true
```

| Khóa | Đã kiểm |
|---|---|
| `card.protocol=T=0` | Java (`javax.smartcardio`) nối thẻ ảo bằng `T=0` được (`T=1` báo `connect() failed`; `*` tự chọn cũng ra `T=0`). Công cụ bài thực hành tự chọn giao thức nên in `T=1`; đó không phải lỗi |
| `card.reader=JAVACOS Virtual` | khớp `JAVACOS Virtual Contact Reader 0`; đầu đọc *Contactless* không có thẻ nên bị bỏ qua |
| `card.aid` | trùng Instance AID ở mục 4.1 |
| `db.url` | một trong hai cách ở mục 3.2 |

Đổi `card.mode=jcardsim` thì phần mềm tự chạy thẻ giả lập trong tiến trình (không cần JCIDE; dùng khi thử nhanh).

Chạy: `code\host\chay-phan-mem.cmd` (tự biên dịch rồi chạy; gõ `.\chay-phan-mem.cmd`, **không** gõ thiếu `.\`). Đăng nhập mẫu trong cửa sổ đăng nhập: `admin / admin@123`.

## 5. Kiểm tra cấu hình (làm theo thứ tự)

| # | Lệnh | Mong đợi |
|---|---|---|
| 1 | `.\kiem-tra-moi-truong.ps1` | **0 lỗi**. Trước khi Run thẻ ảo có 1 cảnh báo "JCIDE chưa chạy thẻ ảo" (bình thường): đã chạy **27 đạt, 1 cảnh báo, 0 lỗi**; sau khi Run: **28 đạt, 0 cảnh báo, 0 lỗi**. Máy chưa có SSMS/NetBeans/`sqlcmd` thêm cảnh báo (không bắt buộc) |
| 2 | JCIDE: bật PCSC, F7, Ctrl+F8 (mục 4.1) | 0 lỗi 0 cảnh báo; "You can send apdu with PC/SC interface now" |
| 3 | `.\bao-cao\cong-cu\kiem-the-ao.cmd` | `[DAT]` ở đầu đọc, `connect("T=0")`, `SELECT … → 90 00`, `GET_STATUS → 00 03 05 …` "THE TRANG"; `KET QUA: DAT` |
| 4 | `cd thuc-hanh` rồi `.\chay.cmd --pcsc=JAVACOS ..\bao-cao\kich-ban\lan1-jcide.apdu` (thẻ vừa Run, **trắng**) | `1 kịch bản: 38 đạt, 0 sai`. Xong thì Shift+F5, Ctrl+F8 lấy thẻ trắng lại |
| 5 | `.\code\host\chay-phan-mem.cmd`, đăng nhập, **Kết nối thẻ** | chip vàng "Thẻ trắng - chưa phát hành", Nhật ký APDU có `B0 10 … 00 03 05 …` |
| 6 | `.\bao-cao\cong-cu\chay-simtest.cmd eeprom` (tùy chọn) | 2 dòng `OK` soi EEPROM + "TẤT CẢ 49 KỊCH BẢN ĐỀU ĐÚNG" (không ghi đè ảnh trong `code\test\`) |

`kiem-the-ao.cmd` còn gửi được APDU tùy ý sau SELECT: `.\bao-cao\cong-cu\kiem-the-ao.cmd "JAVACOS Virtual" 4B4D4153560101 B041020000` (đọc khi chưa nhập PIN, thẻ đã phát hành trả `69 82`).

### Mỗi buổi báo cáo (tóm tắt)

1. SQL Server chạy (`Get-Service 'MSSQL$SQLEXPRESS', SQLBrowser`).
2. Mở JCIDE → bật **Enable PCSC Interface** → F7 → Ctrl+F8.
3. Không mở PyApduTool cùng lúc với phần mềm (cả hai cùng giữ thẻ): đang mở thì bấm Disconnect.
4. Chạy `chay-phan-mem.cmd`, đăng nhập, mở khung Nhật ký APDU (nút ⌨), Kết nối thẻ.

## 6. Lỗi thường gặp

| Thấy gì | Nguyên nhân | Cách xử lý |
|---|---|---|
| `kiem-the-ao.cmd`: "Không có đầu đọc … đang có thẻ" | JCIDE chưa Run, hoặc **Enable PCSC Interface** đã tự bỏ | mở lại Tools → IDE Options, đánh dấu, Build, Run |
| Phần mềm: "Không tạo được kết nối thẻ" / không thấy đầu đọc | `SCardSvr` tắt, `card.reader` sai, JCIDE chưa Run | `Start-Service SCardSvr`; kiểm `card.reader`; Run lại |
| Cả PyApduTool và phần mềm cùng báo lỗi chia sẻ | hai chương trình cùng giữ thẻ | **Rút thẻ** trong phần mềm hoặc Disconnect trong PyApduTool |
| Phần mềm: chip đỏ "Không xác thực được" | thẻ vừa Run lại (khóa RSA mới) trong khi CSDL còn khóa thẻ cũ; hoặc thẻ phát hành ngoài phần mềm | phát hành lại trên phần mềm (khóa cũ thành `REVOKED`). Đây cũng là cách chặn thẻ giả (Lần 2 bước 10) |
| "Lỗi CSDL: Violation of UNIQUE KEY constraint `uq_giao_dich_sv_bo_dem`" khi nạp/trả | chỉ gặp ở **bản phần mềm cũ** (trước 02/12 tối): phát hành lại thẻ cho mã SV đã có giao dịch thì bộ đếm thẻ mới (từ 0) đụng `(ma_sv, bo_dem)` cũ, thẻ đã nạp/trả mà CSDL không ghi | đã sửa (R-06, [kiem-tra-02-12.md](kiem-tra-02-12.md)): `giao_dich` có `the_id`, `UNIQUE(the_id, bo_dem)`; chạy bản mới thì CSDL cũ **tự nâng cấp** khi mở phần mềm (nên sao lưu trước: `BACKUP DATABASE the_sinh_vien TO DISK = ...`). Kiểm: `.\code\run-ledger-test.cmd` (SQLite) hoặc `... sqlserver` |
| Build ra 46 cảnh báo `unmappable character` | dự án để encoding `windows-1252` | `_Encoding` UTF-8 (script `jcide-thesinhvien.ps1` đã đặt) |
| `Login failed for user 'sa'` | sai mật khẩu hoặc chưa bật Mixed Mode | sửa `db.password`; Mixed Mode + khởi động lại dịch vụ |
| `Cannot open server`/`connect timed out` với `localhost\SQLEXPRESS` | SQL Browser hoặc TCP/IP tắt | mục 3.2, bước 3–4 |
| `db.url` cổng 1433 mà instance dùng cổng động | chưa đặt `TcpPort=1433` | đổi sang cách tên instance, hoặc đặt cổng cố định |
| `'chay-phan-mem.cmd' is not recognized` | PowerShell không chạy file ở thư mục hiện tại | gõ `.\chay-phan-mem.cmd` |
| `build-cap.cmd` báo thiếu JDK/JCDK | file đó viết cho bộ Classic (`C:\JavaCardKit\JDK`, `…\JCDK`) | không bắt buộc; muốn dùng thì đặt `JAVA8_HOME` và `JC222_HOME` (Oracle JC 2.2.2 SDK) |
| JCIDE hiện hộp "Register", cửa sổ *Start Page* thừa | hành vi của JCIDE 7.3 | mục 3.3 và 4.1 |
| Windows chặn chạy JCIDE/bộ cài | ứng dụng chưa ký | xem [thuc-hanh/README.md](../thuc-hanh/README.md) |

## 7. Video

Quay bằng công cụ trong [cong-cu/quay/](cong-cu/quay/) (chỉ ghi cửa sổ JCIDE, cầu nối thẻ, phần mềm và console; thao tác vẫn do người làm). Video không chứa mật khẩu `sa` (console che bằng `********`), dùng dữ liệu mẫu.

| Video | Nội dung | Thời lượng, dung lượng |
|---|---|---|
| [cau-hinh.mp4](video/cau-hinh.mp4) | kiểm môi trường, dịch vụ, cấu hình, tạo dự án JCIDE, bật PC/SC, build, Run, kiểm thẻ ảo, mở phần mềm | 3 phút, 16 MB |
| [lan1.mp4](video/lan1.mp4) | 13 bước Lần 1 + chạy kịch bản APDU 38 lệnh (38 đạt) | 8 phút, 42 MB |
| [lan2.mp4](video/lan2.mp4) | 12 bước Lần 2: AES, RSA, thẻ giả, thu hồi khóa, **bước 11b: thẻ phát hành lại nạp được (R-06 đã sửa)**, soi EEPROM bằng SimTest, chạy LedgerTest | 8 phút, 41 MB |
| [lan3.mp4](video/lan3.mp4) | Lần 3: phát hành lại cho sinh viên đã có lịch sử, ví, điểm danh, đối soát CSDL, `SELECT` bảng `the` và `giao_dich`, khóa/mở khóa thẻ, thống kê, giao diện tối | 5 phút, 27 MB |
| [bao-cao-day-du.mp4](video/bao-cao-day-du.mp4) | gộp cả bốn, có thẻ tiêu đề mỗi phần (bitrate 250 kbps, 1280×918 để nhẹ file) | 24 phút, 76 MB |

Ghi chú về nội dung: Lần 2 và Lần 3 đã **quay lại sau khi sửa R-06** (lần quay đầu phải né lỗi bằng mã SV khác); Lần 3 quay trên CT070351, đã có lịch sử từ trước, phát hành lại bằng nút "Lấy từ CSDL (phát hành lại)". Bước đổi PIN/sửa thông tin của Lần 3 không quay lại vì đã có ở Lần 1 và Lần 2. Phần `SELECT` dùng `sqlcmd` vì SSMS không được mở trong lần quay này. Dữ liệu mẫu: ngày sinh, số điện thoại, email là giá trị giả; đã bỏ các khung hình có dữ liệu thật khỏi video.

Quay lại: `.\bao-cao\cong-cu\quay\quay.ps1 bat-dau <tên>` → thao tác (đổi chú thích bằng `quay.ps1 chu "…"`, mở console có hiệu ứng gõ bằng `quay.ps1 lenh …`) → `quay.ps1 ket-thuc <tên>`; gộp: `quay.ps1 tong …`. Lưu ý: khung hình có dữ liệu cá nhân thì xóa khỏi `build\video\<tên>\khung` và dòng tương ứng ở `thoi-gian.txt` rồi chạy lại `ghep.ps1`.
