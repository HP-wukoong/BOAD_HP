package vn.hp.bskey;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.List;

/**
 * Chon dich vu nhan giong noi: uu tien lua chon cua nguoi dung, roi Google app, Speech Services by Google,
 * nhan dang tren may (Android 12+), cuoi cung la mac dinh he thong. Dung chung cho ban phim va Cai dat.
 */
final class VoiceEngine {
    static final String ONDEVICE = "ondevice", AUTO = "", VOSK = "vosk";
    static final String PKG_GOOGLE = "com.google.android.googlequicksearchbox", PKG_SPEECH = "com.google.android.tts";

    static final class Svc {
        final String id, label; final ComponentName comp; final boolean onDevice;
        boolean vosk() { return VOSK.equals(id); }
        Svc(String id, String label, ComponentName comp, boolean onDevice) { this.id = id; this.label = label; this.comp = comp; this.onDevice = onDevice; }
        String pkg() { return comp != null ? comp.getPackageName() : null; }
    }

    static String labelOf(Context c, String pkg) {
        try { PackageManager pm = c.getPackageManager(); return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))); }
        catch (Throwable t) { return pkg; }
    }

    /** tat ca dich vu co trong may */
    static List<Svc> all(Context c) {
        List<Svc> r = new ArrayList<Svc>();
        try {
            List<ResolveInfo> l = c.getPackageManager().queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE), 0);
            for (ResolveInfo ri : l) {
                if (ri.serviceInfo == null) continue;
                ComponentName cn = new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name);
                r.add(new Svc(cn.flattenToShortString(), labelOf(c, cn.getPackageName()), cn, false));
            }
        } catch (Throwable ignored) { }
        if (Vosk.installed(c)) r.add(new Svc(VOSK, "GBOAD ngoại tuyến (tiếng Việt)", null, false));
        if (Build.VERSION.SDK_INT >= 31) {
            try { if (SpeechRecognizer.isOnDeviceRecognitionAvailable(c)) r.add(new Svc(ONDEVICE, "Nhận dạng trên máy (ngoại tuyến)", null, true)); } catch (Throwable ignored) { }
        }
        return r;
    }

    /** thu tu thu: lua chon -> Google app -> Speech Services -> con lai -> tren may */
    static List<Svc> ordered(Context c) {
        List<Svc> a = all(c), r = new ArrayList<Svc>();
        String pref = Prefs.sp(c).getString("vsvc", AUTO);
        for (Svc s : a) if (s.id.equals(pref)) r.add(s);
        for (Svc s : a) if (!r.contains(s) && PKG_GOOGLE.equals(s.pkg())) r.add(s);
        for (Svc s : a) if (!r.contains(s) && PKG_SPEECH.equals(s.pkg())) r.add(s);
        for (Svc s : a) if (!r.contains(s) && s.vosk()) r.add(s);   // khong co Google -> dung goi ngoai tuyen cua GBOAD
        for (Svc s : a) if (!r.contains(s) && !s.onDevice) r.add(s);
        for (Svc s : a) if (!r.contains(s)) r.add(s);
        return r;
    }

    static SpeechRecognizer create(Context c, Svc s) {
        if (s != null && s.vosk()) throw new IllegalStateException("vosk");
        if (s == null) return SpeechRecognizer.createSpeechRecognizer(c);
        if (s.onDevice && Build.VERSION.SDK_INT >= 31) return SpeechRecognizer.createOnDeviceSpeechRecognizer(c);
        return SpeechRecognizer.createSpeechRecognizer(c, s.comp);
    }

    static Intent intent(Context c, String lang, boolean partial) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang);
        i.putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", new String[]{lang});
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partial);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.getPackageName());
        if (Prefs.sp(c).getBoolean("voffline", false)) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        return i;
    }

    /** ung dung nhan giong co quyen micro chua (loi 9 thuong do day, khong phai do ban phim) */
    static boolean svcHasMic(Context c, Svc s) {
        if (s == null || s.pkg() == null) return true;
        try { return c.getPackageManager().checkPermission(Manifest.permission.RECORD_AUDIO, s.pkg()) == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return true; }
    }

    static String errText(int e) {
        switch (e) {
            case SpeechRecognizer.ERROR_NETWORK: case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "Lỗi mạng (cần Internet hoặc gói ngoại tuyến)";
            case SpeechRecognizer.ERROR_AUDIO: return "Lỗi micro — ứng dụng khác đang ghi âm?";
            case SpeechRecognizer.ERROR_SERVER: return "Máy chủ nhận giọng lỗi";
            case SpeechRecognizer.ERROR_CLIENT: return "Dịch vụ nhận giọng từ chối kết nối";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: case SpeechRecognizer.ERROR_NO_MATCH: return "Không nghe rõ";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "Dịch vụ đang bận";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "Ứng dụng nhận giọng chưa có quyền micro";
            case 10: return "Quá nhiều yêu cầu";
            case 11: return "Mất kết nối dịch vụ nhận giọng";
            case 12: return "Ngôn ngữ chưa được hỗ trợ";
            case 13: return "Chưa tải gói ngôn ngữ";
            case 14: return "Không thể kiểm tra gói ngôn ngữ";
        }
        return "Lỗi nhận giọng (" + e + ")";
    }

    /** loi nen chuyen sang dich vu khac */
    static boolean failover(int e) {
        return e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || e == SpeechRecognizer.ERROR_SERVER || e == SpeechRecognizer.ERROR_CLIENT
            || e == 11 || e == 12 || e == 13 || e == 10;
    }

    // ---------- ban phim giong noi cua Google (giong Gboard) ----------
    /** {imeId, subtype} cua ban phim co che do "voice" da bat; null neu khong co */
    static Object[] voiceIme(Context c) {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo imi : imm.getEnabledInputMethodList()) {
                if (imi.getPackageName().equals(c.getPackageName())) continue;
                for (android.view.inputmethod.InputMethodSubtype st : imm.getEnabledInputMethodSubtypeList(imi, true))
                    if ("voice".equals(st.getMode())) return new Object[]{imi.getId(), st};
                for (int i = 0; i < imi.getSubtypeCount(); i++) {
                    android.view.inputmethod.InputMethodSubtype st = imi.getSubtypeAt(i);
                    if ("voice".equals(st.getMode())) return new Object[]{imi.getId(), st};
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** co ban phim giong noi trong may (ke ca chua bat) -> ten hien thi; null neu khong co */
    static String voiceImeLabel(Context c, boolean enabledOnly) {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            java.util.List<android.view.inputmethod.InputMethodInfo> l = enabledOnly ? imm.getEnabledInputMethodList() : imm.getInputMethodList();
            for (android.view.inputmethod.InputMethodInfo imi : l) {
                if (imi.getPackageName().equals(c.getPackageName())) continue;
                for (int i = 0; i < imi.getSubtypeCount(); i++) if ("voice".equals(imi.getSubtypeAt(i).getMode())) return String.valueOf(imi.loadLabel(c.getPackageManager()));
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** mo trang tai goi nhan dang ngoai tuyen (Google app / Gboard / Speech Services) */
    static boolean openOfflinePacks(Context c) {
        String[][] comps = {
            {"com.google.android.inputmethod.latin", "com.google.android.apps.inputmethod.latin.preference.SettingsActivity"},
            {PKG_SPEECH, "com.google.android.apps.speech.tts.googletts.settings.asr.voiceime.VoiceInputMethodSettingsActivity"},
        };
        for (String[] cp : comps) {
            try {
                Intent i = new Intent(); i.setComponent(new ComponentName(cp[0], cp[1])); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (c.getPackageManager().resolveActivity(i, 0) == null) continue;
                c.startActivity(i); return true;
            } catch (Throwable ignored) { }
        }
        String[] acts = {"android.settings.VOICE_INPUT_SETTINGS", android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS};
        for (String a : acts) { try { c.startActivity(new Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Throwable ignored) { } }
        return false;
    }

    // ---------- Gboard: chuyen sang de dung giong noi cua Gboard, xong tu quay ve ----------
    static final String PKG_GBOARD = "com.google.android.inputmethod.latin";

    /** 0 = khong co Gboard, 1 = co nhung chua bat trong danh sach ban phim, 2 = da bat */
    static int gboardState(Context c) {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo i : imm.getEnabledInputMethodList()) if (PKG_GBOARD.equals(i.getPackageName())) return 2;
            for (android.view.inputmethod.InputMethodInfo i : imm.getInputMethodList()) if (PKG_GBOARD.equals(i.getPackageName())) return 1;
        } catch (Throwable ignored) { }
        return 0;
    }

    static String gboardId(Context c) {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            for (android.view.inputmethod.InputMethodInfo i : imm.getEnabledInputMethodList()) if (PKG_GBOARD.equals(i.getPackageName())) return i.getId();
        } catch (Throwable ignored) { }
        return null;
    }

    /** co dich vu nhan giong cua Google (ban phim goi truc tiep duoc) */
    static boolean hasGoogleService(Context c) {
        for (Svc s : all(c)) if (!s.vosk() && !s.onDevice) return true;
        return false;
    }
}
