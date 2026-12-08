import com.rattle.ext.*;
import java.util.Random;

/** Plain-JVM tests for Rattle+ pure logic. Run: java -cp ... Tests */
public class Tests {
    static int pass, fail;

    static void check(String name, boolean ok) {
        if (ok) pass++; else { fail++; System.out.println("FAIL: " + name); }
    }

    /** Simulated raw accelerometer at 50 Hz: gravity on Z + noise + optional flick pulses on X. */
    static int runAccel(ShakeDetector d, double[][] pulses, double noise, double walkAmp, double secs, long seed) {
        Random r = new Random(seed);
        int fires = 0;
        for (int i = 0; i < secs * 50; i++) {
            long t = i * 20L;
            double x = r.nextGaussian() * noise, y = r.nextGaussian() * noise, z = 9.81 + r.nextGaussian() * noise;
            // walking/running: ~2 Hz vertical bounce
            z += walkAmp * Math.sin(2 * Math.PI * 2.0 * t / 1000.0);
            y += walkAmp * 0.5 * Math.sin(2 * Math.PI * 1.0 * t / 1000.0);
            for (double[] p : pulses) { // p = {startMs, amplitude, axis}
                double dt = t - p[0];
                if (dt >= 0 && dt < 200) {
                    double v = p[1] * Math.sin(2 * Math.PI * dt / 200.0); // + then - : a reversal within ~100ms
                    if (p[2] == 0) x += v; else if (p[2] == 1) y += v; else z += v;
                }
            }
            if (d.onAccel((float) x, (float) y, (float) z, t)) fires++;
        }
        return fires;
    }

    public static void main(String[] a) throws Exception {
        // ---- gesture ----
        ShakeDetector d = new ShakeDetector();
        check("double flick fires once", runAccel(d, new double[][]{{2000, 30, 0}, {2450, 30, 0}}, 0.3, 0, 5, 1) == 1);
        d = new ShakeDetector();
        check("single flick does not fire", runAccel(d, new double[][]{{2000, 30, 0}}, 0.3, 0, 5, 2) == 0);
        d = new ShakeDetector();
        check("flicks too far apart do not fire", runAccel(d, new double[][]{{2000, 30, 0}, {3500, 30, 0}}, 0.3, 0, 6, 3) == 0);
        d = new ShakeDetector();
        check("phone at rest never fires", runAccel(d, new double[][]{}, 0.4, 0, 60, 4) == 0);
        d = new ShakeDetector();
        check("walking never fires", runAccel(d, new double[][]{}, 0.8, 4.0, 120, 5) == 0);
        d = new ShakeDetector(); d.threshold = ShakeDetector.SENS[2];
        check("brisk walking, high sensitivity, never fires", runAccel(d, new double[][]{}, 1.0, 7.0, 120, 6) == 0);
        d = new ShakeDetector();
        int cont = 0; double[][] many = new double[20][]; for (int i = 0; i < 20; i++) many[i] = new double[]{1000 + i * 210, 30, 0};
        cont = runAccel(d, many, 0.3, 0, 8, 7);
        check("continuous shaking fires at most once (cooldown)", cont <= 1);
        d = new ShakeDetector(); d.threshold = ShakeDetector.SENS[0];
        check("firm setting ignores light flick", runAccel(d, new double[][]{{2000, 18, 0}, {2450, 18, 0}}, 0.3, 0, 5, 8) == 0);
        d = new ShakeDetector(); d.threshold = ShakeDetector.SENS[2];
        check("light setting catches light flick", runAccel(d, new double[][]{{2000, 18, 0}, {2450, 18, 0}}, 0.3, 0, 5, 9) == 1);
        d = new ShakeDetector(); d.style = ShakeDetector.STYLE_CHOP;
        check("chop style fires on X chops", runAccel(d, new double[][]{{2000, 30, 0}, {2450, 30, 0}}, 0.3, 0, 5, 10) == 1);
        d = new ShakeDetector(); d.style = ShakeDetector.STYLE_CHOP;
        check("chop style ignores Z flicks", runAccel(d, new double[][]{{2000, 30, 2}, {2450, 30, 2}}, 0.3, 0, 5, 11) == 0);
        d = new ShakeDetector();
        check("double flick on Y axis also fires", runAccel(d, new double[][]{{2000, 30, 1}, {2500, 30, 1}}, 0.3, 0, 5, 12) == 1);
        d = new ShakeDetector();
        check("two gestures 4s apart fire twice", runAccel(d, new double[][]{{2000, 30, 0}, {2450, 30, 0}, {6000, 30, 0}, {6450, 30, 0}}, 0.3, 0, 9, 13) == 2);
        // twist (gyro)
        d = new ShakeDetector(); d.style = ShakeDetector.STYLE_TWIST;
        int tf = 0;
        for (int i = 0; i < 250; i++) {
            long t = i * 20L; double gy = 0;
            for (long s : new long[]{2000, 2450}) { double dt = t - s; if (dt >= 0 && dt < 200) gy += 9 * Math.sin(2 * Math.PI * dt / 200.0); }
            if (d.onGyro(0, (float) gy, 0, t)) tf++;
        }
        check("twist fires once with gyro", tf == 1);

        // ---- quick parse ----
        Db.Expense e = QuickParse.simple("120 lunch");
        check("120 lunch amount", e != null && e.amount == 120);
        check("120 lunch category", e != null && "FOOD".equals(e.category));
        e = QuickParse.simple("spent Rs 1,250.50 on petrol");
        check("1,250.50 petrol", e != null && Math.abs(e.amount - 1250.5) < 1e-9 && "TRANSPORT".equals(e.category));
        e = QuickParse.simple("₹499 netflix");
        check("rupee sign + subscription", e != null && e.amount == 499 && "BILLS".equals(e.category));
        check("no amount -> null", QuickParse.simple("hello there") == null);

        // ---- atm ----
        Db.Expense atm = new Db.Expense(); atm.merchant = "ATM WDL SBI MG Road";
        check("ATM detected", Atm.isAtm(atm));
        Db.Expense notAtm = new Db.Expense(); notAtm.merchant = "Batman toys";
        check("batman is not ATM", !Atm.isAtm(notAtm));

        // ---- splits ----
        String s = Splits.fromText("Ravi:200, Sita : 150.5, bad");
        check("split parse", Splits.parse(s).size() == 2 && Splits.parse(s).get("Sita") == 150.5);
        check("split settle", Splits.parse(Splits.settle(s, "Ravi")).containsKey("Ravi!"));

        // ---- csv safety ----
        check("formula neutralised", Exporter.safe("=HYPERLINK(1)").startsWith("'"));
        check("normal text unchanged", Exporter.safe("Lunch").equals("Lunch"));
        check("xlsx col names", "A".equals(callCol(0)) && "Z".equals(callCol(25)) && "AA".equals(callCol(26)));

        // ---- crypto (same format as PC web app) ----
        byte[] blob = Crypto.encrypt("secret ledger ₹".getBytes("UTF-8"), "correct horse".toCharArray());
        check("decrypt roundtrip", new String(Crypto.decrypt(blob, "correct horse".toCharArray()), "UTF-8").equals("secret ledger ₹"));
        boolean wrong = false;
        try { Crypto.decrypt(blob, "nope".toCharArray()); } catch (SecurityException x) { wrong = true; }
        check("wrong password rejected", wrong);
        byte[] k1 = Crypto.key("pw".toCharArray(), new byte[16]);
        byte[] k2 = callPbkdf2("pw".getBytes("UTF-8"), new byte[16]);
        check("PBKDF2 fallback == JCE", java.util.Arrays.equals(k1, k2));

        // ---- report math ----
        long[] r = Report.monthRange(2026, 1);
        check("Feb 2026 has 28 days", Report.daysIn(2026, 1) == 28 && r[1] - r[0] == 28L * 24 * 3600 * 1000);

        // ---- reports (v2.7Ct) ----
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"));
        long d0 = Report.monthRange(2026, 11)[0];
        java.util.List<Db.Expense> L = new java.util.ArrayList<>();
        L.add(mk(100, "FOOD", "Cash", "Swiggy", d0));
        L.add(mk(300, "TRANSPORT", "HDFC", "Uber", d0 + 86400_000L * 9));
        L.add(mk(50, "FOOD", "Cash", "Swiggy", d0 + 86400_000L * 9 + 5));
        L.add(mk(20, "weird", null, "", d0 + 86400_000L * 30 + 3600_000L * 23));
        check("total", Report.total(L) == 470);
        java.util.Map<String, Double> bc = Report.byCategory(L);
        check("byCategory sorted desc", "TRANSPORT".equals(bc.keySet().iterator().next()) && bc.get("FOOD") == 150);
        check("unknown category -> OTHER", bc.get("OTHER") == 20);
        check("byWallet null wallet bucket", Report.byWallet(L).get("—") == 20);
        check("byMerchant groups", Report.byMerchant(L).get("Swiggy") == 150);
        double[] bd = Report.byDay(L, 2026, 11);
        check("byDay length 31 and buckets", bd.length == 31 && bd[0] == 100 && bd[9] == 350 && bd[30] == 20);
        check("byMonth", Report.byMonth(L, 2026)[11] == 470);
        check("biggest", Report.biggest(L, 2).get(0).amount == 300 && Report.biggest(L, 10).size() == 4);
        check("year range 365 days", Report.yearRange(2026)[1] - Report.yearRange(2026)[0] == 365L * 86400_000L);
        check("leap Feb", Report.daysIn(2028, 1) == 29);
        long[] dr = Report.dayRange(d0 + 3600_000L * 15);
        check("dayRange midnight..midnight", dr[0] == d0 && dr[1] - dr[0] == 86400_000L);

        // ---- splits text ----
        check("split toText", "Ravi:300, Sita:200.50".equals(Splits.toText(Splits.fromText("Ravi:300, Sita:200.5"))));
        check("split toText null", "".equals(Splits.toText(null)));
        check("split strips separators", Splits.parse(Splits.fromText("A;=b:10")).containsKey("Ab"));
        check("settled flag", Splits.k("Ravi!") && !Splits.k("Ravi"));

        // ---- category guess ----
        check("guess swiggy", "FOOD".equals(Cat.guess("Swiggy order")));
        check("guess fastag", "TRANSPORT".equals(Cat.guess("FASTag toll")));
        check("guess jio", "BILLS".equals(Cat.guess("Jio recharge")));
        check("guess apollo", "HEALTH".equals(Cat.guess("Apollo pharmacy")));
        check("guess null", "OTHER".equals(Cat.guess(null)));

        // ---- languages: every string exists in Hindi and Telugu ----
        for (String lg : new String[]{"hi", "te"}) {
            Str.lang = lg;
            boolean allTranslated = true;
            for (String k : Cat.KEYS) { String v = Cat.label(k); if (v.startsWith("cat_") || v.matches("[A-Za-z ]+")) allTranslated = false; }
            check("category labels translated (" + lg + ")", allTranslated);
        }
        Str.lang = "en";
        check("missing key falls back to key", "no_such_key".equals(Str.t("no_such_key")));

        // ---- quick parse edge cases ----
        Db.Expense q = QuickParse.simple("lunch 120");
        check("amount after words", q != null && q.amount == 120);
        q = QuickParse.simple("INR 45.75 tea");
        check("INR prefix + decimals", q != null && Math.abs(q.amount - 45.75) < 1e-9);
        check("zero amount rejected", QuickParse.simple("0 lunch") == null);

        // ---- atm variants ----
        Db.Expense a2 = new Db.Expense(); a2.note = "NWD-1234 cash";
        check("NWD is ATM", Atm.isAtm(a2));
        Db.Expense a3 = new Db.Expense(); a3.merchant = "Batmobile Atmosphere cafe";
        check("atmosphere is not ATM", !Atm.isAtm(a3));

        System.out.println("PASS " + pass + " / FAIL " + fail);
        if (fail > 0) System.exit(1);
    }

    static Db.Expense mk(double amt, String cat, String wallet, String merchant, long ts) {
        Db.Expense e = new Db.Expense(); e.amount = amt; e.category = cat; e.walletName = wallet; e.merchant = merchant; e.ts = ts; return e;
    }

    static String callCol(int i) throws Exception {
        java.lang.reflect.Method m = Exporter.class.getDeclaredMethod("col", int.class); m.setAccessible(true); return (String) m.invoke(null, i);
    }

    static byte[] callPbkdf2(byte[] pw, byte[] salt) throws Exception {
        Class<?> k = Class.forName("com.rattle.ext.Pbkdf2");
        java.lang.reflect.Method m = k.getDeclaredMethod("sha256", byte[].class, byte[].class, int.class, int.class); m.setAccessible(true);
        return (byte[]) m.invoke(null, pw, salt, Crypto.ITER, 32);
    }
}
