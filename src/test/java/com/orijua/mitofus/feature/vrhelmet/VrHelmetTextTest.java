package com.orijua.mitofus.feature.vrhelmet;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class VrHelmetTextTest {
    @Test
    void clockWritesLatinDigitsWhateverTheLocale() {
        Locale previous = Locale.getDefault();
        try {
            for (Locale locale : new Locale[]{Locale.forLanguageTag("ar-EG"), Locale.forLanguageTag("hi-IN"), Locale.GERMANY}) {
                Locale.setDefault(locale);
                assertEquals("01:05", VrHelmetText.clock(65), locale.toString());
                assertEquals("1440:00", VrHelmetText.clock(86_400), locale.toString());
            }
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void clockWritesMinutesAndSeconds() {
        assertAll(
                () -> assertEquals("00:00", VrHelmetText.clock(0)),
                () -> assertEquals("00:59", VrHelmetText.clock(59)),
                () -> assertEquals("01:00", VrHelmetText.clock(60)),
                () -> assertEquals("09:59", VrHelmetText.clock(599)),
                () -> assertEquals("30:00", VrHelmetText.clock(1800)),
                () -> assertEquals("1440:00", VrHelmetText.clock(86_400)),
                () -> assertEquals("00:00", VrHelmetText.clock(-1)),
                () -> assertEquals("00:00", VrHelmetText.clock(Integer.MIN_VALUE)));
    }
}
