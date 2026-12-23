package bai4_MayChu;

import javacard.framework.Shareable;

/** Giao dien chia se: applet khach chi goi duoc cac phuong thuc khai bao o day. */
public interface LuongInterface extends Shareable {

    /** Gia tri xemLuong tra ve khi ma nhan vien khong co trong danh sach. */
    public static final byte KHONG_TON_TAI = (byte) 0xFF;

    /** Muc luong (trieu dong/thang) cua nhan vien maNV, hoac KHONG_TON_TAI. */
    public byte xemLuong(byte maNV);
}
