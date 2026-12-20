package org.velddev.create_hydraulic_coupling;

import net.createmod.catnip.lang.LangBuilder;
import net.createmod.catnip.lang.LangNumberFormat;

/** Lang helpers scoped to this mod: {@code translate("x")} reads {@code create_hydraulic_coupling.x}. */
public final class ModLang {

    public static LangBuilder builder() {
        return new LangBuilder(Main.MODID);
    }

    public static LangBuilder translate(String key, Object... args) {
        return builder().translate(key, args);
    }

    public static LangBuilder text(String text) {
        return builder().text(text);
    }

    public static LangBuilder number(double value) {
        return builder().text(LangNumberFormat.format(value));
    }

    private ModLang() {}
}
