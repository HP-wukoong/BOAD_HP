package vn.hp.bskey;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.widget.Toast;

import java.util.ArrayList;

/** Cua so trong suot: xin quyen micro, hoac mo hop thoai nhan giong noi cua he thong (khi may khong co dich vu cho ban phim). */
public class VoiceActivity extends Activity {
    static final String ACT_PERM = "vn.hp.bskey.VOICE_PERM", ACT_RECOGNIZE = "vn.hp.bskey.VOICE_RECOGNIZE";
    private static final int REQ_PERM = 1, REQ_SPEECH = 2;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return;
        String a = getIntent() == null ? null : getIntent().getAction();
        if (ACT_RECOGNIZE.equals(a)) {
            String lang = getIntent().getStringExtra("lang");
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang == null ? "vi-VN" : lang);
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói để nhập chữ");
            try { startActivityForResult(i, REQ_SPEECH); }
            catch (Throwable t) { Toast.makeText(this, "Máy chưa có ứng dụng nhận giọng nói. Hãy cài/bật \"Google\" hoặc \"Speech Recognition & Synthesis\".", Toast.LENGTH_LONG).show(); finish(); }
        } else {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERM);
            else finish();
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        boolean ok = r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        Toast.makeText(this, ok ? "Đã cho phép micro — quay lại chạm 🎤 để nói" : "Chưa có quyền micro: vào Cài đặt > Ứng dụng > Bàn phím BS Việt > Quyền", Toast.LENGTH_LONG).show();
        BsIME.voiceReady = ok;
        finish();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_SPEECH && res == RESULT_OK && data != null) {
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) BsIME.pendingVoice = r.get(0);
        }
        finish();
    }
}
