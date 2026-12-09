package com.rattle.ext;

import java.util.HashMap;
import java.util.Map;

/** Tiny i18n table: English, Hindi, Telugu. Language chosen in Rattle+ settings. */
public final class Str {
    public static String lang = "en";
    private static final Map<String, String[]> M = new HashMap<>();

    private static void p(String k, String en, String hi, String te) { M.put(k, new String[]{en, hi, te}); }

    static {
        p("app", "Rattle+", "Rattle+", "Rattle+");
        p("history", "History & Edit", "इतिहास व संपादन", "చరిత్ర & సవరణ");
        p("reports", "Reports (PDF / Excel)", "रिपोर्ट (PDF / Excel)", "నివేదికలు (PDF / Excel)");
        p("reminders", "Bills & Reminders", "बिल व रिमाइंडर", "బిల్లులు & రిమైండర్లు");
        p("backup", "Backup & Restore", "बैकअप व रिस्टोर", "బ్యాకప్ & రీస్టోర్");
        p("sync", "Google Drive Sync", "Google Drive सिंक", "Google Drive సింక్");
        p("shake", "Shake & Voice", "शेक व आवाज़", "షేక్ & వాయిస్");
        p("battery", "Battery & Phone Setup", "बैटरी व फ़ोन सेटअप", "బ్యాటరీ & ఫోన్ సెటప్");
        p("settings", "Rattle+ Settings", "Rattle+ सेटिंग्स", "Rattle+ సెట్టింగ్‌లు");
        p("legacy", "Old Journal & Trace (v2.1)", "पुराना जर्नल व ट्रेस", "పాత జర్నల్ & ట్రేస్");
        p("splits", "Split with Friends", "दोस्तों के साथ बाँटें", "స్నేహితులతో పంచుకోండి");
        p("crash", "Share crash log", "क्रैश लॉग भेजें", "క్రాష్ లాగ్ పంపండి");
        p("month_total", "Spent this month", "इस महीने खर्च", "ఈ నెల ఖర్చు");
        p("today", "Today", "आज", "ఈరోజు");
        p("income", "Income", "आय", "ఆదాయం");
        p("savings", "Net savings", "शुद्ध बचत", "నికర పొదుపు");
        p("budget_left", "Budget left", "बचा बजट", "మిగిలిన బడ్జెట్");
        p("add", "Add", "जोड़ें", "జోడించు");
        p("add_income", "Add income", "आय जोड़ें", "ఆదాయం జోడించు");
        p("save", "Save", "सेव", "సేవ్");
        p("delete", "Delete", "हटाएँ", "తొలగించు");
        p("cancel", "Cancel", "रद्द", "రద్దు");
        p("amount", "Amount", "राशि", "మొత్తం");
        p("note", "Note / merchant", "नोट / दुकान", "నోట్ / వ్యాపారి");
        p("category", "Category", "श्रेणी", "వర్గం");
        p("wallet", "Wallet", "वॉलेट", "వాలెట్");
        p("date", "Date", "तारीख", "తేదీ");
        p("trip", "Trip / event tag", "ट्रिप / इवेंट टैग", "ట్రిప్ / ఈవెంట్ ట్యాగ్");
        p("split", "Split with (name:amount, …)", "बाँटें (नाम:राशि, …)", "పంచుకోండి (పేరు:మొత్తం, …)");
        p("receipt", "Receipt photo", "रसीद फ़ोटो", "రసీదు ఫోటో");
        p("search", "Search merchant / note", "खोजें", "వెతకండి");
        p("pdf_month", "Monthly PDF", "मासिक PDF", "నెలవారీ PDF");
        p("pdf_year", "Year-end PDF", "वार्षिक PDF", "వార్షిక PDF");
        p("pdf_trip", "Trip PDF", "ट्रिप PDF", "ట్రిప్ PDF");
        p("csv", "CSV", "CSV", "CSV");
        p("xlsx", "Excel", "Excel", "Excel");
        p("by_category", "Spending by category", "श्रेणी अनुसार खर्च", "వర్గం వారీగా ఖర్చు");
        p("by_day", "Daily spending", "दैनिक खर्च", "రోజువారీ ఖర్చు");
        p("by_wallet", "By wallet", "वॉलेट अनुसार", "వాలెట్ వారీగా");
        p("budget_vs", "Budget vs actual", "बजट बनाम वास्तविक", "బడ్జెట్ vs వాస్తవం");
        p("transactions", "Transactions", "लेन-देन", "లావాదేవీలు");
        p("top_merchants", "Top merchants", "शीर्ष दुकानें", "టాప్ వ్యాపారులు");
        p("add_expense", "Add expense", "खर्च जोड़ें", "ఖర్చు జోడించు");
        p("more_edit", "More / Edit", "और / संपादित करें", "మరిన్ని / సవరించు");
        p("atm_section", "ATM withdrawals (moved to cash, not counted as spending)", "एटीएम निकासी (नकद में, खर्च में नहीं गिनी गई)", "ఏటీఎం విత్‌డ్రాలు (నగదుకు, ఖర్చులో లెక్కించలేదు)");
        p("biggest", "Biggest expenses", "सबसे बड़े खर्च", "అతిపెద్ద ఖర్చులు");
        p("trend", "12-month trend", "12 महीने का रुझान", "12 నెలల ధోరణి");
        p("atm_banner", "ATM withdrawals counted as spending: %d. Tap to move them to Cash.", "ATM निकासी खर्च में गिनी गई: %d. कैश में ले जाने हेतु टैप करें।", "ATM విత్‌డ్రాలు ఖర్చుగా లెక్కించబడ్డాయి: %d. క్యాష్‌కు మార్చడానికి నొక్కండి.");
        p("paid", "Paid ✓", "भुगतान ✓", "చెల్లించారు ✓");
        p("due_tomorrow", "Due tomorrow: %s ₹%s", "कल देय: %s ₹%s", "రేపు చెల్లించాలి: %s ₹%s");
        p("budget_alert", "You've used %d%% of your %s budget", "आपने %2$s बजट का %1$d%% उपयोग किया", "మీరు %2$s బడ్జెట్‌లో %1$d%% వాడారు");
        p("unusual", "Unusual: ₹%s at %s (%.1f× your normal)", "असामान्य: %2$s पर ₹%1$s (%3$.1f× सामान्य)", "అసాధారణం: %2$s వద్ద ₹%1$s (%3$.1f× సాధారణం)");
        p("report_ready", "Your %s report is ready", "आपकी %s रिपोर्ट तैयार है", "మీ %s నివేదిక సిద్ధంగా ఉంది");
        p("quick_log", "Type \"120 lunch\" to log", "लिखें \"120 lunch\"", "\"120 lunch\" టైప్ చేయండి");
        p("logged", "Logged ₹%s · %s", "दर्ज ₹%s · %s", "నమోదు ₹%s · %s");
        p("cat_food", "Food", "खाना", "ఆహారం");
        p("cat_transport", "Transport", "यातायात", "రవాణా");
        p("cat_shopping", "Shopping", "खरीदारी", "షాపింగ్");
        p("cat_bills", "Bills", "बिल", "బిల్లులు");
        p("cat_health", "Health", "स्वास्थ्य", "ఆరోగ్యం");
        p("cat_fun", "Fun", "मनोरंजन", "వినోదం");
        p("cat_other", "Other", "अन्य", "ఇతర");
    }

    public static String t(String k) {
        String[] v = M.get(k);
        if (v == null) return k;
        int i = "hi".equals(lang) ? 1 : "te".equals(lang) ? 2 : 0;
        return v[i];
    }

    public static String f(String k, Object... a) { return String.format(t(k), a); }
}
