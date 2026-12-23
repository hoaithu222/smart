# Bài điều kiện Smart Card 2026-2027

**Hạn nộp: 21h ngày 23/12/2026.** File nộp: [L02_59_CT070254_VuThiHoaiThu.docx](L02_59_CT070254_VuThiHoaiThu/L02_59_CT070254_VuThiHoaiThu.docx)

> Thư mục cùng tên ở `D:\sbc\smart\L02_59_CT070254_VuThiHoaiThu` là bài soạn trước cho 6 bài thực hành, **không phải** đề cô giao ngày 23/12. Đừng nộp nhầm.

## 1. Nộp bài

1. Chạy thử trên JCIDE (mục 2).
2. Mở file Word, xem lại phòng ban `CNTT`, ngày vào làm `01/09/2026` và danh sách lương câu 4: đây là dữ liệu ví dụ.
3. Nộp file Word vào link của lớp L02: https://forms.gle/q1ef3K6VUcbPyBwi7
4. Vào [thư mục Drive của cô](https://drive.google.com/drive/folders/14OND0LYr_2xWleghHiKmoVnAbRIruvVz?usp=sharing), mở file danh sách L02, tích X vào cột "Đã nộp" ở dòng STT 59.

## 2. Chạy trên JCIDE

### Máy có JCKit 7.x (có thư mục `C:\JavaCardKit\SDK\Tools\ChipPack`)

```powershell
cd D:\sbc\smart\bai-dieu-kien
```

```powershell
.\jcide.cmd tao
```

Lệnh trên tạo 5 dự án `DK1` đến `DK5` trong `C:\workspace`, đã đặt sẵn AID và tham số. Với từng bài:

1. `.\jcide.cmd mo DK1`
2. **Tool → IDE Options**: đánh dấu **Enable PCSC Interface** (bị bỏ đánh dấu mỗi lần mở lại JCIDE).
3. **F7**, đợi `Task done`. **Ctrl+F8**, đợi `You can send apdu with PC/SC interface now`.
4. `.\jcide.cmd kiem DK1`, bấm Enter khi được hỏi. Dòng cuối phải là `0 sai`.
5. **Shift+F5** rồi mới chuyển sang bài khác.

Sửa mã trong thư mục này thì dự án trong `C:\workspace` không tự đổi: xóa dự án đó rồi `tao` lại.

### Máy có JCIDE bản khác

Tạo project, tạo package và class, dán mã, đặt AID theo bảng ở trang 1 của file Word (chuột phải → **Change AID**), Build, Run, rồi gửi lệnh theo bảng APDU của từng câu.

- Câu 3: Package AID là `45 4D 50 43 41 52 44`, Applet AID là `45 4D 50 43 41 52 44 30 31`.
- Câu 4: hai package. Build `bai4_MayChu` trước. `LuongInterface` là interface, không đặt làm applet.

### Chương trình host (câu 1 và câu 5)

Khi thẻ ảo đang Run:

```powershell
cd D:\sbc\smart\bai-dieu-kien\L02_59_CT070254_VuThiHoaiThu\host
```

```powershell
javac HostBai1.java HostBai5.java
```

```powershell
java HostBai1
```

```powershell
java HostBai5
```

## 3. Kiểm tra không cần JCIDE

```powershell
.\kiem-tra.cmd
```

Chạy 5 kịch bản APDU và các trường hợp biên trên thẻ giả lập jCardSim, chạy hai chương trình host, rồi chuyển CAP bằng bộ Java Card 2.2.2 kèm bộ Verifier. Gõ lệnh bằng tay: `.\chay.cmd bai5_KySo.KySoApplet`.

jCardSim không mô phỏng tường lửa giữa các applet, nên câu 4 cần chạy lại trên JCIDE.

## 4. Đổi dữ liệu rồi tạo lại file Word

Mã và bảng APDU trong Word được lấy từ `code\`, `host\`, `apdu\`, nên sửa ở đó rồi tạo lại. Chạy trong thư mục này:

1. `npm install docx@9` (một lần).
2. Đổi phòng ban, ngày vào làm: sửa dòng `const nv=` trong `cong-cu\sinh-apdu.js`, rồi `node cong-cu\sinh-apdu.js L02_59_CT070254_VuThiHoaiThu\apdu`. Sửa cùng giá trị trong `host\HostBai1.java` và phần kết quả mẫu trong `cong-cu\tao-word.js`.
3. `.\kiem-tra.cmd`
4. `node cong-cu\tao-word.js` (đóng file Word trước). Lệnh này ghi đè mọi chỉnh sửa tay trong file Word.
