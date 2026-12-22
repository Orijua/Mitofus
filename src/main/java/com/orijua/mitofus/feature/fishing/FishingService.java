package com.orijua.mitofus.feature.fishing;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FishingBalance;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

import java.util.List;

/**
 * What a real catch with a rod gives besides the fish: fisher XP and an entry in the catch log. It also lets the spotted trout take the
 * place of a river fish ({@link SpottedTroutModifier}). The quests' fish count is apart, in {@code quest.goal.JobActivity}.
 */
public final class FishingService {
    public static final ResourceLocation FISHER = Mitofus.id("fisher");
    /** What counts as a fish, for the log and for the shipped fisher XP; junk and treasure are not in it. */
    public static final TagKey<Item> FISH = TagKey.create(Registries.ITEM, Mitofus.id("fisher_fish"));

    private static final String ATTACHMENT = "catch_log";
    /** Mark on the hook, which is gone after one retrieval: another mod asking twice about the same catch changes nothing. */
    private static final String ROLLED = "mitofus:rolled";

    /** The catch being pulled out right now, until its hook is gone. Only the server thread touches it. */
    private static ItemFishedEvent pending;

    private FishingService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, FishingService::onFished);
        gameBus.addListener(FishingService::onHookGone);
    }

    public static PlayerCatchLog log(Player player) {
        return player.getData(ModAttachments.CATCH_LOG);
    }

    /** The chance that a fish {@code player} catches in the right river is a spotted trout. It never asks for the job. */
    static double troutChance(ServerPlayer player) {
        return FishingBalance.current().spottedTrout().chance(ProfessionService.level(player, FISHER).map(ProfessionLevel::level).orElse(0));
    }

    /** One roll per catch: a fish that bit where the trout lives may turn out to be one. {@code loot} is changed in place. */
    static void rollTrout(List<ItemStack> loot, FishingHook hook) {
        if (!(hook.getPlayerOwner() instanceof ServerPlayer player) || !ProfessionService.earnsXp(player)) {
            return;
        }
        FishingBalance.RareFish trout = FishingBalance.current().spottedTrout();
        if (loot.stream().noneMatch(stack -> stack.is(trout.replaces())) || !player.serverLevel().getBiome(hook.blockPosition()).is(trout.biomes())) {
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
        if (event.getEntity() instanceof ServerPlayer) {
            pending = event;
        }
    }

    /** The hook of a catch is gone: the catch is final and nothing else of the player has changed in between, so it is credited now, once. */
    private static void onHookGone(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || pending == null || event.getEntity() != pending.getHookEntity()) {
            return;
        }
        ItemFishedEvent caught = pending;
        pending = null;
        if (!caught.isCanceled() && caught.getEntity() instanceof ServerPlayer player && ProfessionService.earnsXp(player)) {
            credit(player, caught.getHookEntity(), caught.getDrops().stream().filter(stack -> !stack.isEmpty() && stack.is(FISH)).toList());
        }
    }

    private static void credit(ServerPlayer player, FishingHook hook, List<ItemStack> fish) {
        if (fish.isEmpty()) {
            return;
        }
        ProfessionService.worked(player, JobXpBalance.Activity.FISH_CAUGHT, reward -> fish.stream().anyMatch(reward::counts));
        player.serverLevel().getBiome(hook.blockPosition()).unwrapKey().ifPresent(biome ->
                record(player, new PlayerCatchLog.Area(player.serverLevel().dimension().location(), biome.location()), fish));
    }

    /** Writes the catch in the log, unless the saved one could not be read: then no discovery is paid either, as it could not be marked. */
    private static void record(ServerPlayer player, PlayerCatchLog.Area area, List<ItemStack> fish) {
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
