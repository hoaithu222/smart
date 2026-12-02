import java.util.List;
import javax.smartcardio.Card;
import javax.smartcardio.CardChannel;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.CommandAPDU;
import javax.smartcardio.ResponseAPDU;
import javax.smartcardio.TerminalFactory;

/**
 * Kiem tra duong truyen PC/SC toi the ao cua JCIDE theo dung cach phan mem bao cao ket noi:
 * tim dau doc theo ten, connect("T=0"), SELECT applet, GET_STATUS (B0 10).
 * Chay: kiem-the-ao.cmd [phan-ten-dau-doc] [AID-hex] [APDU-hex ...]   (mac dinh "JAVACOS Virtual" va 4B4D4153560101)
 * APDU-hex them (tuy chon) duoc gui lan luot sau SELECT va GET_STATUS, vi du doc khi chua nhap PIN: B041020000 (mong doi 69 82).
 * Ma thoat 0 = dat, 1 = loi. File co y viet khong dau.
 */
public class KiemTheAo {
    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) {
            s.append(String.format("%02X ", x));
        }
        return s.toString().trim();
    }

    static byte[] fromHex(String h) {
        h = h.replaceAll("[^0-9A-Fa-f]", "");
        byte[] r = new byte[h.length() / 2];
        for (int i = 0; i < r.length; i++) {
            r[i] = (byte) Integer.parseInt(h.substring(2 * i, 2 * i + 2), 16);
        }
        return r;
    }

    public static void main(String[] a) throws Exception {
        String loc = a.length > 0 ? a[0] : "JAVACOS Virtual";
        byte[] aid = fromHex(a.length > 1 ? a[1] : "4B4D4153560101");
        int loi = 0;
        List<CardTerminal> ds = TerminalFactory.getDefault().terminals().list();
        System.out.println("Dau doc PC/SC thay duoc: " + ds.size());
        CardTerminal chon = null;
        for (CardTerminal t : ds) {
            System.out.println("  - " + t.getName() + (t.isCardPresent() ? "  [co the]" : "  [khong the]"));
            if (chon == null && t.getName().contains(loc) && t.isCardPresent()) {
                chon = t;
            }
        }
        if (chon == null) {
            System.out.println("[LOI] Khong co dau doc nao chua \"" + loc + "\" dang co the. JCIDE da Run chua? Enable PCSC Interface da danh dau chua?");
            System.exit(1);
        }
        System.out.println("[DAT] Dau doc: " + chon.getName());
        Card c = chon.connect("T=0");
        System.out.println("[DAT] connect(\"T=0\") duoc, giao thuc " + c.getProtocol() + ", ATR " + hex(c.getATR().getBytes()));
        CardChannel ch = c.getBasicChannel();
        byte[] sel = new byte[5 + aid.length];
        sel[1] = (byte) 0xA4;
        sel[2] = 0x04;
        sel[4] = (byte) aid.length;
        System.arraycopy(aid, 0, sel, 5, aid.length);
        ResponseAPDU r = ch.transmit(new CommandAPDU(sel));
        boolean ok = r.getSW() == 0x9000;
        System.out.println((ok ? "[DAT]" : "[LOI]") + " SELECT " + hex(aid) + " -> " + hex(r.getBytes()));
        loi += ok ? 0 : 1;
        if (ok) {
            r = ch.transmit(new CommandAPDU(new byte[]{(byte) 0xB0, 0x10, 0, 0, 0}));
            byte[] d = r.getData();
            ok = r.getSW() == 0x9000 && d.length >= 3;
            System.out.println((ok ? "[DAT]" : "[LOI]") + " GET_STATUS B0 10 -> " + hex(r.getBytes()));
            loi += ok ? 0 : 1;
            if (ok) {
                String[] tt = {"THE TRANG (chua phat hanh)", "DA PHAT HANH (ACTIVE)", "BI KHOA (LOCKED)"};
                System.out.println("      trang thai: " + (d[0] >= 0 && d[0] < tt.length ? tt[d[0]] : "?")
                        + ", PIN con " + d[1] + " lan, PUK con " + d[2] + " lan");
            }
        }
        // APDU them tuy y (hex, tu tham so thu 3 tro di): gui lan luot sau SELECT, in tra loi, khong tinh la loi
        for (int i = 2; ok && i < a.length; i++) {
            byte[] lenh = fromHex(a[i]);
            r = ch.transmit(new CommandAPDU(lenh));
            System.out.println("[>>] " + hex(lenh));
            System.out.println("[<<] " + hex(r.getBytes()));
        }
        c.disconnect(false);
        System.out.println(loi == 0 ? "KET QUA: DAT" : "KET QUA: CO LOI");
        System.exit(loi == 0 ? 0 : 1);
    }
}
