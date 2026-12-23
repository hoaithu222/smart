import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.RSAPublicKeySpec;
import java.util.List;
import javax.smartcardio.*;

/**
 * Bai 5 - chuong trinh may chu (host): kiem tra chu ky bang khoa cong khai do the xuat ra.
 *
 *   javac HostBai5.java
 *   java HostBai5 [PIN] [du lieu]              noi voi the: xac thuc PIN, ky, kiem tra
 *   java HostBai5 kiem <n> <du lieu> <chu ky>  chi kiem tra, cac gia tri hex chep tu Debug Shell
 */
public class HostBai5 {

    private static final byte[] AID = {0x11, 0x22, 0x33, 0x44, 0x55, 0x05, 0x01};

    public static void main(String[] args) throws Exception {
        if (args.length == 4 && args[0].equals("kiem")) {
            PublicKey khoa = taoKhoa(doiHex(args[1]), new byte[] {1, 0, 1});
            inKetQua("Chu ky", kiemTra(khoa, doiHex(args[2]), doiHex(args[3])));
            return;
        }
        String pin = args.length > 0 ? args[0] : "1234";
        byte[] duLieu = (args.length > 1 ? args[1] : "Ky so CT070254").getBytes("UTF-8");

        Card the = ketNoi();
        CardChannel kenh = the.getBasicChannel();
        gui(kenh, new CommandAPDU(0x00, 0xA4, 0x04, 0x00, AID));

        // 1. the xuat khoa cong khai (n, e); khong co lenh nao lay duoc khoa rieng
        byte[] n = gui(kenh, new CommandAPDU(0x80, 0x31, 0x00, 0x00, 128));
        byte[] e = gui(kenh, new CommandAPDU(0x80, 0x31, 0x01, 0x00, 3));
        PublicKey khoa = taoKhoa(n, e);
        System.out.println("Khoa cong khai: RSA " + new BigInteger(1, n).bitLength()
                + " bit, e = " + new BigInteger(1, e));

        // 2. xac thuc PIN
        CommandAPDU lenhPin = new CommandAPDU(0x80, 0x20, 0x00, 0x00, pin.getBytes("US-ASCII"));
        ResponseAPDU r = kenh.transmit(lenhPin);
        if ((r.getSW() & 0xFFF0) == 0x63C0) {
            System.out.println("Sai PIN, con " + (r.getSW() & 0x0F) + " lan thu");
            return;
        }
        if (r.getSW() == 0x6983) {
            System.out.println("The da bi khoa");
            return;
        }
        kiemSW(r);
        System.out.println("Xac thuc PIN  : DUNG");

        // 3. the ky bang khoa rieng, host kiem tra bang khoa cong khai
        byte[] chuKy = gui(kenh, new CommandAPDU(0x80, 0x30, 0x00, 0x00, duLieu, 256));
        System.out.println("Chu ky        : " + chuKy.length + " byte");
        inKetQua("Du lieu goc   ", kiemTra(khoa, duLieu, chuKy));

        // 4. sua 1 bit cua du lieu thi chu ky phai sai
        byte[] biSua = duLieu.clone();
        biSua[0] ^= 1;
        inKetQua("Du lieu bi sua", kiemTra(khoa, biSua, chuKy));
        the.disconnect(false);
    }

    static PublicKey taoKhoa(byte[] n, byte[] e) throws Exception {
        return KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(new BigInteger(1, n), new BigInteger(1, e)));
    }

    static boolean kiemTra(PublicKey khoa, byte[] duLieu, byte[] chuKy) throws Exception {
        Signature s = Signature.getInstance("SHA1withRSA");
        s.initVerify(khoa);
        s.update(duLieu);
        return s.verify(chuKy);
    }

    private static void inKetQua(String ten, boolean dung) {
        System.out.println(ten + ": chu ky " + (dung ? "HOP LE" : "KHONG HOP LE"));
    }

    /** Ket noi dau doc dang co the (JCIDE: bat Enable PCSC Interface roi Run). */
    private static Card ketNoi() throws CardException {
        List<CardTerminal> ds = TerminalFactory.getDefault().terminals().list();
        for (CardTerminal t : ds) {
            if (t.isCardPresent()) {
                return t.connect("*");
            }
        }
        throw new CardException("Khong co the nao trong dau doc");
    }

    private static byte[] gui(CardChannel kenh, CommandAPDU lenh) throws CardException {
        ResponseAPDU r = kenh.transmit(lenh);
        kiemSW(r);
        return r.getData();
    }

    private static void kiemSW(ResponseAPDU r) throws CardException {
        if (r.getSW() != 0x9000) {
            throw new CardException("The tra ve loi " + Integer.toHexString(r.getSW()).toUpperCase());
        }
    }

    private static byte[] doiHex(String s) {
        s = s.replaceAll("\\s", "");
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) {
            b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        }
        return b;
    }
}
