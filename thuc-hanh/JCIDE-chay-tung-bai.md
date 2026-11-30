# Chạy lại từng bài thực hành trên JCIDE

Dùng cho máy đã cài bộ JCKit 7.3.0.0 vào `C:\JavaCardKit`. Mỗi **phần** của bài thực hành có một dự án JCIDE riêng trong `C:\workspace`, đã cấu hình sẵn applet và tham số cài đặt.

## Video thao tác

Quay trên thẻ ảo JCIDE, có chú thích từng bước, không có tiếng. Chỉ ghi cửa sổ JCIDE và cửa sổ lệnh; đoạn chờ đã được rút ngắn.

| Bài | Các phần trong video | Dài | Video |
|---|---|---|---|
| Kết nối | `CNT` | 1:21 | [huong-dan-ket-noi-jcide.mp4](video/huong-dan-ket-noi-jcide.mp4) |
| Bài 1 | `TH1` | 2:45 | [huong-dan-TH1-jcide.mp4](video/huong-dan-TH1-jcide.mp4) |
| Bài 2 | `TH2a`, `TH2b` | 2:32 | [huong-dan-TH2-jcide.mp4](video/huong-dan-TH2-jcide.mp4) |
| Bài 3 | `TH3` | 1:52 | [huong-dan-TH3-jcide.mp4](video/huong-dan-TH3-jcide.mp4) |
| Bài 4 | `TH4a`–`TH4e` | 6:54 | [huong-dan-TH4-jcide.mp4](video/huong-dan-TH4-jcide.mp4) |
| Bài 5 | `TH5a`, `TH5b` | 2:13 | [huong-dan-TH5-jcide.mp4](video/huong-dan-TH5-jcide.mp4) |
| Bài 5 mở rộng | `TH5at1`–`TH5at4` | 4:54 | [huong-dan-TH5-mo-rong-jcide.mp4](video/huong-dan-TH5-mo-rong-jcide.mp4) |
| Bài 6 | `TH6`, gồm đối chiếu mật mã | 2:43 | [huong-dan-TH6-jcide.mp4](video/huong-dan-TH6-jcide.mp4) |
| Bài 7 | `TH7` | 1:08 | [huong-dan-TH7-jcide.mp4](video/huong-dan-TH7-jcide.mp4) |

- Video bài kết nối chỉ gồm phần applet trên JCIDE, **không có chương trình máy tính** `Connect_Ex_GUI` (cách chạy: [README](README.md), `chay-ket-noi.cmd pcsc`).
- Ở một số video, cửa sổ lệnh hiện lên trước khi thấy dòng `You can send apdu...`. Khi tự làm vẫn đợi dòng đó rồi mới chạy `kiem`.

## 1. Kết quả đã chạy trên JCIDE (29/11/2026)

Cả 18 phần đạt: **129/129** lệnh kiểm và đối chiếu mật mã bài 6 **27/27**. Đây là thẻ ảo của JCIDE, **chưa chạy trên thẻ thật**.

| Tên | Applet được cài | Tham số cài đặt | Kết quả |
|---|---|---|---|
| `CNT` | `cnt` | | 4/4 |
| `TH1` | bài 1: `Applet1`–`Applet4`, `Calculator` | | 31/31 |
| `TH2a` | bài 2: `Applet1`, `Applet2` | | 14/14 |
| `TH2b` | `Applet2`, `Applet3` | Applet2: `36 36 36 36 36 36` | 8/8 |
| `TH3` | bài 3: `Applet1`–`Applet3` | | 12/12 |
| `TH4a` | bài 4: `Applet1` | | 1/1 |
| `TH4b` | `Applet2` | Instance AID `44 49 45 4D 5F 54 48 49`, dữ liệu `53 56 30 31 09` | 1/1 |
| `TH4c` | `Applet2` | chỉ Instance AID, không dữ liệu | 1/1 |
| `TH4d` | `Applet3` | như `TH4b` | 21/21 |
| `TH4e` | `Applet3` | chỉ Instance AID, không dữ liệu | 1/1 |
| `TH5a` | `masterApp` và 5 applet `slavePack` | | 5/5 |
| `TH5b` | chỉ `slaveApp` (`masterPack` được nạp, không cài) | | 1/1 |
| `TH5at1` | `ChuApplet`, `KhachApplet`, `KeXamNhap` | | 8/8 (sau khi sửa, xem mục 6) |
| `TH5at2` | `ChuApplet`, `KhachApplet` | KhachApplet: khóa `FF EE ... 11 00` | 1/1 |
| `TH5at3` | `ChuApplet`, `KhachApplet` | cả hai dùng khóa trên | 1/1 |
| `TH5at4` | chỉ `KhachApplet` (gói chủ được nạp, không cài) | | 1/1 |
| `TH6` | bài 6: `HashApplet`, `AesApplet`, `RsaApplet` | | 13/13 |
| `TH7` | bài 7: APDU mở rộng (T = 1) | | 5/5 |

## 2. Chuẩn bị (một lần)

1. Cài JCIDE xong và mở được. Windows chặn thì đọc đúng thông báo, xem [README mục 4.1](README.md#41-cài-đặt).
2. Tạo dự án (dự án đã có thì lệnh bỏ qua):

```powershell
D:\sbc\smart\thuc-hanh\jcide.cmd tao
```

## 3. Các bước cho một phần (ví dụ `TH1`)

Mở PowerShell:

```powershell
cd D:\sbc\smart\thuc-hanh
```

1. Mở dự án:

```powershell
.\jcide.cmd mo TH1
```

2. **Tool → IDE Options**, đánh dấu **Enable PCSC Interface** → **Apply** → **OK**. Ô này **bị bỏ đánh dấu mỗi lần mở lại JCIDE**.
3. Bấm **F7** (build), đợi `Task done` ở khung Output.
4. Bấm **Ctrl+F8** (Run). Đợi khung Debug Shell hiện `You can send apdu with PC/SC interface now`.
5. Gửi bộ lệnh kiểm, bấm **Enter** khi công cụ hỏi:

```powershell
.\jcide.cmd kiem TH1
```

6. Xem dòng cuối `... đạt, ... sai`, rồi bấm **Shift+F5** để dừng thẻ ảo.

Mỗi lần Run là một thẻ trắng. Muốn kiểm lại một phần: Shift+F5, Ctrl+F8, rồi `kiem`.

## 4. Chuyển sang phần khác

Làm ngay trong cửa sổ JCIDE đang mở thì không phải bật lại PCSC:

1. **Shift+F5**.
2. **Ctrl+O**, gõ đường dẫn, ví dụ `C:\workspace\TH2a\TH2a.jcsln`, nhấn Enter.
3. Hỏi lưu dự án cũ: chọn **No** (chọn **Yes** nếu bạn đã sửa mã).
4. **F7**, **Ctrl+F8**, rồi `.\jcide.cmd kiem TH2a`.

Mỗi lúc chỉ chạy **một** thẻ ảo. In lại danh sách phần: `.\jcide.cmd danhsach`.

Riêng bài 6 còn phần đối chiếu mật mã. Run lại `TH6` rồi:

```powershell
.\kiem-mat-ma.cmd --pcsc
```

### Quay lại video

`cong-cu\jcide\quay\quay.ps1 -Lab TH3` ghi hình, đổi chú thích và tự chạy các lệnh; **bạn vẫn bấm trong JCIDE** theo mục 3 (với các phần có tham số thì mở thêm **Run or Debug Configuration** rồi đóng). Tên bài: `CNT`, `TH2`, `TH3`, `TH4`, `TH5`, `TH5mr`, `TH6`, `TH7`. Xong thì ghép trong `build\video\<tên>`:

```powershell
cd D:\sbc\smart\thuc-hanh\build\video\TH3; .\ghep.ps1 -ThuMucRa D:\sbc\smart\thuc-hanh\video -Ten huong-dan-TH3-jcide.mp4
```

## 5. Xem, sửa tham số và gửi lệnh bằng tay

- Tham số cài đặt: **Debug → Run or Debug Configuration → Package Upload**, chọn applet → **Edit**.
- Khi Run, JCIDE mở cửa sổ `solution:<tên>` có tab **Apdu** để gõ `CLA INS P1 P2 Lc Data Le` rồi **Send** (chưa thử gửi lệnh từ cửa sổ này). **Đừng bấm X đóng nó**: cầu nối thẻ sẽ thoát.
- PyApduTool giữ thẻ độc quyền: dùng xong bấm **Disconnect** trước khi chạy `kiem`.
- Bạn sửa mã trong `thuc-hanh\src` thì dự án trong `C:\workspace` **không tự cập nhật**: xóa thư mục dự án đó rồi chạy lại `jcide.cmd tao`.

## 6. Hai điều chỉ JCIDE mới bộc lộ

1. **Bài 5 mở rộng từng trả `6F 00`** dù thẻ giả lập đạt. Applet chủ tạo bộ mã AES với `externalAccess = false` rồi dùng nó qua `Shareable` (lúc applet khách đang được chọn), JCIDE ném `SecurityException`. Đã sửa trong [DichVu.java](src/chiaSeAnToan/DichVu.java).
2. **Mỗi tệp phải được khai báo trong dự án.** Interface và lớp thường cần dòng `CLASS`; thiếu thì build báo `cannot be resolved`. `jcide.cmd tao` đã tự ghi. Dự án tự tạo thì chuột phải vào package → **Refresh**.

## 7. Lỗi đã gặp khi chạy thử

| Hiện tượng | Nguyên nhân và cách xử lý |
|---|---|
| Windows chặn khi cài hoặc mở JCIDE | Đọc đúng thông báo chặn, xem [README mục 4.1](README.md#41-cài-đặt) |
| `No card present`, Debug Shell không hiện `You can send apdu...` | Chưa đánh dấu **Enable PCSC Interface**. Shift+F5, bật lại (mục 3 bước 2), Ctrl+F8 |
| Build báo `... cannot be resolved` | Tệp chưa được khai báo trong dự án (mục 6) |
| Hộp **Windows Security** hỏi tường lửa khi Run | Chạy thẻ ảo không cần cho phép: chọn **Cancel** thì cả 18 phần vẫn đạt |
| `Too bad: Smart Card Proxy service has exit` | Đã đóng cửa sổ cầu nối. Shift+F5 rồi Run lại |
| `You haven't added any package in Configurations` | Dự án chưa có cấu hình chạy: **Add package → Install applet**. Dự án do `jcide.cmd tao` tạo đã có sẵn |
| NetBeans báo `Java 21 or newer required` | `JAVA_HOME` trỏ tới JDK cũ. Ghi dòng `netbeans_jdkhome="<thư mục JDK đi kèm NetBeans>"` vào `%APPDATA%\NetBeans\32\etc\netbeans.conf` |
