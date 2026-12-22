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
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a real catch with a rod gives besides the fish: fisher XP and an entry in the catch log. It also lets the spotted trout take the
 * place of a river fish ({@link SpottedTroutModifier}). The quests' fish count is apart, in {@code quest.goal.JobActivity}.
 */
public final class FishingService {
    public static final ResourceLocation FISHER = Mitofus.id("fisher");
    /** What counts as a fish, for the log and for the shipped fisher XP; junk and treasure are not in it. */
    public static final TagKey<Item> FISH = TagKey.create(Registries.ITEM, Mitofus.id("fisher_fish"));

    private static final String ATTACHMENT = "catch_log";
    /** Marks on the hook, which is gone after one retrieval: another mod asking twice about the same catch changes nothing. */
    private static final String ROLLED = "mitofus:rolled";
    private static final String CREDITED = "mitofus:credited";

    /** Catches waiting to know whether they stand. Only the server thread touches it. */
    private static final List<Catch> PENDING = new ArrayList<>();

    /** What came out and where, as it was at that moment: the items may be merged or picked up before the catch is credited. */
    private record Catch(ItemFishedEvent event, ServerPlayer player, List<ItemStack> fish, Optional<PlayerCatchLog.Area> area) {
    }

    private FishingService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, FishingService::onFished);
        gameBus.addListener((ServerTickEvent.Post event) -> creditCatches());
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> creditCatches());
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
     * here, as it is now, and credited once the event has gone round ({@link #creditCatches}).
     */
    private static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ProfessionService.earnsXp(player)) {
            return;
        }
        List<ItemStack> fish = event.getDrops().stream().filter(stack -> !stack.isEmpty() && stack.is(FISH)).map(ItemStack::copy).toList();
        if (!fish.isEmpty()) {
            FishingHook hook = event.getHookEntity();
            PENDING.add(new Catch(event, player, fish, player.serverLevel().getBiome(hook.blockPosition()).unwrapKey()
                    .map(biome -> new PlayerCatchLog.Area(player.serverLevel().dimension().location(), biome.location()))));
        }
    }

    /**
     * Pays and writes down the catches of this tick that nobody cancelled. It runs at the end of every tick and before a player who
     * leaves is saved.
     */
    public static void creditCatches() {
        if (PENDING.isEmpty()) {
            return;
        }
        List<Catch> catches = List.copyOf(PENDING);
        PENDING.clear();
        for (Catch caught : catches) {
            if (!caught.event().isCanceled() && firstTime(caught.event().getHookEntity(), CREDITED)) {
                ProfessionService.worked(caught.player(), JobXpBalance.Activity.FISH_CAUGHT, reward -> caught.fish().stream().anyMatch(reward::counts));
                caught.area().ifPresent(area -> record(caught.player(), area, caught.fish()));
            }
        }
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
