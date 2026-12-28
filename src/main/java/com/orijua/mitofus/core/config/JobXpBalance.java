package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * How a job earns its own level, as written in {@code data/<namespace>/mitofus/job_xp/<job id>.json}. A job without this file has no
 * earned level. The blacksmith has none here on purpose: its level comes from the smithing XP every player has
 * ({@code progression.BlacksmithLevel}).
 *
 * @param xpPerLevelSquared total XP of level L is this times L squared (the smithing curve uses 10)
 * @param milestones        the levels the Profile marks, in ascending order; they give nothing by themselves
 * @param activities        the finished work that gives XP and how much each piece of it gives
 */
public record JobXpBalance(int xpPerLevelSquared, List<Integer> milestones, Map<Activity, Reward> activities) {
    /** With the highest {@code max_level} a job may have (1000), the XP of the last level still fits an int. */
    public static final int MAX_XP_PER_LEVEL_SQUARED = 2000;

    /**
     * The kinds of finished work the mod can recognise (see {@code quest.goal.JobActivity}, {@code fishing.FishingService},
     * {@code woodcutting.CuttingBlockEntity}, {@code tailoring.TailoringService}, {@code alchemy.InfusionCauldronBlock}
     * and {@code cooking.CookingMenu}).
     */
    public enum Activity implements StringRepresentable {
        /** A ripe crop harvested by a player: one per plant, whatever it drops. */
        MATURE_CROP("mature_crop", false),
        /** A fish pulled out of the water with a rod: one per retrieval, however many come out. */
        FISH_CAUGHT("fish_caught", true),
        /** The first catch of a rare species, once per species and player. Only the fisher is paid for it. */
        RARE_FISH_DISCOVERED("rare_fish_discovered", true),
        /** A log cut into planks by hand at the cutting block: one per finished cut, whatever the quality. */
        LOG_CUT("log_cut", true),
        /** A garment made by a player at a crafting table or in their own grid: one per garment, whatever it turns out like. */
        GARMENT_CRAFTED("garment_crafted", true),
        /** Wear a player took off a garment with cloth at a vanilla anvil, measured in durability points. */
        GARMENT_MENDED("garment_mended", true, true),
        /** A leaf infused in a cauldron and taken out at its point: one per leaf, with its first bottle. */
        INFUSION_AT_ITS_POINT("infusion_at_its_point", true),
        /** The same, left too long. */
        BITTER_INFUSION("bitter_infusion", true),
        /** A dish finished at the cooking pot by hand: one per dish, however well it was cooked. */
        MEAL_COOKED_BY_HAND("meal_cooked_by_hand", true),
        /** The same when the pot worked on its own. */
        MEAL_COOKED_AUTOMATICALLY("meal_cooked_automatically", true);

        public static final Codec<Activity> CODEC = StringRepresentable.fromEnum(Activity::values);

        private final String name;
        /** Whether what it counts are items, not blocks. */
        private final boolean ofItems;
        /** Whether it is work of any size, paid by how much of it was done ({@link Reward#per}), not one piece at a time. */
        private final boolean measured;

        Activity(String name, boolean ofItems) {
            this(name, ofItems, false);
        }

        Activity(String name, boolean ofItems, boolean measured) {
            this.name = name;
            this.ofItems = ofItems;
            this.measured = measured;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * The XP one piece of work gives, and what it counts for: {@code blocks} or {@code items}, whichever the activity is about.
     * Another mod's crop or fish joins by being added to the tag, a crop only if it is a {@code CropBlock}.
     *
     * @param per how much measured work gives {@code xp} once; what is left over gives nothing, so a job done in parts never pays more
     *            than done at once. Always 1 for work that is counted by the piece
     */
    public record Reward(Optional<TagKey<Block>> blocks, Optional<TagKey<Item>> items, int xp, int per) {
        static final Codec<Reward> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.hashedCodec(Registries.BLOCK).optionalFieldOf("blocks").forGetter(Reward::blocks),
                TagKey.hashedCodec(Registries.ITEM).optionalFieldOf("items").forGetter(Reward::items),
                BalanceData.whole(0, 100_000).fieldOf("xp").forGetter(Reward::xp),
                BalanceData.whole(1, 100_000).optionalFieldOf("per", 1).forGetter(Reward::per)
        ).apply(instance, Reward::new));

        public boolean counts(BlockState state) {
            return blocks.filter(state::is).isPresent();
        }

        public boolean counts(ItemStack stack) {
            return items.filter(stack::is).isPresent();
        }

        /** The XP of {@code amount} of this work. */
        public int xpFor(int amount) {
            return (int) Math.min(Integer.MAX_VALUE, (long) xp * (amount / per));
        }
    }

    public JobXpBalance {
        milestones = List.copyOf(milestones);
        // In the order of the enum, so the Profile always lists them the same way.
        activities = Collections.unmodifiableMap(new TreeMap<>(activities));
        int previous = 0;
        for (int milestone : milestones) {
            if (milestone <= previous) {
                throw new IllegalArgumentException("milestones must be positive and in ascending order: " + milestones);
            }
            previous = milestone;
        }
        activities.forEach((activity, reward) -> {
            if (reward.items().isPresent() != activity.ofItems || reward.blocks().isPresent() == activity.ofItems) {
                throw new IllegalArgumentException(activity.getSerializedName() + " counts " + (activity.ofItems ? "items" : "blocks") + ", and only those");
            }
            if (reward.per() != 1 && !activity.measured) {
                throw new IllegalArgumentException(activity.getSerializedName() + " is paid by the piece, so it takes no per");
            }
        });
    }

    public static final Codec<JobXpBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(1, MAX_XP_PER_LEVEL_SQUARED).fieldOf("xp_per_level_squared").forGetter(JobXpBalance::xpPerLevelSquared),
            BalanceData.WHOLE.listOf().optionalFieldOf("milestones", List.of()).forGetter(JobXpBalance::milestones),
            Codec.unboundedMap(Activity.CODEC, Reward.CODEC).fieldOf("activities").forGetter(JobXpBalance::activities)
    ).apply(instance, JobXpBalance::new)));
}
