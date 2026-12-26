package com.orijua.mitofus.feature.fishing;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FishingBalance;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a real catch with a rod gives besides the fish: fisher XP and an entry in the catch log. It also lets the spotted trout take the
 * place of a river fish ({@link SpottedTroutModifier}). The quests' fish count is apart, in {@code quest.goal.JobActivity}.
 */
public final class FishingService {
    public static final ResourceLocation FISHER = Mitofus.id("fisher");
    /** What counts as a fish, for the log and for the shipped fisher XP; junk and treasure are not in it. */
    public static final TagKey<Item> FISH = TagKey.create(Registries.ITEM, Mitofus.id("fisher_fish"));
    public static final TagKey<Item> RARE_FISH = TagKey.create(Registries.ITEM, Mitofus.id("rare_fish"));

    /** A rare fish was caught; {@link #DISCOVERED_CUE} plays instead when it is the first of its species. Only the fisher hears them. */
    public static final ResourceLocation RARE_CATCH_CUE = Mitofus.id("profession/rare_catch");
    public static final ResourceLocation DISCOVERED_CUE = Mitofus.id("profession/rare_fish_discovered");

    private static final String ATTACHMENT = "catch_log";
    /** Marks on the hook, which has one retrieval at most: another mod asking twice about the same catch changes nothing. */
    private static final String ROLLED = "mitofus:rolled";
    private static final String SETTLED = "mitofus:settled";

    /** The catches being pulled out right now, by hook. Only the server thread touches it, and it is empty between one tick and the next. */
    private static final Map<FishingHook, Catch> PENDING = new IdentityHashMap<>();

    private record Catch(ItemFishedEvent event, ServerPlayer player) {
    }

    private FishingService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, FishingService::onFished);
        gameBus.addListener(FishingService::onHookGone);
        // A catch whose hook was not removed at once was not a real retrieval.
        gameBus.addListener((ServerTickEvent.Post event) -> PENDING.clear());
        gameBus.addListener((ServerStoppedEvent event) -> PENDING.clear());
    }

    public static PlayerCatchLog log(Player player) {
        return player.getData(ModAttachments.CATCH_LOG);
    }

    /** The chance that a fish {@code player} catches in the right river is a spotted trout.  */
    static double troutChance(ServerPlayer player) {
        return FishingBalance.current().spottedTrout().chance(ProfessionService.level(player, FISHER).map(ProfessionLevel::level).orElse(0));
    }

    /** One roll per catch: a fish that bit where the trout lives may turn out to be one. {@code loot} is changed in place. */
    static void rollTrout(List<ItemStack> loot, FishingHook hook) {
        if (!(hook.getPlayerOwner() instanceof ServerPlayer player) || !ProfessionService.earnsXp(player)) {
            return;
        }
        FishingBalance.RareFish trout = FishingBalance.current().spottedTrout();
        if (loot.stream().noneMatch(stack -> stack.is(trout.replaces())) || !hook.level().getBiome(hook.blockPosition()).is(trout.biomes())) {
            return;
        }
        // The world's random and not the loot table's, whose own sequence stays as it would be without the trout.
        if (firstTime(hook, ROLLED) && player.serverLevel().getRandom().nextDouble() < troutChance(player)) {
            replaceOne(loot, trout.replaces(), new ItemStack(ModItems.SPOTTED_TROUT.get()));
        }
    }

    /** Puts {@code rare} in the place of one fish in {@code replaces}: the catch holds as many fish as before. */
    static void replaceOne(List<ItemStack> loot, TagKey<Item> replaces, ItemStack rare) {
        for (int i = 0; i < loot.size(); i++) {
            ItemStack stack = loot.get(i);
            if (stack.is(replaces)) {
                if (stack.getCount() == 1) {
                    loot.set(i, rare);
                } else {
                    stack.shrink(1);
                    loot.add(rare);
                }
                return;
            }
        }
    }

    /**
     * The rod came out with something. Any listener can still cancel the catch after this one, whatever its priority, so it is only noted
     * here. The game goes on within the same call: it drops the items, unless the catch was cancelled, and removes the hook.
     */
    private static void onFished(ItemFishedEvent event) {
        FishingHook hook = event.getHookEntity();
        if (event.getEntity() instanceof ServerPlayer player && !hook.getPersistentData().getBoolean(SETTLED)) {
            PENDING.putIfAbsent(hook, new Catch(event, player));
        }
    }

    /** The hook of a catch is gone: the catch is final, so it is settled now, once for each hook, whether it was cancelled or not. */
    private static void onHookGone(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof FishingHook hook)) {
            return;
        }
        Catch caught = PENDING.remove(hook);
        // Pulling it out discards it; a hook that leaves for another reason, such as its chunk unloading, brought nothing.
        if (caught == null || hook.getRemovalReason() != Entity.RemovalReason.DISCARDED || !firstTime(hook, SETTLED)) {
            return;
        }
        if (!caught.event().isCanceled() && ProfessionService.earnsXp(caught.player())) {
            credit(caught, hook, caught.event().getDrops().stream().filter(stack -> !stack.isEmpty() && stack.is(FISH)).toList());
        }
    }

    private static void credit(Catch caught, FishingHook hook, List<ItemStack> fish) {
        if (fish.isEmpty()) {
            return;
        }
        ServerPlayer player = caught.player();
        PlayerCatchLog before = log(player);
        ProfessionService.worked(player, JobXpBalance.Activity.FISH_CAUGHT, reward -> fish.stream().anyMatch(reward::counts));
        hook.level().getBiome(hook.blockPosition()).unwrapKey().ifPresent(biome ->
                record(caught, new PlayerCatchLog.Area(hook.level().dimension().location(), biome.location()), fish));
        cue(player, before, fish.stream().filter(stack -> stack.is(RARE_FISH)).map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem())).toList());
    }

    /** One cue per pull. A discovery is a species that was not in the log and now is, whenever its bonus is paid. */
    private static void cue(ServerPlayer player, PlayerCatchLog before, List<ResourceLocation> rare) {
        if (!rare.isEmpty()) {
            boolean discovered = rare.stream().anyMatch(id -> !before.species().containsKey(id) && log(player).species().containsKey(id));
            VfxEvents.toSelf(player, discovered ? DISCOVERED_CUE : RARE_CATCH_CUE);
        }
    }

    /** Writes the catch in the log, unless the saved one could not be read: then no discovery is paid either, as it could not be marked. */
    private static void record(Catch caught, PlayerCatchLog.Area area, List<ItemStack> fish) {
        ServerPlayer player = caught.player();
        if (PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return;
        }
        PlayerCatchLog before = log(player);
        PlayerCatchLog log = before;
        for (ItemStack stack : fish) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            log = log.caught(id, area);
            if (log.bonusPending(id)
                    && ProfessionService.workedAs(player, FISHER, JobXpBalance.Activity.RARE_FISH_DISCOVERED, reward -> reward.counts(stack))) {
                log = log.withBonusEarned(id);
            }
        }
        if (!log.equals(before)) {
            player.setData(ModAttachments.CATCH_LOG, log);
        }
    }

    private static boolean firstTime(FishingHook hook, String mark) {
        if (hook.getPersistentData().getBoolean(mark)) {
            return false;
        }
        hook.getPersistentData().putBoolean(mark, true);
        return true;
    }
}
