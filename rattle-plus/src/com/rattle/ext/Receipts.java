package com.rattle.ext;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Receipt photos stored privately in files/receipts, downscaled to save space. */
public final class Receipts {
    /** Downsampled image no larger than ~maxPx on its long side. */
    public static Bitmap preview(String path, int maxPx) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(path, o);
            int s = 1; while (Math.max(o.outWidth, o.outHeight) / s > maxPx) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = s; return BitmapFactory.decodeFile(path, o2);
        } catch (Throwable t) { return null; }
    }

    public static String save(Context c, Uri src, String uuid) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            InputStream in = c.getContentResolver().openInputStream(src); BitmapFactory.decodeStream(in, null, o); in.close();
            int s = 1; while (Math.max(o.outWidth, o.outHeight) / s > 1600) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options(); o2.inSampleSize = s;
            in = c.getContentResolver().openInputStream(src); Bitmap b = BitmapFactory.decodeStream(in, null, o2); in.close();
            File d = new File(c.getFilesDir(), "receipts"); d.mkdirs();
            File f = new File(d, uuid + ".jpg");
            FileOutputStream out = new FileOutputStream(f); b.compress(Bitmap.CompressFormat.JPEG, 80, out); out.close();
            return f.getAbsolutePath();
        } catch (Exception e) { Ext.log(c, e); return null; }
    }
}
