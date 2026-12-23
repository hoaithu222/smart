// Sinh 5 kich ban .apdu tu mo ta (tu tinh Lc, tu doi chuoi sang hex) de khong sai tay.
const fs=require('fs'),path=require('path');const out=process.argv[2];
const hx=s=>Buffer.from(s,'utf8').toString('hex').toUpperCase().match(/../g).join(' ');
const lc=s=>Buffer.byteLength(s).toString(16).toUpperCase().padStart(2,'0');
const sel=a=>{const n=a.split(' ').length;return `00 A4 04 00 ${n.toString(16).toUpperCase().padStart(2,'0')} ${a} 00`};
const D=(ins,p1,s,le)=>`80 ${ins} ${p1} 00 ${lc(s)} ${hx(s)}${le?' '+le:''}`;
const nv=['CT070254','Vu Thi Hoai Thu','CNTT','01/09/2026'];const ca=nv.join('|');const ok=s=>hx(s)+' 90 00';
const f={};
const A1='11 22 33 44 55 01 01',A2='11 22 33 44 55 02 01',A3='45 4D 50 43 41 52 44 30 31',S4='11 22 33 44 55 04 00 00',K4='11 22 33 44 55 04 01 00',A5='11 22 33 44 55 05 01';
f.bai1=[`# Bài 1 - gói bai1_NhanChuoi`,`/cai bai1_NhanChuoi.NhanChuoiApplet`,
['Chọn applet',sel(A1),'90 00'],
['Lấy mã nhân viên khi chưa gửi chuỗi: báo lỗi','80 02 01 00 00','69 85'],
[`Gửi chuỗi “${ca}”, thẻ trả lại đúng chuỗi đó`,D('01','00',ca,'00'),ok(ca)],
[`Riêng mã nhân viên: “${nv[0]}”`,'80 02 01 00 00',ok(nv[0])],
[`Riêng họ tên: “${nv[1]}”`,'80 02 02 00 00',ok(nv[1])],
[`Riêng phòng ban: “${nv[2]}”`,'80 02 03 00 00',ok(nv[2])],
[`Riêng ngày vào làm: “${nv[3]}”`,'80 02 04 00 00',ok(nv[3])],
['P1 = 5 không có: báo lỗi','80 02 05 00 00','6A 86'],
['Chuỗi thiếu thông tin “A|B”: báo lỗi',D('01','00','A|B','00'),'6A 80']];
const o=i=>{const b=Buffer.alloc(32);b[0]=Buffer.byteLength(nv[i]);b.write(nv[i],1);return b};
const day=Buffer.concat([0,1,2,3].map(o)).toString('hex').toUpperCase().match(/../g).join(' ');
const khong=Array(128).fill('00').join(' ');
f.bai2=[`# Bài 2 - gói bai2_BoDemTam`,`/cai bai2_BoDemTam.BoDemApplet`,
['Chọn applet',sel(A2),'90 00'],
[`Nhập maNV = “${nv[0]}”`,D('01','01',nv[0]),'90 00'],
[`Nhập hoTenNV = “${nv[1]}”`,D('01','02',nv[1]),'90 00'],
[`Nhập phongBan = “${nv[2]}”`,D('01','03',nv[2]),'90 00'],
[`Nhập ngayVaoLam = “${nv[3]}”`,D('01','04',nv[3]),'90 00'],
['Đọc lại hoTenNV từ tempBuffer','80 02 02 00 00',ok(nv[1])],
['Đọc cả tempBuffer: đang có dữ liệu','80 04 00 00 80',day+' 90 00'],
['Đã gửi xong: xóa tempBuffer','80 03 00 00','90 00'],
['Đọc cả tempBuffer: 128 byte đều là 00','80 04 00 00 80',khong+' 90 00'],
['Đọc lại hoTenNV: đã bị xóa','80 02 02 00 00','69 85']];
f.bai3=[`# Bài 3 - gói bai3_TheNhanVien`,`/cai bai3_TheNhanVien.TheNhanVien`,
['Chọn applet “EMPCARD01”',sel(A3),'90 00'],
['Case 1 khi chưa nhập: ID mặc định đặt lúc cài','80 02 01 00 00',ok(nv[0])],
['Case 2 khi chưa nhập họ tên: báo lỗi','80 02 02 00 00','69 85'],
[`Nhập thông tin “${ca}”`,D('01','00',ca),'90 00'],
[`Case 1: in mã nhân viên “${nv[0]}”`,'80 02 01 00 00',ok(nv[0])],
[`Case 2: in họ tên “${nv[1]}”`,'80 02 02 00 00',ok(nv[1])],
[`Case 3: in phòng ban “${nv[2]}”`,'80 02 03 00 00',ok(nv[2])],
['Case 4: in toàn bộ thông tin','80 02 04 00 00',ok(ca)],
['P1 = 5 không có trong menu: báo lỗi','80 02 05 00 00','6A 86'],
'/reset',
['Sau khi reset thẻ: chọn lại applet',sel(A3),'90 00'],
['Case 4: thông tin vẫn còn','80 02 04 00 00',ok(ca)]];
f.bai4=[`# Bài 4 - gói bai4_MayChu và bai4_Khach (cài MayChuApplet trước)`,`/cai bai4_MayChu.MayChuApplet`,`/cai bai4_Khach.KhachApplet`,
['Chọn applet máy chủ',sel(S4),'90 00'],
['In danh sách điểm danh: [mã NV][số ngày công][mức lương]','80 01 00 00 00','01 16 0A 02 14 0C 03 18 0F 54 1A 14 90 00'],
['Chọn applet khách',sel(K4),'90 00'],
['Lương nhân viên 54: 14h = 20 triệu đồng','80 10 54 00 01','14 90 00'],
['Lương nhân viên 01: 0Ah = 10 triệu đồng','80 10 01 00 01','0A 90 00'],
['Lương nhân viên 03: 0Fh = 15 triệu đồng','80 10 03 00 01','0F 90 00'],
['Mã nhân viên 09 không tồn tại: báo lỗi','80 10 09 00 01','6A 83'],
['P2 khác 00: báo lỗi','80 10 54 01 01','6A 86']];
const dl='Ky so CT070254';
f.bai5=[`# Bài 5 - gói bai5_KySo`,`/cai bai5_KySo.KySoApplet`,
['Chọn applet',sel(A5),'90 00'],
['Số lần thử còn lại: 3','80 21 00 00 01','03 90 00'],
['Ký khi chưa xác thực PIN: từ chối',D('30','00',dl,'00'),'69 82'],
['Lấy khóa công khai: modulus n, 128 byte','80 31 00 00 80','.. '.repeat(128)+'90 00'],
['Lấy khóa công khai: số mũ e = 65537','80 31 01 00 03','01 00 01 90 00'],
['Nhập sai PIN (0000): còn 2 lần',D('20','00','0000'),'63 C2'],
['PIN có chữ (12A4): báo lỗi, không trừ lần thử',D('20','00','12A4'),'6A 80'],
['Nhập đúng PIN (1234)',D('20','00','1234'),'90 00'],
['Số lần thử trở lại 3','80 21 00 00 01','03 90 00'],
[`Ký dữ liệu “${dl}”: chữ ký 128 byte`,D('30','00',dl,'00'),'.. '.repeat(128)+'90 00'],
'/reset',
['Sau khi reset thẻ: chọn lại applet',sel(A5),'90 00'],
['Khóa công khai: giống hệt lần lấy trước khi reset','80 31 00 00 80','.. '.repeat(128)+'90 00'],
['Ký khi chưa xác thực lại PIN: từ chối',D('30','00',dl,'00'),'69 82'],
['Nhập sai PIN lần 1: còn 2 lần',D('20','00','0000'),'63 C2'],
['Nhập sai PIN lần 2: còn 1 lần',D('20','00','0000'),'63 C1'],
['Nhập sai PIN lần 3: còn 0 lần, thẻ bị khóa',D('20','00','0000'),'63 C0'],
['Nhập đúng PIN sau khi khóa: vẫn từ chối',D('20','00','1234'),'69 83'],
['Ký sau khi khóa: từ chối',D('30','00',dl,'00'),'69 83']];
for(const k in f){const t=f[k].map(x=>typeof x==='string'?x:`# ${x[0]}\n${x[1]} => ${x[2].trim()}`).join('\n')+'\n';fs.writeFileSync(path.join(out,k+'.apdu'),t);console.log(k,f[k].filter(x=>typeof x!=='string').length)}
