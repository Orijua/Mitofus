package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The tunable numbers of the training dummy.
 *
 * @param roundSeconds    how long one measured round lasts, pauses included
 * @param maxActiveRounds rounds that may run at once on the server; past it, blows land but are not measured
 * @param profiles        what a dummy can stand in for, in the order its owner goes through them; the first is the default
 */
public record TrainingBalance(int roundSeconds, int maxActiveRounds, List<Profile> profiles) {
    public static final int MAX_ROUND_SECONDS = 300;
    public static final int MAX_ACTIVE_ROUNDS = 1000;
    public static final int MAX_PROFILES = 16;

    /**
     * One thing to train against.
     *
     * @param id             its name in saves and in the language files ({@code training.mitofus.profile.<id>})
     * @param armor          armor points, 0 to 30
     * @param armorToughness armor toughness, 0 to 20
     * @param element        its defending element, if any; an element that does not exist counts as none
     */
    public record Profile(String id, double armor, double armorToughness, Optional<ResourceLocation> element) {
        public Profile {
            if (!id.matches("[a-z0-9_]+")) {
                throw new IllegalArgumentException("profile id must use only a-z, 0-9 and _: " + id);
            }
            if (!(armor >= 0 && armor <= 30)) {
                throw new IllegalArgumentException("armor must be between 0 and 30: " + armor);
            }
            if (!(armorToughness >= 0 && armorToughness <= 20)) {
                throw new IllegalArgumentException("armor_toughness must be between 0 and 20: " + armorToughness);
            }
        }

        public Component name() {
            return Component.translatableWithFallback("training.mitofus.profile." + id, id);
        }

        static final Codec<Profile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Profile::id),
                Codec.DOUBLE.optionalFieldOf("armor", 0.0).forGetter(Profile::armor),
                Codec.DOUBLE.optionalFieldOf("armor_toughness", 0.0).forGetter(Profile::armorToughness),
                ResourceLocation.CODEC.optionalFieldOf("element").forGetter(Profile::element)
        ).apply(instance, Profile::new));
    }

    public static final TrainingBalance DEFAULT = new TrainingBalance(15, 32, List.of(
            new Profile("neutral", 0, 0, Optional.empty()),
            new Profile("armored", 15, 0, Optional.empty()),
            new Profile("elemental", 0, 0, Optional.of(Mitofus.id("earth")))));

    public TrainingBalance {
        if (roundSeconds < 1 || roundSeconds > MAX_ROUND_SECONDS) {
            throw new IllegalArgumentException("round_seconds must be between 1 and " + MAX_ROUND_SECONDS + ": " + roundSeconds);
        }
        if (maxActiveRounds < 1 || maxActiveRounds > MAX_ACTIVE_ROUNDS) {
            throw new IllegalArgumentException("max_active_rounds must be between 1 and " + MAX_ACTIVE_ROUNDS + ": " + maxActiveRounds);
        }
        profiles = List.copyOf(profiles);
        if (profiles.isEmpty() || profiles.size() > MAX_PROFILES) {
            throw new IllegalArgumentException("profiles must have 1 to " + MAX_PROFILES + " entries: " + profiles.size());
        }
        Set<String> ids = new HashSet<>();
        for (Profile profile : profiles) {
            if (!ids.add(profile.id())) {
                throw new IllegalArgumentException("profile " + profile.id() + " is there twice");
            }
        }
    }

    /** The shape of {@code data/mitofus/mitofus/training_dummy/default.json}. */
    public static final Codec<TrainingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("round_seconds").forGetter(TrainingBalance::roundSeconds),
            BalanceData.WHOLE.fieldOf("max_active_rounds").forGetter(TrainingBalance::maxActiveRounds),
            Profile.CODEC.listOf().fieldOf("profiles").forGetter(TrainingBalance::profiles)
    ).apply(instance, TrainingBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile TrainingBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static TrainingBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.TRAINING_DUMMY, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(TrainingBalance balance, Runnable action) {
        TrainingBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    /** The profile called {@code id}, or the first one when the data no longer has it. */
    public Profile profile(String id) {
        return profiles.stream().filter(profile -> profile.id().equals(id)).findFirst().orElse(profiles.getFirst());
    }

    /** The profile after {@code id}, back to the first after the last. */
    public Profile after(String id) {
        return profiles.get((profiles.indexOf(profile(id)) + 1) % profiles.size());
    }

    public int roundTicks() {
        return roundSeconds * 20;
    }
}
