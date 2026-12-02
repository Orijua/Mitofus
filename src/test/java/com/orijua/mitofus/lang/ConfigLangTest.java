package com.orijua.mitofus.lang;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonObject;
import com.orijua.mitofus.core.config.Config;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NeoForge's config screen names every option and section by its last path element,
 * {@code mitofus.configuration.<name>}, and shows {@code <name>.tooltip} as its help. Without them it shows the
 * raw key, so every option of both configs needs both in each language, and two options may not share a name.
 */
class ConfigLangTest {
    private static final String PREFIX = "mitofus.configuration.";
    private static final List<ModConfigSpec> SPECS = List.of(Config.SPEC);

    @Test
    void everyOptionAndSectionHasANameAndEveryOptionAHelpText() {
        TreeSet<String> missing = new TreeSet<>();
        for (String file : List.of("en_us.json", "es_es.json")) {
            JsonObject lang = LangFiles.load(file);
            for (ModConfigSpec spec : SPECS) {
                walk(spec.getSpec(), (name, isSection) -> {
                    if (!lang.has(PREFIX + name)) {
                        missing.add(file + ": " + PREFIX + name);
                    }
                    if (!isSection && !lang.has(PREFIX + name + ".tooltip")) {
                        missing.add(file + ": " + PREFIX + name + ".tooltip");
                    }
                });
            }
        }
        assertTrue(missing.isEmpty(), "Config keys without translation: " + missing);
    }

    @Test
    void noTwoOptionsShareAName() {
        Set<String> seen = new HashSet<>();
        TreeSet<String> repeated = new TreeSet<>();
        int[] options = {0};
        for (ModConfigSpec spec : SPECS) {
            walk(spec.getSpec(), (name, isSection) -> {
                if (!seen.add(name)) {
                    repeated.add(name);
                }
                if (!isSection) {
                    options[0]++;
                }
            });
        }
        // The config shrinks as its values move to JSON, so this only checks that the walk reaches the options at all.
        assertTrue(options[0] > 0, "The walk found no options: it is not reading the specs");
        assertTrue(repeated.isEmpty(), "These names would share one translation on the config screen: " + repeated);
    }

    /** An option that moved to JSON leaves no translation behind: every config key names something the specs still have. */
    @Test
    void noTranslationIsLeftForARemovedOption() {
        Set<String> names = new HashSet<>();
        for (ModConfigSpec spec : SPECS) {
            walk(spec.getSpec(), (name, isSection) -> names.add(name));
        }
        TreeSet<String> stale = new TreeSet<>();
        for (String file : List.of("en_us.json", "es_es.json")) {
            for (String key : LangFiles.load(file).keySet()) {
                if (key.startsWith(PREFIX)) {
                    String name = key.substring(PREFIX.length()).replaceFirst("\\.tooltip$", "");
                    if (!names.contains(name) && !name.equals("title") && !name.startsWith("section.")) {
                        stale.add(file + ": " + key);
                    }
                }
            }
        }
        assertTrue(stale.isEmpty(), "Translations of options that no longer exist: " + stale);
    }

    private interface Visitor {
        void visit(String name, boolean isSection);
    }

    private static void walk(UnmodifiableConfig config, Visitor visitor) {
        for (UnmodifiableConfig.Entry entry : config.entrySet()) {
            if (entry.getRawValue() instanceof UnmodifiableConfig section) {
                visitor.visit(entry.getKey(), true);
                walk(section, visitor);
            } else {
                visitor.visit(entry.getKey(), false);
            }
        }
    }
}
