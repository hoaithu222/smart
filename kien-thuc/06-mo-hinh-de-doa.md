# 06 · Mô hình đe dọa của hệ thống thẻ sinh viên

> Trả lời có hệ thống câu "hệ thống an toàn tới đâu": **bảo vệ cái gì**, **trước ai**, **họ làm được gì**, **chặn ở đâu**, **còn lại rủi ro gì**. Mã F-xx, R-xx, SIM-xx trùng với [03 mục 5.6](../03-thiet-ke.md#56-giới-hạn-nói-thẳng-khi-bị-hỏi) và [bao-cao/kiem-tra-02-12.md](../bao-cao/kiem-tra-02-12.md).

## 1. Tài sản cần bảo vệ

| Tài sản | Nằm ở | Mục tiêu |
|---|---|---|
| Thông tin cá nhân, ảnh | thẻ (bản mã), CSDL (rõ) | bí mật khi mất thẻ; chỉ phòng Đào tạo sửa học vụ |
| PIN, PUK, PIN quản trị | thẻ (băm) | không ai biết; không dò được |
| Số dư ví | thẻ (bền) | đúng, không tăng/giảm sai |
| Sổ giao dịch | CSDL | đúng, có bằng chứng, không chối được |
| Khóa bí mật RSA của thẻ | thẻ | không rời chip |
| DEK | thẻ (đã bọc; RAM khi phiên mở) | không rời chip |
| Bảng khóa công khai `the` | CSDL | toàn vẹn (gốc tin cậy) |
| Điểm danh | CSDL | chỉ người có thẻ thật mới điểm danh |

## 2. Ai có thể tấn công

| Kẻ tấn công | Có gì trong tay | Muốn gì |
|---|---|---|
| A1 · Người nhặt được thẻ | thẻ, không PIN | đọc thông tin, tiêu tiền |
| A2 · Bạn cùng phòng (thấy PIN) | thẻ + PIN một lúc | tiêu tiền, sửa thông tin |
| A3 · Sinh viên gian lận | thẻ của mình + PIN | tăng số dư, điểm danh hộ, chối giao dịch |
| A4 · Thu ngân gian lận | máy thu ngân, đầu đọc | trừ tiền nhiều hơn, nạp ảo |
| A5 · Phần mềm độc trên máy tính | điều khiển phần mềm, thấy APDU | lấy PIN, chèn lệnh |
| A6 · Kẻ có quyền ghi CSDL | sửa bảng | thay khóa công khai, sửa sổ |
| A7 · Kẻ có phòng thí nghiệm phần cứng | mổ chip, đo điện năng | đọc EEPROM, lấy khóa |
| A8 · Kẻ làm thẻ giả | thẻ trắng, đầu đọc | giả thẻ của người khác |

## 3. Bảng đe dọa – biện pháp – rủi ro còn lại

| # | Đe dọa | Kẻ | Biện pháp của đề tài | Rủi ro còn lại |
|---|---|---|---|---|
| T1 | Đọc thông tin trên thẻ nhặt được | A1 | AES + PIN; phiên trong RAM | Thấp (cần dò PIN offline qua EEPROM, A7) |
| T2 | Dò PIN qua đầu đọc | A1 | `OwnerPIN` 3 lần, bộ đếm bền, giảm trước | Rất thấp |
| T3 | Dò PIN offline | A7 | băm có salt | **Cao nếu đọc được EEPROM** (dưới 1 giây, F-11); thẻ thật khó đọc |
| T4 | Tiêu tiền khi biết PIN | A2 | PIN trong mỗi lệnh; biên nhận có chữ ký | Không chặn được (đúng thiết kế: biết PIN = chủ thẻ) |
| T5 | Tự tăng số dư | A3 | Số dư chỉ đổi qua `TOPUP` (cần PIN) | **Thẻ không kiểm thu ngân** (F-03): sinh viên tự "nạp" không cần đưa tiền; CSDL lộ ra khi đối chiếu tiền mặt |
| T6 | Sửa biên nhận / gửi lại biên nhận cũ | A3, A4 | chữ ký RSA, bộ đếm, `UNIQUE` | Thấp; F-08 (biên nhận thật đến muộn bị từ chối), F-09 (bộ đếm quay vòng) |
| T7 | Điểm danh hộ không có thẻ | A3 | thẻ ký `CHECK_IN` | Thấp |
| T8 | Điểm danh hộ **có** thẻ bạn | A3 | — | Không chặn (`CHECK_IN` không PIN, F-04); đẩy hết nhật ký nạp/trả |
| T9 | Thẻ giả cùng mã SV | A8 | thử thách – phản hồi, khóa từ CSDL | Thấp |
| T10 | Thay khóa công khai trong CSDL | A6 | — | **Cao nếu có quyền ghi CSDL** (đã chạy); dùng `sa` |
| T11 | Lấy PIN khi gõ trên máy tính | A5 | Nhật ký APDU che PIN | **Không chặn** (APDU đi rõ, PIN gõ trên bàn phím máy tính) |
| T12 | Chèn lệnh sau khi xác thực | A5 | thao tác tiền cần PIN trong lệnh | Trung bình (không có kênh bảo mật) |
| T13 | Đổi số tiền hiển thị khác số tiền gửi thẻ | A4, A5 | — | Trung bình ("ký cái mình thấy") |
| T14 | Chuyển tiếp tới thẻ thật ở xa | A5, A8 | — | Không chặn (relay) |
| T15 | Khóa PIN quản trị bằng cách thử sai | A1 | PUK quản trị (F-02 đã sửa) | Thấp nếu cài kèm PUK quản trị |
| T16 | Cài applet không tham số → PIN quản trị mặc định | (lỗi vận hành) | từ chối cài (F-01 đã sửa) | — |
| T17 | Sửa bản mã trên EEPROM | A7 | — | Có (không MAC, F-13) |
| T18 | Lộ khóa bí mật RSA | A7 | sinh trên thẻ, không xuất | Nếu xảy ra: thẻ nhân bản tiêu tiền ảo; thu hồi bằng `LOCKED`/`REVOKED` |
| T19 | Rút thẻ để làm lệch sổ | A3 | giao dịch nguyên tử | Chỉ còn "đã trừ, chưa có biên nhận" (phát hiện được) |
| T20 | Ghi khối dữ liệu bị nhận thiếu | (thẻ bộ đệm nhỏ) | — | R-02, chưa thử trên JCIDE |

## 4. Xếp theo nhóm STRIDE **[Thêm]**

| Nhóm | Nghĩa | Đe dọa trong bảng |
|---|---|---|
| **S**poofing – giả danh | Giả làm người / thẻ khác | T9, T10, T14, T18 |
| **T**ampering – sửa | Sửa dữ liệu | T6, T13, T17 |
| **R**epudiation – chối bỏ | Chối đã làm | T6 (biên nhận có chữ ký chống), T8 |
| **I**nformation disclosure – lộ | Đọc trộm | T1, T3, T11 |
| **D**enial of service – từ chối dịch vụ | Làm hệ thống không dùng được | T8 (đẩy nhật ký), T15 |
| **E**levation of privilege – leo quyền | Làm việc không được phép | T5, T12, T16 |

## 5. Ưu tiên cải tiến (nếu có thêm thời gian)

| Ưu tiên | Việc | Chặn | Công sức |
|---|---|---|---|
| 1 | Tài khoản CSDL riêng, bỏ `sa`; nhật ký thay đổi bảng `the` | T10 | nhỏ |
| 2 | So số byte nhận với Lc trong `writeObj` | T20 | rất nhỏ |
| 3 | Đưa bộ đếm vào chữ ký `AUTH_CARD`; phần mềm báo khi bộ đếm lùi | phát hiện T18 | nhỏ |
| 4 | PIN thu ngân trên thẻ cho `TOPUP` | T5 | vừa |
| 5 | MAC cho từng khối dữ liệu | T17 | vừa |
| 6 | Kênh bảo mật: khóa phiên bọc bằng khóa công khai của thẻ, mọi APDU có MAC | T11 (một phần), T12 | lớn |
| 7 | Đầu đọc có bàn phím PIN và màn hình | T11, T13 | phần cứng |
| 8 | Java Card 3.x: RSA-2048 + SHA-256, AES-GCM | giới hạn thuật toán | đổi nền tảng |

## 6. Câu trả lời mẫu khi cô hỏi "hệ thống an toàn chưa?"

> "Hệ thống chặn được các tấn công từ người nhặt thẻ (mã hóa + PIN 3 lần), thẻ giả (thử thách – phản hồi RSA), sửa và phát lại biên nhận (chữ ký + bộ đếm), rút thẻ giữa chừng (giao dịch nguyên tử). Nhóm biết rõ các điểm chưa chặn: ai đọc được toàn bộ EEPROM thì dò được PIN 6 số; CSDL là gốc tin cậy nên phải phân quyền; đường APDU chưa mã hóa; thẻ chưa phân biệt thu ngân khi nạp tiền. Hướng sửa theo thứ tự ưu tiên là…"

## 7. Tự kiểm tra

1. Kể 3 tài sản quan trọng nhất và chúng nằm ở đâu.
2. Đe dọa nào có rủi ro còn lại cao nhất, vì sao?
3. Vì sao biết PIN của bạn thì hệ thống không chặn được việc tiêu tiền?
4. STRIDE là gì? Xếp 3 đe dọa vào đúng nhóm.
5. Nếu chỉ được sửa một điểm, bạn sửa điểm nào? Vì sao?
