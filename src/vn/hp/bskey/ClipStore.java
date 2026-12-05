package vn.hp.bskey;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Lich su bo nho tam (bang ghim): toi da 40 muc thuong + muc da ghim, luu files/clips.json */
final class ClipStore {
    static final class Item { String text; boolean pinned; long time; }

    private static ClipStore inst;
    private final File file;
    final List<Item> items = new ArrayList<Item>();
    static final int MAX = 40, MAX_LEN = 5000;
    static volatile boolean otpSkip = true;
    static volatile long expireMs = 0;   // >0: muc chua ghim tu xoa sau thoi gian nay

    static synchronized ClipStore get(Context c) {
        if (inst == null) inst = new ClipStore(c.getApplicationContext());
        try { android.content.SharedPreferences sp = Prefs.sp(c); otpSkip = sp.getBoolean("clip_otp", true); expireMs = sp.getBoolean("clip_expire", false) ? 3600000L : 0; } catch (Throwable ignored) { }
        return inst;
    }

    private ClipStore(Context c) {
        file = new File(c.getFilesDir(), "clips.json");
        try {
            if (file.isFile()) {
                byte[] b = StickerStore.readAll(new FileInputStream(file));
                JSONArray a = new JSONArray(new String(b, "UTF-8"));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    Item it = new Item(); it.text = o.getString("t"); it.pinned = o.optBoolean("p"); it.time = o.optLong("ts");
                    if (it.text.length() > 0) items.add(it);
                }
            }
        } catch (Throwable ignored) { }
    }

    /** them len dau (trung thi dua len dau, giu trang thai ghim) */
    synchronized boolean add(String t) {
        if (t == null) return false;
        if (t.length() > MAX_LEN) t = t.substring(0, MAX_LEN);
        if (t.trim().length() == 0) return false;
        if (otpSkip && t.trim().matches("\\d{4,8}")) return false;   // ma OTP / ma PIN: khong luu
        Item old = null;
        for (Item it : items) if (it.text.equals(t)) old = it;
        if (old != null) items.remove(old);
        Item it = old != null ? old : new Item();
        it.text = t; it.time = System.currentTimeMillis();
        items.add(0, it);
        int n = 0;
        for (int i = 0; i < items.size(); i++) if (!items.get(i).pinned && ++n > MAX) { items.remove(i--); }
        save();
        return true;
    }

    /** danh sach hien: muc ghim truoc, roi moi nhat */
    synchronized List<Item> ordered() {
        if (expireMs > 0) {
            long now = System.currentTimeMillis(); boolean ch = false;
            for (int i = items.size() - 1; i >= 0; i--) if (!items.get(i).pinned && now - items.get(i).time > expireMs) { items.remove(i); ch = true; }
            if (ch) save();
        }
        List<Item> r = new ArrayList<Item>();
        for (Item it : items) if (it.pinned) r.add(it);
        for (Item it : items) if (!it.pinned) r.add(it);
        return r;
    }

    /** ghim tao tay / sua: luon ghim, khong loc OTP; orig != null -> thay noi dung muc cu */
    synchronized void putManual(String orig, String t) {
        if (t == null || t.trim().length() == 0) return;
        if (t.length() > MAX_LEN) t = t.substring(0, MAX_LEN);
        Item old = null;
        if (orig != null) for (Item it : items) if (it.text.equals(orig)) old = it;
        for (int i = items.size() - 1; i >= 0; i--) if (items.get(i) != old && items.get(i).text.equals(t)) items.remove(i);
        Item it = old != null ? old : new Item();
        it.text = t; it.pinned = true; it.time = System.currentTimeMillis();
        if (old == null) items.add(0, it);
        save();
    }

    synchronized void togglePin(Item it) { it.pinned = !it.pinned; save(); }
    synchronized void remove(Item it) { items.remove(it); save(); }
    /** xoa cac muc chua ghim */
    synchronized void clearUnpinned() {
        for (int i = items.size() - 1; i >= 0; i--) if (!items.get(i).pinned) items.remove(i);
        save();
    }

    private void save() {
        try {
            JSONArray a = new JSONArray();
            for (Item it : items) { JSONObject o = new JSONObject(); o.put("t", it.text); o.put("p", it.pinned); o.put("ts", it.time); a.put(o); }
            File tmp = new File(file.getPath() + ".tmp");
            FileOutputStream o = new FileOutputStream(tmp);
            try { o.write(a.toString().getBytes("UTF-8")); } finally { o.close(); }
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file); }
        } catch (Throwable ignored) { }
    }
}
