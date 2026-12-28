package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MobLevelTests {
    private MobLevelTests() {
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void levelScalesHealthAndDamage(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        double baseDamage = zombie.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        MobLevelService.assign(zombie, new MobLevel(11, false), com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        // Level 11 = 10 levels above 1: +80% health, +50% damage.
        TestSupport.assertClose(helper, 36.0, zombie.getMaxHealth(), "max health");
        TestSupport.assertClose(helper, 36.0, zombie.getHealth(), "spawns at full health");
        TestSupport.assertClose(helper, baseDamage * 1.5,
                zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), "attack damage");

        // Assigning again replaces the bonus instead of stacking it.
        MobLevelService.assign(zombie, new MobLevel(1, true), com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        TestSupport.assertClose(helper, 30.0, zombie.getMaxHealth(), "a level 1 elite has +50% health");
        helper.assertFalse(zombie.hasGlowingTag(), "the glow of an elite never shows through walls");
        TestSupport.assertClose(helper, baseDamage * 1.5, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE),
                "a level 1 elite has +50% damage, not stacked on the level 11 bonus");
        TestSupport.assertClose(helper, 30.0, zombie.getHealth(), "refilled to the new max");

        // A plain level 1 has no bonus at all: the modifier is removed.
        MobLevelService.assign(zombie, new MobLevel(1, false), com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        TestSupport.assertClose(helper, 20.0, zombie.getMaxHealth(), "back to the base health");
        TestSupport.assertClose(helper, 20.0, zombie.getHealth(), "and full");
        TestSupport.assertClose(helper, baseDamage, zombie.getAttributeValue(Attributes.ATTACK_DAMAGE), "back to the base damage");
        helper.succeed();
    }

    /** An elite saved with the vanilla glow, which shows through walls, loses it when it is loaded. */
    @GameTest(template = TestSupport.EMPTY)
    public static void savedElitesLoseTheGlowThroughWalls(GameTestHelper helper) {
        Zombie saved = EntityType.ZOMBIE.create(helper.getLevel());
        saved.setData(com.orijua.mitofus.core.registry.ModAttachments.MOB_LEVEL, new MobLevel(5, true));
        saved.setGlowingTag(true);
        saved.setNoAi(true);
        saved.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        helper.getLevel().addFreshEntity(saved);
        helper.assertFalse(saved.hasGlowingTag(), "no glow through walls after loading");
        saved.discard();
        helper.succeed();
    }

    /** A hostile mob takes the element of where it stands (#403); skills then use it; passive mobs stay neutral. */
    @GameTest(template = TestSupport.EMPTY)
    public static void hostileMobsTakeTheirBiomesElement(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
        MobLevelService.assign(zombie, new MobLevel(5, false), com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        helper.assertTrue(MobLevelService.get(zombie).element().equals(com.orijua.mitofus.feature.mob.MobElements.forSpawn(zombie)),
                "the level carries the element of the zombie's biome");

        com.orijua.mitofus.feature.effect.AreaDamageEffect flame = (com.orijua.mitofus.feature.effect.AreaDamageEffect)
                com.orijua.mitofus.core.registry.Definitions.get(level, com.orijua.mitofus.core.registry.ModDatapackRegistries.SKILL,
                        Mitofus.id("flame_slash")).orElseThrow().effects().get(0);
        MobLevelService.assign(zombie, new MobLevel(5, false, java.util.Optional.of(Mitofus.id("earth"))),
                com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        helper.assertTrue(com.orijua.mitofus.feature.mob.MobElements.of(zombie).equals(java.util.Optional.of(Mitofus.id("earth"))),
                "an element given with the level is kept");
        helper.assertTrue(flame.elementMultiplier(level, zombie) > 1.0, "Fire is strong against an Earth zombie");
        MobLevelService.assign(zombie, new MobLevel(5, false, java.util.Optional.of(Mitofus.id("water"))),
                com.orijua.mitofus.core.config.MobBalance.DEFAULT);
        helper.assertTrue(flame.elementMultiplier(level, zombie) < 1.0, "Fire is weak against a Water zombie");

        net.minecraft.world.entity.animal.Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 2, 1, 2);
        helper.assertTrue(com.orijua.mitofus.feature.mob.MobElements.of(cow).isEmpty(), "a cow has no element");
        TestSupport.assertClose(helper, 1.0, flame.elementMultiplier(level, cow), "so every skill is neutral on it");
        helper.succeed();
    }

    /** A leveled hostile mob that joins the world with no element (an old save) takes its biome's element then. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aLeveledMobWithNoElementTakesItOnJoining(GameTestHelper helper) {
        Zombie zombie = EntityType.ZOMBIE.create(helper.getLevel());
        net.minecraft.world.phys.Vec3 pos = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5));
        zombie.moveTo(pos.x, pos.y, pos.z);
        zombie.setData(com.orijua.mitofus.core.registry.ModAttachments.MOB_LEVEL, new MobLevel(5, false));
        java.util.Optional<net.minecraft.resources.ResourceLocation> expected = com.orijua.mitofus.feature.mob.MobElements.forSpawn(zombie);
        helper.getLevel().addFreshEntity(zombie);
        helper.assertTrue(MobLevelService.get(zombie).element().equals(expected),
                "on joining it takes " + expected + ", got " + MobLevelService.get(zombie).element());
        helper.assertTrue(MobLevelService.get(zombie).level() == 5, "and keeps its level");
        zombie.discard();
        helper.succeed();
    }
}
