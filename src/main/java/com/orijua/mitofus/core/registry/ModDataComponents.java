package com.orijua.mitofus.core.registry;

import com.mojang.serialization.Codec;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.Appraisal;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.UUID;

/** Typed data stored on an ItemStack: saved with the item ("persistent") and sent to clients ("networkSynchronized"). */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Mitofus.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemRating>> ITEM_RATING =
            DATA_COMPONENTS.registerComponentType("item_rating", builder -> builder
                    .persistent(ItemRating.CODEC)
                    .networkSynchronized(ItemRating.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<RolledOption>>> ITEM_OPTIONS =
            DATA_COMPONENTS.registerComponentType("item_options", builder -> builder
                    .persistent(RolledOption.LIST_CODEC)
                    .networkSynchronized(RolledOption.LIST_STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EquipRequirements>> REQUIREMENTS =
            DATA_COMPONENTS.registerComponentType("requirements", builder -> builder
                    .persistent(EquipRequirements.CODEC)
                    .networkSynchronized(EquipRequirements.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENHANCEMENT =
            DATA_COMPONENTS.registerComponentType("enhancement", builder -> builder
                    .persistent(Codec.intRange(0, EquipmentRules.MAX_ENHANCEMENT))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** On a piece not yet appraised in full: the seed and the data revealed so far. No component means appraised. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Appraisal>> APPRAISAL =
            DATA_COMPONENTS.registerComponentType("appraisal", builder -> builder
                    .persistent(Appraisal.CODEC)
                    .networkSynchronized(Appraisal.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> SKILL_BOOK =
            DATA_COMPONENTS.registerComponentType("skill_book", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** On an item a quest giver lends: the quest it is lent for; it is taken back when that quest ends. */
    /** The final class (combination id) a Golden Orb makes its reader legendary in (see combination.GoldenOrbItem). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> LEGEND =
            DATA_COMPONENTS.registerComponentType("legend", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> LOANED_FOR =
            DATA_COMPONENTS.registerComponentType("loaned_for", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** Legacy, no longer written: the found talents live on the player now (ModAttachments.TALENTS_FOUND). Kept so old stacks still load. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<UUID>>> TALENTS_FOUND =
            DATA_COMPONENTS.registerComponentType("talents_found", builder -> builder
                    .persistent(UUIDUtil.CODEC.listOf())
                    .networkSynchronized(UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list())));

    /** On an aging piece (Riverbank Falcata and Harness): blows counted and whether it is waxed. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.orijua.mitofus.feature.weapon.AgingState>> AGING =
            DATA_COMPONENTS.registerComponentType("aging", builder -> builder
                    .persistent(com.orijua.mitofus.feature.weapon.AgingState.CODEC)
                    .networkSynchronized(com.orijua.mitofus.feature.weapon.AgingState.STREAM_CODEC));

    /** On a bow that marks every Nth arrow (Green Wicker Bow): arrows shot so far, modulo N. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHOT_COUNT =
            DATA_COMPONENTS.registerComponentType("shot_count", builder -> builder
                    .persistent(Codec.intRange(0, 1000))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /**
     * On a staff with a flask (Alchemist's Staff): the element of the liquid in it. No component means an empty flask; a value
     * that cannot be read, or that the staff's signature does not list, counts as empty too, so the item always loads.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> FLASK =
            DATA_COMPONENTS.registerComponentType("flask", builder -> builder
                    .persistent(ResourceLocation.CODEC.orElse(Mitofus.id("empty")))
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** On a piece an apprentice forged: it sells for the apprentice share, within the master's daily limit (#113). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> APPRENTICE_MADE =
            DATA_COMPONENTS.registerComponentType("apprentice_made", builder -> builder
                    .persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /** On graded planks: their wood and grade. It is not {@link #ITEM_RATING}, so nothing takes them for rated gear. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.orijua.mitofus.feature.woodcutting.GradedPlanks>> GRADED_PLANKS =
            DATA_COMPONENTS.registerComponentType("graded_planks", builder -> builder
                    .persistent(com.orijua.mitofus.feature.woodcutting.GradedPlanks.CODEC)
                    .networkSynchronized(com.orijua.mitofus.feature.woodcutting.GradedPlanks.STREAM_CODEC));

    /** On a bow: who made it (a maker definition, see equipment.Makers). No component means nobody signed it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> MAKER =
            DATA_COMPONENTS.registerComponentType("maker", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    private ModDataComponents() {
    }
}
