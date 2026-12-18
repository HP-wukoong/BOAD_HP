package vn.hp.bskey;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Sao luu / khoi phuc: cai dat, tu da hoc, nhan dan, anh dong, bang ghim, anh nen -> 1 file .zip.
 * Bo qua: mo hinh giong noi (rat lon, tai lai duoc), bo dem, ma thiet bi thong ke.
 */
final class Backup {
    private Backup() { }

    static final String PREFS_ENTRY = "settings.json";
    private static final String[] SKIP_DIRS = {"vosk", "cache", "thumbs"};
    private static final String[] SKIP_KEYS = {"st_", "upd_", "el_", "owner", "pin_fail", "pin_lock"};

    static boolean skipKey(String k) { for (String s : SKIP_KEYS) if (k.startsWith(s)) return true; return false; }

    private static boolean skipPath(String rel) {
        String top = rel.contains("/") ? rel.substring(0, rel.indexOf('/')) : rel;
        for (String s : SKIP_DIRS) if (top.equals(s)) return true;
        return rel.endsWith(".tmp") || rel.endsWith(".part") || rel.equals(ErrLogFile());
    }

    private static String ErrLogFile() { return "errlog.jsonl"; }

    /** @return so file da luu */
    static int export(Context c, OutputStream os) throws Exception {
        ZipOutputStream z = new ZipOutputStream(os);
        int n = 0;
        try {
            JSONObject j = new JSONObject();
            j.put("_app", "GBOAD HP");
            j.put("_ver", 1);
            JSONObject p = new JSONObject();
            for (Map.Entry<String, ?> e : Prefs.sp(c).getAll().entrySet()) {
                if (skipKey(e.getKey())) continue;
                Object v = e.getValue();
                JSONObject o = new JSONObject();
                if (v instanceof Boolean) o.put("b", v);
                else if (v instanceof Integer) o.put("i", v);
                else if (v instanceof Long) o.put("l", v);
                else if (v instanceof Float) o.put("f", (double) (Float) v);
                else if (v instanceof String) o.put("s", v);
                else if (v instanceof Set) { JSONArray a = new JSONArray(); for (Object x : (Set<?>) v) a.put(String.valueOf(x)); o.put("ss", a); }
                else continue;
                p.put(e.getKey(), o);
            }
            j.put("prefs", p);
            z.putNextEntry(new ZipEntry(PREFS_ENTRY));
            z.write(j.toString(1).getBytes("UTF-8"));
            z.closeEntry();
            n += addDir(z, c.getFilesDir(), "");
        } finally { z.finish(); z.flush(); }
        return n;
    }

    private static int addDir(ZipOutputStream z, File dir, String rel) throws Exception {
        File[] fs = dir.listFiles();
        if (fs == null) return 0;
        int n = 0;
        byte[] buf = new byte[16384];
        for (File f : fs) {
            String r = rel.isEmpty() ? f.getName() : rel + "/" + f.getName();
            if (skipPath(r)) continue;
            if (f.isDirectory()) { n += addDir(z, f, r); continue; }
            z.putNextEntry(new ZipEntry("files/" + r));
            InputStream in = new FileInputStream(f);
            try { int k; while ((k = in.read(buf)) > 0) z.write(buf, 0, k); } finally { in.close(); }
            z.closeEntry();
            n++;
        }
        return n;
    }

    /** @return so file da khoi phuc; nem loi neu khong phai file sao luu GBOAD HP */
    static int restore(Context c, InputStream is) throws Exception {
        ZipInputStream z = new ZipInputStream(is);
        File root = c.getFilesDir().getCanonicalFile();
        int n = 0; boolean ok = false;
        byte[] buf = new byte[16384];
        ZipEntry e;
        while ((e = z.getNextEntry()) != null) {
            String name = e.getName();
            if (e.isDirectory()) continue;
            if (name.equals(PREFS_ENTRY)) {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                int k; while ((k = z.read(buf)) > 0) bo.write(buf, 0, k);
                JSONObject j = new JSONObject(bo.toString("UTF-8"));
                if (!"GBOAD HP".equals(j.optString("_app"))) throw new Exception("Không phải file sao lưu GBOAD HP");
                applyPrefs(c, j.getJSONObject("prefs"));
                ok = true;
                continue;
            }
            if (!name.startsWith("files/")) continue;
            String rel = name.substring(6);
            if (rel.isEmpty() || skipPath(rel)) continue;
            File out = new File(root, rel).getCanonicalFile();
            if (!out.getPath().startsWith(root.getPath() + File.separator)) continue;   // chan duong dan ../
            File par = out.getParentFile();
            if (par != null && !par.isDirectory()) par.mkdirs();
            File tmp = new File(out.getPath() + ".tmp");
            OutputStream os = new FileOutputStream(tmp);
            try { int k; while ((k = z.read(buf)) > 0) os.write(buf, 0, k); } finally { os.close(); }
            if (!tmp.renameTo(out)) { out.delete(); tmp.renameTo(out); }
            n++;
        }
        z.close();
        if (!ok) throw new Exception("Không phải file sao lưu GBOAD HP");
        return n;
    }

    static void applyPrefs(Context c, JSONObject p) throws Exception {
        SharedPreferences.Editor ed = Prefs.sp(c).edit();
        java.util.Iterator<String> it = p.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (skipKey(k)) continue;
            JSONObject o = p.getJSONObject(k);
            if (o.has("b")) ed.putBoolean(k, o.getBoolean("b"));
            else if (o.has("i")) ed.putInt(k, o.getInt("i"));
            else if (o.has("l")) ed.putLong(k, o.getLong("l"));
            else if (o.has("f")) ed.putFloat(k, (float) o.getDouble("f"));
            else if (o.has("s")) ed.putString(k, o.getString("s"));
            else if (o.has("ss")) {
                java.util.HashSet<String> s = new java.util.HashSet<String>();
                JSONArray a = o.getJSONArray("ss");
                for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                ed.putStringSet(k, s);
            }
        }
        ed.putLong("bg_ver", System.currentTimeMillis());
        ed.commit();
    }
}
