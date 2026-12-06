package sinhvien.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Bộ dựng khung hình cho video hướng dẫn: vẽ THẲNG giao diện thật của phần mềm (không mở cửa sổ, không chụp màn
 * hình), khoanh chỗ cần bấm / gõ / xem, thêm thanh chú thích. Xuất khung\*.jpg + thoi-gian.txt cho ghep.ps1.
 */
final class Phim {

    static final int W = 1440, H = 1032, VIEW_H = 900;
    static final int APP_W = 1280, APP_H = 800;
    static final double S = 1.125;

    static final Color NEN_CHU = new Color(20, 30, 60);
    static final Color DO = new Color(230, 40, 40);
    static final Color CAM = new Color(236, 128, 0);
    static final Color XANH = new Color(22, 150, 70);

    /** Nhãn cạnh chỗ khoanh. */
    enum Kieu {
        BAM("BẤM", DO), GO("GÕ", CAM), XEM("XEM", XANH), KHONG("", new Color(70, 90, 140));

        final String chu;
        final Color mau;

        Kieu(String chu, Color mau) {
            this.chu = chu;
            this.mau = mau;
        }
    }

    private final File khung;
    private final File thuMuc;
    private final String tenVideo;
    private final List<String> dong = new ArrayList<String>();
    private final List<File> tatCaKhung = new ArrayList<File>();
    private final List<Long> tatCaMs = new ArrayList<Long>();
    private long ms;
    private int n;
    int buoc;            // số bước đang hiện ở thanh chú thích

    JComponent view;      // MainView hiện tại (hoặc màn đăng nhập)
    int viewW = APP_W, viewH = APP_H;

    Phim(File goc, String ten, String tenVideo) throws IOException {
        thuMuc = new File(goc, ten);
        khung = new File(thuMuc, "khung");
        khung.mkdirs();
        File[] cu = khung.listFiles();
        if (cu != null) {
            for (File f : cu) {
                f.delete();
            }
        }
        this.tenVideo = tenVideo;
    }

    List<File> khungList() {
        return tatCaKhung;
    }

    List<Long> msList() {
        return tatCaMs;
    }

    void ketThuc() throws IOException {
        List<String> out = new ArrayList<String>(dong);
        out.add("HET;" + ms);
        Files.write(new File(thuMuc, "thoi-gian.txt").toPath(), out, StandardCharsets.UTF_8);
        System.out.println("KHUNG " + thuMuc.getName() + " = " + n + " khung, " + (ms / 1000) + " giay");
    }

    // ------------------------------------------------------------ chạy trên luồng giao diện

    interface Viec {
        void chay() throws Exception;
    }

    static void ui(final Viec v) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            v.chay();
            return;
        }
        final Exception[] loi = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                v.chay();
            } catch (Exception e) {
                loi[0] = e;
            }
        });
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> { });
        if (loi[0] != null) {
            throw loi[0];
        }
    }

    // ------------------------------------------------------------ vẽ

    static void layoutTree(Component c) {
        c.doLayout();
        if (c instanceof Container) {
            for (Component k : ((Container) c).getComponents()) {
                layoutTree(k);
            }
        }
    }

    static void sap(JComponent c, int w, int h) {
        c.setSize(w, h);
        for (int i = 0; i < 3; i++) {
            c.validate();
            layoutTree(c);
        }
    }

    private static Graphics2D g2(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }

    /** Cuộn mọi khung cuộn bao quanh để thành phần hiện trong tầm nhìn. */
    void cuonToi(Component c) {
        if (c == null || view == null) {
            return;
        }
        sap(view, viewW, viewH);
        Component x = c;
        while (x != null) {
            if (x.getParent() instanceof JViewport) {
                JViewport vp = (JViewport) x.getParent();
                Component noiDung = x;
                if (c != noiDung && c.getParent() != null) {
                    Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), noiDung);
                    Rectangle thay = vp.getViewRect();
                    int y = thay.y;
                    if (r.y + r.height + 24 > thay.y + thay.height) {
                        y = r.y + r.height + 24 - thay.height;
                    }
                    if (r.y - 24 < y) {
                        y = r.y - 24;
                    }
                    y = Math.max(0, Math.min(y, Math.max(0, noiDung.getHeight() - thay.height)));
                    vp.setViewPosition(new Point(0, y));
                }
            }
            x = x.getParent();
        }
        sap(view, viewW, viewH);
    }

    /** Ảnh phần mềm (vùng 1440×900). */
    BufferedImage anhApp() {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = g2(img);
        g.setColor(new Color(40, 46, 60));
        g.fillRect(0, 0, W, VIEW_H);
        if (view != null) {
            sap(view, viewW, viewH);
            Graphics2D a = (Graphics2D) g.create(0, 0, W, VIEW_H);
            a.translate(lech().x, lech().y);
            a.scale(S, S);
            view.paint(a);
            a.dispose();
        }
        g.dispose();
        return img;
    }

    private Point lech() {
        return new Point((int) ((W - viewW * S) / 2), (int) ((VIEW_H - viewH * S) / 2));
    }

    /** Khung bao (toạ độ ảnh) của một thành phần trong view. */
    Rectangle vung(Component c) {
        Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), view);
        Point p = lech();
        return new Rectangle(p.x + (int) (r.x * S), p.y + (int) (r.y * S), (int) (r.width * S), (int) (r.height * S));
    }

    Rectangle vungTrongApp(int x, int y, int w, int h) {
        Point p = lech();
        return new Rectangle(p.x + (int) (x * S), p.y + (int) (y * S), (int) (w * S), (int) (h * S));
    }

    private static void khoanh(Graphics2D g, Rectangle r, Kieu k) {
        Rectangle b = new Rectangle(r.x - 6, r.y - 6, r.width + 12, r.height + 12);
        b = b.intersection(new Rectangle(3, 3, W - 6, VIEW_H - 6));
        if (b.isEmpty()) {
            return;
        }
        g.setStroke(new BasicStroke(11f));
        g.setColor(new Color(k.mau.getRed(), k.mau.getGreen(), k.mau.getBlue(), 60));
        g.drawRoundRect(b.x, b.y, b.width, b.height, 18, 18);
        g.setStroke(new BasicStroke(4f));
        g.setColor(k.mau);
        g.drawRoundRect(b.x, b.y, b.width, b.height, 18, 18);
        // nhãn BẤM / GÕ / XEM
        if (!k.chu.isEmpty()) {
            g.setFont(new Font("Segoe UI", Font.BOLD, 17));
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(k.chu) + 18, h = 28;
            int x = Math.max(4, Math.min(b.x, W - w - 4));
            int y = b.y - h - 2;
            if (y < 4) {
                y = b.y + b.height + 2;
            }
            g.setColor(k.mau);
            g.fillRoundRect(x, y, w, h, 10, 10);
            g.setColor(Color.WHITE);
            g.drawString(k.chu, x + 9, y + 20);
        }
        if (k == Kieu.BAM) {
            conTro(g, b.x + Math.min(b.width - 8, Math.max(b.width * 2 / 3, 14)), b.y + Math.max(b.height * 2 / 3, 10));
        }
    }

    private static void conTro(Graphics2D g, int x, int y) {
        g.setStroke(new BasicStroke(2.5f));
        g.setColor(new Color(255, 190, 0, 150));
        g.fillOval(x - 17, y - 17, 34, 34);
        Polygon p = new Polygon(new int[] {x, x, x + 8, x + 13, x + 19, x + 14, x + 25},
                new int[] {y, y + 34, y + 26, y + 39, y + 36, y + 24, y + 24}, 7);
        g.setColor(Color.WHITE);
        g.fillPolygon(p);
        g.setColor(Color.BLACK);
        g.drawPolygon(p);
    }

    private static List<String> xuongDong(Graphics2D g, String s, int rong) {
        List<String> out = new ArrayList<String>();
        for (String doan : s.split("\n")) {
            StringBuilder cur = new StringBuilder();
            for (String tu : doan.split(" ")) {
                String thu = cur.length() == 0 ? tu : cur + " " + tu;
                if (g.getFontMetrics().stringWidth(thu) > rong && cur.length() > 0) {
                    out.add(cur.toString());
                    cur = new StringBuilder(tu);
                } else {
                    cur = new StringBuilder(thu);
                }
            }
            out.add(cur.toString());
        }
        return out;
    }

    private void chuThich(Graphics2D g, Kieu k, String chinh, String phu) {
        g.setColor(NEN_CHU);
        g.fillRect(0, VIEW_H, W, H - VIEW_H);
        g.setColor(k.mau);
        g.fillRect(0, VIEW_H, W, 5);
        g.fillRoundRect(18, VIEW_H + 22, 118, 54, 14, 14);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 23));
        String b = "Bước " + buoc;
        g.drawString(b, 18 + (118 - g.getFontMetrics().stringWidth(b)) / 2, VIEW_H + 58);
        g.setFont(new Font("Segoe UI", Font.BOLD, 27));
        List<String> a = xuongDong(g, chinh, W - 180);
        int y = VIEW_H + 42;
        for (int i = 0; i < Math.min(2, a.size()); i++) {
            g.drawString(a.get(i), 156, y);
            y += 34;
        }
        if (phu != null && !phu.isEmpty()) {
            g.setFont(new Font("Segoe UI", Font.PLAIN, 20));
            g.setColor(new Color(185, 202, 235));
            for (String s : xuongDong(g, phu, W - 180)) {
                if (y > H - 14) {
                    break;
                }
                g.drawString(s, 156, y - 4);
                y += 26;
            }
        }
        g.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        g.setColor(new Color(130, 150, 195));
        g.drawString(tenVideo, 20, H - 14);
    }

    private static double giayDoc(String a, String b) {
        int len = a.length() + (b == null ? 0 : b.length());
        return Math.max(3.5, Math.min(11, 2.0 + len / 19.0));
    }

    void luu(BufferedImage img, double giay) throws IOException {
        n++;
        File f = new File(khung, String.format("k%04d.jpg", n));
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam p = w.getDefaultWriteParam();
        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        p.setCompressionQuality(0.92f);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(f)) {
            w.setOutput(out);
            w.write(null, new IIOImage(img, null, null), p);
        }
        w.dispose();
        dong.add(f.getName() + ";" + ms + ";k;");
        tatCaKhung.add(f);
        tatCaMs.add((long) (giay * 1000));
        ms += (long) (giay * 1000);
    }

    private void xuat(BufferedImage img, Kieu k, Rectangle r, String chinh, String phu, double giay) throws IOException {
        Graphics2D g = g2(img);
        if (r != null) {
            khoanh(g, r, k);
        }
        chuThich(g, k, chinh, phu);
        g.dispose();
        luu(img, giay > 0 ? giay : giayDoc(chinh, phu));
    }

    // ------------------------------------------------------------ các loại khung

    /** Bìa phần. */
    void bia(String to, String nho, double giay) throws IOException {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = g2(img);
        g.setColor(NEN_CHU);
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(76, 110, 245));
        g.fillRect(560, 330, 320, 6);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 52));
        int y = 440;
        for (String s : xuongDong(g, to, W - 160)) {
            g.drawString(s, (W - g.getFontMetrics().stringWidth(s)) / 2, y);
            y += 68;
        }
        g.setFont(new Font("Segoe UI", Font.PLAIN, 28));
        g.setColor(new Color(190, 205, 235));
        y += 14;
        for (String s : xuongDong(g, nho, W - 260)) {
            g.drawString(s, (W - g.getFontMetrics().stringWidth(s)) / 2, y);
            y += 40;
        }
        g.setFont(new Font("Segoe UI", Font.PLAIN, 22));
        g.setColor(new Color(140, 160, 200));
        String t = "Thẻ sinh viên sử dụng Smart Card  ·  Nhóm 1  ·  L02";
        g.drawString(t, (W - g.getFontMetrics().stringWidth(t)) / 2, 940);
        g.dispose();
        luu(img, giay);
    }

    /** Một thao tác bấm (khung trước khi bấm). */
    void bam(Component c, String chinh, String phu) throws Exception {
        buoc++;
        final BufferedImage[] img = new BufferedImage[1];
        final Rectangle[] r = new Rectangle[1];
        ui(() -> {
            cuonToi(c);
            img[0] = anhApp();
            r[0] = c == null ? null : vung(c);
        });
        xuat(img[0], Kieu.BAM, r[0], chinh, phu, 0);
    }

    /** Một ô vừa gõ xong (khung sau khi chữ đã nằm trong ô). */
    void daGo(Component c, String chinh, String phu) throws Exception {
        buoc++;
        final BufferedImage[] img = new BufferedImage[1];
        final Rectangle[] r = new Rectangle[1];
        ui(() -> {
            cuonToi(c);
            img[0] = anhApp();
            r[0] = c == null ? null : vung(c);
        });
        xuat(img[0], Kieu.GO, r[0], chinh, phu, 0);
    }

    /** Gõ vào ô rồi chụp. */
    void go(JTextComponent c, String giaTri, String chinh, String phu) throws Exception {
        ui(() -> c.setText(giaTri));
        daGo(c, chinh, phu);
    }

    /** Kết quả cần nhìn. */
    void xem(Component c, String chinh, String phu) throws Exception {
        buoc++;
        final BufferedImage[] img = new BufferedImage[1];
        final Rectangle[] r = new Rectangle[1];
        ui(() -> {
            cuonToi(c);
            img[0] = anhApp();
            r[0] = c == null ? null : vung(c);
        });
        xuat(img[0], Kieu.XEM, r[0], chinh, phu, 0);
    }

    /** Khoanh một vùng bất kỳ (toạ độ ảnh). */
    void xemVung(Rectangle r, String chinh, String phu) throws Exception {
        buoc++;
        final BufferedImage[] img = new BufferedImage[1];
        ui(() -> img[0] = anhApp());
        xuat(img[0], Kieu.XEM, r, chinh, phu, 0);
    }

    /** Màn chữ kiểu cửa sổ lệnh (kết quả chạy công cụ, truy vấn CSDL, nội dung file). */
    void lenh(String tieuDe, List<String> noiDung, String[] noiBat, String chinh, String phu, double giay)
            throws IOException {
        buoc++;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = g2(img);
        g.setColor(new Color(14, 16, 22));
        g.fillRect(0, 0, W, VIEW_H);
        g.setColor(new Color(44, 49, 62));
        g.fillRect(0, 0, W, 44);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 19));
        g.drawString(tieuDe, 18, 29);
        Font mono = new Font("Consolas", Font.PLAIN, 18);
        g.setFont(mono);
        int y = 76;
        for (String s : noiDung) {
            boolean sang = false;
            if (noiBat != null) {
                for (String k : noiBat) {
                    sang |= s.contains(k);
                }
            }
            while (g.getFontMetrics().stringWidth(s) > W - 44 && s.length() > 10) {
                s = s.substring(0, s.length() - 5) + "…";
            }
            if (sang) {
                g.setColor(new Color(30, 90, 55));
                g.fillRect(12, y - 18, W - 24, 24);
                g.setColor(Color.WHITE);
            } else {
                g.setColor(new Color(205, 212, 224));
            }
            g.drawString(s, 20, y);
            y += 24;
            if (y > VIEW_H - 14) {
                break;
            }
        }
        chuThich(g, Kieu.XEM, chinh, phu);
        g.dispose();
        luu(img, giay > 0 ? giay : giayDoc(chinh, phu) + 2);
    }

    /** Ảnh chụp có sẵn (cửa sổ JCIDE, Windows) kèm chú thích. */
    void anh(File f, String chinh, String phu, double giay) throws IOException {
        buoc++;
        BufferedImage goc = ImageIO.read(f);
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = g2(img);
        g.setColor(NEN_CHU);
        g.fillRect(0, 0, W, H);
        double s = Math.min((double) W / goc.getWidth(), (double) VIEW_H / goc.getHeight());
        int w = (int) (goc.getWidth() * s), h = (int) (goc.getHeight() * s);
        g.drawImage(goc, (W - w) / 2, (VIEW_H - h) / 2, w, h, null);
        chuThich(g, Kieu.KHONG, chinh, phu);
        g.dispose();
        luu(img, giay > 0 ? giay : giayDoc(chinh, phu));
    }

    // ------------------------------------------------------------ hộp thoại

    /** Trả lời một hộp thoại: vẽ các khung cần thiết rồi trả mã lựa chọn. */
    interface TraLoi {
        int tra(Phim p, Dialogs.Req r) throws Exception;
    }

    final Deque<TraLoi> choSan = new ArrayDeque<TraLoi>();

    /** Gắn vào Dialogs.handler. */
    int hopThoai(Dialogs.Req r) {
        try {
            TraLoi t = choSan.poll();
            String m = r.message instanceof String ? (String) r.message : r.message.getClass().getSimpleName();
            System.out.println("HOP-THOAI [" + r.title + "] " + m.replace('\n', ' '));
            if (t == null) {
                System.out.println("CANH-BAO hop thoai ngoai du kien: " + r.title);
                return -1;
            }
            return t.tra(this, r);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Hộp thoại đã dựng thành ảnh: nội dung + vị trí để khoanh. */
    static final class Hop {
        JComponent noiDung;
        String tieuDe;
        int x, y, w, h;          // toạ độ phần mềm (1280×800)
        static final int THANH = 34;
    }

    Hop dung(String tieuDe, JComponent noiDung, boolean laOption) {
        Hop hop = new Hop();
        hop.noiDung = noiDung;
        hop.tieuDe = tieuDe;
        java.awt.Dimension d = noiDung.getPreferredSize();
        sap(noiDung, d.width, d.height);
        d = noiDung.getPreferredSize();
        hop.w = Math.max(d.width, 330);
        hop.h = d.height;
        sap(noiDung, hop.w, hop.h);
        hop.x = (viewW - hop.w) / 2;
        hop.y = Math.max(10, (viewH - hop.h - Hop.THANH) / 2);
        return hop;
    }

    private BufferedImage anhHop(Hop hop) {
        BufferedImage img = anhApp();
        Graphics2D g = g2(img);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.42f));
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, W, VIEW_H);
        g.setComposite(AlphaComposite.SrcOver);
        Point p = lech();
        Graphics2D a = (Graphics2D) g.create();
        a.translate(p.x + hop.x * S, p.y + hop.y * S);
        a.scale(S, S);
        a.setColor(new Color(0, 0, 0, 70));
        a.fillRoundRect(5, 7, hop.w, hop.h + Hop.THANH, 10, 10);
        a.setColor(Theme.surface());
        a.fillRect(0, 0, hop.w, Hop.THANH);
        a.setColor(Theme.isDark() ? Color.WHITE : Color.BLACK);
        a.setFont(Theme.font(Font.BOLD, 13.5f));
        a.drawString(hop.tieuDe, 12, 22);
        a.setFont(Theme.font(Font.PLAIN, 15));
        a.drawString("✕", hop.w - 24, 23);
        a.translate(0, Hop.THANH);
        a.setColor(javax.swing.UIManager.getColor("OptionPane.background") != null
                ? javax.swing.UIManager.getColor("OptionPane.background") : Theme.surface());
        a.fillRect(0, 0, hop.w, hop.h);
        sap(hop.noiDung, hop.w, hop.h);
        hop.noiDung.paint(a);
        a.setColor(Theme.border());
        a.drawRect(0, -Hop.THANH, hop.w, hop.h + Hop.THANH);
        a.dispose();
        g.dispose();
        return img;
    }

    private Rectangle vungHop(Hop hop, Component c) {
        Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), hop.noiDung);
        return vungTrongApp(hop.x + r.x, hop.y + Hop.THANH + r.y, r.width, r.height);
    }

    /** Vẽ hộp thoại, khoanh thành phần c (null: khoanh cả hộp). */
    void khungHop(Hop hop, Component c, Kieu k, String chinh, String phu) throws IOException {
        buoc++;
        BufferedImage img = anhHop(hop);
        Rectangle r = c == null ? vungTrongApp(hop.x, hop.y, hop.w, hop.h + Hop.THANH) : vungHop(hop, c);
        xuat(img, k, r, chinh, phu, 0);
    }

    static JOptionPane pane(Dialogs.Req r) {
        JOptionPane p = new JOptionPane(r.message, r.messageType, r.optionType, null, r.options, r.initial);
        if (r.input) {
            p.setWantsInput(true);
        }
        return p;
    }

    /** Nút trong hộp thoại có chữ nhan (nhan = null: nút đầu tiên). */
    static JButton nut(Component goc, String nhan) {
        if (goc instanceof JButton && goc.isVisible()) {
            JButton b = (JButton) goc;
            if (b.getText() != null && !b.getText().isEmpty() && (nhan == null || nhan.equals(b.getText()))) {
                return b;
            }
        }
        if (goc instanceof Container) {
            for (Component k : ((Container) goc).getComponents()) {
                JButton b = nut(k, nhan);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    static <T extends Component> List<T> tim(Component goc, Class<T> loai) {
        List<T> out = new ArrayList<T>();
        if (loai.isInstance(goc)) {
            out.add(loai.cast(goc));
        }
        if (goc instanceof Container) {
            for (Component k : ((Container) goc).getComponents()) {
                out.addAll(tim(k, loai));
            }
        }
        return out;
    }

    static AbstractButton nutBatKy(Component goc, String nhan) {
        for (AbstractButton b : tim(goc, AbstractButton.class)) {
            if (b.isVisible() && nhan.equals(b.getText())) {
                return b;
            }
        }
        return null;
    }

    /** Hộp thông báo: đọc rồi bấm OK. */
    static TraLoi dong(final String chinh, final String phu) {
        return (p, r) -> {
            Hop hop = p.dung(r.title, pane(r), true);
            p.khungHop(hop, null, Kieu.XEM, chinh, phu);
            JButton ok = nut(hop.noiDung, null);
            p.khungHop(hop, ok, Kieu.BAM, "Bấm “" + (ok == null ? "OK" : ok.getText()) + "” để đóng hộp thoại", "");
            ((JOptionPane) hop.noiDung).removeAll();
            return 0;
        };
    }

    /** Hộp có vài nút: bấm nút nhan, trả chỉ số của nó. */
    static TraLoi chon(final String nhan, final String chinh, final String phu) {
        return (p, r) -> {
            Hop hop = p.dung(r.title, pane(r), true);
            JButton b = nut(hop.noiDung, nhan);
            if (b == null) {
                System.out.println("CANH-BAO khong thay nut " + nhan);
                b = nut(hop.noiDung, null);
            }
            p.khungHop(hop, b, Kieu.BAM, chinh, phu);
            ((JOptionPane) hop.noiDung).removeAll();
            if (r.options == null) {
                return 0;
            }
            for (int i = 0; i < r.options.length; i++) {
                if (nhan.equals(String.valueOf(r.options[i]))) {
                    return i;
                }
            }
            return -1;
        };
    }

    /** Hộp hỏi PIN: gõ rồi bấm OK. */
    static TraLoi matKhau(final String giaTri, final String chinh, final String phu) {
        return (p, r) -> {
            JOptionPane pane = pane(r);
            Hop hop = p.dung(r.title, pane, true);
            r.secret.setText(giaTri);
            p.khungHop(hop, r.secret, Kieu.GO, chinh, phu);
            JButton ok = nut(hop.noiDung, null);
            p.khungHop(hop, ok, Kieu.BAM, "Bấm “" + (ok == null ? "OK" : ok.getText()) + "”", "");
            pane.removeAll();
            return JOptionPane.OK_OPTION;
        };
    }

    /** Hộp nhập một dòng chữ. */
    static TraLoi nhap(final String giaTri, final String chinh, final String phu) {
        return (p, r) -> {
            JOptionPane pane = pane(r);
            pane.setInitialSelectionValue(giaTri);
            Hop hop = p.dung(r.title, pane, true);
            List<javax.swing.JTextField> o = tim(pane, javax.swing.JTextField.class);
            if (!o.isEmpty()) {
                o.get(0).setText(giaTri);
            }
            p.khungHop(hop, o.isEmpty() ? null : o.get(0), Kieu.GO, chinh, phu);
            JButton ok = nut(hop.noiDung, null);
            p.khungHop(hop, ok, Kieu.BAM, "Bấm “" + (ok == null ? "OK" : ok.getText()) + "”", "");
            pane.removeAll();
            r.inputText = giaTri;
            return JOptionPane.OK_OPTION;
        };
    }

    int soKhung() {
        return n;
    }

    static void xoaHet(Iterator<?> it) {
        while (it.hasNext()) {
            it.next();
            it.remove();
        }
    }
}
