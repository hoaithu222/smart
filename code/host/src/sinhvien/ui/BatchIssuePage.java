package sinhvien.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import sinhvien.host.CardIssuer;
import sinhvien.host.PinPolicy;
import sinhvien.host.CardRepository;
import sinhvien.host.Exports;
import sinhvien.host.IssueQueue;

/**
 * Cấp thẻ hàng loạt (chỉ quản trị): chọn tất cả hoặc một vài sinh viên, rồi cấp lần lượt theo hàng đợi
 * chờ thẻ trắng → cấp → rút thẻ → người kế. Trạng thái hàng đợi ở IssueQueue, lệnh xuống thẻ ở CardIssuer.
 */
public class BatchIssuePage extends Page {

    private static final String PICK = "pick";
    private static final String QUEUE = "queue";

    /** Kết quả một lần bấm "Cấp thẻ", tạo ở luồng nền. */
    private static final class Outcome {
        enum Kind { DONE, NOT_BLANK, ADMIN_PIN, NOT_STARTED, REJECTED, NEEDS_REISSUE, FAILED }

        Kind kind;
        String message = "";
        boolean cardTouched;
        String pin, puk, handoverError, cardNo;
        boolean mustChange;
    }

    /** Hồ sơ đã kiểm trước khi lập hàng đợi. */
    static final class Plan {
        final List<CardRepository.StudentRow> rows = new ArrayList<CardRepository.StudentRow>();
        final Map<String, String> invalid = new LinkedHashMap<String, String>();
    }

    private final List<CardRepository.StudentRow> all = new ArrayList<CardRepository.StudentRow>();
    private final List<CardRepository.StudentRow> shown = new ArrayList<CardRepository.StudentRow>();
    private final Set<String> checked = new LinkedHashSet<String>();
    private boolean filling;

    private IssueQueue queue;
    private Exports.HandoverFile handover;   // null: hiện PIN/PUK trên màn hình
    private String adminPin;                 // chỉ giữ trong bộ nhớ suốt một đợt
    private String[] lastSecret;             // {mã SV, họ tên, PIN, PUK, số thẻ, "1" nếu bắt đổi PIN} của thẻ vừa cấp, xóa khi rút thẻ
    private String lastFileError;            // khác null: mã của thẻ vừa cấp CHƯA vào được phiếu bàn giao

    private final JTextField search = Ui.field("Tìm theo mã SV, họ tên, lớp…", 18);
    private final JComboBox<String> filter = new JComboBox<String>(
            new String[] {"Tất cả sinh viên", "Chưa có thẻ", "Đang có thẻ"});
    private final DefaultTableModel pickModel = new DefaultTableModel(
            new Object[] {"Chọn", "Mã SV", "Họ tên", "Lớp", "Thẻ hiện tại"}, 0) {
        public boolean isCellEditable(int r, int c) {
            return c == 0;
        }

        public Class<?> getColumnClass(int c) {
            return c == 0 ? Boolean.class : Object.class;
        }
    };
    private final DefaultTableModel queueModel = new DefaultTableModel(
            new Object[] {"#", "Mã SV", "Họ tên", "Kết quả", "Ghi chú"}, 0) {
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTable pickTable = Ui.table(pickModel);
    private final JTable queueTable = Ui.table(queueModel);
    private final CardLayout tables = new CardLayout();
    private final JPanel tablePanel = Ui.transparent(tables);
    private final JPanel filterRow = Ui.transparent(new BorderLayout(8, 0));
    private final JPanel pickButtons = Ui.transparent(new GridLayout(0, 3, 8, 8));
    private final JButton exportResults = Ui.button("Xuất kết quả đợt cấp (CSV)", Ui.Kind.DEFAULT,
            Icons.of(Icons.Kind.CHART, 16));

    private final JLabel headline = Ui.bold(" ", 18);
    private final JLabel sub = Ui.muted(" ");
    private final JProgressBar progress = new JProgressBar();
    private final JLabel summary = Ui.muted(" ");
    private final JTextArea guide = Ui.paragraph("");
    private final JButton primary = Ui.button("Bắt đầu", Ui.Kind.PRIMARY, Icons.of(Icons.Kind.CARD, 18, Color.WHITE));
    private final JButton everyone = Ui.button("Cấp cho tất cả sinh viên", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.USERS, 16));
    private final JButton skip = Ui.button("Bỏ qua người này", Ui.Kind.DEFAULT);
    private final JButton pause = Ui.button("Tạm dừng", Ui.Kind.DEFAULT);
    private final JButton retry = Ui.button("Làm lại mục lỗi / bỏ qua", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.REFRESH, 16));
    private final JButton secret = Ui.button("Xem lại PIN/PUK vừa cấp", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.KEY, 16));
    private final JButton cancel = Ui.button("Hủy hàng đợi", Ui.Kind.GHOST);

    public BatchIssuePage(Ctx ctx) {
        super(ctx);
        // ---- trái: danh sách ----
        filterRow.add(search, BorderLayout.CENTER);
        filterRow.add(filter, BorderLayout.EAST);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        filter.addActionListener(e -> applyFilter());

        Ui.widths(pickTable, 50, 90, 180, 70, 110);
        pickTable.getColumnModel().getColumn(0).setMaxWidth(60);
        pickModel.addTableModelListener(e -> {
            if (filling || e.getColumn() != 0 || e.getFirstRow() < 0) {
                return;
            }
            String id = String.valueOf(pickModel.getValueAt(e.getFirstRow(), 1));
            if (Boolean.TRUE.equals(pickModel.getValueAt(e.getFirstRow(), 0))) {
                checked.add(id);
            } else {
                checked.remove(id);
            }
            render();
        });
        Ui.widths(queueTable, 36, 90, 160, 80, 260);
        queueTable.getColumnModel().getColumn(0).setMaxWidth(44);
        queueTable.setAutoCreateRowSorter(false);
        queueTable.setRowSorter(null);
        queueTable.getColumnModel().getColumn(1).setMinWidth(92);
        queueTable.getColumnModel().getColumn(3).setMinWidth(84);
        pickTable.getColumnModel().getColumn(1).setMinWidth(92);
        queueTable.getColumnModel().getColumn(3).setCellRenderer(new ResultRenderer());
        // ghi chú dài: rê chuột để đọc đủ
        queueTable.getColumnModel().getColumn(4).setCellRenderer(new Ui.PaddedRenderer(JLabel.LEFT) {
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, f, r, c);
                String s = String.valueOf(v);
                l.setToolTipText(s.isEmpty() ? null : s);
                return l;
            }
        });
        tablePanel.add(Ui.scroll(pickTable), PICK);
        tablePanel.add(Ui.scroll(queueTable), QUEUE);

        JButton add = Ui.button("Thêm sinh viên…", Ui.Kind.SUCCESS, Icons.of(Icons.Kind.PLUS, 16, Color.WHITE));
        add.addActionListener(e -> addStudent());
        JButton selectAll = Ui.button("Chọn tất cả", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.CHECK, 16));
        selectAll.addActionListener(e -> selectShown(false));
        JButton selectNew = Ui.button("Chọn chưa có thẻ", Ui.Kind.DEFAULT);
        selectNew.addActionListener(e -> selectShown(true));
        JButton none = Ui.button("Bỏ chọn", Ui.Kind.GHOST);
        none.addActionListener(e -> {
            checked.clear();
            applyFilter();
        });
        JButton exportList = Ui.button("Xuất danh sách (CSV)", Ui.Kind.DEFAULT, Icons.of(Icons.Kind.CHART, 16));
        exportList.addActionListener(e -> ExportUi.exportStudents(this, this.ctx, checked));
        for (JButton b : new JButton[] {add, selectAll, selectNew, none, exportList}) {
            pickButtons.add(b);
        }
        exportResults.addActionListener(e -> exportResults());

        JPanel south = Ui.transparent(new BorderLayout());
        south.add(pickButtons, BorderLayout.NORTH);
        south.add(Ui.row(0, exportResults), BorderLayout.SOUTH);
        JPanel listBody = Ui.transparent(new BorderLayout(0, 12));
        listBody.add(filterRow, BorderLayout.NORTH);
        listBody.add(tablePanel, BorderLayout.CENTER);
        listBody.add(south, BorderLayout.SOUTH);
        Ui.RoundPanel list = Ui.card("Sinh viên cần cấp thẻ", "Tích chọn một vài người, hoặc chọn tất cả", listBody);

        // ---- phải: hàng đợi ----
        JPanel head = Ui.vstack(6, headline, sub, progress, summary);
        guide.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));

        primary.setPreferredSize(new Dimension(10, 44));
        primary.addActionListener(e -> onPrimary());
        everyone.addActionListener(e -> selectEveryoneAndStart());
        skip.addActionListener(e -> {
            queue.skip();
            afterControl();
        });
        pause.addActionListener(e -> {
            queue.pause();
            render();
        });
        retry.addActionListener(e -> {
            queue.retryUnfinished();
            render();
        });
        secret.addActionListener(e -> showSecret());
        cancel.addActionListener(e -> cancelQueue());
        JPanel buttons = Ui.vstack(8, primary, everyone, skip, pause, retry, secret, cancel);

        // hướng dẫn nằm trong khung cuộn: cửa sổ thấp thì cuộn chứ không mất chữ
        JScrollPane guideScroll = new JScrollPane(guide);
        guideScroll.setBorder(BorderFactory.createEmptyBorder());
        guideScroll.setOpaque(false);
        guideScroll.getViewport().setOpaque(false);
        guideScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        guideScroll.setPreferredSize(new Dimension(10, 10));
        JPanel control = Ui.transparent(new BorderLayout(0, 10));
        control.add(head, BorderLayout.NORTH);
        control.add(guideScroll, BorderLayout.CENTER);
        control.add(buttons, BorderLayout.SOUTH);
        Ui.RoundPanel right = Ui.card("Hàng đợi cấp thẻ", "Mỗi lần một thẻ trắng cho một sinh viên", control);

        JPanel body = Ui.transparent(new BorderLayout(16, 0));
        body.add(list, BorderLayout.CENTER);
        body.add(Ui.fixedWidth(right, 360), BorderLayout.EAST);
        body.setPreferredSize(new Dimension(10, 590));
        add(body, BorderLayout.CENTER);
        render();
    }

    public String title() {
        return "Cấp thẻ hàng loạt";
    }

    public String subtitle() {
        return "Cấp thẻ cho tất cả hoặc một vài sinh viên, thêm sinh viên, xuất file thông tin";
    }

    public Icons.Kind icon() {
        return Icons.Kind.CHIP;
    }

    public void onShow() {
        if (queue == null) {
            reload();
        } else {
            render();
        }
    }

    // ------------------------------------------------------------ chọn sinh viên

    private void reload() {
        Task.run(this, "Đang tải danh sách…", () -> ctx.repo.listStudents(""), list -> {
            all.clear();
            all.addAll(list);
            Set<String> known = new LinkedHashSet<String>();
            for (CardRepository.StudentRow r : all) {
                known.add(r.maSv);
            }
            checked.retainAll(known);
            applyFilter();
        });
    }

    private void applyFilter() {
        String k = search.getText().trim().toLowerCase(Locale.ROOT);
        int mode = filter.getSelectedIndex();
        shown.clear();
        filling = true;
        pickModel.setRowCount(0);
        for (CardRepository.StudentRow r : all) {
            boolean has = CardIssuer.hasCard(r.trangThaiThe);
            if ((mode == 1 && has) || (mode == 2 && !has)) {
                continue;
            }
            if (!k.isEmpty() && !(r.maSv + " " + r.hoTen + " " + r.lop).toLowerCase(Locale.ROOT).contains(k)) {
                continue;
            }
            shown.add(r);
            pickModel.addRow(new Object[] {checked.contains(r.maSv), r.maSv, r.hoTen, r.lop,
                Exports.cardLabel(r.trangThaiThe)});
        }
        filling = false;
        render();
    }

    private void selectShown(boolean onlyWithoutCard) {
        if (onlyWithoutCard) {
            checked.clear();
        }
        for (CardRepository.StudentRow r : shown) {
            if (!onlyWithoutCard || !CardIssuer.hasCard(r.trangThaiThe)) {
                checked.add(r.maSv);
            }
        }
        applyFilter();
    }

    private void addStudent() {
        String id = StudentForm.ask(this, ctx);
        if (id != null) {
            checked.add(id);
            search.setText("");
            filter.setSelectedIndex(0);
            reload();
        }
    }

    /** Màn "Sinh viên & thẻ" chuyển sang đây với danh sách đã chọn. Trả false nếu đang có đợt chưa xong. */
    boolean preselect(Collection<String> ids) {
        if (queue != null && !queue.isOver()) {
            return false;
        }
        reset();
        checked.addAll(ids);
        search.setText("");
        filter.setSelectedIndex(0);
        return true;
    }

    private void selectEveryoneAndStart() {
        search.setText("");
        filter.setSelectedIndex(0);
        selectShown(false);
        start();
    }

    // ------------------------------------------------------------ bắt đầu đợt

    private void start() {
        if (!ctx.isAdmin()) {
            Dialogs.error(this, "Chỉ quản trị viên được cấp thẻ");
            return;
        }
        final List<String> ids = checkedInOrder();
        if (ids.isEmpty()) {
            Dialogs.error(this, "Chưa chọn sinh viên nào");
            return;
        }
        Task.run(this, "Đang kiểm tra hồ sơ…", () -> plan(ids), this::askAndStart);
    }

    private List<String> checkedInOrder() {
        List<String> ids = new ArrayList<String>();
        for (CardRepository.StudentRow r : all) {
            if (checked.contains(r.maSv)) {
                ids.add(r.maSv);
            }
        }
        return ids;
    }

    /** Đọc lại trạng thái thẻ mới nhất và kiểm hồ sơ từng người trước khi tốn thẻ trắng. */
    Plan plan(Collection<String> ids) throws SQLException {
        Plan p = new Plan();
        for (CardRepository.StudentRow r : ctx.repo.listStudents("")) {
            if (!ids.contains(r.maSv)) {
                continue;
            }
            p.rows.add(r);
            CardIssuer.Profile profile = CardIssuer.load(ctx.repo, r.maSv);
            String why = profile == null ? "Không còn hồ sơ trong CSDL" : CardIssuer.validate(profile);
            if (why != null) {
                p.invalid.put(r.maSv, why);
            }
        }
        return p;
    }

    private void askAndStart(Plan p) {
        List<String> holding = new ArrayList<String>();
        for (CardRepository.StudentRow r : p.rows) {
            if (CardIssuer.hasCard(r.trangThaiThe)) {
                holding.add(r.maSv + " – " + r.hoTen + " (" + Exports.cardLabel(r.trangThaiThe).toLowerCase(Locale.ROOT) + ")");
            }
        }
        boolean reissue = false;
        if (!holding.isEmpty()) {
            StringBuilder msg = new StringBuilder(holding.size() + " sinh viên đang có thẻ:\n");
            for (int i = 0; i < Math.min(8, holding.size()); i++) {
                msg.append("• ").append(holding.get(i)).append('\n');
            }
            if (holding.size() > 8) {
                msg.append("… và ").append(holding.size() - 8).append(" người nữa\n");
            }
            msg.append("\nCấp lại thì thẻ cũ của họ bị THU HỒI và không dùng được nữa.");
            int c = Dialogs.choose(this, "Sinh viên đang có thẻ", msg.toString(),
                    "Bỏ qua những người này", "Cấp lại (thu hồi thẻ cũ)", "Hủy");
            if (c != 0 && c != 1) {
                return;
            }
            reissue = c == 1;
        }
        if (!reissue && holding.size() == p.rows.size()) {
            Dialogs.error(this, "Không còn ai để cấp: mọi người đã chọn đều đang có thẻ.");
            return;
        }
        Boolean useFile = askHandover();
        if (useFile == null) {
            return;
        }
        ExportUi.Target target = null;
        if (useFile) {
            target = ExportUi.chooseTarget(this, "Lưu phiếu bàn giao PIN/PUK",
                    Exports.fileName("phieu-ban-giao-PIN-PUK"));
            if (target == null) {
                return;
            }
        }
        String admin = askAdminPin();
        if (admin == null) {
            return;
        }
        try {
            Validators.secret(admin, "PIN quản trị thẻ");
            startQueue(p, reissue,
                    target == null ? null : Exports.HandoverFile.create(target.file, target.delimiter), admin);
        } catch (Task.UserError e) {
            Dialogs.error(this, e.getMessage());
        } catch (IOException e) {
            Dialogs.error(this, ExportUi.saveError(target.file, e));
        }
    }

    /** null = hủy, false = hiện trên màn hình, true = ghi ra file. */
    private Boolean askHandover() {
        JRadioButton onScreen = new JRadioButton("Hiện PIN/PUK trên màn hình sau mỗi thẻ (không tạo file)", true);
        JRadioButton toFile = new JRadioButton("Ghi phiếu bàn giao PIN/PUK ra file CSV (tự chọn nơi lưu)");
        ButtonGroup g = new ButtonGroup();
        g.add(onScreen);
        g.add(toFile);
        JCheckBox understood = new JCheckBox("Tôi hiểu file chứa PIN/PUK dạng rõ: giao tận tay sinh viên rồi xóa file");
        understood.setEnabled(false);
        toFile.addItemListener(e -> understood.setEnabled(toFile.isSelected()));
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        PinPolicy.Mode pm = ctx.cfg.pinInitialMode();
        p.add(new JLabel(pm == PinPolicy.Mode.DEFAULT
                ? "Mọi thẻ cùng PIN mặc định " + ctx.cfg.defaultPin() + " (thẻ bắt đổi lần đầu), mỗi thẻ một PUK ngẫu nhiên. Giao cho sinh viên bằng cách nào?"
                : "Mỗi thẻ có PIN và PUK ngẫu nhiên riêng (thẻ bắt đổi PIN lần đầu). Giao cho sinh viên bằng cách nào?"));
        p.add(onScreen);
        p.add(toFile);
        p.add(understood);
        String[] options = {"Tiếp tục", "Hủy"};
        while (true) {
            if (JOptionPane.showOptionDialog(this, p, "Giao PIN/PUK", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE, null, options, options[0]) != 0) {
                return null;
            }
            if (!toFile.isSelected() || understood.isSelected()) {
                return toFile.isSelected();
            }
            Dialogs.error(this, "Tích ô xác nhận nếu muốn ghi PIN/PUK ra file");
        }
    }

    void startQueue(Plan p, boolean reissue, Exports.HandoverFile file, String admin) {
        List<IssueQueue.Item> items = new ArrayList<IssueQueue.Item>();
        for (CardRepository.StudentRow r : p.rows) {
            String existing = "CHƯA CẤP".equals(r.trangThaiThe) ? null : r.trangThaiThe;
            IssueQueue.Item i = new IssueQueue.Item(r.maSv, r.hoTen, r.lop, existing);
            i.reissueApproved = reissue && CardIssuer.hasCard(existing);
            items.add(i);
        }
        queue = new IssueQueue(items);
        for (Map.Entry<String, String> e : p.invalid.entrySet()) {
            queue.markInvalid(e.getKey(), e.getValue());
        }
        handover = file;
        adminPin = queue.isOver() ? null : admin;
        forgetSecret();
        render();
    }

    // ------------------------------------------------------------ cấp từng thẻ

    private void onPrimary() {
        if (queue == null) {
            start();
        } else if (queue.isOver()) {
            reset();
            reload();
        } else if (queue.isPaused()) {
            queue.resume();
            render();
        } else if (queue.phase() == IssueQueue.Phase.WAIT_BLANK) {
            issueCurrent();
        } else if (queue.phase() == IssueQueue.Phase.WAIT_REMOVE) {
            removeCard();
        }
    }

    void issueCurrent() {
        if (queue == null || queue.phase() != IssueQueue.Phase.WAIT_BLANK || queue.isPaused() || !ctx.isAdmin()) {
            return;
        }
        if (adminPin == null) {
            adminPin = askAdminPin();
            if (adminPin == null) {
                return;
            }
        }
        final IssueQueue q = queue;
        final IssueQueue.Item item = q.begin();
        final String admin = adminPin;
        final Exports.HandoverFile file = handover;
        render();
        Task.run(this, "Đang cấp thẻ cho " + item.maSv + " – đừng rút thẻ…", () -> work(item, admin, file),
                o -> apply(q, item, o));
    }

    /** Chạy ngoài luồng giao diện. Không ném lỗi: mọi kết quả trả về dạng Outcome để hàng đợi xử lý. */
    private Outcome work(IssueQueue.Item item, String admin, Exports.HandoverFile file) {
        Outcome o = new Outcome();
        CardSession s = ctx.session;
        try {
            CardIssuer.Profile profile = CardIssuer.load(ctx.repo, item.maSv);
            String why = profile == null ? "Không còn hồ sơ trong CSDL" : CardIssuer.validate(profile);
            if (why != null) {
                o.kind = Outcome.Kind.REJECTED;
                o.message = why;
                return o;
            }
            try {
                s.disconnect();   // thẻ vừa thay (Run lại JCIDE) cần kết nối mới
                s.connect();
            } catch (Exception e) {
                s.disconnect();
                o.kind = Outcome.Kind.NOT_STARTED;
                o.message = "Chưa kết nối được thẻ. " + Task.message(e);
                return o;
            }
            // cấp hàng loạt không có sinh viên đứng cạnh nên không có chế độ "tự đặt tại quầy": OWN được xử như RANDOM
            PinPolicy.Mode mode = ctx.cfg.pinInitialMode() == PinPolicy.Mode.OWN ? PinPolicy.Mode.RANDOM : ctx.cfg.pinInitialMode();
            String pin = PinPolicy.initialPin(mode, ctx.cfg.defaultPin(), ctx.cfg.pinLength());
            String puk = CardIssuer.randomCode(ctx.cfg.pukLength());
            CardIssuer.Result res = CardIssuer.issue(s.client, ctx.repo, profile, pin, puk, admin, item.reissueApproved,
                    CardIssuer.Options.full(ctx.cfg.cardUnit(), ctx.repo.schoolKey(), mode,
                            ctx.user == null ? null : ctx.user.username));
            o.kind = Outcome.Kind.DONE;
            o.pin = pin;
            o.puk = puk;
            o.cardNo = res.cardNo;
            o.mustChange = res.pinMustChange;
            if (file != null) {
                try {
                    file.add(item.maSv, item.hoTen, item.lop, pin, puk, res.cardNo, res.pinMustChange);
                } catch (IOException e) {
                    o.handoverError = e.getMessage();
                    o.message = "Chưa ghi được vào phiếu bàn giao";
                }
            }
            try {
                s.disconnect();   // đóng phiên quản trị + PIN trên thẻ, đồng thời xác thực lại
                s.connect();
                if (!s.isGenuine()) {
                    o.message = "Đã cấp nhưng xác thực lại chưa đạt – kiểm tra ở màn Bảo mật thẻ";
                }
            } catch (Exception e) {
                o.message = "Đã cấp; không đọc lại được thẻ";
            }
        } catch (CardIssuer.IssueException e) {
            o.message = e.getMessage();
            o.cardTouched = e.cardTouched;
            if (e.problem == CardIssuer.Problem.NOT_BLANK) {
                o.kind = Outcome.Kind.NOT_BLANK;
            } else if (e.problem == CardIssuer.Problem.ADMIN_PIN) {
                o.kind = Outcome.Kind.ADMIN_PIN;
            } else if (e.problem == CardIssuer.Problem.NEEDS_REISSUE) {
                o.kind = Outcome.Kind.NEEDS_REISSUE;
            } else {
                o.kind = Outcome.Kind.FAILED;
            }
            s.refreshQuietly();
        } catch (Exception e) {
            o.kind = Outcome.Kind.NOT_STARTED;
            o.message = Task.message(e);
        }
        return o;
    }

    private void apply(IssueQueue q, IssueQueue.Item item, Outcome o) {
        switch (o.kind) {
        case DONE:
            q.succeeded(o.message);
            lastSecret = new String[] {item.maSv, item.hoTen, o.pin, o.puk, o.cardNo == null ? "" : o.cardNo,
                o.mustChange ? "1" : "0"};
            lastFileError = o.handoverError;
            break;
        case ADMIN_PIN:
            adminPin = null;   // không tự thử lại: thẻ chỉ cho sai 5 lần
            q.notStarted(o.message);
            break;
        case NOT_BLANK:
        case NOT_STARTED:
            q.notStarted(o.message);
            break;
        case REJECTED:
            q.rejected(o.message);
            break;
        case NEEDS_REISSUE:
            q.skippedNoConsent();
            break;
        default:
            q.failed(o.message, o.cardTouched);
        }
        if (q.isOver()) {
            adminPin = null;
        }
        render();
        if (Task.sync) {
            return;
        }
        if (o.kind == Outcome.Kind.DONE && secretMustBeShown()) {
            showSecret();
        } else if (o.kind == Outcome.Kind.ADMIN_PIN) {
            Dialogs.error(this, o.message + "\nBấm cấp thẻ lần nữa để nhập lại. Thẻ khóa PIN quản trị sau 5 lần sai.");
        } else if (o.kind == Outcome.Kind.NOT_BLANK && ctx.session.isSimulator() && queue == q && !q.isOver()
                && Dialogs.confirm(this, "Thẻ giả lập không trắng", o.message
                        + ".\nThay bằng thẻ trắng mới? Thẻ giả lập đang cắm sẽ mất.")) {
            ctx.session.newBlankSimCard();
            issueCurrent();
        }
    }

    void removeCard() {
        if (queue == null || queue.phase() != IssueQueue.Phase.WAIT_REMOVE) {
            return;
        }
        if (ctx.session.isSimulator()) {
            ctx.session.newBlankSimCard();   // giả lập: tự có thẻ trắng cho người kế
        } else {
            ctx.session.disconnect();
        }
        forgetSecret();
        queue.cardRemoved();
        render();
    }

    private void afterControl() {
        if (queue.isOver()) {
            adminPin = null;
        }
        render();
    }

    private void cancelQueue() {
        if (queue != null && Dialogs.confirm(this, "Hủy hàng đợi",
                "Hủy phần còn lại? Những thẻ đã cấp vẫn giữ nguyên.")) {
            queue.cancel();
            afterControl();
        }
    }

    private void reset() {
        queue = null;
        handover = null;
        adminPin = null;
        forgetSecret();
        checked.clear();
        render();
    }

    private void forgetSecret() {
        lastSecret = null;
        lastFileError = null;
    }

    /** Không dùng phiếu bàn giao, hoặc ghi phiếu bị lỗi: màn hình là nơi duy nhất còn có PIN/PUK. */
    private boolean secretMustBeShown() {
        return lastSecret != null && (handover == null || lastFileError != null);
    }

    private void showSecret() {
        if (lastSecret == null) {
            return;
        }
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 6));
        p.add(new JLabel("Giao cho: " + lastSecret[1] + " (" + lastSecret[0] + ")"));
        JLabel pin = new JLabel("PIN   " + lastSecret[2]);
        JLabel puk = new JLabel("PUK  " + lastSecret[3]);
        Font big = new Font(Font.MONOSPACED, Font.BOLD, 26);
        pin.setFont(big);
        puk.setFont(big);
        p.add(pin);
        p.add(puk);
        if (lastSecret.length > 4 && !lastSecret[4].isEmpty()) {
            p.add(new JLabel("Số thẻ  " + lastSecret[4]));
        }
        p.add(new JLabel(lastSecret.length > 5 && "1".equals(lastSecret[5])
                ? "Thẻ BẮT ĐỔI PIN ở lần dùng đầu (màn Mã PIN). Mã không lưu trong CSDL hay nhật ký."
                : "Mã không lưu trong CSDL hay nhật ký. Dặn sinh viên đổi PIN ở màn Mã PIN."));
        if (lastFileError != null) {
            JLabel w = new JLabel("CHƯA ghi được vào file bàn giao, hãy chép lại mã này: " + lastFileError);
            w.setForeground(Theme.DANGER);
            p.add(w);
        }
        String[] options = {"Đã ghi nhận"};
        JOptionPane.showOptionDialog(this, p, "PIN/PUK của thẻ vừa cấp", JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
    }

    private void exportResults() {
        if (queue == null) {
            return;
        }
        ExportUi.Target t = ExportUi.chooseTarget(this, "Lưu kết quả đợt cấp thẻ", Exports.fileName("ket-qua-cap-the"));
        if (t == null) {
            return;
        }
        try {
            sinhvien.host.CsvFile.write(t.file, t.delimiter, Exports.batchResults(queue));
            Dialogs.info(this, "Đã xuất file", t.file.getAbsolutePath() + "\n(File này không chứa PIN/PUK.)");
        } catch (IOException e) {
            Dialogs.error(this, ExportUi.saveError(t.file, e));
        }
    }

    // ------------------------------------------------------------ vẽ lại theo trạng thái

    private void render() {
        boolean picking = queue == null;
        tables.show(tablePanel, picking ? PICK : QUEUE);
        filterRow.setVisible(picking);
        pickButtons.setVisible(picking);
        exportResults.setVisible(!picking);
        progress.setVisible(!picking);
        summary.setVisible(!picking);
        for (JButton b : new JButton[] {everyone, skip, pause, retry, secret, cancel}) {
            b.setVisible(false);
        }
        primary.setEnabled(true);
        if (picking) {
            int n = checked.size();
            headline.setText("Chưa bắt đầu");
            sub.setText("Đã chọn " + n + " / " + all.size() + " sinh viên");
            guide.setText("1. Tích chọn sinh viên (thêm mới nếu chưa có trong danh sách).\n"
                    + "2. Bấm Bắt đầu: chọn cách giao PIN/PUK, nhập PIN quản trị thẻ một lần.\n"
                    + "3. Lần lượt đưa thẻ trắng cho từng người.\n\n" + blankCardHint());
            primary.setText("Bắt đầu cấp (" + n + " sinh viên)");
            primary.setEnabled(n > 0);
            everyone.setVisible(true);
            everyone.setEnabled(!all.isEmpty());
        } else {
            renderQueue();
        }
        guide.setCaretPosition(0);
        revalidate();
        repaint();
    }

    private String blankCardHint() {
        return ctx.session.isSimulator()
                ? "Chế độ giả lập: phần mềm tự lấy thẻ trắng mới giữa hai sinh viên."
                : "Thẻ ảo JCIDE: mỗi thẻ trắng = bấm Stop rồi Run lại applet (đã bật Enable PCSC Interface), "
                + "chờ dòng \"You can send apdu with PC/SC interface now\".";
    }

    private void renderQueue() {
        List<IssueQueue.Item> items = queue.items();
        queueModel.setRowCount(0);
        for (int k = 0; k < items.size(); k++) {
            IssueQueue.Item i = items.get(k);
            queueModel.addRow(new Object[] {(k + 1), i.maSv, i.hoTen, i.state().label, i.note()});
        }
        int done = queue.count(IssueQueue.ItemState.DONE);
        int failed = queue.count(IssueQueue.ItemState.FAILED);
        int skipped = queue.count(IssueQueue.ItemState.SKIPPED);
        int waiting = queue.count(IssueQueue.ItemState.PENDING) + queue.count(IssueQueue.ItemState.ISSUING);
        progress.setMaximum(items.size());
        progress.setValue(items.size() - queue.count(IssueQueue.ItemState.PENDING)
                - queue.count(IssueQueue.ItemState.ISSUING));
        summary.setText("Đã cấp " + done + "/" + items.size() + " · lỗi " + failed + " · bỏ qua " + skipped
                + " · còn " + waiting);

        IssueQueue.Item item = queue.current();
        if (item != null) {
            int row = queue.currentIndex();
            queueTable.setRowSelectionInterval(row, row);
            queueTable.scrollRectToVisible(queueTable.getCellRect(row, 0, true));
            headline.setText(item.hoTen);
            sub.setText(item.maSv + (item.lop == null ? "" : " · " + item.lop) + " · người thứ " + (row + 1) + "/"
                    + items.size() + (item.reissueApproved ? " · CẤP LẠI" : ""));
        }
        secret.setVisible(secretMustBeShown());
        String file = handover == null ? "" : "\n\nPhiếu bàn giao PIN/PUK: " + handover.file.getName()
                + "\ntrong thư mục " + handover.file.getAbsoluteFile().getParent();

        if (queue.isOver()) {
            headline.setText(queue.phase() == IssueQueue.Phase.CANCELLED ? "Đã hủy hàng đợi" : "Đã xong đợt cấp thẻ");
            sub.setText(done + " thẻ đã cấp");
            guide.setText((ctx.session.isSimulator() || done == 0 ? "" : "Rút thẻ cuối cùng và giao cho sinh viên.\n")
                    + "Xuất kết quả nếu cần lưu lại." + file);
            primary.setText("Đợt mới");
            retry.setVisible(queue.canRetry());
            return;
        }
        cancel.setVisible(true);
        if (queue.phase() == IssueQueue.Phase.ISSUING) {
            guide.setText("Đang khởi tạo thẻ, sinh khóa RSA và ghi dữ liệu mã hóa.\nKHÔNG rút thẻ / Stop JCIDE lúc này.");
            primary.setText("Đang cấp…");
            primary.setEnabled(false);
            cancel.setVisible(false);
        } else if (queue.phase() == IssueQueue.Phase.WAIT_REMOVE) {
            if (item.state() == IssueQueue.ItemState.DONE) {
                guide.setText("ĐÃ CẤP XONG. Rút thẻ và giao cho " + item.hoTen + " (" + item.maSv + ")"
                        + (ctx.session.isSimulator() ? "." : " – thẻ ảo JCIDE: bấm Stop.")
                        + "\nSau đó bấm nút dưới để chuyển sang người kế." + (item.note().isEmpty() ? "" : "\n\nLƯU Ý: " + item.note())
                        + file);
            } else {
                guide.setText("LỖI: " + item.note() + "\n\nThẻ đang cắm đã bị ghi dở: KHÔNG dùng thẻ này. Rút ra "
                        + "(JCIDE: Stop rồi Run lại), bấm nút dưới rồi thử lại cho " + item.maSv + ".");
            }
            primary.setText("Đã rút thẻ – tiếp tục");
            pause.setVisible(!queue.isPaused());
        } else {
            String problem = item.note().isEmpty() ? "" : "LƯU Ý: " + item.note() + "\n\n";
            guide.setText(problem + "Đưa một thẻ TRẮNG vào đầu đọc cho sinh viên này rồi bấm nút dưới. "
                    + "Thẻ đã phát hành sẽ bị từ chối, không ghi đè.\n\n" + blankCardHint() + file);
            primary.setText((item.state() == IssueQueue.ItemState.FAILED ? "Thử lại cho " : "Cấp thẻ cho ") + item.maSv);
            skip.setVisible(true);
            pause.setVisible(true);
            retry.setVisible(queue.canRetry());
        }
        if (queue.isPaused() && queue.phase() != IssueQueue.Phase.ISSUING) {
            guide.setText("ĐANG TẠM DỪNG. Bấm Tiếp tục để làm tiếp." + file);
            primary.setText("Tiếp tục");
            skip.setVisible(false);
            pause.setVisible(false);
        }
    }

    /** Tô màu cột kết quả. */
    private static class ResultRenderer extends DefaultTableCellRenderer {
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, false, row, col);
            l.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            if (!sel) {
                String s = String.valueOf(v);
                l.setForeground(IssueQueue.ItemState.DONE.label.equals(s) ? Theme.SUCCESS
                        : IssueQueue.ItemState.FAILED.label.equals(s) ? Theme.DANGER
                        : IssueQueue.ItemState.SKIPPED.label.equals(s) ? Theme.WARNING : Theme.muted());
            }
            l.setFont(l.getFont().deriveFont(Font.BOLD));
            return l;
        }
    }

    // ------------------------------------------------------------ kiểm thử tự động

    IssueQueue queue() {
        return queue;
    }

    String[] lastSecret() {
        return lastSecret == null ? null : lastSecret.clone();
    }

    void startForTest(Collection<String> ids, boolean reissue, Exports.HandoverFile file, String admin) throws Exception {
        reset();
        startQueue(plan(ids), reissue, file, admin);
    }

    void setAdminPinForTest(String admin) {
        adminPin = admin;
    }

    void pauseForTest(boolean on) {
        if (on) {
            queue.pause();
        } else {
            queue.resume();
        }
        render();
    }
}
