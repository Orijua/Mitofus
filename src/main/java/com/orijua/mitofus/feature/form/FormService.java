package com.orijua.mitofus.feature.form;

import com.orijua.mitofus.core.config.FormXpBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.vrhelmet.CombatClock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Reads and writes {@link PlayerForms}: owning, equipping and levelling forms. Only one form is equipped at a time. */
public final class FormService {
    public enum Result { OK, UNKNOWN, LOCKED, IN_COMBAT }

    private FormService() {
    }

    public static PlayerForms forms(Player player) {
        return player.getData(ModAttachments.PLAYER_FORMS);
    }

    private record FormList(Object registries, List<Definitions.Entry<FormDefinition>> forms) {
    }

    private static volatile FormList cachedForms = new FormList(null, List.of());

    /** Every form definition, sorted once per registry instead of on every hit. */
    private static List<Definitions.Entry<FormDefinition>> allForms(Player player) {
        Object registries = player.level().registryAccess();
        FormList current = cachedForms;
        if (current.registries() != registries) {
            current = new FormList(registries, Definitions.all(player.level(), ModDatapackRegistries.FORM));
            cachedForms = current;
        }
        return current.forms();
    }

    /** The forms the player's classes give them, with their levels. Works on both sides. */
    public static List<FormCatalogue.Owned> owned(Player player) {
        PlayerClasses classes = player.getData(ModAttachments.PLAYER_CLASSES);
        return FormCatalogue.owned(allForms(player), classes.slots(), forms(player), finalClassForms(player));
    }

    /** The {@code final_class} forms the player's current final class gives them (see {@link FinalClassAccess}). Works on both sides. */
    public static Set<ResourceLocation> finalClassForms(Player player) {
        return FinalClassAccess.forms(Definitions.all(player.level(), ModDatapackRegistries.QUEST), QuestService.get(player),
                Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds()), ProgressionService.get(player).level());
    }

    /** The {@code final_class} forms the player's held branches can earn, done or not (see {@link FinalClassAccess#eligible}). */
    public static Set<ResourceLocation> finalClassEligible(Player player) {
        return FinalClassAccess.eligible(Definitions.all(player.level(), ModDatapackRegistries.QUEST),
                Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds()));
    }

    /**
     * The equipped form if the player still owns it. On the server, a form the player lost (the class level dropped or
     * the class was replaced) is taken off here, so nothing keeps working from a form that is no longer theirs.
     */
    public static Optional<FormCatalogue.Owned> equipped(Player player) {
        Optional<FormCatalogue.Owned> found = ownedEquipped(player);
        if (found.isEmpty() && forms(player).equipped().isPresent() && player instanceof ServerPlayer server) {
            setEquipped(server, Optional.empty());
            server.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.mitofus.form_lost"), false);
        }
        return found;
    }

    /** The equipped form if owned, with no side effect: looks up just that form, not the whole catalogue. */
    private static Optional<FormCatalogue.Owned> ownedEquipped(Player player) {
        PlayerForms forms = forms(player);
        if (forms.equipped().isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation id = forms.equipped().get();
        PlayerClasses classes = player.getData(ModAttachments.PLAYER_CLASSES);
        return Definitions.get(player.level(), ModDatapackRegistries.FORM, id)
                .flatMap(form -> FormCatalogue.ownedForm(id, form, allForms(player), classes.slots(), forms,
                        form.source() == FormSource.FINAL_CLASS ? finalClassForms(player) : Set.of()));
    }

    /** The equipped form's passive once its form level reaches it (also counts for the Mitofus world only). */
    public static Optional<ResourceLocation> equippedPassive(Player player) {
        return equipped(player).flatMap(owned -> FormRules.unlockedPassive(owned.form(), owned.level()));
    }

    /** The damage bonus of the equipped form's type (0.1 = +10 %), 0 with no form or outside Mitofus. */
    public static double typeBonus(Player player) {
        return equipped(player).map(owned -> FormRules.typeBonus(owned.form(), owned.level())).orElse(0.0);
    }

    /** In combat for a form: it dealt or took damage less than the form's {@code switch_delay_seconds} ago. */
    public static boolean inCombat(ServerPlayer player, int delaySeconds) {
        return CombatClock.inCombat(player, delaySeconds);
    }

    /** Equips {@code id}; only out of combat and only a form the player owns. */
    public static Result equip(ServerPlayer player, ResourceLocation id) {
        if (Definitions.get(player.level(), ModDatapackRegistries.FORM, id).isEmpty()) {
            return Result.UNKNOWN;
        }
        var target = FormCatalogue.find(owned(player), id);
        if (target.isEmpty()) {
            return Result.LOCKED;
        }
        if (inCombat(player, target.get().form().switchDelaySeconds())) {
            return Result.IN_COMBAT;
        }
        setEquipped(player, Optional.of(id));
        return Result.OK;
    }

    /** Takes the equipped form off (back to the base form of the class); only out of combat. */
    public static Result unequip(ServerPlayer player) {
        int delay = equipped(player).map(o -> o.form().switchDelaySeconds()).orElse(FormDefinition.DEFAULT_SWITCH_DELAY_SECONDS);
        if (inCombat(player, delay)) {
            return Result.IN_COMBAT;
        }
        setEquipped(player, Optional.empty());
        return Result.OK;
    }

    /** Operator: equips a form the player owns, ignoring combat. A form the classes do not give cannot be worn. */
    public static boolean forceEquip(ServerPlayer player, ResourceLocation id) {
        Optional<FormDefinition> form = Definitions.get(player.level(), ModDatapackRegistries.FORM, id);
        if (form.isEmpty() || FormCatalogue.ownedForm(id, form.get(), allForms(player),
                player.getData(ModAttachments.PLAYER_CLASSES).slots(), forms(player), finalClassForms(player)).isEmpty()) {
            return false;
        }
        setEquipped(player, Optional.of(id));
        return true;
    }

    /** Operator: takes the form off with no combat check. */
    public static void forceUnequip(ServerPlayer player) {
        setEquipped(player, Optional.empty());
    }

    private static void setEquipped(ServerPlayer player, Optional<ResourceLocation> id) {
        Optional<ResourceLocation> before = forms(player).equipped();
        if (!before.equals(id)) {
            com.orijua.mitofus.feature.effect.StoneSkinEffect.clear(player);
        }
        player.setData(ModAttachments.PLAYER_FORMS, forms(player).withEquipped(id));
        sync(player);
        if (!before.equals(id)) {
            // Taking the old form off plays only when nothing replaces it: putting on a form shows the transformation.
            id.ifPresentOrElse(form -> FormLooks.playEquip(player, form), () -> before.ifPresent(form -> FormLooks.playUnequip(player, form)));
        }
    }

    /** Called when a grade quest gives a form as its reward. */
    public static void grant(ServerPlayer player, ResourceLocation id) {
        player.setData(ModAttachments.PLAYER_FORMS, forms(player).withGranted(id));
    }

    /** Operator: sets the form level, as the uses that reach it. */
    public static boolean setLevel(ServerPlayer player, ResourceLocation id, int level) {
        return Definitions.get(player.level(), ModDatapackRegistries.FORM, id).map(form -> {
            player.setData(ModAttachments.PLAYER_FORMS, forms(player).withXp(id, FormRules.usesToReach(form.curve(), level)));
            sync(player);
            return true;
        }).orElse(false);
    }

    /** What a credited action was: damage is the baseline, the others weigh what {@link FormXpBalance} says. */
    public enum Contribution { DAMAGE, HEALING, PROTECTION, CONTROL }

    /** The weight of {@code kind} relative to a damage credit (damage itself is always 1). */
    public static double weight(Contribution kind) {
        FormXpBalance balance = FormXpBalance.current();
        return switch (kind) {
            case DAMAGE -> 1.0;
            case HEALING -> balance.healingWeight();
            case PROTECTION -> balance.protectionWeight();
            case CONTROL -> balance.controlWeight();
        };
    }

    /**
     * Each player's credit in the current server tick (the best weight already paid) and the fraction of XP carried to their
     * next credit for {@code form}. {@code guarded}: a protection credit was paid since the player's last damaging action.
     * Only in memory: a restart loses at most a fraction of one use.
     */
    private record Tally(long tick, double best, ResourceLocation form, double carry, boolean guarded) {
    }

    private static final java.util.Map<java.util.UUID, Tally> TALLY = new java.util.concurrent.ConcurrentHashMap<>();

    /** An effective damaging action: see {@link #credit}. Returns true if the form gained a level. */
    public static boolean creditAction(ServerPlayer player) {
        return credit(player, Contribution.DAMAGE);
    }

    /**
     * An effective contribution of the player (damage dealt, a heal that restored health, damage blocked or absorbed, a harmful
     * status that took effect): a credit of the equipped form. The callers pass only effective results. However many targets and
     * kinds land in one server tick, the player gets one credit at the highest weight among them, whatever their order: a better
     * one later in the tick pays only the difference. Protection pays once until the player's next damaging action, so standing
     * behind a shield while a weak enemy strikes does not train the form. Returns true if the form gained a level.
     */
    public static boolean credit(ServerPlayer player, Contribution kind) {
        double weight = weight(kind);
        if (weight <= 0) {
            return false;
        }
        Optional<FormCatalogue.Owned> equipped = equipped(player);
        if (equipped.isEmpty()) {
            return false;
        }
        FormCatalogue.Owned owned = equipped.get();
        long tick = player.server.getTickCount();
        Tally before = TALLY.get(player.getUUID());
        boolean sameForm = before != null && before.form().equals(owned.id());
        double best = sameForm && before.tick() == tick ? before.best() : 0;
        // The guard outlives a change of form, so swapping forms does not win another credit.
        boolean guarded = before != null && before.guarded() && kind != Contribution.DAMAGE;
        if (weight <= best || guarded && kind == Contribution.PROTECTION) {
            if (before != null && before.guarded() != guarded) {
                TALLY.put(player.getUUID(), new Tally(before.tick(), before.best(), before.form(), before.carry(), guarded));
            }
            return false;
        }
        guarded |= kind == Contribution.PROTECTION;
        if (owned.level() >= FormRules.MAX_LEVEL) {
            TALLY.put(player.getUUID(), new Tally(tick, weight, owned.id(), 0, guarded));
            return false;
        }
        int base = (int) Math.round(FormRules.useValue(owned.form().curve(), owned.level()));
        FormRules.WeightedGain gain = FormRules.weightedGain(base, weight - best, sameForm ? before.carry() : 0);
        TALLY.put(player.getUUID(), new Tally(tick, weight, owned.id(), gain.carry(), guarded));
        return addXp(player, owned, gain.xp());
    }

    /** One use of the equipped form, in any world. Returns true if it gained a level. */
    public static boolean addUse(ServerPlayer player) {
        Optional<FormCatalogue.Owned> equipped = equipped(player);
        if (equipped.isEmpty() || equipped.get().level() >= FormRules.MAX_LEVEL) {
            return false;
        }
        FormCatalogue.Owned owned = equipped.get();
        return addXp(player, owned, (int) Math.round(FormRules.useValue(owned.form().curve(), owned.level())));
    }

    private static boolean addXp(ServerPlayer player, FormCatalogue.Owned owned, int gain) {
        if (gain <= 0) {
            return false;
        }
        PlayerForms before = forms(player);
        int xp = before.xpOf(owned.id()) + gain;
        player.setData(ModAttachments.PLAYER_FORMS, before.withXp(owned.id(), xp));
        boolean levelled = FormRules.level(owned.form().curve(), xp) > owned.level();
        if (levelled) {
            sync(player);
        }
        return levelled;
    }

    /** The elemental type of the equipped form: the player's defensive element. Empty with no form. */
    public static Optional<ResourceLocation> defenseElement(Player player) {
        return equipped(player).map(owned -> owned.form().type());
    }

    /**
     * Makes the player's skills and passives match the equipped form: the attack and ultimate it has reached are
     * learned (back in the bar slot they had), every other form skill is forgotten with its cooldown paused, and the
     * attribute passives are refreshed.
     */
    public static void sync(ServerPlayer player) {
        List<Definitions.Entry<FormDefinition>> all = Definitions.all(player.level(), ModDatapackRegistries.FORM);
        Set<ResourceLocation> every = new HashSet<>();
        all.forEach(entry -> every.addAll(entry.value().activeSkills()));
        Set<ResourceLocation> wanted = new HashSet<>();
        ownedEquipped(player).ifPresent(owned -> wanted.addAll(FormRules.unlockedActiveSkills(owned.form(), owned.level())));

        for (ResourceLocation skill : every) {
            PlayerSkills skills = SkillService.get(player);
            if (skills.knows(skill) && !wanted.contains(skill)) {
                Optional<Integer> slot = Optional.empty();
                for (int i = 0; i < skills.slots().size(); i++) {
                    if (skills.slots().get(i).equals(Optional.of(skill))) {
                        slot = Optional.of(i);
                    }
                }
                player.setData(ModAttachments.PLAYER_FORMS, forms(player).withBar(skill, slot));
                // Access is lost: its cooldown freezes until the skill is learned again (SkillService.learn resumes it).
                player.setData(ModAttachments.PLAYER_SKILLS, skills.pauseCooldown(skill, player.level().getGameTime()));
                SkillService.forget(player, skill);
            }
        }
        for (ResourceLocation skill : wanted) {
            if (SkillService.learn(player, skill)) {
                forms(player).barSlot(skill).ifPresent(slot -> SkillService.assign(player, slot, Optional.of(skill)));
            }
        }
        ActiveTraits.apply(player);
        FormLooks.refresh(player);
    }

    /** What the server does with a click on the Forms tab: wears the form or takes it off, and says why when it cannot. */
    public static void handle(ServerPlayer player, Optional<ResourceLocation> form) {
        Result result = form.map(id -> equip(player, id)).orElseGet(() -> unequip(player));
        messageKey(result).ifPresent(key -> {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(key), true);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new FormMessagePayload(key));
        });
    }

    /** The action-bar message of a refusal; nothing when it went through. */
    public static Optional<String> messageKey(Result result) {
        return switch (result) {
            case OK -> Optional.empty();
            case UNKNOWN -> Optional.of("message.mitofus.form_unknown");
            case LOCKED -> Optional.of("message.mitofus.form_locked");
            case IN_COMBAT -> Optional.of("message.mitofus.form_in_combat");
        };
    }
}
