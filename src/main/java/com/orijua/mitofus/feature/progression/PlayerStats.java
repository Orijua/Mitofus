package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Persistent Mitofus progression of one player. Immutable: every change returns a new copy,
 * which is then stored with {@code player.setData(...)} (that call also syncs it to the client).
 *
 * @param startingPoints the starting points this character has received, so a raise of the data's number reaches it only once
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
        int startingPoints) {
    /** The starting points of every character saved before {@code starting_points} was. */
    public static final int LEGACY_STARTING_POINTS = 2;

    /** A new character with the default starting points; the game uses {@link #starting} with the data's balance. */
    public static final PlayerStats DEFAULT = starting(com.orijua.mitofus.core.config.Balance.DEFAULT);

    /** A new character: level 1, no XP, the balance's starting points and no stat raised. */
    public static PlayerStats starting(com.orijua.mitofus.core.config.Balance balance) {
        return new PlayerStats(1, 0, balance.startingStatPoints(), 0, 0, 0, 0, 0, 0, balance.startingStatPoints());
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
            Codec.INT.optionalFieldOf("starting_points", LEGACY_STARTING_POINTS).forGetter(PlayerStats::startingPoints)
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
                smithingXp, startingPoints);
    }

    public PlayerStats withProgress(int level, int xp, int freePoints) {
        return new PlayerStats(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, startingPoints);
    }

    public PlayerStats withSmithingXp(int smithingXp) {
        return new PlayerStats(level, xp, freePoints, strength, stamina, agility, intelligence, dexterity, smithingXp, startingPoints);
    }

    /** The points {@code starting} gives over those this character already received are now free points too; the same instance if none are missing. */
    public PlayerStats withStartingPoints(int starting) {
        if (starting <= startingPoints) {
            return this;
        }
        int free = (int) Math.min(Integer.MAX_VALUE, (long) freePoints + starting - startingPoints);
        return new PlayerStats(level, xp, free, strength, stamina, agility, intelligence, dexterity, smithingXp, starting);
    }

    public int smithingLevel() {
        return ProgressionRules.smithingLevel(smithingXp);
    }
}
