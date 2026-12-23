import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import javax.tools.ToolProvider;

import thuchanh.CauHinh;

/**
 * Bien dich va kiem bai dieu kien (goi tu kiem-tra.cmd, chay.cmd).
 *   kiemtra     the gia lap: 5 kich ban APDU + host; sau do chuyen CAP Java Card 2.2.2 va Verifier
 *   chay [...]  shell APDU / chay kich ban / --pcsc (dung lai cong cu cua thu muc thuc-hanh)
 */
public class XayDung {

    private static final Path GOC = Paths.get("").toAbsolutePath();
    private static final Path BUILD = GOC.resolve("build");
    private static final Path TH = GOC.resolve("../thuc-hanh").normalize();
    private static final Path JCARDSIM = GOC.resolve("../code/host/lib/jcardsim-2.2.2.jar").normalize();
    private static final Path JAR = BUILD.resolve("lib/jcardsim-khong-ky.jar");
    private static final Path LOP = BUILD.resolve("lop");
    private static final String SEP = File.pathSeparator;

    public static void main(String[] args) throws Exception {
        String viec = args.length > 0 ? args[0] : "kiemtra";
        bienDichGiaLap();
        if (viec.equals("chay")) {
            System.exit(java("thuchanh.ThucHanh", Arrays.asList(args).subList(1, args.length)));
        }
        List<String> kb = new ArrayList<String>();
        for (Path p : lietKe(baiNop().resolve("apdu"), "*.apdu")) {
            kb.add(p.toString());
        }
        kb.add(GOC.resolve("cong-cu/kiem-them.apdu").toString());
        boolean okApdu = !kb.isEmpty() && java("thuchanh.ThucHanh", kb) == 0;
        System.out.println();
        boolean okHost = java("KiemHost", Collections.<String>emptyList()) == 0;
        System.out.println();
        Path kit = Paths.get(System.getenv("JC222_HOME") != null ? System.getenv("JC222_HOME") : "C:/JavaCardKit/JCDK");
        String cap = "BO QUA (khong thay " + kit + "/lib/converter.jar, Build trong JCIDE)";
        boolean okCap = true;
        if (Files.isRegularFile(kit.resolve("lib/converter.jar"))) {
            okCap = chuyenCap(kit);
            cap = okCap ? "DAT" : "LOI";
        }
        System.out.println();
        System.out.println("================ KET QUA CHUNG");
        System.out.println("Kich ban APDU         : " + (okApdu ? "DAT" : "LOI"));
        System.out.println("Host + kiem them      : " + (okHost ? "DAT" : "LOI"));
        System.out.println("CAP 2.2.2 + Verifier  : " + cap);
        System.exit(okApdu && okHost && okCap ? 0 : 1);
    }

    /** Thu muc nop bai: thu muc con duy nhat co ca code va apdu. */
    private static Path baiNop() throws IOException {
        for (Path p : lietKe(GOC, "L0*")) {
            if (Files.isDirectory(p.resolve("code")) && Files.isDirectory(p.resolve("apdu"))) {
                return p;
            }
        }
        throw new IOException("Khong thay thu muc nop bai trong " + GOC);
    }

    private static void bienDichGiaLap() throws IOException {
        if (!Files.isRegularFile(JCARDSIM)) {
            throw new IOException("Khong thay " + JCARDSIM + " (chay ..\\code\\host\\tai-thu-vien.cmd)");
        }
        xoa(LOP);
        boChuKy();
        // applet phai thuan ASCII vi JCIDE bien dich bang windows-1252
        javac(nguon(baiNop().resolve("code")), LOP, JAR.toString(), "-encoding", "US-ASCII", "-XDignore.symbol.file");
        List<String> n = new ArrayList<String>();
        for (String ten : new String[] {"ThucHanh", "CauHinh", "Hex", "KenhThe", "TheGiaLap", "ThePcsc", "AppletRong",
                "NguCanh", "NhatKyGiaoDich", "GiaLapProvider"}) {
            n.add(TH.resolve("cong-cu/src/thuchanh/" + ten + ".java").toString());
        }
        n.addAll(nguon(TH.resolve("cong-cu/shim")));
        n.addAll(nguon(baiNop().resolve("host")));
        n.add(GOC.resolve("cong-cu/KiemHost.java").toString());
        javac(n, LOP, JAR + SEP + LOP, "-encoding", "UTF-8", "-XDignore.symbol.file");
    }

    private static boolean chuyenCap(Path kit) throws Exception {
        System.out.println("Chuyen CAP bang bo Java Card 2.2.2: " + kit);
        Path lop = BUILD.resolve("cap-lop");
        Path ra = BUILD.resolve("cap");
        xoa(lop);
        xoa(ra);
        Files.createDirectories(ra);
        String api = kit.resolve("lib/api.jar").toString();
        Path exp = kit.resolve("api_export_files");
        javac(nguon(baiNop().resolve("code")), lop, api, "-encoding", "US-ASCII", "-g", "-source", "1.5", "-target", "1.5");
        String cp = kit.resolve("lib/converter.jar") + SEP + kit.resolve("lib/offcardverifier.jar") + SEP + api;
        boolean tatCa = true;
        List<String> expBai = new ArrayList<String>();
        for (CauHinh.Goi g : CauHinh.doc(GOC.resolve("goi.cfg")).goi) {
            List<String> l = new ArrayList<String>(Arrays.asList(lenhJava(), "-cp", cp,
                    "com.sun.javacard.converter.Converter", "-classdir", lop.toString(),
                    "-exportpath", exp + SEP + ra, "-d", ra.toString(), "-out", "CAP", "EXP"));
            for (CauHinh.Lop a : g.lop) {
                l.addAll(Arrays.asList("-applet", aid(a.aid), a.ten));
            }
            l.addAll(Arrays.asList(g.ten, aid(g.aid), "1.0"));
            String log1 = chay(l);
            Path thu = ra.resolve(g.ten).resolve("javacard");
            Path cap = thu.resolve(g.ten + ".cap");
            List<String> v = new ArrayList<String>(Arrays.asList(lenhJava(), "-cp", cp,
                    "com.sun.javacard.offcardverifier.Verifier", "-nobanner",
                    exp.resolve("java/lang/javacard/lang.exp").toString(),
                    exp.resolve("javacard/framework/javacard/framework.exp").toString(),
                    exp.resolve("javacard/security/javacard/security.exp").toString(),
                    exp.resolve("javacardx/crypto/javacard/crypto.exp").toString()));
            for (String c : g.can) {
                v.add(ra.resolve(c).resolve("javacard").resolve(c + ".exp").toString());
            }
            v.add(thu.resolve(g.ten + ".exp").toString());
            v.add(cap.toString());
            String log2 = Files.isRegularFile(cap) ? chay(v) : "(khong co CAP)";
            boolean ok = log1.contains("0 errors and 0 warnings") && log2.contains("0 warnings and 0 errors");
            System.out.println(String.format("  %-18s %s", g.ten, ok ? "DAT  0 loi, 0 canh bao, Verifier 0 loi, "
                    + Files.size(cap) + " byte" : "LOI\n" + log1 + log2));
            tatCa &= ok;
        }
        return tatCa;
    }

    // ------------------------------------------------------------ tien ich

    private static void boChuKy() throws IOException {
        if (Files.isRegularFile(JAR)) {
            return;
        }
        Files.createDirectories(JAR.getParent());
        try (JarFile vao = new JarFile(JCARDSIM.toFile());
                JarOutputStream ra = new JarOutputStream(Files.newOutputStream(JAR))) {
            Enumeration<JarEntry> ds = vao.entries();
            while (ds.hasMoreElements()) {
                String ten = ds.nextElement().getName();
                if (ten.matches("META-INF/[^/]+\\.(SF|RSA|DSA|MF)")) {
                    continue;
                }
                ra.putNextEntry(new JarEntry(ten));
                try (InputStream in = vao.getInputStream(vao.getJarEntry(ten))) {
                    chep(in, ra);
                }
                ra.closeEntry();
            }
        }
    }

    private static void javac(List<String> nguon, Path dich, String cp, String... them) throws IOException {
        Files.createDirectories(dich);
        List<String> o = new ArrayList<String>(Arrays.asList(them));
        o.addAll(Arrays.asList("-nowarn", "-Xlint:-options", "-cp", cp, "-d", dich.toString()));
        o.addAll(nguon);
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, o.toArray(new String[0])) != 0) {
            System.out.println("BIEN DICH THAT BAI");
            System.exit(1);
        }
    }

    private static int java(String lop, List<String> thamSo) throws Exception {
        List<String> l = new ArrayList<String>(Arrays.asList(lenhJava(), "-Dfile.encoding=UTF-8", "-cp",
                LOP + SEP + JAR, lop));
        l.addAll(thamSo);
        System.out.flush();
        return new ProcessBuilder(l).directory(GOC.toFile()).inheritIO().start().waitFor();
    }

    private static String chay(List<String> l) throws Exception {
        Process p = new ProcessBuilder(l).directory(GOC.toFile()).redirectErrorStream(true).start();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        chep(p.getInputStream(), o);
        p.waitFor();
        return o.toString();
    }

    private static String lenhJava() {
        return new File(System.getProperty("java.home"), "bin/java").getPath();
    }

    private static String aid(byte[] a) {
        StringBuilder s = new StringBuilder();
        for (byte b : a) {
            s.append(s.length() > 0 ? ":" : "").append(String.format("0x%02X", b & 0xFF));
        }
        return s.toString();
    }

    private static List<String> nguon(Path goc) throws IOException {
        final List<String> ds = new ArrayList<String>();
        Files.walkFileTree(goc, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                if (f.toString().endsWith(".java")) {
                    ds.add(f.toString());
                }
                return FileVisitResult.CONTINUE;
            }
        });
        Collections.sort(ds);
        return ds;
    }

    private static List<Path> lietKe(Path thuMuc, String mau) throws IOException {
        List<Path> ds = new ArrayList<Path>();
        try (DirectoryStream<Path> s = Files.newDirectoryStream(thuMuc, mau)) {
            for (Path p : s) {
                ds.add(p);
            }
        }
        Collections.sort(ds);
        return ds;
    }

    private static void xoa(Path p) throws IOException {
        if (!Files.exists(p)) {
            return;
        }
        Files.walkFileTree(p, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void chep(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) {
            out.write(b, 0, n);
        }
    }
}
