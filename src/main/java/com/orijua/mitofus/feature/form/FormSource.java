package com.orijua.mitofus.feature.form;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * How a form is obtained: just by reaching its class level, by finishing the grade quest of that level, or ({@code final_class})
 * by finishing the unlock quest of a final class and holding that final class (see {@link FinalClassAccess}).
 */
public enum FormSource implements StringRepresentable {
    LEVEL("level"),
    GRADE_QUEST("grade_quest"),
    FINAL_CLASS("final_class");

    public static final Codec<FormSource> CODEC = StringRepresentable.fromEnum(FormSource::values);

    private final String serialized;

    FormSource(String serialized) {
        this.serialized = serialized;
    }

    @Override
    public String getSerializedName() {
        return serialized;
    }
}
