package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Persistent Mitofus progression of one player. Immutable: every change returns a new copy,
 * which is then stored with {@code player.setData(...)} (that call also syncs it to the client).
 */
public record PlayerStats(
        int level,
        int xp,
        int freePoints,
        int strength,
        int stamina,
        int agility,
        int intelligence,
        int dexterity,
        int smithingXp,
        boolean freeRespecUsed) {

    /** Without the free respec flag: a character whose one free attribute respec is still available. */
    public PlayerStats(int level, int xp, int freePoints, int strength, int stamina, int agility, int intelligence, int dexterity,
                       int smithingXp) {
        this(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, false);
    }

    /** A new character with the default starting points; the game uses {@link #starting} with the data's balance. */
    public static final PlayerStats DEFAULT = starting(com.orijua.mitofus.core.config.Balance.DEFAULT);

    /** A new character: level 1, no XP, the balance's starting points and no stat raised. */
    public static PlayerStats starting(com.orijua.mitofus.core.config.Balance balance) {
        return new PlayerStats(1, 0, balance.startingStatPoints(), 0, 0, 0, 0, 0, 0);
    }

    public static final Codec<PlayerStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("level").forGetter(PlayerStats::level),
            Codec.INT.fieldOf("xp").forGetter(PlayerStats::xp),
            Codec.INT.fieldOf("free_points").forGetter(PlayerStats::freePoints),
            Codec.INT.fieldOf("strength").forGetter(PlayerStats::strength),
            Codec.INT.fieldOf("stamina").forGetter(PlayerStats::stamina),
            Codec.INT.fieldOf("agility").forGetter(PlayerStats::agility),
            Codec.INT.fieldOf("intelligence").forGetter(PlayerStats::intelligence),
            Codec.INT.fieldOf("dexterity").forGetter(PlayerStats::dexterity),
            Codec.INT.optionalFieldOf("smithing_xp", 0).forGetter(PlayerStats::smithingXp),
            // Missing in older saves: they get their free respec.
            Codec.BOOL.optionalFieldOf("free_respec_used", false).forGetter(PlayerStats::freeRespecUsed)
    ).apply(instance, PlayerStats::new));

    // Simple approach for a template: reuse the disk codec for the network.
    public static final StreamCodec<ByteBuf, PlayerStats> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public int get(StatType stat) {
        return switch (stat) {
            case STRENGTH -> strength;
            case STAMINA -> stamina;
            case AGILITY -> agility;
            case INTELLIGENCE -> intelligence;
            case DEXTERITY -> dexterity;
        };
    }

    public PlayerStats with(StatType stat, int value) {
        return new PlayerStats(level, xp, freePoints,
                stat == StatType.STRENGTH ? value : strength,
                stat == StatType.STAMINA ? value : stamina,
                stat == StatType.AGILITY ? value : agility,
                stat == StatType.INTELLIGENCE ? value : intelligence,
                stat == StatType.DEXTERITY ? value : dexterity,
                smithingXp, freeRespecUsed);
    }

    public PlayerStats withProgress(int level, int xp, int freePoints) {
        return new PlayerStats(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, freeRespecUsed);
    }

    public PlayerStats withSmithingXp(int smithingXp) {
        return new PlayerStats(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, freeRespecUsed);
    }

    /** The one free attribute respec of this character is spent. */
    public PlayerStats withFreeRespecUsed() {
        return new PlayerStats(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, true);
    }

    /** The attribute points spent on stats, which a respec gives back. */
    public int investedPoints() {
        int invested = 0;
        for (StatType stat : StatType.values()) {
            invested += get(stat);
        }
        return invested;
    }

    public int smithingLevel() {
        return ProgressionRules.smithingLevel(smithingXp);
    }
}
