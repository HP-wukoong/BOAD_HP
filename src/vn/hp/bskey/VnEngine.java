package vn.hp.bskey;

/**
 * Bo go tieng Viet khong trang thai (stateless): nhan "tu hien tai" (da co dau)
 * va mot phim, tra ve tu moi; tra ve null neu phim chi duoc them vao binh thuong.
 * Ho tro Telex va VNI, dat dau kieu moi/cu, kiem tra am tiet hop le.
 */
public final class VnEngine {
    public static final int TELEX = 0, VNI = 1;

    // 12 nguyen am goc, moi dong 6 thanh: ngang, sac, huyen, hoi, nga, nang
    private static final String[] V = {
        "aáàảãạ", "ăắằẳẵặ", "âấầẩẫậ", "eéèẻẽẹ", "êếềểễệ", "iíìỉĩị",
        "oóòỏõọ", "ôốồổỗộ", "ơớờởỡợ", "uúùủũụ", "ưứừửữự", "yýỳỷỹỵ"};
    private static final String BASE = "aăâeêioôơuưy";

    public int method = TELEX;
    public boolean modernTone = true;   // hoà, khoẻ, thuý
    public boolean checkSpelling = true; // chi bo dau khi am tiet hop le

    // ---- tien ich ky tu ----
    static int vIndex(char c) { // tra ve row*6+tone hoac -1
        char l = Character.toLowerCase(c);
        for (int r = 0; r < V.length; r++) { int t = V[r].indexOf(l); if (t >= 0) return r * 6 + t; }
        return -1;
    }
    public static boolean isVowel(char c) { return vIndex(c) >= 0; }
    static char make(int row, int tone, boolean upper) { char c = V[row].charAt(tone); return upper ? Character.toUpperCase(c) : c; }
    static int toneOf(char c) { int i = vIndex(c); return i < 0 ? 0 : i % 6; }
    static char baseRow(char c) { int i = vIndex(c); return i < 0 ? Character.toLowerCase(c) : BASE.charAt(i / 6); }
    /** bo ca dau thanh lan dau mu/moc: a/ă/â -> a */
    public static char plain(char c) {
        char b = baseRow(c);
        switch (b) { case 'ă': case 'â': return 'a'; case 'ê': return 'e'; case 'ô': case 'ơ': return 'o'; case 'ư': return 'u'; case 'đ': return 'd'; }
        return b;
    }
    static char withRow(char c, char newBase) { // giu thanh va hoa/thuong, doi nguyen am goc
        int tone = toneOf(c); int row = BASE.indexOf(newBase);
        return make(row, tone, Character.isUpperCase(c));
    }
    static char withTone(char c, int tone) { int i = vIndex(c); if (i < 0) return c; return make(i / 6, tone, Character.isUpperCase(c)); }
    public static boolean isWordChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == 'đ' || c == 'Đ' || isVowel(c);
    }

    // ---- phan tich am tiet ----
    /** vi tri bat dau / ket thuc (exclusive) cum nguyen am */
    static int[] vowelSpan(CharSequence w) {
        int n = w.length(), s = -1, e = -1;
        for (int i = 0; i < n; i++) {
            if (isVowel(w.charAt(i))) { if (s < 0) s = i; e = i + 1; }
            else if (s >= 0) break;
        }
        if (s < 0) return null;
        // "qu", "gi" la phu am dau
        char p0 = s > 0 ? Character.toLowerCase(w.charAt(s - 1)) : 0;
        if (e - s >= 2) {
            char f = plain(w.charAt(s));
            if ((p0 == 'q' && f == 'u') || (p0 == 'g' && f == 'i' && s == 1)) s++;
        }
        return new int[]{s, e};
    }

    private static final String[] INITIALS = {"", "b", "c", "ch", "d", "đ", "g", "gh", "gi", "h", "k", "kh", "l", "m", "n", "ng", "ngh", "nh", "p", "ph", "q", "qu", "r", "s", "t", "th", "tr", "v", "x", "z", "w", "f", "j", "dz"};
    private static final String[] FINALS = {"", "c", "ch", "m", "n", "ng", "nh", "p", "t"};
    // cum nguyen am (da bo dau thanh), gom ca dang trung gian khi dang go
    private static final String[] CLUSTERS = {
        "a","ă","â","e","ê","i","o","ô","ơ","u","ư","y",
        "ai","ao","au","ay","âu","ây","eo","êu","ia","iê","ie","iu","oa","oă","oe","oi","ôi","ơi","oo","ôô",
        "ua","uâ","uê","ue","ui","uô","uo","ươ","ưo","uơ","uy","ưa","ưi","ưu","ya","yê","ye",
        "iêu","ieu","oai","oay","oao","oeo","uây","uôi","uoi","ươi","ưoi","uơi","ươu","ưou","uya","uyê","uye","uyu","yêu","yeu","uay"};
    static boolean in(String[] arr, String s) { for (String a : arr) if (a.equals(s)) return true; return false; }

    static String low(CharSequence s) { return s.toString().toLowerCase(); }

    /** Am tiet (khong tinh dau thanh) co the la tieng Viet hop le hoac dang go do */
    public static boolean plausible(CharSequence w) {
        if (w.length() == 0) return true;
        int[] sp = vowelSpan(w);
        String lw = low(w);
        if (sp == null) return in(INITIALS, lw) || lw.equals("ngh") || lw.equals("gh");
        String ini = lw.substring(0, sp[0]);
        StringBuilder cl = new StringBuilder();
        for (int i = sp[0]; i < sp[1]; i++) cl.append(baseRow(lw.charAt(i)));
        String fin = lw.substring(sp[1]);
        if (!in(INITIALS, ini)) return false;
        if (!in(CLUSTERS, cl.toString())) return false;
        if (!in(FINALS, fin)) return false;
        for (int i = 0; i < fin.length(); i++) if (isVowel(fin.charAt(i))) return false;
        return true;
    }

    /** vi tri dat dau thanh trong tu */
    int tonePos(CharSequence w) {
        int[] sp = vowelSpan(w);
        if (sp == null) return -1;
        int s = sp[0], e = sp[1], len = e - s;
        boolean hasFinal = e < w.length();
        // uu tien nguyen am co mu/moc (ươ -> ơ)
        int hat = -1;
        for (int i = s; i < e; i++) {
            char b = baseRow(w.charAt(i));
            if ("ăâêôơ".indexOf(b) >= 0) hat = i;
            else if (b == 'ư' && hat < 0) hat = i;
        }
        if (hat >= 0) {
            // "ưu", "ưa", "ưi": dau o ư; "ươ": o ơ (da xu ly vi ơ thang)
            return hat;
        }
        if (len == 1) return s;
        if (len == 3) return s + 1;
        if (hasFinal) return s + 1;
        String c = "" + plain(w.charAt(s)) + plain(w.charAt(s + 1));
        if (modernTone && (c.equals("oa") || c.equals("oe") || c.equals("uy"))) return s + 1;
        return s;
    }

    /** Chuan hoa vi tri dau thanh theo kieu dang chon (hoà / hòa) */
    public String normalize(String w) { return reTone(new StringBuilder(w)); }

    /** dat lai dau thanh dung vi tri sau khi tu thay doi */
    String reTone(StringBuilder w) {
        int tone = 0, at = -1;
        for (int i = 0; i < w.length(); i++) { int t = toneOf(w.charAt(i)); if (t != 0) { tone = t; at = i; } }
        if (tone == 0) return w.toString();
        int p = tonePos(w);
        if (p < 0 || p == at) return w.toString();
        w.setCharAt(at, withTone(w.charAt(at), 0));
        w.setCharAt(p, withTone(w.charAt(p), tone));
        return w.toString();
    }

    private String accept(StringBuilder r, String orig, char key) {
        String out = reTone(r);
        if (checkSpelling && !plausible(stripTone(out))) return null;
        return out;
    }
    public static String stripTone(String s) {
        StringBuilder b = new StringBuilder(s);
        for (int i = 0; i < b.length(); i++) b.setCharAt(i, withTone(b.charAt(i), 0));
        return b.toString();
    }

    /**
     * Xu ly mot phim tren tu hien tai.
     * @return tu moi (da gom phim) neu co bien doi; null neu chi can them phim binh thuong.
     */
    public String apply(String word, char key) {
        if (word == null) word = "";
        char k = Character.toLowerCase(key);
        int act; // 1..5 thanh, 0 xoa thanh, 10 mu, 11 moc/trang, 12 đ
        int hatTarget = 0;
        if (method == TELEX) {
            switch (k) {
                case 's': act = 1; break; case 'f': act = 2; break; case 'r': act = 3; break;
                case 'x': act = 4; break; case 'j': act = 5; break; case 'z': act = 0; break;
                case 'a': case 'e': case 'o': act = 10; hatTarget = k; break;
                case 'w': act = 11; break; case 'd': act = 12; break;
                default: return reToneOnly(word, key);
            }
        } else {
            if (k < '0' || k > '9') return reToneOnly(word, key);
            if (word.length() == 0) return null;
            switch (k) {
                case '1': act = 1; break; case '2': act = 2; break; case '3': act = 3; break;
                case '4': act = 4; break; case '5': act = 5; break; case '0': act = 0; break;
                case '6': act = 10; break; case '7': case '8': act = 11; break; case '9': act = 12; break;
                default: return null;
            }
        }
        if (word.length() == 0) {
            if (method == TELEX && k == 'w' && !checkSpelling) return key == 'W' ? "Ư" : "ư";
            return null;
        }
        StringBuilder r = new StringBuilder(word);
        int[] sp = vowelSpan(r);
        if (act <= 5) {
            if (sp == null) return null;
            int cur = 0, at = -1;
            for (int i = 0; i < r.length(); i++) { int t = toneOf(r.charAt(i)); if (t != 0) { cur = t; at = i; } }
            if (act == 0) { // xoa dau
                if (cur == 0) return null;
                r.setCharAt(at, withTone(r.charAt(at), 0));
                return r.toString();
            }
            if (cur == act) { // go lap: huy dau, them phim
                r.setCharAt(at, withTone(r.charAt(at), 0));
                r.append(key);
                return r.toString();
            }
            if (at >= 0) r.setCharAt(at, withTone(r.charAt(at), 0));
            int p = tonePos(r);
            r.setCharAt(p, withTone(r.charAt(p), act));
            return accept(r, word, key);
        }
        if (act == 12) { // đ
            int d = -1;
            for (int i = 0; i < r.length() && !isVowel(r.charAt(i)); i++) {
                char c = r.charAt(i);
                if (c == 'd' || c == 'D' || c == 'đ' || c == 'Đ') { d = i; break; }
            }
            if (d < 0) return null;
            char c = r.charAt(d);
            if (c == 'đ' || c == 'Đ') { r.setCharAt(d, c == 'đ' ? 'd' : 'D'); r.append(key); return r.toString(); }
            // telex: chi "dd" lien ke hoac d dau tu; vni: d...9
            r.setCharAt(d, c == 'd' ? 'đ' : 'Đ');
            return accept(r, word, key);
        }
        if (sp == null) {
            if (method == TELEX && act == 11 && !checkSpelling) { r.append(key == 'W' ? 'Ư' : 'ư'); return r.toString(); }
            if (method == TELEX && act == 11 && plausible(r) && r.toString().toLowerCase().indexOf('w') < 0) { r.append(key == 'W' ? 'Ư' : 'ư'); return r.toString(); }
            return null;
        }
        int s = sp[0], e = sp[1];
        if (act == 10) { // mu ^
            for (int i = e - 1; i >= s; i--) {
                char c = r.charAt(i), b = baseRow(c), pl = plain(c);
                if (method == TELEX && pl != hatTarget) continue;
                if (pl != 'a' && pl != 'e' && pl != 'o') continue;
                char hat = pl == 'a' ? 'â' : pl == 'e' ? 'ê' : 'ô';
                if (b == hat) { r.setCharAt(i, withRow(c, pl)); r.append(key); return r.toString(); }
                r.setCharAt(i, withRow(c, hat));
                return accept(r, word, key);
            }
            return null;
        }
        // act 11: moc / trang (w, 7, 8)
        boolean vni8 = method == VNI && k == '8', vni7 = method == VNI && k == '7';
        String cl = "";
        for (int i = s; i < e; i++) cl += plain(r.charAt(i));
        int iu = cl.indexOf("uo");
        if (!vni8 && iu >= 0) {
            boolean qu = s > 0 && Character.toLowerCase(r.charAt(s - 1)) == 'q';
            char bu = baseRow(r.charAt(s + iu)), bo = baseRow(r.charAt(s + iu + 1));
            boolean full = bo == 'ơ' && (qu || bu == 'ư');
            if (!full) {
                if (!qu) r.setCharAt(s + iu, withRow(r.charAt(s + iu), 'ư'));
                r.setCharAt(s + iu + 1, withRow(r.charAt(s + iu + 1), 'ơ'));
                return accept(r, word, key);
            }
        }
        // da co moc -> huy
        for (int i = s; i < e; i++) {
            char b = baseRow(r.charAt(i));
            if ((b == 'ư' || b == 'ơ') && !vni8 || (b == 'ă' && !vni7)) {
                for (int j = s; j < e; j++) { char bj = baseRow(r.charAt(j)); if (bj == 'ư' || bj == 'ơ' || bj == 'ă') r.setCharAt(j, withRow(r.charAt(j), plain(r.charAt(j)))); }
                r.append(key); return reTone(r);
            }
        }
        int target = -1; char nb = 0;
        if (vni8) { int ia = cl.lastIndexOf('a'); if (ia >= 0) { target = s + ia; nb = 'ă'; } }
        else if (vni7) {
            int io = cl.lastIndexOf('o'), iu2 = cl.lastIndexOf('u');
            if (io >= 0) { target = s + io; nb = 'ơ'; } else if (iu2 >= 0) { target = s + iu2; nb = 'ư'; }
        } else {
            int ia = cl.indexOf("oa");
            if (ia >= 0) { target = s + ia + 1; nb = 'ă'; }
            else if (cl.startsWith("u")) { target = s; nb = 'ư'; }
            else if (cl.indexOf('o') >= 0) { target = s + cl.indexOf('o'); nb = 'ơ'; }
            else if (cl.indexOf('u') >= 0) { target = s + cl.indexOf('u'); nb = 'ư'; }
            else if (cl.indexOf('a') >= 0) { target = s + cl.indexOf('a'); nb = 'ă'; }
        }
        if (target < 0) return null;
        r.setCharAt(target, withRow(r.charAt(target), nb));
        return accept(r, word, key);
    }

    /** phim thuong: them vao va chinh lai vi tri dau neu can (vd: hoá + n -> hoán) */
    private String reToneOnly(String word, char key) {
        if (!isWordChar(key) || word.length() == 0) return null;
        StringBuilder r = new StringBuilder(word).append(key);
        String out = reTone(r);
        String plainAppend = word + key;
        return out.equals(plainAppend) ? null : out;
    }

    /** Ap dung lan luot cac phim cua mot chuoi ASCII (dung khi bo go goc commit ca tu) */
    public String convertWord(CharSequence raw) {
        String w = "";
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            String n = apply(w, c);
            w = n != null ? n : w + c;
        }
        return w;
    }
    /** phan tu cuoi cua doan van (toi da 9 ky tu, chi gom chu), null neu khong hop le */
    public static String reattachWord(CharSequence b) {
        int i = b.length();
        while (i > 0 && VnEngine.isWordChar(b.charAt(i - 1))) i--;
        int len = b.length() - i;
        if (len == 0 || len > 9) return null;
        if (i > 0) {
            char c = b.charAt(i - 1);
            if (Character.isLetterOrDigit(c) || c == '@' || c == '/' || c == '_' || c == '.' && i > 1 && Character.isLetterOrDigit(b.charAt(i - 2)) && len < 4) return null;
        }
        return b.subSequence(i, b.length()).toString();
    }

}
