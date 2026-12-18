-- ================================================================
-- CSDL Thẻ sinh viên (Nhóm 1 - L02) - SQL Server 2016 trở lên (kể cả Express)
-- Phần mềm TỰ CHẠY file này mỗi lần khởi động (mọi câu đều có kiểm tra tồn tại).
-- Muốn chạy tay trong SSMS: tạo database trước
--     IF DB_ID(N'the_sinh_vien') IS NULL CREATE DATABASE the_sinh_vien;
--     USE the_sinh_vien;
-- rồi chạy toàn bộ file. Quy ước: mỗi câu kết thúc bằng dấu chấm phẩy,
-- không có dấu chấm phẩy bên trong câu (phần mềm tách câu theo dấu này).
-- Chữ tiếng Việt: luôn NVARCHAR và chuỗi N'...'.
-- ================================================================

IF OBJECT_ID(N'dbo.sinh_vien', N'U') IS NULL
CREATE TABLE dbo.sinh_vien (
    ma_sv        NVARCHAR(16)  NOT NULL PRIMARY KEY,
    ho_ten       NVARCHAR(100) NOT NULL,
    ngay_sinh    NVARCHAR(10)  NULL,
    gioi_tinh    NVARCHAR(5)   NULL,
    que_quan     NVARCHAR(200) NULL,
    lop          NVARCHAR(20)  NULL,
    khoa_nganh   NVARCHAR(100) NULL,
    khoa_hoc     NVARCHAR(30)  NULL,
    han_the      NVARCHAR(10)  NULL,
    sdt          NVARCHAR(15)  NULL,
    email        NVARCHAR(100) NULL,
    anh          VARBINARY(MAX) NULL,          -- ảnh gốc, khi có khóa trường thì là bản MÃ HÓA AES-GCM (magic SBC1)
    so_cccd            NVARCHAR(12)  NULL,     -- CHỈ có ở CSDL, không ghi lên thẻ
    dia_chi_thuong_tru NVARCHAR(200) NULL,     -- CHỈ có ở CSDL, không ghi lên thẻ
    ngay_tao           DATETIME2     NULL DEFAULT SYSDATETIME()
);

IF OBJECT_ID(N'dbo.the', N'U') IS NULL
CREATE TABLE dbo.the (
    id              INT IDENTITY(1,1) PRIMARY KEY,
    ma_sv           NVARCHAR(16)  NOT NULL REFERENCES dbo.sinh_vien(ma_sv),
    rsa_modulus     VARCHAR(600)  NOT NULL,
    rsa_exponent    VARCHAR(16)   NOT NULL,
    trang_thai      VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    ly_do_khoa      NVARCHAR(200) NULL,
    ngay_phat_hanh  DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    bo_dem_cuoi     INT           NOT NULL DEFAULT 0,
    so_the          NVARCHAR(24)  NULL,   -- số thẻ có quy tắc KMA-yyyyMMdd-NNNNNN
    escrow_nonce    VARCHAR(32)   NULL,   -- nonce (không bí mật) để tính lại khóa khôi phục = HMAC(khóa trường, số thẻ, nonce)
    kdf_iter        INT           NULL,   -- số vòng PBKDF2 trên thẻ
    che_do_pin      VARCHAR(8)    NULL,   -- DEFAULT / RANDOM / OWN
    nguoi_phat_hanh NVARCHAR(50)  NULL,
    ngay_kich_hoat  DATETIME2     NULL,   -- lúc sinh viên đổi PIN lần đầu
    van_tay_khoa    VARCHAR(64)   NULL    -- SHA-256 của modulus RSA
);

-- Bộ đếm giao dịch (bo_dem) là của TỪNG THẺ: thẻ mới phát hành lại cho cùng mã SV chạy lại từ 0.
-- Vì vậy mỗi biên nhận gắn với dòng `the` (the_id) và UNIQUE là (the_id, bo_dem), không phải (ma_sv, bo_dem).
IF OBJECT_ID(N'dbo.giao_dich', N'U') IS NULL
CREATE TABLE dbo.giao_dich (
    id          BIGINT IDENTITY(1,1) PRIMARY KEY,
    ma_sv       NVARCHAR(16)  NOT NULL REFERENCES dbo.sinh_vien(ma_sv),
    the_id      INT           NOT NULL REFERENCES dbo.the(id),
    loai        VARCHAR(8)    NOT NULL,
    gia_tri     INT           NOT NULL,
    so_du_sau   INT           NOT NULL,
    bo_dem      INT           NOT NULL,
    thoi_gian   BIGINT        NOT NULL,
    nonce       VARCHAR(16)   NOT NULL,
    chu_ky      VARCHAR(512)  NOT NULL,
    dich_vu     NVARCHAR(50)  NULL,
    ghi_luc     DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    CONSTRAINT uq_giao_dich_the_bo_dem UNIQUE (the_id, bo_dem)
);

-- Nâng cấp CSDL cũ (bản có UNIQUE (ma_sv, bo_dem), chưa có the_id). Chạy lại nhiều lần không sao.
-- 1) thêm cột, 2) gán biên nhận cũ cho thẻ phát hành trước thời điểm ghi (không có thì thẻ đầu tiên của sinh viên),
-- 3) bắt buộc có giá trị, 4) đổi ràng buộc UNIQUE, 5) khóa ngoại.
IF COL_LENGTH(N'dbo.giao_dich', N'the_id') IS NULL
ALTER TABLE dbo.giao_dich ADD the_id INT NULL;

UPDATE g SET g.the_id = COALESCE((SELECT MAX(t.id) FROM dbo.the t WHERE t.ma_sv = g.ma_sv AND t.ngay_phat_hanh <= g.ghi_luc), (SELECT MIN(t2.id) FROM dbo.the t2 WHERE t2.ma_sv = g.ma_sv)) FROM dbo.giao_dich g WHERE g.the_id IS NULL;

IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID(N'dbo.giao_dich') AND name = N'the_id' AND is_nullable = 1) AND NOT EXISTS (SELECT 1 FROM dbo.giao_dich WHERE the_id IS NULL)
ALTER TABLE dbo.giao_dich ALTER COLUMN the_id INT NOT NULL;

IF EXISTS (SELECT 1 FROM sys.key_constraints WHERE name = N'uq_giao_dich_sv_bo_dem')
ALTER TABLE dbo.giao_dich DROP CONSTRAINT uq_giao_dich_sv_bo_dem;

IF NOT EXISTS (SELECT 1 FROM sys.key_constraints WHERE name = N'uq_giao_dich_the_bo_dem')
ALTER TABLE dbo.giao_dich ADD CONSTRAINT uq_giao_dich_the_bo_dem UNIQUE (the_id, bo_dem);

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE parent_object_id = OBJECT_ID(N'dbo.giao_dich') AND referenced_object_id = OBJECT_ID(N'dbo.the'))
ALTER TABLE dbo.giao_dich ADD CONSTRAINT fk_giao_dich_the FOREIGN KEY (the_id) REFERENCES dbo.the(id);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'idx_giao_dich_sv')
CREATE INDEX idx_giao_dich_sv ON dbo.giao_dich (ma_sv, thoi_gian);

-- Nâng cấp CSDL cũ: thêm cột mới (chạy lại nhiều lần không sao).
IF COL_LENGTH(N'dbo.sinh_vien', N'so_cccd') IS NULL
ALTER TABLE dbo.sinh_vien ADD so_cccd NVARCHAR(12) NULL;

IF COL_LENGTH(N'dbo.sinh_vien', N'dia_chi_thuong_tru') IS NULL
ALTER TABLE dbo.sinh_vien ADD dia_chi_thuong_tru NVARCHAR(200) NULL;

IF COL_LENGTH(N'dbo.sinh_vien', N'ngay_tao') IS NULL
ALTER TABLE dbo.sinh_vien ADD ngay_tao DATETIME2 NULL;

IF COL_LENGTH(N'dbo.the', N'so_the') IS NULL
ALTER TABLE dbo.the ADD so_the NVARCHAR(24) NULL;

IF COL_LENGTH(N'dbo.the', N'escrow_nonce') IS NULL
ALTER TABLE dbo.the ADD escrow_nonce VARCHAR(32) NULL;

IF COL_LENGTH(N'dbo.the', N'kdf_iter') IS NULL
ALTER TABLE dbo.the ADD kdf_iter INT NULL;

IF COL_LENGTH(N'dbo.the', N'che_do_pin') IS NULL
ALTER TABLE dbo.the ADD che_do_pin VARCHAR(8) NULL;

IF COL_LENGTH(N'dbo.the', N'nguoi_phat_hanh') IS NULL
ALTER TABLE dbo.the ADD nguoi_phat_hanh NVARCHAR(50) NULL;

IF COL_LENGTH(N'dbo.the', N'ngay_kich_hoat') IS NULL
ALTER TABLE dbo.the ADD ngay_kich_hoat DATETIME2 NULL;

IF COL_LENGTH(N'dbo.the', N'van_tay_khoa') IS NULL
ALTER TABLE dbo.the ADD van_tay_khoa VARCHAR(64) NULL;

-- Số thẻ là duy nhất (chỉ mục lọc: thẻ cũ chưa có số thẻ để NULL thì không vướng).
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'uq_the_so_the' AND object_id = OBJECT_ID(N'dbo.the'))
CREATE UNIQUE INDEX uq_the_so_the ON dbo.the (so_the) WHERE so_the IS NOT NULL;

IF OBJECT_ID(N'dbo.nguoi_dung', N'U') IS NULL
CREATE TABLE dbo.nguoi_dung (
    ten_dang_nhap NVARCHAR(50)  NOT NULL PRIMARY KEY,
    mat_khau_bam  VARCHAR(100)  NOT NULL,
    salt          VARCHAR(32)   NOT NULL,
    vai_tro       VARCHAR(12)   NOT NULL,
    ho_ten        NVARCHAR(100) NULL
);

IF OBJECT_ID(N'dbo.phong', N'U') IS NULL
CREATE TABLE dbo.phong (
    ma_phong  INT           NOT NULL PRIMARY KEY,
    ten_phong NVARCHAR(50)  NOT NULL
);

-- ---------- Dữ liệu mẫu (chỉ thêm nếu chưa có) ----------
-- Mật khẩu: admin@123, thungan@123, gv@123  (băm SHA-256(salt + mật khẩu))
IF NOT EXISTS (SELECT 1 FROM dbo.nguoi_dung WHERE ten_dang_nhap = N'admin')
INSERT INTO dbo.nguoi_dung VALUES (N'admin', 'b253d3ffe28af6f64febd4600b0a66cf8405a1b3eb3f1a4c8d52ab03aa607c09', 'a1b2c3d4e5f60718a1b2c3d4e5f60718', 'ADMIN', N'Phòng Đào tạo');
IF NOT EXISTS (SELECT 1 FROM dbo.nguoi_dung WHERE ten_dang_nhap = N'thungan')
INSERT INTO dbo.nguoi_dung VALUES (N'thungan', '8d928baf3b37e1970dcc22faa740f8f80a26d528e2a5e0503e0c75c4a1bf3729', 'a1b2c3d4e5f60718a1b2c3d4e5f60718', 'THU_NGAN', N'Căng tin A1');
IF NOT EXISTS (SELECT 1 FROM dbo.nguoi_dung WHERE ten_dang_nhap = N'gv')
INSERT INTO dbo.nguoi_dung VALUES (N'gv', '1de896693fa203d02629ca99f140be7100422f796487a55ff34fdb4d57f47338', 'a1b2c3d4e5f60718a1b2c3d4e5f60718', 'GIANG_VIEN', N'Giảng viên');
IF NOT EXISTS (SELECT 1 FROM dbo.phong WHERE ma_phong = 515)
INSERT INTO dbo.phong VALUES (515, N'P203 - Tầng 2');
IF NOT EXISTS (SELECT 1 FROM dbo.phong WHERE ma_phong = 769)
INSERT INTO dbo.phong VALUES (769, N'P301 - Tầng 3');
IF NOT EXISTS (SELECT 1 FROM dbo.phong WHERE ma_phong = 1025)
INSERT INTO dbo.phong VALUES (1025, N'P401 - Phòng máy');
