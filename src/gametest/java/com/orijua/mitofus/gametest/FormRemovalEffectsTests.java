package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.effect.ActiveTraits;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
import com.orijua.mitofus.feature.form.FormService;
import com.orijua.mitofus.feature.vrhelmet.CombatClock;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Removing Ember Blade ends what only the form gives (Searing Edge) and leaves alone what already exists elsewhere: a burn
 * the form put on an enemy, the player's equipment and effects from other sources.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FormRemovalEffectsTests {
    private static final ResourceLocation EMBER_BLADE = Mitofus.id("ember_blade");
    private static final ResourceLocation SEARING_EDGE = Mitofus.id("searing_edge");
    private static final ResourceLocation BURN = Mitofus.id("burn");

    private FormRemovalEffectsTests() {
    }

    private static boolean searingEdgeActive(GameTestHelper helper, ServerPlayer player) {
        PassiveDefinition searing = Definitions.get(helper.getLevel(), ModDatapackRegistries.PASSIVE, SEARING_EDGE).orElseThrow();
        return ActiveTraits.active(player).contains(searing);
    }

    private static boolean burnsOnHit(ServerPlayer player) {
        return ActiveTraits.onHitStatuses(player).stream().anyMatch(bonus -> bonus.status().orElseThrow().equals(BURN));
    }

    private static void hit(ServerPlayer player, Zombie target) {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        target.hurt(player.damageSources().playerAttack(player), 1.0f);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void removingEmberBladeEndsSearingEdgeButKeepsTheBurnAndOtherEffects(GameTestHelper helper) {
        ServerPlayer player = TestSupport.arcaneDuelist(helper, true);
        helper.assertTrue(FormService.equip(player, EMBER_BLADE) == FormService.Result.OK, "Ember Blade is worn");
        FormService.setLevel(player, EMBER_BLADE, 30);

        // Unrelated sources: a worn chestplate (its armor, as equipping applies it) and an effect from a potion.
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        chestplate.forEachModifier(EquipmentSlot.CHEST, (attribute, modifier) -> player.getAttribute(attribute).addOrUpdateTransientModifier(modifier));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
        double armor = player.getAttributeValue(Attributes.ARMOR);
        helper.assertTrue(armor > 0, "the chestplate gives armor");

        helper.assertTrue(searingEdgeActive(helper, player), "Searing Edge is active with the form at level 30");
        helper.assertTrue(burnsOnHit(player), "a hit can burn while the form is worn");

        // The form burns an enemy through Searing Edge (a chance per hit, so hit until it lands).
        Zombie burned = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
        for (int i = 0; i < 300 && !burned.hasEffect(ModEffects.BURNING); i++) {
            hit(player, burned);
        }
        helper.assertTrue(burned.hasEffect(ModEffects.BURNING), "Searing Edge burned the enemy");
        MobEffectInstance burn = burned.getEffect(ModEffects.BURNING);
        int burnLeft = burn.getDuration();
        int burnAmplifier = burn.getAmplifier();
        helper.assertTrue(burnLeft > 0, "the burn has time left at the switch");

        // Out of combat, through the player's own switch path.
        CombatClock.forget(player);
        helper.assertTrue(FormService.unequip(player) == FormService.Result.OK, "Ember Blade is removed");

        // What only the form gave is gone: deterministic, no hit can carry the burn any more.
        helper.assertFalse(searingEdgeActive(helper, player), "Searing Edge is no longer active");
        helper.assertFalse(burnsOnHit(player), "no on-hit burn is left without the form");
        Zombie fresh = helper.spawn(EntityType.ZOMBIE, 3, 2, 1);
        for (int i = 0; i < 50; i++) {
            hit(player, fresh);
        }
        helper.assertFalse(fresh.hasEffect(ModEffects.BURNING), "hits after the removal burn nothing");

        // The burn already on the enemy is neither removed nor refreshed.
        MobEffectInstance after = burned.getEffect(ModEffects.BURNING);
        helper.assertTrue(after != null, "the existing burn stays");
        helper.assertTrue(after.getDuration() == burnLeft, "its time is not refreshed: " + after.getDuration() + " vs " + burnLeft);
        helper.assertTrue(after.getAmplifier() == burnAmplifier, "its intensity is unchanged");

        // Unrelated sources stay.
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "the chestplate is still worn");
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == armor, "its armor still counts");
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "the potion effect stays");

        // Ember Blade gives no temporary effect to its wearer, so nothing else is left to end.
        helper.assertTrue(player.getActiveEffects().size() == 1, "only the potion effect is on the player");
        CombatClock.forget(player);
        helper.succeed();
    }
}
