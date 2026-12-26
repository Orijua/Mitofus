package com.orijua.mitofus.feature.talent;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.skill.CounterWindow;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Buying and refunding talent nodes. The nodes bought live in the player's {@link ClassSlot}, so they are saved, synced and
 * cleared together with the class. The server checks every purchase with {@link TalentRules}; the client only asks.
 */
public final class TalentService {
    /** What only the player hears after their click: a node was bought, or an owned skill variant was switched on or off. */
    public static final ResourceLocation BOUGHT_CUE = Mitofus.id("talent/bought");
    public static final ResourceLocation VARIANT_CUE = Mitofus.id("talent/variant");

    private TalentService() {
    }

    /** Every talent node that is loaded, by id; the same on server and client. */
    public static Map<ResourceLocation, TalentDefinition> all(Level level) {
        Map<ResourceLocation, TalentDefinition> all = new HashMap<>();
        Definitions.all(level, ModDatapackRegistries.TALENT).forEach(entry -> all.put(entry.id(), entry.value()));
        return all;
    }

    /**
     * Buys {@code node} for the class in {@code slot}. @return the result of the check; anything but OK changed nothing and the
     * player is told why. Only works in the world of Mitofus.
     */
    public static TalentRules.Buy buy(ServerPlayer player, int slot, ResourceLocation node) {
        PlayerClasses classes = ClassService.classes(player);
        Optional<ClassSlot> placed = classes.slot(slot);
        if (placed.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.mitofus.talent_no_class"), true);
            return TalentRules.Buy.UNKNOWN;
        }
        Map<ResourceLocation, TalentDefinition> all = all(player.level());
        TalentRules.Buy result = TalentRules.check(all, placed.get(), node);
        if (result != TalentRules.Buy.OK) {
            player.displayClientMessage(Component.translatable("message.mitofus.talent_" + switch (result) {
                case OWNED -> "owned";
                case LOCKED -> "locked";
                case GRADE -> "grade";
                case POINTS -> "points";
                default -> "unknown";
            }), true);
            return result;
        }
        ClassSlot bought = TalentRules.buy(placed.get(), node);
        // Buying a variant is choosing it: the plain skill stays until the player opts in, and the newest choice wins.
        if (SkillVariants.variantOf(all.get(node)).isPresent()) {
            bought = bought.withVariant(Optional.of(node));
            CounterWindow.close(player);
        }
        player.setData(ModAttachments.PLAYER_CLASSES, classes.withSlot(bought));
        for (TalentEffect effect : all.get(node).effects()) {
            if (effect instanceof GrantSkillTalentEffect grant) {
                SkillService.learn(player, grant.skill());
            }
        }
        return result;
    }

    /**
     * What a click on a node in the Talents tab does: an owned variant node is switched on, or off again (back to the plain skill);
     * any other node is bought. Switching is free and keeps every unlock, cost and cooldown as they are. A click that changed
     * something sounds once, for the player alone; a refused one only shows its message. Commands buy without a sound.
     */
    public static void click(ServerPlayer player, int slot, ResourceLocation node) {
        if (toggleVariant(player, slot, node)) {
            VfxEvents.toSelf(player, VARIANT_CUE);
        } else if (buy(player, slot, node) == TalentRules.Buy.OK) {
            VfxEvents.toSelf(player, BOUGHT_CUE);
        }
    }

    /** @return false if {@code node} is not a variant node that the class in {@code slot} owns (nothing changed). */
    public static boolean toggleVariant(ServerPlayer player, int slot, ResourceLocation node) {
        PlayerClasses classes = ClassService.classes(player);
        Optional<ClassSlot> placed = classes.slot(slot);
        Map<ResourceLocation, TalentDefinition> all = all(player.level());
        if (placed.isEmpty() || !TalentRules.owned(all, placed.get()).contains(node)) {
            return false;
        }
        Optional<SkillVariantTalentEffect> variant = SkillVariants.variantOf(all.get(node));
        if (variant.isEmpty()) {
            return false;
        }
        boolean turnOn = !placed.get().variant().filter(node::equals).isPresent();
        player.setData(ModAttachments.PLAYER_CLASSES, classes.withSlot(placed.get().withVariant(turnOn ? Optional.of(node) : Optional.empty())));
        CounterWindow.close(player);
        Component skill = Definitions.get(player.level(), ModDatapackRegistries.SKILL, turnOn ? variant.get().variant() : variant.get().skill())
                .map(definition -> definition.name()).orElse(all.get(node).name());
        player.displayClientMessage(Component.translatable("message.mitofus.variant_active", skill), true);
        return true;
    }

    /** Gives back every bought node of every class. @return how many talent points that frees (0 if nothing was bought). */
    public static int refundAll(ServerPlayer player) {
        PlayerClasses classes = ClassService.classes(player);
        Map<ResourceLocation, TalentDefinition> all = all(player.level());
        int refunded = 0;
        PlayerClasses result = classes;
        for (ClassSlot slot : classes.slots()) {
            if (slot.talents().isEmpty()) {
                continue;
            }
            refunded += TalentRules.pointsSpent(all, slot);
            forgetGrantedSkills(player, all, slot);
            result = result.withSlot(slot.withTalents(List.of()));
        }
        if (result != classes) {
            player.setData(ModAttachments.PLAYER_CLASSES, result);
        }
        return refunded;
    }

    /** A branch in a slot and the talent points refunding it would give back (0 when nothing is bought). */
    public record BranchRefund(ResourceLocation branch, int points) {
    }

    /** The equipped branches, in slot order, with what a refund of each gives back. Dormant branches are not listed. */
    public static List<BranchRefund> branchRefunds(ServerPlayer player) {
        Map<ResourceLocation, TalentDefinition> all = all(player.level());
        return ClassService.classes(player).slots().stream()
                .map(slot -> new BranchRefund(slot.classId(), slot.talents().isEmpty() ? 0 : TalentRules.pointsSpent(all, slot)))
                .toList();
    }

    /**
     * Gives back every bought node of the equipped branch {@code branch} only: the other equipped branches, the dormant ones, the
     * branch's level and grade, and the attribute points stay as they are. The skills its nodes taught are forgotten unless another
     * equipped branch or the job still gives them, and its chosen variant goes back to the plain skill.
     * @return the talent points freed; 0 (nothing changed) when the branch is not equipped or has nothing bought
     */
    public static int refundBranch(ServerPlayer player, ResourceLocation branch) {
        PlayerClasses classes = ClassService.classes(player);
        Optional<ClassSlot> placed = classes.slots().stream().filter(slot -> slot.classId().equals(branch)).findFirst();
        if (placed.isEmpty() || placed.get().talents().isEmpty()) {
            return 0;
        }
        Map<ResourceLocation, TalentDefinition> all = all(player.level());
        ClassSlot slot = placed.get();
        int refunded = TalentRules.pointsSpent(all, slot);
        PlayerClasses after = classes.withSlot(slot.withTalents(List.of()));
        player.setData(ModAttachments.PLAYER_CLASSES, after);
        java.util.Set<ResourceLocation> keep = new java.util.HashSet<>();
        for (ClassSlot other : after.slots()) {
            keep.addAll(TalentEffects.grantedSkills(all, other));
            Definitions.get(player.level(), ModDatapackRegistries.PLAYER_CLASS, other.classId()).ifPresent(definition -> keep.addAll(definition.skills()));
        }
        after.job().flatMap(job -> Definitions.get(player.level(), ModDatapackRegistries.JOB, job)).ifPresent(job -> keep.addAll(job.skills()));
        for (ResourceLocation skill : TalentEffects.grantedSkills(all, slot)) {
            if (!keep.contains(skill)) {
                SkillService.forget(player, skill);
            }
        }
        if (slot.variant().isPresent()) {
            CounterWindow.close(player);
        }
        com.orijua.mitofus.feature.progression.ProgressionService.refreshEffects(player);
        return refunded;
    }

    /** Takes back the skills the bought nodes taught, unless the class itself gives them. */
    private static void forgetGrantedSkills(ServerPlayer player, Map<ResourceLocation, TalentDefinition> all, ClassSlot slot) {
        List<ResourceLocation> ownSkills = Definitions.get(player.level(), ModDatapackRegistries.PLAYER_CLASS, slot.classId())
                .map(playerClass -> playerClass.skills()).orElse(List.of());
        for (ResourceLocation skill : TalentEffects.grantedSkills(all, slot)) {
            if (!ownSkills.contains(skill)) {
                SkillService.forget(player, skill);
            }
        }
    }
}
