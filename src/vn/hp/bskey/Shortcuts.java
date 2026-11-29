package vn.hp.bskey;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Locale;

/** Go tat: "ko" -> "không", "dc" -> "được"... (bo co san + danh sach rieng "tat = day du" moi dong) */
final class Shortcuts {
    static final String BUILTIN =
        "ko = không\nkh = không\nkhg = không\ndc = được\nđc = được\nbn = bạn\nmk = mình\nmn = mọi người\nntn = như thế nào\n"
        + "vs = với\ncx = cũng\nnx = nữa\ntrc = trước\nbh = bây giờ\nnc = nói chuyện\nng = người\nnhg = nhưng\n"
        + "ms = mới\nhqua = hôm qua\nhnay = hôm nay\ntks = cảm ơn\nsđt = số điện thoại\nđt = điện thoại\n"
        + "vn = Việt Nam\nhn = Hà Nội\nhcm = TP. Hồ Chí Minh\nkp = không phải\nlm = làm";

    private static HashMap<String, String> map, mapUser;
    private static String sig = "";

    static synchronized HashMap<String, String> get(Context c, boolean vn) {
        SharedPreferences sp = Prefs.sp(c);
        boolean on = sp.getBoolean("sc_on", true), bi = sp.getBoolean("sc_builtin", true);
        String user = sp.getString("sc_user", "");
        String s = on + "|" + bi + "|" + user;
        if (map == null || !s.equals(sig)) {
            HashMap<String, String> m = new HashMap<String, String>(), u = new HashMap<String, String>();
            if (on) { if (bi) parse(BUILTIN, m); parse(user, m); parse(user, u); }
            map = m; mapUser = u; sig = s;
        }
        return vn ? map : mapUser;   // bo co san (teen code tieng Viet) chi dung khi go tieng Viet
    }

    static void parse(String txt, HashMap<String, String> m) {
        if (txt == null) return;
        for (String line : txt.split("\n")) {
            int i = line.indexOf('=');
            if (i <= 0) continue;
            String k = line.substring(0, i).trim().toLowerCase(Locale.ROOT), v = line.substring(i + 1).trim();
            if (k.length() > 0 && v.length() > 0 && !k.contains(" ")) m.put(k, v);
        }
    }

    /** bung tu go tat (giu kieu viet hoa cua tu go), null neu khong co */
    static String expand(Context c, String word, boolean vn) {
        if (word == null || word.length() == 0) return null;
        String v = get(c, vn).get(word.toLowerCase(Locale.ROOT));
        if (v == null) return null;
        if (v.equals(v.toLowerCase(Locale.ROOT))) return BsIME.applyCase(word, v);
        return v;
    }
}
