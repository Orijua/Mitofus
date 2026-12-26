package com.orijua.mitofus.feature.bestiary;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.mob.MobElements;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.npc.PeacefulNpc;
import com.orijua.mitofus.feature.view.Observation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Optional;

/**
 * The personal bestiary: studying a creature ({@link Observation} runs the one shared interaction) records its species once
 * and the element it had. It is apart from View: neither feeds the other. After {@link BestiaryBalance#elementSpecies()}
 * distinct species the elements already seen are identified, with no need to study those creatures again.
 */
public final class Bestiary {
    /** Never recorded ({@code tags/entity_type/bestiary_excluded.json}): stand-ins that are not real creatures. */
    public static final TagKey<EntityType<?>> EXCLUDED = TagKey.create(Registries.ENTITY_TYPE, Mitofus.id("bestiary_excluded"));
    /** Creatures of the miscellaneous category, which otherwise holds characters and objects ({@code bestiary_included.json}). */
    public static final TagKey<EntityType<?>> INCLUDED = TagKey.create(Registries.ENTITY_TYPE, Mitofus.id("bestiary_included"));
    public static final String SNEAK_KEY = "key.sneak";
    private static final int HINT_CHECK_TICKS = 10;

    private Bestiary() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % HINT_CHECK_TICKS == 0 && hintPending(player)) {
                hint(player, Observation.lookedAt(player));
            }
        });
    }

    public static PlayerBestiary get(Player player) {
        return player.getData(ModAttachments.BESTIARY);
    }

    /** Whether {@code entity} is a real passive, neutral or hostile creature: not a player, a character or a stand-in. */
    public static boolean isCreature(Entity entity) {
        EntityType<?> type = entity.getType();
        return entity instanceof Mob && !(entity instanceof PeacefulNpc) && !(entity instanceof Npc) && !type.is(EXCLUDED)
                && (type.getCategory() != MobCategory.MISC || type.is(INCLUDED));
    }

    public static ResourceLocation speciesOf(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
    }

    /** Whether studying {@code target} would add a species or an element. Never one the player cannot see, nor while a saved bestiary waits to be recovered. */
    public static boolean teaches(ServerPlayer player, Entity target) {
        return isCreature(target) && !target.isInvisibleTo(player) && after(player, (Mob) target) != get(player)
                && !PreservedAttachments.unresolved(player, ModAttachments.BESTIARY_NAME);
    }

    private static PlayerBestiary after(ServerPlayer player, Mob target) {
        return get(player).with(speciesOf(target), MobElements.of(target));
    }

    /** Records a finished study of {@code target}. Returns whether it added anything. */
    public static boolean record(ServerPlayer player, Entity target) {
        if (!teaches(player, target)) {
            return false;
        }
        boolean knewElements = identifiesElements(player);
        player.setData(ModAttachments.BESTIARY, after(player, (Mob) target));
        if (!knewElements && identifiesElements(player)) {
            NotificationEvents.send(player, SystemNotification.Kind.BESTIARY, List.of(
                    Component.translatable("notification.mitofus.bestiary.elements"),
                    Component.translatable("notification.mitofus.bestiary.elements_body")));
        }
        return true;
    }

    /** Whether the player has studied enough species to tell elements apart. */
    public static boolean identifiesElements(Player player) {
        return get(player).count() >= BestiaryBalance.current().elementSpecies();
    }

    /** Whether the player can tell that {@code mob} has {@code element}: elements unlocked, and that variant studied. */
    public static boolean identifies(Player player, Mob mob, ResourceLocation element) {
        return identifiesElements(player) && get(player).hasSeen(speciesOf(mob), element);
    }

    private static boolean hintPending(ServerPlayer player) {
        PlayerBestiary bestiary = get(player);
        return !bestiary.hinted() && bestiary.count() == 0 && !player.isSpectator() && !player.isShiftKeyDown()
                && !PreservedAttachments.unresolved(player, ModAttachments.BESTIARY_NAME);
    }

    /** The first time a player who has studied nothing aims at an animal, says once how to study it. Returns whether it did. */
    public static boolean hint(ServerPlayer player, Entity target) {
        if (target == null || !hintPending(player) || !isCreature(target) || target.isInvisibleTo(player) || !target.getType().getCategory().isFriendly()) {
            return false;
        }
        player.setData(ModAttachments.BESTIARY, get(player).withHint());
        player.displayClientMessage(Component.translatable("message.mitofus.bestiary.hint", Component.keybind(SNEAK_KEY)), true);
        return true;
    }

    /** What the bestiary says about {@code species}, if it has a written entry. */
    public static Optional<BestiaryEntryDefinition> entry(Player player, ResourceLocation species) {
        return com.orijua.mitofus.core.registry.Definitions.all(player.level(), com.orijua.mitofus.core.registry.ModDatapackRegistries.BESTIARY_ENTRY)
                .stream().map(com.orijua.mitofus.core.registry.Definitions.Entry::value)
                .filter(entry -> BuiltInRegistries.ENTITY_TYPE.getKey(entry.species()).equals(species)).findFirst();
    }
}
