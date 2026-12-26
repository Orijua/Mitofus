package com.orijua.mitofus.feature.quest.client;

import com.google.gson.JsonObject;
import com.orijua.mitofus.lang.LangFiles;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The Quests tab builds its empty texts from the section, so the check for literal keys does not see them. */
class QuestsTabTextTest {

    @ParameterizedTest
    @ValueSource(strings = {"en_us.json", "es_es.json"})
    void everySectionHasItsEmptyText(String file) {
        JsonObject lang = LangFiles.load(file);
        List<String> missing = Arrays.stream(QuestsTab.Section.values()).map(QuestsTab.Section::emptyKey)
                .filter(key -> !lang.has(key)).toList();
        assertEquals(List.of(), missing, "Missing in " + file);
    }
}
