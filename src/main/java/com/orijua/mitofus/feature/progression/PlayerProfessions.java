package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The XP a player has earned in each profession and which ones are masteries. Only {@link ProfessionService} writes it. Ids the data no
 * longer has are kept. The blacksmith's XP is not here: it stays in {@link PlayerStats#smithingXp}; its mastery is.
 *
 * @param xp             XP by profession id; one with no entry has none yet
 * @param masteries      the professions that are masteries now, in the order they were taken
 * @param legendary      the legendary forms earned (Heir of Sancho II), kept for good whether or not their profession is a mastery now
 * @param masteryChanges how many times a mastery was changed for another; the first ones are free
 */
public record PlayerProfessions(Map<ResourceLocation, Integer> xp, List<ResourceLocation> masteries, List<ResourceLocation> legendary,
                                int masteryChanges) {
    public static final PlayerProfessions EMPTY = new PlayerProfessions(Map.of());

    public static final Codec<PlayerProfessions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(0, Integer.MAX_VALUE)).optionalFieldOf("xp", Map.of())
                    .forGetter(PlayerProfessions::xp),
            ResourceLocation.CODEC.listOf().optionalFieldOf("masteries", List.of()).forGetter(PlayerProfessions::masteries),
            ResourceLocation.CODEC.listOf().optionalFieldOf("legendary", List.of()).forGetter(PlayerProfessions::legendary),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("mastery_changes", 0).forGetter(PlayerProfessions::masteryChanges)
    ).apply(instance, PlayerProfessions::new));

    public static final StreamCodec<ByteBuf, PlayerProfessions> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public PlayerProfessions {
        xp = Map.copyOf(xp);
        masteries = List.copyOf(masteries);
        legendary = List.copyOf(legendary);
    }

    /** Only XP, with no mastery: what a save from before the masteries reads as. */
    public PlayerProfessions(Map<ResourceLocation, Integer> xp) {
        this(xp, List.of(), List.of(), 0);
    }

    public int xp(ResourceLocation profession) {
        return xp.getOrDefault(profession, 0);
    }

    public boolean mastered(ResourceLocation profession) {
        return masteries.contains(profession);
    }

    /** {@code amount} more XP, stopping at {@code limit}. XP already past the limit stays as it is; the same instance if nothing is added. */
    public PlayerProfessions addXp(ResourceLocation profession, int amount, int limit) {
        int before = xp(profession);
        if (amount <= 0 || before >= limit) {
            return this;
        }
        return withXp(profession, (int) Math.min(limit, (long) before + amount));
    }

    public PlayerProfessions withXp(ResourceLocation profession, int value) {
        Map<ResourceLocation, Integer> copy = new HashMap<>(xp);
        copy.put(profession, value);
        return new PlayerProfessions(copy, masteries, legendary, masteryChanges);
    }

    /** {@code profession} takes a free place. */
    public PlayerProfessions withMastery(ResourceLocation profession) {
        return mastered(profession) ? this : new PlayerProfessions(xp, added(masteries, profession), legendary, masteryChanges);
    }

    /** {@code profession} takes the place of {@code leaving}, which keeps its XP; it counts as a change. */
    public PlayerProfessions withChangedMastery(ResourceLocation leaving, ResourceLocation profession) {
        return new PlayerProfessions(xp, masteries.stream().map(held -> held.equals(leaving) ? profession : held).toList(), legendary,
                masteryChanges == Integer.MAX_VALUE ? masteryChanges : masteryChanges + 1);
    }

    public PlayerProfessions withLegendary(ResourceLocation form) {
        return legendary.contains(form) ? this : new PlayerProfessions(xp, masteries, added(legendary, form), masteryChanges);
    }

    /** No mastery and no change used; the XP and the legendary forms stay. */
    public PlayerProfessions withoutMasteries() {
        return new PlayerProfessions(xp, List.of(), legendary, 0);
    }

    private static List<ResourceLocation> added(List<ResourceLocation> list, ResourceLocation id) {
        List<ResourceLocation> copy = new ArrayList<>(list);
        copy.add(id);
        return copy;
    }
}
