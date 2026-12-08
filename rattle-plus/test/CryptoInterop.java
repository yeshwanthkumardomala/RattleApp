import com.rattle.ext.Crypto;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

/** Helper for tests/web_crypto_compat.test.js: the same gzip+encrypt steps as Backup.create/open. */
public class CryptoInterop {
    public static void main(String[] a) throws Exception {
        char[] pw = a[2].toCharArray();
        if (a[0].equals("encrypt")) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            GZIPOutputStream z = new GZIPOutputStream(b); z.write(Files.readAllBytes(Paths.get(a[1]))); z.close();
            Files.write(Paths.get(a[3]), Crypto.encrypt(b.toByteArray(), pw));
        } else {
            try {
                byte[] gz = Crypto.decrypt(Files.readAllBytes(Paths.get(a[1])), pw);
                GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(gz));
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                System.out.print(new String(o.toByteArray(), "UTF-8"));
            } catch (SecurityException e) { System.out.print("WRONG_PASSWORD"); }
        }
    }
}
