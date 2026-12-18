package vn.hp.bskey;

/** Dich nhanh qua Google Dich (giao dien web mien phi, can Internet). Tach khoi BsIME. */
final class Translator {
    private Translator() { }

    static final String[] CODES = {"en", "vi", "zh-CN", "ko", "ja", "fr", "th", "de", "ru", "es"};
    static final String[] NAMES = {"Anh", "Việt", "Trung", "Hàn", "Nhật", "Pháp", "Thái", "Đức", "Nga", "T.Ban Nha"};

    /** chay o luong nen */
    static String fetch(String src, String tl) throws Exception {
        java.net.URL u = new java.net.URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" + tl + "&dt=t&q=" + java.net.URLEncoder.encode(src, "UTF-8"));
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) u.openConnection();
        try {
            c.setConnectTimeout(6000); c.setReadTimeout(8000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15)");
            if (c.getResponseCode() / 100 != 2) throw new java.io.IOException("HTTP " + c.getResponseCode());
            String js = new String(StickerStore.readAll(c.getInputStream()), "UTF-8");
            return parse(js);
        } finally { c.disconnect(); }
    }

    static String parse(String js) throws Exception {
        org.json.JSONArray a = new org.json.JSONArray(js).getJSONArray(0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length(); i++) { org.json.JSONArray seg = a.optJSONArray(i); if (seg != null && !seg.isNull(0)) sb.append(seg.getString(0)); }
        return sb.toString();
    }
}
