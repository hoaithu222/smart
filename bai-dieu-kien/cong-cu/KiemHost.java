import java.math.BigInteger;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.Arrays;

import thuchanh.CauHinh;
import thuchanh.GiaLapProvider;
import thuchanh.Hex;
import thuchanh.TheGiaLap;

/** Chay HostBai1, HostBai5 tren the gia lap va kiem nhung dieu kich ban .apdu khong so duoc. */
public final class KiemHost {

    private static int sai;
    private static TheGiaLap the;
    private static CauHinh cauHinh;

    public static void main(String[] args) throws Exception {
        cauHinh = CauHinh.doc(Paths.get("goi.cfg"));

        System.out.println("--- HostBai1");
        moi("NhanChuoiApplet");
        HostBai1.main(new String[0]);

        System.out.println("--- HostBai5");
        moi("KySoApplet");
        HostBai5.main(new String[0]);
        System.out.println("--- HostBai5, nhap sai PIN");
        HostBai5.main(new String[] {"9999"});

        System.out.println("--- Kiem them Bai 5");
        moi("KySoApplet");
        String chon = "00 A4 04 00 07 11 22 33 44 55 05 01";
        gui(chon);
        byte[] n1 = gui("80 31 00 00 80");
        the.reset();
        gui(chon);
        byte[] n2 = gui("80 31 00 00 80");
        kiem("Reset the: khoa cong khai khong doi", n1.length == 130 && Arrays.equals(n1, n2));

        byte[] duLieu = "Ky so CT070254".getBytes("US-ASCII");
        gui("80 20 00 00 04 31 32 33 34");
        byte[] ck = gui("80 30 00 00 0E " + Hex.in(duLieu) + " 00");
        PublicKey khoa = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(
                new BigInteger(1, Arrays.copyOf(n1, 128)), BigInteger.valueOf(65537)));
        Signature s = Signature.getInstance("SHA1withRSA");
        s.initVerify(khoa);
        s.update(duLieu);
        kiem("Chu ky cua the dung voi thu vien Java", s.verify(Arrays.copyOf(ck, 128)));
        System.out.println("  Che do 'kiem' cua HostBai5 (dan hex):");
        HostBai5.main(new String[] {"kiem", Hex.in(Arrays.copyOf(n1, 128)), Hex.in(duLieu), Hex.in(Arrays.copyOf(ck, 128))});

        StringBuilder dai = new StringBuilder("80 30 00 00 FF");
        for (int i = 0; i < 255; i++) {
            dai.append(" 5A");
        }
        kiem("Ky duoc du lieu dai 255 byte", gui(dai.toString()).length == 130);

        // chon applet khac roi quay lai: phai xac thuc PIN lai
        the.boChon();
        gui(chon);
        kiem("Bo chon applet: mat xac thuc PIN", sw(gui("80 30 00 00 01 41 00")) == 0x6982);

        // khong INS nao tra ve khoa rieng: the chi co 4 lenh
        int soLenh = 0;
        for (int ins = 0; ins < 256; ins++) {
            if (ins == 0x20) {
                continue;
            }
            if (sw(gui("80 " + Hex.in(new byte[] {(byte) ins}) + " 00 00 01 41")) != 0x6D00) {
                soLenh++;
            }
        }
        kiem("Quet moi INS: ngoai lenh PIN chi co 21, 30, 31", soLenh == 3);

        // khoa the, reset, van khoa
        for (int i = 0; i < 3; i++) {
            gui("80 20 00 00 04 30 30 30 30");
        }
        the.reset();
        gui(chon);
        kiem("Khoa the roi reset: van bi khoa", sw(gui("80 20 00 00 04 31 32 33 34")) == 0x6983);

        moi("KySoApplet");
        gui(chon);
        kiem("Cai the khac: cap khoa khac", !Arrays.equals(n1, gui("80 31 00 00 80")));

        System.out.println(sai == 0 ? "Host va kiem them: DAT" : "Host va kiem them: SAI " + sai);
        System.exit(sai == 0 ? 0 : 1);
    }

    private static void moi(String lop) throws Exception {
        the = new TheGiaLap();
        CauHinh.Lop l = cauHinh.tim(lop);
        the.cai(l, l.instance, l.param);
        GiaLapProvider.batDau(the);
    }

    private static byte[] gui(String hex) throws Exception {
        // sao chep ngay: jCardSim xoa mang tra loi cu khi reset the
        return the.gui(Hex.doc(hex)).clone();
    }

    private static int sw(byte[] r) {
        return (r[r.length - 2] & 0xFF) << 8 | (r[r.length - 1] & 0xFF);
    }

    private static void kiem(String ten, boolean ok) {
        if (!ok) {
            sai++;
        }
        System.out.println((ok ? "  [DAT] " : "  [SAI] ") + ten);
    }
}
