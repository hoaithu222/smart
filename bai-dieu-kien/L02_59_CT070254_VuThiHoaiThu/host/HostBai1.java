import java.util.List;
import javax.smartcardio.*;

/**
 * Bai 1 - chuong trinh may chu (host): gui chuoi xuong the, nhan lai chuoi do
 * va in rieng le tung thong tin ra man hinh.
 *
 *   javac HostBai1.java
 *   java HostBai1
 *   java HostBai1 "CT070254" "Vu Thi Hoai Thu" "CNTT" "01/09/2026"
 */
public class HostBai1 {

    private static final byte[] AID = {0x11, 0x22, 0x33, 0x44, 0x55, 0x01, 0x01};
    private static final String[] NHAN = {"Ma nhan vien", "Ho ten", "Phong ban", "Ngay vao lam"};

    public static void main(String[] args) throws Exception {
        String[] nv = args.length == 4 ? args
                : new String[] {"CT070254", "Vu Thi Hoai Thu", "CNTT", "01/09/2026"};
        String chuoi = nv[0] + "|" + nv[1] + "|" + nv[2] + "|" + nv[3];

        Card the = ketNoi();
        CardChannel kenh = the.getBasicChannel();
        gui(kenh, new CommandAPDU(0x00, 0xA4, 0x04, 0x00, AID));

        System.out.println("Gui xuong the : " + chuoi);
        byte[] tra = gui(kenh, new CommandAPDU(0x80, 0x01, 0x00, 0x00, chuoi.getBytes("UTF-8"), 256));
        String nhanLai = new String(tra, "UTF-8");
        System.out.println("The gui tra   : " + nhanLai);
        System.out.println("Giong nhau    : " + (nhanLai.equals(chuoi) ? "DUNG" : "SAI"));

        String[] tach = nhanLai.split("\\|");
        for (int i = 0; i < NHAN.length; i++) {
            System.out.println(String.format("%-14s: %s", NHAN[i], tach[i]));
        }
        the.disconnect(false);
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
        if (r.getSW() != 0x9000) {
            throw new CardException("The tra ve loi " + Integer.toHexString(r.getSW()).toUpperCase());
        }
        return r.getData();
    }
}
