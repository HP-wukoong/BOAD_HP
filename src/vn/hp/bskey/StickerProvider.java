package vn.hp.bskey;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Cap nhan dan (chi doc) cho ung dung nhan qua commitContent / bo nho tam. */
public class StickerProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    private File file(Uri u) throws FileNotFoundException {
        List<String> seg = u.getPathSegments();
        if (seg.size() != 2 || !("s".equals(seg.get(0)) || "g".equals(seg.get(0))) || !StickerStore.validName(seg.get(1))) throw new FileNotFoundException(String.valueOf(u));
        File f = new File("g".equals(seg.get(0)) ? StickerStore.gifDir(getContext()) : StickerStore.dir(getContext()), seg.get(1));
        if (!f.isFile()) throw new FileNotFoundException(f.getName());
        return f;
    }

    @Override public String getType(Uri u) {
        List<String> seg = u.getPathSegments();
        return seg.size() == 2 ? StickerStore.mime(seg.get(1)) : null;
    }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        if (mode != null && (mode.contains("w") || mode.contains("t"))) throw new SecurityException("read-only");
        return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri u, String[] proj, String sel, String[] args, String sort) {
        File f;
        try { f = file(u); } catch (FileNotFoundException e) { return null; }
        if (proj == null) proj = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(proj, 1);
        Object[] row = new Object[proj.length];
        for (int i = 0; i < proj.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(proj[i])) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(proj[i])) row[i] = f.length();
            else if ("mime_type".equals(proj[i])) row[i] = StickerStore.mime(f.getName());
        }
        c.addRow(row);
        return c;
    }

    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
