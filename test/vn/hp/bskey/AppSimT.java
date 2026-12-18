package vn.hp.bskey;

import java.util.ArrayList;
import java.util.List;

/**
 * Gia lap cac "app kho" de bat loi go tieng Viet truoc khi phat hanh.
 * Moi app la 1 o nhap ao co hanh vi rieng (giong ban ghi chan doan that):
 *  - Shopee  : inputType 0x220000 (lop 0 nhung khong phai TYPE_NULL); phim Xoa (KeyEvent) bi xu ly TRE sau commitText.
 *  - Termux  : TYPE_NULL that - chi nhan KeyEvent, xu ly dung thu tu.
 *  - ChatGPT : o binh thuong, nhung tu xoa sach sau khi bam Gui.
 *  - Zalo    : o binh thuong; app giu lai vung gach chan (composing) cu.
 * Ban phim ao dung dung quy tac cua BsIME: EditPlan.fieldNull quyet dinh dung KeyEvent hay deleteSurroundingText.
 */
public class AppSimT {
    static int fail = 0;

    static final class Field {
        final String name; final int inputType, selStart;
        final boolean lateKeys, clearOnSend, stickyComposing;
        final StringBuilder text = new StringBuilder();
        final List<Runnable> lagQ = new ArrayList<Runnable>();
        int composing = -1;   // dau vung gach chan con sot (-1 = khong co)
        Field(String n, int it, int sel, boolean late, boolean clear, boolean sticky) { name = n; inputType = it; selStart = sel; lateKeys = late; clearOnSend = clear; stickyComposing = sticky; }

        void keyDel() {
            Runnable r = new Runnable() { public void run() { if (text.length() > 0) text.setLength(text.length() - 1); } };
            if (lateKeys) lagQ.add(r); else r.run();
        }
        void keyChar(final char c) {
            Runnable r = new Runnable() { public void run() { text.append(c); } };
            if (lateKeys) lagQ.add(r); else r.run();
        }
        void deleteSurrounding(int n) {
            if (inputType == 0) return;   // o TYPE_NULL bo qua lenh sua chu
            // app co vung gach chan cu: xoa tinh tu truoc vung do (loi thuc te) - ban phim phai finishComposing truoc
            int end = composing >= 0 ? composing : text.length();
            int s = Math.max(0, end - n);
            text.delete(s, end);
            composing = -1;
        }
        void commit(String s) { if (inputType == 0) return; text.append(s); if (stickyComposing && composing < 0) composing = text.length() - s.length(); }
        void finishComposing() { composing = -1; }
        void idle() { for (Runnable r : lagQ) r.run(); lagQ.clear(); }
        String tail(int n) { return text.substring(Math.max(0, text.length() - n)); }
    }

    /** ban phim ao: telex -> VnEngine -> sua o nhap bang dung chien luoc cua BsIME.replaceShown */
    static final class Ime {
        final Field f; final boolean nul; final VnEngine eng = new VnEngine();
        String word = "", shown = "";
        Ime(Field f) {
            this.f = f; nul = EditPlan.fieldNull(f.inputType, f.selStart);
            eng.method = VnEngine.TELEX; eng.modernTone = true; eng.checkSpelling = true;
        }
        void replaceShown(String nw) {
            int p0 = EditPlan.common(shown, nw), del = shown.length() - p0;
            String add = nw.substring(p0);
            if (!nul) f.finishComposing();
            if (del > 0) { if (nul) for (int i = 0; i < del; i++) f.keyDel(); else f.deleteSurrounding(del); }
            if (add.length() > 0) { if (nul && add.length() == 1 && add.charAt(0) < 128) f.keyChar(add.charAt(0)); else if (nul) for (char c : add.toCharArray()) f.keyChar(c); else f.commit(add); }
            shown = nw;
        }
        void key(char c) {
            if (c == ' ') { if (nul) f.keyChar(' '); else f.commit(" "); word = ""; shown = ""; return; }
            String n = eng.apply(word, c);
            word = n != null ? n : word + c;
            replaceShown(word);
        }
        void type(String keys) { for (char c : keys.toCharArray()) key(c); }
        void send() { if (f.clearOnSend) { f.text.setLength(0); } word = ""; shown = ""; }
    }

    static void check(String app, String got, String want) {
        if (!got.equals(want)) { fail++; System.out.println("FAIL [" + app + "] \"" + got + "\" != \"" + want + "\""); }
        else System.out.println("ok   [" + app + "] " + got);
    }

    public static void main(String[] a) {
        String keys = "dduwowcj buwowcs nguwowif truwowngf vieejt nam ", want = "được bước người trường việt nam ";
        Field[] apps = {
            new Field("Shopee", 0x220000, 0, true, false, false),
            new Field("Termux", 0, -1, false, false, false),
            new Field("ChatGPT", 0x20001 | 0x40000, 0, false, true, false),
            new Field("Zalo", 0x24001, 0, false, false, true),
            new Field("Thuong", 0x1, 0, false, false, false),
        };
        for (Field f : apps) {
            Ime ime = new Ime(f);
            ime.type(keys);
            f.idle();
            check(f.name, f.text.toString(), want);
            if (f.clearOnSend) {
                ime.send();
                ime.type("xin chaof ");
                f.idle();
                check(f.name + " sau Gui", f.text.toString(), "xin chào ");
            }
        }
        // chung minh vi sao Shopee KHONG duoc dung KeyEvent: neu coi la TYPE_NULL thi loi "nuoư"
        Field bad = new Field("Shopee(cu)", 0x220000, -1, true, false, false);
        Ime old = new Ime(bad);
        old.type("nuwowc ");
        bad.idle();
        System.out.println("(minh hoa loi cu, khong tinh) Shopee neu dung KeyEvent: " + bad.text);
        System.out.println("fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
