# Mã nguồn đề tài: Thẻ sinh viên (Nhóm 1 · L02)

> Đây là **bản hoàn chỉnh** của cả hai phần: applet Java Card và phần mềm máy tính (Java Swing + SQL Server). Các file trong `../th/` giải thích applet theo từng bài thực hành – vấn đáp sẽ hỏi từng dòng, nên mỗi người phải đọc hiểu phần mình trình bày.
> **Cập nhật 18/12/2026** (theo yêu cầu buổi học 16/12 của cô): PBKDF2 + khóa khôi phục (escrow), PIN mặc định bắt đổi lần đầu (SW `6986`), số thẻ có quy tắc, kiểm dữ liệu/ảnh, ma trận phân quyền, ảnh trong CSDL mã hóa. Bộ kiểm mới [run-feature-test.cmd](run-feature-test.cmd) (126 kiểm tra). Giải thích từng tính năng kèm hình: [../cuoi-ky/README.md](../cuoi-ky/README.md).
> Kiểm chứng bằng [run-test.cmd](run-test.cmd): **49/49 kịch bản** applet + thư viện + CSDL và **8/8 kiểm tra giao diện** (chạy đủ luồng qua các màn hình, chụp 14 ảnh), trên jCardSim 2.2.2 + SQLite. Ngày 23/11/2026 thêm [run-test-sqlserver.cmd](run-test-sqlserver.cmd): cùng bộ kịch bản trên **SQL Server 2022 Express thật** (52/52, database riêng `the_sinh_vien_test` tự tạo/xóa) và [applet/build-cap.cmd](applet/build-cap.cmd): applet qua bộ chuyển đổi Java Card 2.2.2 + Off-card Verifier của Oracle (0 lỗi). **Chưa Run thẻ ảo trong giao diện JCIDE** – làm theo [../07-cai-dat-chay-that.md](../07-cai-dat-chay-that.md) mục 5 rồi ghi nhật ký ở [../04-moi-truong-cau-hinh.md](../04-moi-truong-cau-hinh.md). Kiểm tra cả môi trường một lệnh: [../kiem-tra-moi-truong.ps1](../kiem-tra-moi-truong.ps1).

## Cấu trúc

```text
code/
├── applet/src/sinhvien/StudentCard.java   ← applet: chép vào project JCIDE (package sinhvien)
├── host/                                  ← THƯ MỤC PROJECT NETBEANS (Project Folder)
│   ├── app.properties                     ← cấu hình: card.mode, đầu đọc, AID, SQL Server, giao diện
│   ├── tai-thu-vien.cmd                   ← tải 4 jar vào lib\
│   ├── chay-phan-mem.cmd                  ← biên dịch + chạy không cần NetBeans
│   ├── lib/                               ← flatlaf, mssql-jdbc (jre8), sqlite-jdbc, jcardsim
│   └── src/sinhvien/
│       ├── host/                          ← lõi, không phụ thuộc giao diện
│       │   ├── AppConfig.java             đọc app.properties
│       │   ├── ApduChannel.java           giao diện "đường truyền APDU"
│       │   ├── PcscChannel.java           JCIDE / đầu đọc thật qua PC/SC (mở rộng SmartCardWord của cô)
│       │   ├── SimCardChannel.java        thẻ giả lập jCardSim chạy StudentCard ngay trong phần mềm
│       │   ├── LoggingChannel.java        nhật ký APDU (che PIN) cho console + khung trên giao diện
│       │   ├── CardClient.java            mỗi lệnh APDU = 1 hàm; SW -> thông báo tiếng Việt
│       │   ├── CardCrypto.java            đệm ISO 9797-1 M2, dựng khóa RSA, kiểm SHA1withRSA
│       │   ├── ProfileTlv.java            thông tin sinh viên dạng TLV (UTF-8)
│       │   ├── ProfileValidator.java      kiểm ngày sinh, SĐT, email, CCCD, mã SV… (báo mọi lỗi một lượt, chuẩn hóa giá trị)
│       │   ├── PhotoCheck.java            kiểm ảnh: kích thước file, chữ ký byte JPEG/PNG, bom ảnh, JPEG cuối cùng đủ dữ liệu
│       │   ├── PinPolicy.java             chế độ PIN ban đầu (DEFAULT/RANDOM/OWN) + chính sách PIN mới
│       │   ├── CardNumber.java            số thẻ KMA-yyyyMMdd-NNNNNN (tạo/kiểm/tách)
│       │   ├── SchoolKey.java             khóa trường escrow.key → khóa khôi phục (RK) từng thẻ, khóa mã ảnh DB
│       │   ├── Permissions.java           ma trận vai trò × chức năng × nền tảng (admin không ở điện thoại)
│       │   ├── CardIssuer.java            phát hành 1 thẻ: kiểm → INIT_CARD → khóa công khai → ghi dữ liệu → ghi sổ DB
│       │   ├── CardRepository.java        JDBC: đăng nhập, sinh viên, thẻ, biên nhận, thống kê
│       │   ├── DatabaseBootstrap.java     tự CREATE DATABASE + chạy schema + báo lỗi dễ hiểu
│       │   └── db/schema-sqlserver.sql, db/schema-sqlite.sql
│       └── ui/                            ← giao diện Swing + FlatLaf
│           ├── App.java                   main: cấu hình → giao diện → CSDL → phiên thẻ → đăng nhập
│           ├── LoginDialog.java           đăng nhập cán bộ / chế độ sinh viên
│           ├── MainView.java              thanh bên theo vai trò, header chip thẻ, khung Nhật ký APDU
│           ├── CardSession.java           trạng thái thẻ dùng chung (cắm/rút, thẻ thật, đã nhập PIN)
│           ├── Page.java, Task.java       khung màn hình; chạy việc chậm ngoài luồng giao diện
│           ├── Theme.java, Ui.java, Icons.java, BarChart.java, Fmt.java, Validators.java, ImageUtil.java, Dialogs.java
│           ├── FirstPinDialog.java        hộp thoại bắt đổi PIN lần đầu
│           └── DashboardPage, IssueCardPage, BatchIssuePage, StudentsPage, MyInfoPage, PinPage,
│               WalletPage, CashierPage, AttendancePage, SecurityPage, StatsPage
├── applet/build-cap.cmd                   ← build CAP bằng bộ chuyển đổi Java Card 2.2.2 + Off-card Verifier
├── test/src/SimTest.java                  ← 49 kịch bản (applet + host + CSDL); -Dtest.config=… thì chạy trên SQL Server thật
├── test/src/LedgerTest.java               ← 18 kiểm tra sổ giao dịch theo từng thẻ (R-06) + nâng cấp CSDL cũ; SQLite hoặc SQL Server thật
├── test/src/DeepTest.java, DeepTest2.java ← kiểm thử chuyên sâu (170 + 32 kiểm tra, fuzz, đối chiếu AES/SHA-256/PBKDF2 bằng JDK, dò PIN offline)
├── test/src/FeatureTest.java              ← 126 kiểm tra các tính năng theo yêu cầu 16/12 (PIN mặc định, 6986, escrow, số thẻ, validate, ảnh, quyền); -Dtest.config=… thì chạy trên SQL Server thật
├── test/src/sinhvien/ui/BatchLockTest.java← 97 kiểm tra cấp hàng loạt + khóa thẻ qua giao diện
├── test/src/sinhvien/ui/UiShots.java      ← chạy luồng qua giao diện + chụp ảnh màn hình
├── run-test.cmd                           ← SimTest + UiShots (SQLite, không cần cài gì)
├── run-feature-test.cmd                   ← FeatureTest (SQLite, biên dịch vào thư mục tạm, không đụng code\build)
├── run-deep-test.cmd, run-deep-test2.cmd  ← DeepTest, DeepTest2
├── run-batch-test.cmd                     ← BatchLockTest
├── run-ledger-test.cmd                    ← LedgerTest (SQLite); thêm tham số sqlserver để chạy trên SQL Server thật (database the_so_gd_test)
└── run-test-sqlserver.cmd                 ← SimTest trên SQL Server thật (database the_sinh_vien_test)
```

## Chạy

| Muốn | Làm |
|---|---|
| Lần đầu | `host\tai-thu-vien.cmd` |
| Chạy trong NetBeans | Tạo project theo [04 mục 4](../04-moi-truong-cau-hinh.md#4-cấu-hình-project-netbeans), F6 |
| Chạy không cần NetBeans | `host\chay-phan-mem.cmd` |
| Xem thử khi chưa cài JCIDE / SQL Server | `app.properties`: `card.mode=jcardsim`, `db.url=jdbc:sqlite:the_sinh_vien.db` ([04 mục 4.4](../04-moi-truong-cau-hinh.md#44-chạy-nhanh-không-cần-netbeans--jcide--sql-server)) |
| Demo báo cáo | JCIDE Run + SQL Server, `card.mode=pcsc` ([04 mục 7](../04-moi-truong-cau-hinh.md#7-chạy-demo-đúng-chuẩn-báo-cáo-jcide--sql-server)) |
| Kiểm thử tính năng mới (18/12) | `run-feature-test.cmd` → `126` kiểm tra đạt (SQL Server thật: 127, thêm `-Dtest.config=<file .properties>`, database `the_sinh_vien_test` tự tạo/xóa) |
| Kiểm thử | `run-test.cmd` → hai dòng `TẤT CẢ … ĐỀU ĐÚNG`; `run-test-sqlserver.cmd` → `52 KỊCH BẢN … SQL Server thật`; `applet\build-cap.cmd` → `0 errors`, `0 warnings` |
| Kiểm tra môi trường | `powershell -ExecutionPolicy Bypass -File ..\kiem-tra-moi-truong.ps1` (thêm `-ChayKiemThu` để chạy luôn 3 bộ kiểm thử) |

## Kết quả kiểm thử ngày 18/12/2026 (chạy trên máy soạn notes)

| Bộ kiểm | Kết quả | Ghi chú |
|---|---|---|
| `SimTest` | 49/49 (SQLite) · 52/52 (SQL Server thật) | applet + thư viện + CSDL |
| `DeepTest` | 170 đúng · 0 sai · 11 điểm yếu đã biết | đối chiếu PBKDF2/AES/SHA-256 độc lập bằng JDK |
| `DeepTest2` | 32 đúng · 0 sai · 5 điểm yếu đã biết | dò PIN offline đo ~0,27 ms/lần |
| `LedgerTest` | 18/18 (SQLite) · 18/18 (SQL Server thật) | sổ giao dịch từng thẻ + nâng cấp CSDL cũ |
| `UiShots` | 8/8 | luồng qua các màn hình, chụp ảnh |
| `BatchLockTest` | 97/97 | cấp hàng loạt, 6986, khóa thẻ |
| **`FeatureTest`** | **126/126** (SQLite) · **127/127** (SQL Server thật) | tính năng mới theo yêu cầu 16/12 |
| Nâng cấp CSDL cũ | đạt (SQLite + SQL Server) | tự thêm cột `so_the`, `escrow_nonce`, … |
| CAP Java Card 2.2.2 | 0 lỗi · 0 cảnh báo · 9324 byte; Off-card Verifier 0 lỗi | `applet\build-cap.cmd` |

**Chưa làm:** chạy applet trong giao diện JCIDE / thẻ thật (mới kiểm bằng jCardSim). **Phải sao lưu `escrow.key`** (nằm cạnh `app.properties`, đã `.gitignore`): mất file = mất khả năng cấp lại PIN bằng khóa khôi phục và mất ảnh mã hóa trong CSDL. Thẻ phát hành bằng applet **cũ** (băm SHA-256) không tương thích applet mới: cài lại applet / phát hành lại.

## Ảnh giao diện

Chụp bởi `UiShots` (thẻ giả lập + SQLite, dữ liệu mẫu của nhóm) – dùng được cho Chương 2 của báo cáo: [../images/giao-dien/](../images/giao-dien/).

| | |
|---|---|
| ![Đăng nhập](../images/giao-dien/00-dang-nhap.png) | ![Tổng quan](../images/giao-dien/01-tong-quan.png) |
| ![Phát hành thẻ](../images/giao-dien/02-phat-hanh-the.png) | ![Thông tin thẻ](../images/giao-dien/04-thong-tin-the.png) |
| ![Thu ngân](../images/giao-dien/07-thu-ngan.png) | ![Bảo mật thẻ](../images/giao-dien/09-bao-mat-the.png) |

## Khác biệt jCardSim ↔ JCIDE / thẻ thật cần biết

| Điểm | jCardSim 2.2.2 | JCIDE / thẻ JCOP |
|---|---|---|
| `SELECT` | Không nhận qua `transmitCommand` – `SimCardChannel` tự chuyển sang `selectAppletWithResult` | Gửi `00 A4 04 00 …` bình thường |
| Rút thẻ | `reset()` không xóa RAM → "Rút thẻ" = chọn applet khác để `deselect()` chạy (đúng kịch bản 1 của TH2) | Ngắt kết nối xóa `CLEAR_ON_RESET` và cờ PIN |
| Modulus RSA | 129 byte (có byte `00` đầu) | 128 byte; máy tính dùng `new BigInteger(1, …)` nên cả hai đều đúng |
| Sinh khóa RSA-1024 | ~0,1 giây | Giả lập vài giây; thẻ thật 2–15 giây |
| Thuật toán | Có SHA-256, khóa AES tạm | Chưa kiểm – applet tự lùi về SHA-1 / khóa AES bền nếu thiếu |

## Khi biên dịch bằng JDK mới hơn 8

Biên dịch ở mức Java 8 bằng JDK 11+ phải dùng `-source 8 -target 8`, **không** dùng `--release 8` (bộ API của `--release 8` thiếu `javax.smartcardio`). Các script `.cmd` dùng mặc định của JDK đang cài nên không gặp vấn đề này.
