// Dung file Word nop bai tu code\, host\, apdu\ (ma va lenh trong Word luon khop file da kiem).
//   node cong-cu/tao-word.js        (can goi "docx": npm install docx@9 trong thu muc bai-dieu-kien)
const fs = require('fs'), path = require('path');
const { Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell, WidthType, AlignmentType, HeadingLevel,
  ShadingType, BorderStyle, LevelFormat, Footer, PageNumber, TableLayoutType } = require('docx');

const GOC = path.join(__dirname, '..');
const TEN = fs.readdirSync(GOC).find(f => /^L0\d_/.test(f));
const NOP = path.join(GOC, TEN);
const RONG = 9638;                       // A4, le trai phai 2 cm
const MA = 'Consolas', CHU = 'Times New Roman';

// ---------------------------------------------------------------- thanh phan
const chay = (s, o = {}) => s.split(/(`[^`]+`|\*\*[^*]+\*\*)/).filter(Boolean).map(t =>
  t[0] === '`' ? new TextRun({ text: t.slice(1, -1), font: MA, size: (o.size || 26) - 4, noProof: true })
    : t.startsWith('**') ? new TextRun({ ...o, text: t.slice(2, -2), bold: true }) : new TextRun({ ...o, text: t }));
const doan = (s, o = {}) => new Paragraph({ children: chay(s, o.run), alignment: o.align || AlignmentType.LEFT,
  spacing: { before: o.before || 0, after: o.after === undefined ? 100 : o.after }, keepNext: o.keepNext, indent: o.indent });
const y = s => new Paragraph({ children: chay(s), numbering: { reference: 'gach', level: 0 }, spacing: { after: 60 },
  alignment: AlignmentType.LEFT });
const nhan = s => new Paragraph({ children: [new TextRun({ text: s, bold: true })], spacing: { before: 160, after: 80 }, keepNext: true });
const tieuDe = (s, moiTrang = true) => new Paragraph({ heading: HeadingLevel.HEADING_1, pageBreakBefore: moiTrang, children: [new TextRun(s)] });
const dongMa = (s, cuoi, dinh) => new Paragraph({ style: 'Code', keepNext: dinh && !cuoi, spacing: { before: 0, after: cuoi ? 120 : 0 },
  shading: { type: ShadingType.CLEAR, fill: 'F5F6F8', color: 'auto' }, children: [new TextRun({ text: s === '' ? ' ' : s, noProof: true })] });
const khoiMa = s => { const d = s.replace(/\r/g, '').replace(/\n+$/, '').split('\n'); return d.map((x, i) => dongMa(x, i === d.length - 1, d.length <= 10)); };
const tep = f => [new Paragraph({ keepNext: true, spacing: { before: 140, after: 60 },
  children: [new TextRun({ text: 'File ' + f.replace(/^code\//, ''), italics: true, bold: true })] }),
  ...khoiMa(fs.readFileSync(path.join(NOP, f), 'utf8'))];

const vien = { style: BorderStyle.SINGLE, size: 4, color: '8A8F98' };
const o = (noiDung, w, tuy = {}) => new TableCell({ width: { size: w, type: WidthType.DXA }, columnSpan: tuy.span,
  borders: { top: vien, bottom: vien, left: vien, right: vien }, margins: { top: 50, bottom: 50, left: 90, right: 90 },
  shading: tuy.nen ? { type: ShadingType.CLEAR, fill: tuy.nen, color: 'auto' } : undefined,
  children: [new Paragraph({ alignment: AlignmentType.LEFT, spacing: { after: 0 }, children:
    tuy.ma ? [new TextRun({ text: noiDung, font: MA, size: 18, noProof: true })] : chay(noiDung, { size: 22, bold: tuy.dam, italics: tuy.nghieng }) })] });
function bang(cot, rong, dong) {
  return new Table({ width: { size: RONG, type: WidthType.DXA }, columnWidths: rong, layout: TableLayoutType.FIXED, rows: [
    new TableRow({ tableHeader: true, cantSplit: true, children: cot.map((c, i) => o(c, rong[i], { dam: true, nen: 'DCE6F1' })) }),
    ...dong.map(d => new TableRow({ cantSplit: true, children: typeof d === 'string'
      ? [o(d, RONG, { span: cot.length, nen: 'F2F2F2', nghieng: true })]
      : d.map((x, i) => typeof x === 'string' ? o(x, rong[i]) : o(x.ma, rong[i], { ma: true })) }))] });
}
const ma = s => ({ ma: s });
const cach = () => new Paragraph({ children: [], spacing: { after: 60 } });

/** Bang lenh APDU doc tu apdu/baiN.apdu. */
function bangApdu(so) {
  const dong = []; let yNghia = '';
  for (const t of fs.readFileSync(path.join(NOP, 'apdu', `bai${so}.apdu`), 'utf8').replace(/\r/g, '').split('\n')) {
    if (t.startsWith('#')) { yNghia = t.slice(1).trim(); continue; }
    if (t === '/reset') { dong.push('Reset thẻ (rút thẻ rồi cắm lại), sau đó gửi tiếp:'); continue; }
    if (!t.includes('=>')) continue;
    const [lenh, kq] = t.split('=>').map(x => x.trim());
    dong.push([ma(lenh), ma(rutGon(kq, yNghia).replace(/ (\S\S)$/, '\u00A0$1')), yNghia]);
  }
  return bang(['Lệnh APDU gửi xuống', 'Kết quả mong đợi', 'Ý nghĩa'], [4238, 2460, 2940], dong);
}
function rutGon(kq, yNghia) {
  const b = kq.split(' ');
  if (b.length < 100) return kq;
  const du = b.length - 2, sw = b.slice(-2).join(' ');
  if (b[0] === '..') return `(${du} byte ${/ký/i.test(yNghia) && !/khóa công khai/i.test(yNghia) ? 'chữ ký' : 'modulus n'}) ${sw}`;
  return `${b.slice(0, 5).join(' ')} … ${b[du - 1]} (${du} byte) ${sw}`;
}
const cauHoi = ds => ds.map(s => s.startsWith('- ')
  ? new Paragraph({ children: chay(s.slice(2), { italics: true }), numbering: { reference: 'gach', level: 0 }, spacing: { after: 40 } })
  : doan(s, { run: { italics: true } }));
const apdu = (so, moDau) => [nhan('Lệnh APDU:'), ...moDau.map(s => doan(s, { keepNext: true })), bangApdu(so)];
const thongTin = (a, b) => new Paragraph({ indent: { left: 2268 }, spacing: { after: 20 }, children: [new TextRun({ text: a + ': ', bold: true }), new TextRun(b)] });
const giua = (s, size, after) => new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after }, children: [new TextRun({ text: s, bold: size > 26, size })] });

// ---------------------------------------------------------------- noi dung
const noiDung = [
  giua('HỌC VIỆN KỸ THUẬT MẬT MÃ', 28, 40), giua('KHOA CÔNG NGHỆ THÔNG TIN', 27, 300),
  giua('BÀI ĐIỀU KIỆN', 36, 80), giua('Học phần: Phát triển phần mềm trong thẻ thông minh', 26, 200),
  thongTin('Giảng viên', 'Cao Thanh Vinh'), thongTin('Họ và tên', 'Vũ Thị Hoài Thu'), thongTin('Mã sinh viên', 'CT070254'),
  thongTin('Lớp học phần', 'L02'), thongTin('STT trong danh sách', '59'), thongTin('Lớp', 'CT7B'),
  nhan('Cách kiểm tra'),
  y('Mã viết cho Java Card 2.2.2, chạy trên JCIDE. Mỗi package là một thư mục, chú thích viết không dấu.'),
  y('Đặt Package AID và Applet AID theo bảng dưới (chuột phải → Change AID), Build rồi Run.'),
  y('Gửi lệnh bằng Debug Shell (`/send`) hoặc PyApduTool, đúng thứ tự trong bảng của từng câu, trên applet vừa cài. Kết quả gồm dữ liệu và SW1 SW2; `90 00` là thành công.'),
  y('Các lệnh của bài dùng CLA = `80` (lớp lệnh riêng của ứng dụng); lệnh chọn applet dùng CLA = `00`.'),
  y('Mã nhân viên là mã sinh viên CT070254, họ tên là Vu Thi Hoai Thu (viết không dấu vì dữ liệu là mã ASCII). Phòng ban và ngày vào làm là dữ liệu ví dụ.'),
  cach(),
  bang(['Câu', 'Package', 'Package AID', 'Applet', 'Applet AID'], [600, 1950, 2250, 2000, 2838], [
    ['1', 'bai1_NhanChuoi', ma('11 22 33 44 55 01'), 'NhanChuoiApplet', ma('11 22 33 44 55 01 01')],
    ['2', 'bai2_BoDemTam', ma('11 22 33 44 55 02'), 'BoDemApplet', ma('11 22 33 44 55 02 01')],
    ['3', 'bai3_TheNhanVien', ma('45 4D 50 43 41 52 44'), 'TheNhanVien', ma('45 4D 50 43 41 52 44 30 31')],
    ['4', 'bai4_MayChu', ma('11 22 33 44 55 04 00'), 'MayChuApplet', ma('11 22 33 44 55 04 00 00')],
    ['4', 'bai4_Khach', ma('11 22 33 44 55 04 01'), 'KhachApplet', ma('11 22 33 44 55 04 01 00')],
    ['5', 'bai5_KySo', ma('11 22 33 44 55 05'), 'KySoApplet', ma('11 22 33 44 55 05 01')]]),

  // ---- Cau 1
  tieuDe('Câu 1: Applet nhận chuỗi từ máy chủ và trả lại'),
  ...cauHoi(['Tạo một Applet nhận chuỗi gồm mã nhân viên, họ tên, phòng ban và ngày vào làm do máy chủ gửi xuống, rồi gửi lại đúng chuỗi thông tin đó cho máy chủ. (In riêng lẻ từng thông tin ra màn hình của host.)']),
  nhan('Đáp án:'),
  doan('Máy chủ gửi bốn thông tin trong một chuỗi, cách nhau bằng dấu “|” (mã `7C`): `maNV|hoTen|phongBan|ngayVaoLam`.'),
  y('**INS = 01**: applet nhận chuỗi, kiểm tra đủ bốn thông tin, lưu vào mảng RAM `chuoi` rồi gửi trả nguyên chuỗi.'),
  y('**INS = 02**: gửi riêng một thông tin, chọn bằng P1 (1: mã NV, 2: họ tên, 3: phòng ban, 4: ngày vào làm).'),
  y('Chương trình `HostBai1` trên máy tính nhận chuỗi thẻ trả về, tách theo dấu “|” và in mỗi thông tin trên một dòng.'),
  ...tep('code/bai1_NhanChuoi/NhanChuoiApplet.java'),
  ...tep('host/HostBai1.java'),
  doan('Cách chạy: Run applet trong JCIDE (đã bật Enable PCSC Interface), rồi `javac HostBai1.java` và `java HostBai1`. Màn hình host in ra:', { keepNext: true }),
  ...khoiMa(`Gui xuong the : CT070254|Vu Thi Hoai Thu|CNTT|01/09/2026
The gui tra   : CT070254|Vu Thi Hoai Thu|CNTT|01/09/2026
Giong nhau    : DUNG
Ma nhan vien  : CT070254
Ho ten        : Vu Thi Hoai Thu
Phong ban     : CNTT
Ngay vao lam  : 01/09/2026`),
  ...apdu(1, ['Cài `NhanChuoiApplet`, không cần tham số.']),

  // ---- Cau 2
  tieuDe('Câu 2: Bộ đệm tempBuffer'),
  ...cauHoi(['Tạo một Applet nhận dữ liệu vào (maNV, hoTenNV, phongBan, ngayVaoLam). Các dữ liệu này nhập vào sẽ được lưu vào bộ đệm byte[] tempBuffer.',
    'a) Sau khi người dùng đã gửi xong, hãy giải phóng bộ đệm đó đi. Hãy viết lệnh xóa dữ liệu trong bộ đệm.',
    'b) Vì sao không nên khai báo bộ đệm này bằng new byte[...] bên trong hàm process()? Nên khai báo ở đâu, và dùng loại bộ nhớ nào của Java Card cho dữ liệu tạm thời?']),
  nhan('Đáp án:'),
  doan('Mỗi thông tin được gửi bằng một lệnh INS = 01, P1 cho biết là thông tin nào (1: maNV, 2: hoTenNV, 3: phongBan, 4: ngayVaoLam). `tempBuffer` dài 128 byte, chia thành 4 ngăn 32 byte: byte đầu của ngăn là độ dài, phần còn lại là nội dung.'),
  nhan('a) Lệnh xóa dữ liệu trong bộ đệm'),
  ...khoiMa('Util.arrayFillNonAtomic(tempBuffer, (short) 0, (short) tempBuffer.length, (byte) 0x00);'),
  doan('Khi gửi xong, máy chủ gửi lệnh INS = 03, applet gọi lệnh trên để ghi `00` lên toàn bộ `tempBuffer`. Lệnh INS = 04 đọc nguyên bộ đệm để thấy trước khi xóa có dữ liệu, sau khi xóa cả 128 byte đều là `00`. Vùng RAM này vẫn được giữ cho applet để dùng lại ở lần nhập sau.'),
  ...tep('code/bai2_BoDemTam/BoDemApplet.java'),
  nhan('b) Vị trí khai báo và loại bộ nhớ'),
  doan('Không nên dùng `new byte[...]` trong `process()` vì:', { keepNext: true }),
  y('**Hết bộ nhớ.** `process()` chạy lại ở mỗi lệnh APDU nên mỗi lệnh lại cấp phát thêm một mảng. Mảng tạo bằng `new` nằm trong EEPROM, mà Java Card không bắt buộc có bộ dọn rác nên mảng cũ không tự được thu hồi. Gửi nhiều lệnh thì thẻ hết bộ nhớ và ném `SystemException` (`NO_RESOURCE`), máy chủ nhận `6F 00`.'),
  y('**Chậm và hao mòn thẻ.** Ghi EEPROM chậm hơn ghi RAM nhiều lần, và mỗi ô nhớ EEPROM chỉ chịu được một số lần ghi giới hạn.'),
  y('**Lộ dữ liệu.** EEPROM không mất nội dung khi rút thẻ, nên thông tin tạm có thể còn sót lại trên thẻ.'),
  doan('**Nên khai báo** `tempBuffer` là thuộc tính của lớp applet và cấp phát đúng một lần trong hàm tạo (được gọi từ `install()`). Thẻ thiếu bộ nhớ thì báo lỗi ngay lúc cài đặt.', { before: 80 }),
  doan('**Loại bộ nhớ:** RAM, tức mảng tạm thời (transient), tạo bằng:', { keepNext: true }),
  ...khoiMa('tempBuffer = JCSystem.makeTransientByteArray((short) 128, JCSystem.CLEAR_ON_DESELECT);'),
  y('`CLEAR_ON_DESELECT`: thẻ tự xóa mảng về 0 khi chọn applet khác hoặc khi reset. Bài này dùng loại này vì dữ liệu chỉ cần trong lúc applet đang được chọn.'),
  y('`CLEAR_ON_RESET`: chỉ xóa khi reset hoặc mất điện, dùng khi cần giữ dữ liệu lúc chuyển qua lại giữa các applet.'),
  ...apdu(2, ['Cài `BoDemApplet`, không cần tham số.']),

  // ---- Cau 3
  tieuDe('Câu 3: Applet lưu thông tin nhân viên'),
  ...cauHoi(['Viết Applet lưu thông tin nhân viên với các tham số cài đặt mặc định như sau:',
    '- AID của Applet: [\'E\', \'M\', \'P\', \'C\', \'A\', \'R\', \'D\', \'0\', \'1\']', '- ID của nhân viên: [Mã số nhân viên của SV]',
    'Applet có chức năng chính là nhập thông tin nhân viên (mã NV, họ tên, phòng ban, ngày vào làm) và in ra thông tin đã nhập. Khi in ra có menu:',
    '- Case 1: In mã nhân viên', '- Case 2: In họ tên', '- Case 3: In phòng ban', '- Case 4: In toàn bộ thông tin']),
  nhan('Đáp án:'),
  doan('Tham số cài đặt (Debug → Run or Debug Configuration → chọn applet → Edit):', { keepNext: true }),
  bang(['Mục trong JCIDE', 'Giá trị', 'Ý nghĩa'], [3400, 3300, 2938], [
    ['Instance AID', ma('45 4D 50 43 41 52 44 30 31'), 'AID của Applet: “EMPCARD01”'],
    ['Application Specific Parameters', ma('43 54 30 37 30 32 35 34'), 'ID của nhân viên: “CT070254”']]),
  doan('Bỏ trống cả hai mục thì applet vẫn dùng đúng hai giá trị mặc định này: AID lấy từ Applet AID trong CAP, ID lấy từ mảng `ID_MAC_DINH`.', { before: 100 }),
  y('**INS = 01**: nhập chuỗi `maNV|hoTen|phongBan|ngayVaoLam`. Bốn thông tin lưu trong EEPROM và được ghi trong một giao dịch, nên mất điện giữa chừng thì dữ liệu cũ còn nguyên.'),
  y('**INS = 02**: in thông tin, P1 là mục menu, xử lý bằng `switch` với `case 1` đến `case 4` trong hàm `in()`.'),
  ...tep('code/bai3_TheNhanVien/TheNhanVien.java'),
  ...apdu(3, ['Cài `TheNhanVien` với tham số ở bảng trên (hoặc bỏ trống).']),

  // ---- Cau 4
  tieuDe('Câu 4: Applet máy chủ và Applet khách'),
  ...cauHoi(['Xây dựng Applet máy chủ (host) và Applet khách (card), trong đó Applet máy chủ sẽ chứa danh sách điểm danh của các nhân viên và chứa cả Applet khách phương thức: public byte xemLuong (byte maNV) dùng để xem mức lương của nhân viên dựa vào mã số nhân viên. Trong Applet khách có lệnh in ra mức lương với mã nhân viên được nhập vào thông qua P1 của lệnh APDU và sẽ gọi đến phương thức xemLuong để lấy ra mức lương của nhân viên đó.',
    '(Lưu ý: nêu rõ CLA, INS, P1, P2 của lệnh APDU do SV tự chọn. Phải xử lý trường hợp mã nhân viên không tồn tại bằng cách trả về status word lỗi.)']),
  nhan('Đáp án:'),
  doan('Hai applet nằm ở hai package khác nhau nên bị tường lửa Java Card ngăn cách. Applet máy chủ chia sẻ phương thức `xemLuong` qua giao diện `LuongInterface` (kế thừa `Shareable`). Applet khách tìm máy chủ bằng `lookupAID`, xin đối tượng chia sẻ bằng `getAppletShareableInterfaceObject` rồi gọi `xemLuong(P1)`.'),
  doan('Lệnh xem lương của Applet khách:', { keepNext: true }),
  bang(['CLA', 'INS', 'P1', 'P2', 'Le', 'Dữ liệu trả về'], [1100, 1100, 2700, 1100, 900, 2738], [
    [ma('80'), ma('10'), 'Mã nhân viên (1 byte)', ma('00'), ma('01'), '1 byte mức lương, đơn vị triệu đồng/tháng']]),
  doan('Danh sách trong Applet máy chủ, mỗi nhân viên 3 byte. Vì `maNV` có kiểu `byte` nên mã `54` là hai số cuối của mã sinh viên CT070254; các dòng còn lại là dữ liệu ví dụ.', { before: 120, keepNext: true }),
  bang(['Mã NV (P1)', 'Số ngày công', 'Mức lương (triệu đồng)', 'Ba byte lưu trong danhSach'], [1900, 2100, 2700, 2938], [
    [ma('01'), '22', '10', ma('01 16 0A')], [ma('02'), '20', '12', ma('02 14 0C')], [ma('03'), '24', '15', ma('03 18 0F')], [ma('54'), '26', '20', ma('54 1A 14')]]),
  doan('**Mã không tồn tại:** `xemLuong` trả về `KHONG_TON_TAI` (`FF`), applet khách ném status word `6A 83` (không tìm thấy bản ghi). Các lỗi khác: `6A 86` khi P2 khác `00`, `6A 82` khi chưa cài Applet máy chủ, `69 85` khi máy chủ từ chối chia sẻ.', { before: 120 }),
  ...tep('code/bai4_MayChu/LuongInterface.java'),
  ...tep('code/bai4_MayChu/MayChuApplet.java'),
  ...tep('code/bai4_Khach/KhachApplet.java'),
  ...apdu(4, ['Build và cài `MayChuApplet` trước, sau đó tới `KhachApplet`; không cần tham số. `LuongInterface` là interface, không đặt làm applet.']),

  // ---- Cau 5
  tieuDe('Câu 5: Xác thực PIN, ký số và kiểm tra chữ ký'),
  ...cauHoi(['Xây dựng Applet có 3 chức năng:',
    '- Xác thực PIN: PIN gồm 4 chữ số, cho phép nhập sai tối đa 3 lần. Sai quá 3 lần thì khóa thẻ, kèm trả về số lần thử còn lại.',
    '- Ký số: Ký dữ liệu do host gửi xuống bằng khóa riêng RSA lưu trong thẻ. Chỉ được ký khi đã xác thực PIN thành công.',
    '- Kiểm tra chữ ký: Host kiểm tra chữ ký bằng khóa công khai do thẻ xuất ra. Khóa riêng không bao giờ được rời khỏi thẻ.',
    'Cặp khóa được sinh một lần duy nhất khi Applet được cài đặt (install) và không bị sinh lại khi thẻ được reset.']),
  nhan('Đáp án:'),
  y('**Xác thực PIN (INS = 20):** dùng `OwnerPIN` với 3 lần thử, PIN mặc định 1234. Sai PIN trả về `63 Cx`, trong đó x là số lần thử còn lại. Sai lần thứ ba (`63 C0`) thì thẻ khóa: mọi lệnh khác trả về `69 83`, kể cả khi nhập đúng PIN hoặc đã reset. Lệnh INS = 21 đọc số lần thử còn lại.'),
  y('**Ký số (INS = 30):** kiểm tra `pin.isValidated()`, chưa xác thực thì trả về `69 82`. Dữ liệu được băm SHA-1 rồi ký RSA 1024 bit theo PKCS#1 v1.5 (`ALG_RSA_SHA_PKCS1`), chữ ký dài 128 byte.'),
  y('**Kiểm tra chữ ký:** thẻ xuất khóa công khai bằng INS = 31 (P1 = 0: modulus n, P1 = 1: số mũ e). Host dùng khóa này để kiểm tra chữ ký (`SHA1withRSA`).'),
  y('**Khóa riêng** nằm trong đối tượng `capKhoa`, không có lệnh nào đọc hay gửi nó ra ngoài.'),
  y('**Sinh khóa một lần:** `genKeyPair()` chỉ được gọi trong hàm tạo, mà hàm tạo chỉ chạy khi `install()`. Cặp khóa lưu trong EEPROM nên reset thẻ không mất và không sinh lại.'),
  ...tep('code/bai5_KySo/KySoApplet.java'),
  ...tep('host/HostBai5.java'),
  doan('Cách chạy: Run applet trong JCIDE (đã bật Enable PCSC Interface), rồi `javac HostBai5.java` và `java HostBai5`. Màn hình host in ra:', { keepNext: true }),
  ...khoiMa(`Khoa cong khai: RSA 1024 bit, e = 65537
Xac thuc PIN  : DUNG
Chu ky        : 128 byte
Du lieu goc   : chu ky HOP LE
Du lieu bi sua: chu ky KHONG HOP LE`),
  doan('Nếu gửi lệnh bằng tay trong Debug Shell, có thể chép kết quả hex sang để kiểm tra: `java HostBai5 kiem "<modulus n>" "<dữ liệu đã ký>" "<chữ ký>"`.'),
  ...apdu(5, ['Cài `KySoApplet`, không cần tham số. Các lệnh cuối bảng làm khóa thẻ; muốn thử lại thì Run lại trong JCIDE để có thẻ mới. Modulus và chữ ký khác nhau ở mỗi lần cài vì cặp khóa được sinh ngẫu nhiên.']),
];

const taiLieu = new Document({
  creator: 'Vũ Thị Hoài Thu', title: 'Bài điều kiện - ' + TEN, description: '',
  styles: {
    default: {
      document: { run: { font: CHU, size: 26, language: { value: 'vi-VN' } }, paragraph: { spacing: { line: 276 } } },
      heading1: { run: { font: CHU, size: 28, bold: true, color: '1F3864' }, paragraph: { spacing: { before: 0, after: 140 }, keepNext: true } },
    },
    paragraphStyles: [{ id: 'Code', name: 'Code', basedOn: 'Normal', quickFormat: true, run: { font: MA, size: 17 },
      paragraph: { alignment: AlignmentType.LEFT, spacing: { line: 240, before: 0, after: 0 } } }],
  },
  numbering: { config: [{ reference: 'gach', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT,
    style: { paragraph: { indent: { left: 500, hanging: 260 } } } }] }] },
  sections: [{
    properties: { page: { size: { width: 11906, height: 16838 }, margin: { top: 1134, bottom: 1134, left: 1134, right: 1134 } } },
    footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [
      new TextRun({ text: 'Vũ Thị Hoài Thu – CT070254 – L02 – Trang ', size: 20 }), new TextRun({ children: [PageNumber.CURRENT, '/', PageNumber.TOTAL_PAGES], size: 20 })] })] }) },
    children: noiDung,
  }],
});
Packer.toBuffer(taiLieu).then(b => { const f = path.join(NOP, TEN + '.docx'); fs.writeFileSync(f, b); console.log(f, b.length); });
