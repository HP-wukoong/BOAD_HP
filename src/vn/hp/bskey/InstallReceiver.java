package vn.hp.bskey;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Nhan ket qua cai dat ban cap nhat */
public class InstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        int st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { c.startActivity(confirm); } catch (Throwable t) { Toast.makeText(c, "Mở cài đặt bàn phím để xác nhận cập nhật", Toast.LENGTH_LONG).show(); }
            }
        } else if (st == PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(c, "Đã cập nhật Bàn phím BS Việt", Toast.LENGTH_SHORT).show();
        } else {
            String m = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(c, "Cập nhật thất bại: " + (m == null ? st : m), Toast.LENGTH_LONG).show();
        }
    }
}
