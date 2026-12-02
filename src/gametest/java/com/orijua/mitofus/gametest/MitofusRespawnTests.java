package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.vrhelmet.MitofusRespawn;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Dying in Mitofus is vanilla: nothing is put aside, nothing extra is lost, and the only thing the mod decides is where
 * the player appears (Covadonga's plaza). The test server's overworld plays Mitofus (see {@link VrHelmetTests}).
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class MitofusRespawnTests {
    private MitofusRespawnTests() {
    }

    private static BlockPos covadonga(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 1, 1));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDeathInMitofusLeavesTheItemsAndExperienceToVanilla(GameTestHelper helper) {
        VrHelmetTests.inMitofus(helper, covadonga(helper), () -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 5));
            player.setHealth(0.0f);
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
            helper.assertTrue(player.getInventory().getItem(0).is(Items.DIAMOND), "nothing is taken aside: vanilla drops the inventory");
            LivingExperienceDropEvent xp = NeoForge.EVENT_BUS.post(new LivingExperienceDropEvent(player, null, 35));
            helper.assertTrue(!xp.isCanceled() && xp.getDroppedExperience() == 35, "the experience orbs are vanilla's");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRespawnGoesToCovadongaWhateverTheLastSave(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VrHelmetTests.inMitofus(helper, covadonga(helper), () -> {
            BlockPos saved = helper.absolutePos(new BlockPos(2, 1, 2));
            player.setData(ModAttachments.VR_HELMET.get(), VrHelmetState.EMPTY.disconnected(saved));
            DimensionTransition plaza = MitofusRespawn.transition(player).orElseThrow();
            helper.assertTrue(plaza.newLevel() == helper.getLevel(), "in Mitofus");
            BlockPos landing = WorldSites.landingFor(helper.getLevel().getSeed()).orElseThrow();
            BlockPos spot = VrHelmetService.freeSpot(helper.getLevel(), landing, "respawn", player);
            helper.assertTrue(plaza.pos().equals(new Vec3(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5)),
                    "Covadonga's plaza, not the last save: " + plaza.pos());
            helper.assertTrue(plaza.yRot() == player.getYRot(), "looking the same way");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theRespawnEventIsOnlyChangedForADeathInMitofus(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        ServerLevel level = helper.getLevel();
        DimensionTransition vanilla = new DimensionTransition(level, new Vec3(0, 200, 0), Vec3.ZERO, 0.0f, 0.0f, DimensionTransition.DO_NOTHING);
        VrHelmetTests.outsideMitofus(helper, () -> {
            helper.assertTrue(MitofusRespawn.transition(player).isEmpty(), "the real world: vanilla respawn");
            PlayerRespawnPositionEvent event = NeoForge.EVENT_BUS.post(new PlayerRespawnPositionEvent(player, vanilla, false));
            helper.assertTrue(event.getDimensionTransition() == vanilla, "the event is untouched");
        });
        VrHelmetTests.inMitofus(helper, covadonga(helper), () -> {
            PlayerRespawnPositionEvent fromEnd = NeoForge.EVENT_BUS.post(new PlayerRespawnPositionEvent(player, vanilla, true));
            helper.assertTrue(fromEnd.getDimensionTransition() == vanilla, "coming from the End fight: untouched");
            PlayerRespawnPositionEvent normal = NeoForge.EVENT_BUS.post(new PlayerRespawnPositionEvent(player, vanilla, false));
            helper.assertTrue(normal.getDimensionTransition().pos().equals(MitofusRespawn.transition(player).orElseThrow().pos()),
                    "a death in Mitofus: sent to Covadonga");
        });
        helper.succeed();
    }
}
