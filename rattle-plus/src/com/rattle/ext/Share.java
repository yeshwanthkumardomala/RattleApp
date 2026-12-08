package com.rattle.ext;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.io.File;

/** Share files through the app's existing (non-exported) FileProvider. */
public final class Share {
    public static Uri uri(Context c, File f) {
        String root;
        String path = f.getAbsolutePath();
        if (path.startsWith(new File(c.getCacheDir(), "plus").getAbsolutePath())) root = "plus";
        else if (path.startsWith(new File(c.getFilesDir(), "receipts").getAbsolutePath())) root = "receipts";
        else if (path.startsWith(new File(c.getFilesDir(), "logs").getAbsolutePath())) root = "logs";
        else throw new IllegalArgumentException("not shareable: " + f);
        return Uri.parse("content://" + c.getPackageName() + ".fileprovider/" + root + "/" + Uri.encode(f.getName()));
    }

    public static void file(Context c, File f, String mime) {
        if (f == null || !f.exists()) return;
        Uri u = uri(c, f);
        Intent s = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        s.setClipData(ClipData.newRawUri(f.getName(), u));
        Intent v = new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent ch = Intent.createChooser(s, f.getName()).putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{v})
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        c.startActivity(ch);
    }

    public static void text(Context c, String body) {
        c.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
