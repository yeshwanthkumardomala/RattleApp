package com.rattle.ext;

public class LegacyActivity extends Base {
    @Override protected void build() {
        title(Str.t("legacy"));
        button(root, "Export as Markdown", v -> bg(() -> {
            try { Share.file(this, Legacy.export(this), "text/markdown"); } catch (java.io.IOException e) { throw new RuntimeException(e); }
        }, null));
        root.addView(text(Legacy.markdown(this), 13, TEXT, false));
    }
}
