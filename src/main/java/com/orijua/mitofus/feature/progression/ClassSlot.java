package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

/**
 * A class placed in one of the player's class slots: it has its own level and XP (it starts at level 1 and gets the
 * same level XP the player earns while it sits in a slot), its own grade and the talent nodes bought in its tree (the free
 * root is not stored: it is always owned). {@code variant} is the bought skill-variant node the player chose to use (see
 * talent.SkillVariants); empty means the plain skills. It is optional in saves, so older saves load with no variant.
 */
public record ClassSlot(int slot, ResourceLocation classId, int classLevel, int classXp, ClassGrade grade,
                        List<ResourceLocation> talents, Optional<ResourceLocation> variant) {
    public static final Codec<ClassSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("slot").forGetter(ClassSlot::slot),
            ResourceLocation.CODEC.fieldOf("class").forGetter(ClassSlot::classId),
            Codec.INT.optionalFieldOf("class_level", 1).forGetter(ClassSlot::classLevel),
            Codec.INT.optionalFieldOf("class_xp", 0).forGetter(ClassSlot::classXp),
            ClassGrade.CODEC.optionalFieldOf("grade", ClassGrade.APPRENTICE).forGetter(ClassSlot::grade),
            ResourceLocation.CODEC.listOf().optionalFieldOf("talents", List.of()).forGetter(ClassSlot::talents),
            ResourceLocation.CODEC.optionalFieldOf("variant").forGetter(ClassSlot::variant)
    ).apply(instance, ClassSlot::new));

    public ClassSlot(int slot, ResourceLocation classId, int classLevel, int classXp, ClassGrade grade) {
        this(slot, classId, classLevel, classXp, grade, List.of());
    }

    public ClassSlot(int slot, ResourceLocation classId, int classLevel, int classXp, ClassGrade grade,
                     List<ResourceLocation> talents) {
        this(slot, classId, classLevel, classXp, grade, talents, Optional.empty());
    }

    /** A class just placed in {@code slot}: level 1, no XP, Apprentice. */
    public static ClassSlot fresh(int slot, ResourceLocation classId) {
        return new ClassSlot(slot, classId, 1, 0, ClassGrade.APPRENTICE);
    }

    /** The same branch moved to another slot index (a dormant branch coming back keeps everything else). */
    public ClassSlot inSlot(int newSlot) {
        return new ClassSlot(newSlot, classId, classLevel, classXp, grade, talents, variant);
    }

    public ClassSlot withProgress(int level, int xp) {
        return new ClassSlot(slot, classId, level, xp, grade, talents, variant);
    }

    public ClassSlot withGrade(ClassGrade newGrade) {
        return new ClassSlot(slot, classId, classLevel, classXp, newGrade, talents, variant);
    }

    /** The slot with these bought nodes; a chosen variant that is no longer bought is dropped (a refund clears it). */
    public ClassSlot withTalents(List<ResourceLocation> bought) {
        return new ClassSlot(slot, classId, classLevel, classXp, grade, List.copyOf(bought), variant.filter(bought::contains));
    }

    /** The slot using {@code node} as its skill variant, or the plain skills when empty. */
    public ClassSlot withVariant(Optional<ResourceLocation> node) {
        return new ClassSlot(slot, classId, classLevel, classXp, grade, talents, node);
    }
}
