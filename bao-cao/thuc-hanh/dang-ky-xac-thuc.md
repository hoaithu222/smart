# Đăng ký thẻ và xác thực bằng thử thách – phản hồi (phân tích sâu)

> Soạn 02/12/2026. Mở rộng slide 10 bài 6 ([th6-mat-ma-trong-java-card.md](../../smart/docs/th6-mat-ma-trong-java-card.md)), [th6-mat-ma.md mục 4.4](th6-mat-ma.md#44-xác-thực-thử-thách--phản-hồi-slide-10-áp-vào-auth_card), [chu-ky-so.md](chu-ky-so.md).
> Kết quả ở mục 5 **chạy thật** ngày 02/12/2026: thẻ thật là applet `StudentCard` trên jCardSim, đi qua đúng mã `CardClient.authenticate` của phần mềm; thẻ giả là một thiết bị có khóa RSA riêng.
> **[Thêm]** = ngoài tài liệu của cô.

## 0. Bài toán

Một thẻ cắm vào máy muốn **"vào hệ thống"**. Hệ thống phải trả lời: *thẻ này có đúng là thẻ đã được đăng ký cho sinh viên CT070254 không?* Đây là **xác thực thực thể** (chứng minh *ai* đang ở đầu kia), khác với xác thực thông điệp (chứng minh một văn bản không bị sửa, [chu-ky-so.md](chu-ky-so.md)).

Ý tưởng: lúc **đăng ký**, hệ thống lưu **mã thẻ + khóa công khai**; thẻ giữ **khóa bí mật**. Lúc **đăng nhập**, hệ thống đưa một **thử thách** ngẫu nhiên, thẻ **ký** lên đó, hệ thống **kiểm** bằng khóa công khai đã lưu. Thẻ chứng minh "tôi có khóa bí mật" mà **không bao giờ gửi khóa bí mật đi**.

## 1. Tổng quan hai pha

```text
═══════════ PHA 1: ĐĂNG KÝ (một lần, tại phòng Đào tạo) ═══════════
Phần mềm (QT)                          Thẻ (StudentCard)                      CSDL
VERIFY_ADMIN  B0 20 <PIN QT>     ──▶   kiểm PIN quản trị
INIT_CARD     B0 30 <mã SV,PIN,PUK> ─▶ ... rsaPair.genKeyPair()  ← khóa bí mật sinh và NẰM LẠI trong chip
GET_PUBKEY    B0 31              ──▶   trả (n, e) 
                                 ◀──   [00 80][modulus 128][00 03][01 00 01]
saveIssuedCard(mã SV, n, e)  ──────────────────────────────────────────────▶  the: dòng cũ → REVOKED
                                                                                    dòng mới (mã SV, n, e, ACTIVE)

═══════════ PHA 2: XÁC THỰC (mỗi lần cắm thẻ) ═══════════
Phần mềm                               Thẻ                                    CSDL
SELECT 4B4D4153560101            ──▶   (thẻ LOCKED → 64 00)
GET_STATUS    B0 10              ──▶
                                 ◀──   state, …, mã SV "CT070254"   ← danh tính TỰ XƯNG
activePublicKey("CT070254")  ──────────────────────────────────────────────▶  SELECT n, e FROM the
                                                                               WHERE ma_sv = ? AND trang_thai = 'ACTIVE'
c = 16 byte SecureRandom
AUTH_CARD     B0 32 00 00 10 <c> ──▶   ký m = 'A' ‖ Lid ‖ mã SV ‖ c   bằng khóa bí mật
                                 ◀──   σ (128 byte)
SHA1withRSA.verify(n,e ; 'A'‖Lid‖mã SV‖c ; σ)
   đúng → "Thẻ thật", mở các màn hình     sai / không có khóa → chặn mọi thao tác
```

Mã: phát hành [IssueCardPage.issueOnCard](../../code/host/src/sinhvien/ui/IssueCardPage.java#L304), lưu khóa [CardRepository.saveIssuedCard](../../code/host/src/sinhvien/host/CardRepository.java#L254), cắm thẻ [CardSession.connect/refresh](../../code/host/src/sinhvien/ui/CardSession.java), thử thách [CardClient.authenticate](../../code/host/src/sinhvien/host/CardClient.java#L167), thẻ ký [StudentCard.authCard](../../code/applet/src/sinhvien/StudentCard.java#L514).

## 2. Pha 1 – Đăng ký: lưu gì, vì sao

### 2.1 Cái được lưu và cái **không** được lưu

| Nơi | Lưu | Vì sao |
|---|---|---|
| CSDL bảng `the` | `ma_sv` (định danh thẻ), `rsa_modulus` (hex 256 ký tự), `rsa_exponent` (`010001`), `trang_thai` (ACTIVE / LOCKED / REVOKED), `ngay_phat_hanh`, `bo_dem_cuoi` | Tra khóa công khai theo danh tính; thu hồi; mỗi lần phát hành một dòng (`id` tự tăng) nên giữ được lịch sử |
| Thẻ | khóa bí mật RSA (trong `KeyPair`), mã SV (rõ) | Khóa bí mật là "bằng chứng sở hữu"; mã SV để tự xưng danh tính khi cắm thẻ |
| **Không ở đâu cả ngoài thẻ** | khóa bí mật | Lộ khóa bí mật = làm được thẻ nhân bản ([th6 mục 4.6](th6-mat-ma.md#46-bất-đối-xứng-và-chuyện-lộ-khóa-bí-mật)) |
| **Không ở CSDL** | PIN, PUK | Thẻ tự giữ dạng băm |

So sánh với đăng nhập bằng mật khẩu: server lưu băm mật khẩu, người dùng **gửi mật khẩu** mỗi lần → lộ trên đường truyền hoặc server bị lấy CSDL là nguy. Ở đây server chỉ lưu **khóa công khai**: kẻ trộm được cả CSDL vẫn **không** giả được thẻ (nhưng **sửa** được CSDL thì có, mục 5 dòng 6).

### 2.2 Thời điểm đăng ký là thời điểm nhạy cảm nhất

Hệ thống tin rằng khóa công khai đọc được lúc phát hành **đúng là** của thẻ thật. Niềm tin đó dựa vào:

| Điều kiện | Trong đề tài |
|---|---|
| Thẻ đang ở tay người có thẩm quyền | Phòng Đào tạo phát hành tại chỗ |
| Chỉ người có thẩm quyền mới khởi tạo được | `INIT_CARD` đòi `VERIFY_ADMIN` (PIN quản trị là tham số cài đặt) |
| Khóa sinh **trên thẻ**, đọc ra **ngay trong cùng phiên** | `genKeyPair()` rồi `GET_PUBKEY` liền sau, không qua tay ai |
| Mỗi mã SV một khóa ACTIVE | `saveIssuedCard` chuyển khóa cũ sang REVOKED |

**[Thêm]** Hệ thống lớn (FIDO2, thẻ ngân hàng) thêm **chứng thực khóa** (attestation): nhà sản xuất ký lên khóa công khai của thiết bị, server kiểm chữ ký đó để chắc khóa sinh ra trong chip thật chứ không phải phần mềm giả. Đề tài không có bước này; bù bằng việc phát hành tại chỗ.

## 3. Pha 2 – Xác thực: từng bước và vì sao

| Bước | Việc | Vì sao như vậy |
|---|---|---|
| 1 | `GET_STATUS` lấy mã SV từ thẻ | Thẻ **tự xưng** danh tính (giống gõ tên đăng nhập). Chưa tin, chỉ dùng để biết tra khóa nào. Vì vậy mã SV lưu **rõ** trên thẻ |
| 2 | Tra khóa ACTIVE của mã SV trong CSDL | Khóa lấy từ **nguồn tin cậy** (CSDL), **không** lấy từ thẻ đang cắm: thẻ giả cũng tự đưa được khóa của nó |
| 3 | Sinh challenge 16 byte bằng `SecureRandom` | **Mới, không đoán trước**: xác suất trùng một challenge cũ là 2⁻¹²⁸. Đây là thứ chống phát lại |
| 4 | Thẻ ký `'A' ‖ Lid ‖ mã SV ‖ challenge` | `'A'` (tách miền): chữ ký này không thể dùng làm biên nhận (loại `01/02/03`). Mã SV: chữ ký gắn với đúng danh tính đã xưng |
| 5 | Kiểm chữ ký bằng khóa CSDL | Chỉ người giữ khóa bí mật tạo được chữ ký đúng (EUF-CMA, [chu-ky-so mục 1](chu-ky-so.md#1-mô-hình-hình-thức-của-chữ-ký-số-thêm)) |
| 6 | Kết quả quyết định quyền | `CardSession.requireGenuine()` chặn mọi màn hình khi `genuine = false` |

Thông điệp thẻ ký thật (đã chạy, challenge `00 11 … FF`):

```text
41 08 43 54 30 37 30 32 35 34 00 11 22 33 44 55 66 77 88 99 AA BB CC DD EE FF
'A' Lid  C  T  0  7  0  2  5  4  └──────────── challenge 16 byte ───────────┘
```

### 3.1 Vì sao an toàn: lập luận

Kẻ tấn công **không có khóa bí mật** muốn qua bước 5 phải tạo được chữ ký hợp lệ cho một thông điệp **chứa challenge mới**. Các cách có thể:

1. **Dùng lại** chữ ký cũ: thông điệp cũ có challenge cũ ≠ challenge mới → sai (dòng 2 mục 5).
2. **Tự ký** bằng khóa khác: kiểm bằng khóa của thẻ thật → sai (dòng 3).
3. **Tính** chữ ký mới mà không có khóa: chính là giả mạo chữ ký RSA, khó ngang phân tích thừa số `n`.
4. **Mượn thẻ một lúc, xin chữ ký sẵn** cho các challenge đoán trước: chỉ có lợi khi challenge **đoán được** (dòng 5). Với 2¹²⁸ khả năng thì vô ích.

Vậy an toàn dựa trên **ba giả định**: khóa bí mật không lộ; challenge ngẫu nhiên, mới mỗi lần; khóa công khai trong CSDL đúng là khóa đã đăng ký.

## 4. "Server" là ai trong đề tài

Đề tài chạy **một phần mềm trên một máy**: cùng một chương trình vừa là **thiết bị đầu cuối** (nói chuyện với đầu đọc) vừa là **server** (sinh challenge, kiểm, giữ CSDL). Hệ thống thật nhiều máy thì tách:

```text
Thẻ ── đầu đọc ── Máy đầu cuối (căng tin) ── mạng ── Server (CSDL, sinh challenge, kiểm chữ ký)
```

Khi đó **server** phải tự sinh challenge, **nhớ** challenge đang chờ (dùng một lần, có hạn vài giây), và tự kiểm chữ ký. Máy đầu cuối chỉ chuyển tiếp: kể cả máy đầu cuối bị chiếm cũng không giả được thẻ.

## 5. Thực nghiệm (chạy 02/12/2026)

| # | Tình huống | Kết quả kiểm | Ý nghĩa |
|---|---|---|---|
| — | Đăng ký: lưu `(CT070254, modulus, e = 01 00 01)` | | |
| 1 | Thẻ thật, challenge ngẫu nhiên mới | **hợp lệ** | Hoạt động đúng |
| 2 | Phát lại chữ ký cũ cho challenge mới | không hợp lệ | Chống phát lại |
| 3 | Thẻ giả cùng mã SV, khóa riêng của nó | không hợp lệ | Chống nhân bản khi không có khóa |
| 4 | Chữ ký thật nhưng xưng mã SV khác | không hợp lệ | Chữ ký gắn với danh tính |
| 5 | **Server dùng challenge cố định**, kẻ ghi lại một lần rồi phát lại | **hợp lệ** | Lỗi thiết kế server: challenge phải mới mỗi lần |
| 6 | **Kẻ sửa bảng `the`** thành khóa công khai của hắn | thẻ giả **hợp lệ**, thẻ thật bị từ chối | CSDL là **gốc tin cậy**; phải bảo vệ toàn vẹn CSDL |
| 7 | Thẻ thật ký 2 lần cùng challenge | **cùng** chữ ký | PKCS#1 v1.5 tất định, nên tính mới phải đến từ challenge |
| 8 | Thu hồi (báo mất / phát hành lại) | không còn khóa ACTIVE để kiểm | Thẻ bị loại khỏi hệ thống |

Ghi chú công cụ: jCardSim 2.2.2 dùng **chung một môi trường thẻ** cho mọi thẻ giả lập trong cùng tiến trình Java (lần thử đầu tạo hai thẻ, thẻ sau ghi đè thẻ trước). Muốn mô phỏng nhiều thẻ phải chạy nhiều tiến trình, hoặc dùng khóa RSA của thư viện Java cho "thẻ giả" như ở đây.

## 6. Tấn công và giới hạn: phân tích sâu

| Tấn công | Đề tài chặn? | Giải thích | Hướng sửa |
|---|---|---|---|
| Phát lại phản hồi cũ | **Có** | challenge ngẫu nhiên 16 byte | — |
| Thẻ giả không có khóa | **Có** | | — |
| Xưng danh người khác bằng thẻ thật của mình | **Có** | mã SV nằm trong phần được ký | — |
| Dùng chữ ký xác thực làm biên nhận | **Có** | tiền tố `'A'` + phần mềm chỉ nhận loại 1–3 (F-10) | — |
| Challenge đoán được | Có (phần mềm dùng `SecureRandom`) | Dòng 5 cho thấy nếu sai thì hỏng hẳn | Server sinh, dùng một lần, có hạn |
| **Sửa CSDL** (thay khóa) | **Không** | dòng 6 | Phân quyền CSDL, không dùng `sa`; server ký lên bản ghi khóa; nhật ký thay đổi |
| **Lộ khóa bí mật** của thẻ | Không | thẻ nhân bản qua được ([th6 4.6](th6-mat-ma.md#46-bất-đối-xứng-và-chuyện-lộ-khóa-bí-mật)) | Thu hồi, phát hành lại |
| **Chuyển tiếp** (relay): kẻ đặt đầu đọc giả ở cửa, chuyển challenge tới thẻ thật ở xa qua mạng, chuyển chữ ký về | **Không** | Giao thức chỉ chứng minh "thẻ thật có tham gia", không chứng minh "thẻ đang ở đây" | **[Thêm]** Đo thời gian khứ hồi (distance bounding); với thẻ tiếp xúc thì khó làm hơn thẻ không tiếp xúc |
| **Tráo lệnh sau khi xác thực**: phần mềm/đầu đọc độc chèn APDU vào phiên đã xác thực | **Không** (về giao thức) | Xác thực chỉ xảy ra lúc cắm thẻ; các lệnh sau **không** gắn với kết quả xác thực. Thao tác nhạy cảm vẫn đòi PIN trong lệnh | **[Thêm]** Kênh bảo mật: sau xác thực thỏa thuận khóa phiên, mọi APDU có MAC (kiểu GlobalPlatform Secure Channel) |
| Tráo thẻ giữa chừng | Một phần | PC/SC báo mất kết nối khi rút thẻ; phần mềm phải kết nối và xác thực lại. `refresh()` cũng xác thực lại sau mỗi thao tác | Gắn mọi lệnh với khóa phiên |
| Thẻ ký challenge **không cần PIN** | Có chủ đích | Xác thực **thiết bị**, chưa xác thực **người**; PIN được hỏi riêng trước thao tác nhạy cảm | Nếu cần "người + thẻ" ngay lúc vào: đòi PIN trước `AUTH_CARD` |
| Thẻ **không** xác thực lại máy tính | Không | Máy nào cũng hỏi được thẻ; thẻ tự bảo vệ bằng PIN, PIN quản trị | **[Thêm]** Xác thực hai chiều: thẻ giữ khóa công khai của server, đòi server ký lên challenge của thẻ |
| Đăng ký bị tráo thẻ | Phụ thuộc quy trình | Mục 2.2 | **[Thêm]** Chứng thực khóa (attestation) |
| Thẻ nhân bản (khi lộ khóa) không bị phát hiện lúc xác thực | Không | `AUTH_CARD` không có bộ đếm; chỉ biên nhận có bộ đếm | Đưa bộ đếm của thẻ vào chữ ký xác thực; server nhớ giá trị lớn nhất, thấy lùi là báo nhân bản |
| RSA-1024 + SHA-1 | Giới hạn | Java Card 2.2.2 | RSA ≥ 2048, SHA-256 (Java Card 3.x) |

## 7. So sánh với các cách xác thực khác

| Cách | Server lưu | Gửi qua đường truyền | Lộ CSDL server | Chống phát lại | Chống chối bỏ |
|---|---|---|---|---|---|
| Mật khẩu | băm mật khẩu | **mật khẩu** | dò offline mật khẩu yếu | không (tự nó) | không |
| Thử thách – phản hồi **đối xứng** (MAC, khóa chung) | **khóa bí mật** của từng thẻ | MAC | **mất hết**: giả được mọi thẻ | có | **không** (server cũng tạo được MAC) |
| Thử thách – phản hồi **bất đối xứng** (đề tài) | **khóa công khai** | chữ ký | **không** giả được thẻ (chỉ sửa CSDL mới hại) | có | có |

**[Thêm] Liên hệ FIDO2 / WebAuthn** (đăng nhập không mật khẩu bằng khóa bảo mật, vân tay trên web) dùng **đúng mô hình này**:

| FIDO2 / WebAuthn | Đề tài |
|---|---|
| Đăng ký: thiết bị sinh cặp khóa, server lưu *credential ID* + khóa công khai | `INIT_CARD` + `GET_PUBKEY`, bảng `the` (mã SV + khóa) |
| Đăng nhập: server gửi challenge, thiết bị ký, server kiểm | `AUTH_CARD` |
| Chữ ký gắn với **tên miền** của trang (chống trang giả mạo) | tiền tố `'A'` + mã SV (gắn mục đích + danh tính) |
| **Bộ đếm chữ ký** để phát hiện thiết bị nhân bản | chưa có trong xác thực (chỉ có trong biên nhận) |
| Cờ "người dùng đã xác minh" (PIN / vân tay) | `AUTH_CARD` không đòi PIN; PIN hỏi riêng sau |
| Chứng thực thiết bị (attestation) | chưa có |

## 8. Câu hỏi vấn đáp

**Mô hình**
1. ★ **Đăng ký lưu gì vào CSDL? Thẻ giữ gì?** CSDL: mã SV + khóa công khai (n, e) + trạng thái; thẻ: khóa bí mật (không bao giờ ra ngoài).
2. ★ **Xác thực diễn ra thế nào?** Thẻ xưng mã SV → server lấy khóa trong CSDL → gửi challenge ngẫu nhiên → thẻ ký → server kiểm (mục 1).
3. Xác thực thực thể khác xác thực thông điệp? Chứng minh *ai* đang ở đầu kia, ngay lúc này / chứng minh văn bản không bị sửa.
4. Vì sao gọi là "chứng minh sở hữu"? Thẻ chứng minh có khóa bí mật mà không tiết lộ nó.

**Vì sao từng chi tiết**
5. ★ Vì sao challenge phải ngẫu nhiên và mới mỗi lần? Chống phát lại; challenge cố định thì ghi lại một lần là dùng mãi (dòng 5).
6. ★ Vì sao lấy khóa công khai từ CSDL, không từ thẻ? Thẻ giả cũng tự đưa khóa của nó.
7. Vì sao mã SV lưu rõ trên thẻ? Để thẻ xưng danh tính trước khi có PIN, server biết tra khóa nào.
8. Vì sao thẻ ký cả mã SV và tiền tố `'A'`? Gắn chữ ký với danh tính; tách khỏi chữ ký biên nhận.
9. Vì sao khóa sinh trên thẻ và đọc ngay lúc phát hành? Khóa bí mật chưa từng ra ngoài; khóa công khai lấy khi thẻ còn trong tay người có thẩm quyền.
10. Vì sao mỗi lần phát hành một dòng, dòng cũ REVOKED? Thu hồi khóa cũ, giữ lịch sử.

**An toàn**
11. ★ Kẻ trộm được cả CSDL có giả được thẻ không? Không (chỉ có khóa công khai). Nhưng **sửa** được CSDL thì có (dòng 6).
12. So với mật khẩu, cách này hơn ở đâu? Không gửi bí mật; CSDL không chứa bí mật.
13. So với thử thách – phản hồi đối xứng? Server không giữ khóa bí mật của thẻ; có chống chối bỏ.
14. Tấn công chuyển tiếp là gì, đề tài có chặn không? Chuyển challenge tới thẻ thật ở xa; không chặn; đo thời gian khứ hồi.
15. Sau khi xác thực, các lệnh sau có được bảo vệ không? Không gắn với xác thực; thao tác nhạy cảm vẫn đòi PIN. Hướng sửa: kênh bảo mật có khóa phiên.
16. Thẻ có xác thực máy tính không? Không; hướng sửa: xác thực hai chiều.
17. Khóa bí mật bị lộ thì sao, phát hiện thế nào? Thẻ nhân bản qua được; thu hồi; nên thêm bộ đếm vào chữ ký xác thực để phát hiện.
18. Vì sao `AUTH_CARD` không đòi PIN? Xác thực thiết bị khi cắm thẻ; PIN hỏi trước thao tác nhạy cảm.

**Liên hệ**
19. Mô hình này có dùng ngoài đời không? FIDO2 / WebAuthn, thẻ ngân hàng EMV, thẻ căn cước gắn chip (mục 7).
20. Nếu tách server khỏi máy đầu cuối thì sửa gì? Server tự sinh, nhớ và kiểm challenge (dùng một lần, có hạn).
