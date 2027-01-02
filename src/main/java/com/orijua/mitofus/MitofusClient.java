/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus;

import com.orijua.mitofus.feature.guide.StatusOpenedPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.orijua.mitofus.core.client.MitofusTabs;
import com.orijua.mitofus.core.client.MitofusTooltips;
import com.orijua.mitofus.feature.npc.client.MitofusShop;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModMenus;
import com.orijua.mitofus.feature.mob.client.BoneLordRenderer;
import com.orijua.mitofus.feature.mob.client.MobLevelNameTags;
import com.orijua.mitofus.feature.npc.client.NpcNameColors;
import com.orijua.mitofus.feature.notification.ClientNotifications;
import com.orijua.mitofus.feature.notification.client.SystemNotificationHudLayer;
import com.orijua.mitofus.feature.npc.client.NpcModel;
import com.orijua.mitofus.feature.npc.client.NpcRenderer;
import com.orijua.mitofus.feature.sancho.client.NunoRenderer;
import com.orijua.mitofus.feature.progression.client.JobXpHudLayer;
import com.orijua.mitofus.feature.progression.client.XpHudLayer;
import com.orijua.mitofus.feature.quest.client.QuestTrackerHudLayer;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.skill.UseSkillPayload;
import com.orijua.mitofus.feature.form.client.FormHudLayer;
import com.orijua.mitofus.feature.skill.client.ManaHudLayer;
import com.orijua.mitofus.feature.skill.client.SkillSlotsHudLayer;
import com.orijua.mitofus.feature.smelting.client.SmelterScreen;
import com.orijua.mitofus.feature.smithing.client.SmithingAnvilScreen;
import com.orijua.mitofus.feature.eibar.client.MenciaRenderer;
import com.orijua.mitofus.feature.eibar.client.LevanteThugRenderer;
import com.orijua.mitofus.feature.mob.Restraint;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Client-only entry point: never loaded on a dedicated server, so it may use client classes freely. */
@Mod(value = Mitofus.MODID, dist = Dist.CLIENT)
public class MitofusClient {
    private static final String KEY_CATEGORY = "key.categories.mitofus";

    public static final KeyMapping OPEN_STATUS = key("status", GLFW.GLFW_KEY_K);
    /** One key per skill slot; the HUD shows their bound letters. */
    public static final List<KeyMapping> SKILL_KEYS = List.of(
            key("skill_1", GLFW.GLFW_KEY_Z),
            key("skill_2", GLFW.GLFW_KEY_X),
            key("skill_3", GLFW.GLFW_KEY_C));
    /** Casts the held weapon's own skill (Bisection on a Legendary Guadalete); its HUD slot only shows while one is held. */
    public static final KeyMapping WEAPON_SKILL = key("weapon_skill", GLFW.GLFW_KEY_V);
    /** Toggles the combat mode: the number keys cast the 9 slots of the current page instead of choosing the hotbar. */
    public static final KeyMapping COMBAT_MODE = key("combat_mode", GLFW.GLFW_KEY_R);
    /** Changes the page of skill slots while in combat mode (Tab by default, as decided; it shares the key with the player list). */
    public static final KeyMapping NEXT_PAGE = key("next_page", GLFW.GLFW_KEY_TAB);

    public MitofusClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.orijua.mitofus.feature.quest.client.QuestTrackerPosition.SPEC);
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.orijua.mitofus.feature.vfx.client.VfxSettings.SPEC,
                "mitofus-vfx-client.toml");
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.orijua.mitofus.feature.notification.client.NoticeSettings.SPEC,
                "mitofus-notices-client.toml");
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.orijua.mitofus.feature.skill.client.SkillHudSettings.SPEC,
                "mitofus-skills-client.toml");
        // Mods list > Mitofus > Config: the client settings (visual effects, notices, skill slots, quest panel position) can be changed in game.
        modContainer.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener(com.orijua.mitofus.feature.vfx.client.VfxCues.INSTANCE));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener(com.orijua.mitofus.feature.weapon.client.ShieldPatternTextures.INSTANCE));
        modEventBus.addListener(com.orijua.mitofus.feature.vfx.client.VfxParticles::register);
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.region.client.GuestiaWandererModel.LAYER, com.orijua.mitofus.feature.region.client.GuestiaWandererModel::createLayer));
        com.orijua.mitofus.core.client.TitleScreenPack.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.vfx.client.VfxImpact.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.vfx.client.VfxPlayer.tick());
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.vfx.client.VfxImpact::onCameraAngles);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.vfx.client.HitText.tick());
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.vfx.client.HitText::onLevelRendered);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.training.client.DamageNumbers.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.equipment.client.DurabilityHudLayer.tick());
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.training.client.DamageNumbers::onLevelRendered);
        // Last, so a drawing that another mod cancels or changes is left to it.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, com.orijua.mitofus.feature.vfx.client.HitLeans::onRenderPre);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.vfx.client.HitLeans::onRenderPost);
        modEventBus.addListener(com.orijua.mitofus.feature.form.client.FormAuraLayer::registerDefinitions);
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.mob.client.TarascaModel.LAYER, com.orijua.mitofus.feature.mob.client.TarascaModel::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.training.client.TrainingDummyModel.LAYER, com.orijua.mitofus.feature.training.client.TrainingDummyModel::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.mob.client.BoneLordModel.LAYER, com.orijua.mitofus.feature.mob.client.BoneLordModel::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.region.client.LobishomeModel.LAYER, com.orijua.mitofus.feature.region.client.LobishomeModel::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.region.client.LavandeiraModel.LAYER, com.orijua.mitofus.feature.region.client.LavandeiraModel::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                NpcModel.LAYER, NpcModel::createLayer));
        modEventBus.addListener(com.orijua.mitofus.feature.form.client.FormAuraLayer::addLayers);
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> NunoRenderer.registerLayers(event));
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.form.client.FormAuras::tick);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.mob.client.BossAuras::tick);
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.mob.client.CuelebreRenderer.LAYER, com.orijua.mitofus.feature.mob.client.CuelebreRenderer::createLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.mob.client.CuelebreRenderer.MARK_LAYER, com.orijua.mitofus.feature.mob.client.CuelebreRenderer::createMarkLayer));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> event.registerLayerDefinition(
                com.orijua.mitofus.feature.mob.client.XanaModel.LAYER, com.orijua.mitofus.feature.mob.client.XanaModel::createLayer));
        modEventBus.addListener(com.orijua.mitofus.feature.mob.client.CuelebrePiece::addLayers);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.mob.client.CuelebrePiece::tick);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.mob.client.CuelebrePiece::onRenderHand);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.region.client.LobishomeEffects::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            com.orijua.mitofus.feature.vfx.client.VfxTimelines.tick();
            com.orijua.mitofus.feature.vfx.client.VfxCameraSequence.tick();
        });
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.vfx.client.VfxCameraSequence::onMovementInput);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> com.orijua.mitofus.feature.vfx.client.VfxTimelines.clear());
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) ->
                com.orijua.mitofus.core.client.RankColors.register(event));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) ->
                event.register((state, level, pos, layer) -> state.getValue(com.orijua.mitofus.feature.alchemy.InfusionCauldronBlock.STAGE).color(),
                        com.orijua.mitofus.core.registry.ModBlocks.MOUNTAIN_THYME_CAULDRON.get()));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) ->
                com.orijua.mitofus.feature.bag.client.BagPreview.registerColor(event));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent event) ->
                com.orijua.mitofus.feature.bag.client.BagPreview.registerTooltip(event));
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.bag.client.BagPreview::onTooltip);
        modEventBus.addListener(com.orijua.mitofus.feature.portal.client.CrossingScreen::register);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> com.orijua.mitofus.feature.portal.client.CrossingEffect.tick());
        modEventBus.addListener(MitofusClient::onRegisterKeys);
        modEventBus.addListener(MitofusClient::onRegisterScreens);
        modEventBus.addListener(MitofusClient::onRegisterGuiLayers);
        modEventBus.addListener(MitofusClient::onRegisterRenderers);
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) ->
                event.enqueueWork(com.orijua.mitofus.feature.weapon.client.WeaponItemProperties::register));
        modEventBus.addListener(com.orijua.mitofus.feature.weapon.client.WeaponItemProperties::registerExtensions);
        modEventBus.addListener(com.orijua.mitofus.feature.equipment.client.RatingGlints::registerBuffers);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.equipment.client.RatingFrames::onContainerBackground);
        NeoForge.EVENT_BUS.addListener(MitofusClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(MitofusClient::onClientTickPre);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> com.orijua.mitofus.feature.skill.client.ClientCombat.reset());
        // Combat mode swaps the hotbar for the skill row, drawn in the same place (SkillSlotsHudLayer).
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) -> {
            if (event.getName().equals(VanillaGuiLayers.HOTBAR) && com.orijua.mitofus.feature.skill.client.ClientCombat.active()) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.mob.client.RestraintClient::onMovementInput);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.mob.client.RestraintClient::onClientTick);
        modEventBus.addListener(com.orijua.mitofus.feature.mob.client.WolfMouthLayer::registerDefinitions);
        modEventBus.addListener(com.orijua.mitofus.feature.mob.client.WolfMouthLayer::addLayers);
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) ->
                com.orijua.mitofus.feature.mob.client.EliteGlowLayer.addLayers(event));
        NeoForge.EVENT_BUS.addListener(MobLevelNameTags::onRenderNameTag);
        NeoForge.EVENT_BUS.addListener(NpcNameColors::onRenderNameTag);
        // After the listeners that change the name: it draws the name as they left it.
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.bestiary.client.TargetDisplay::onRenderNameTag);
        NeoForge.EVENT_BUS.addListener(com.orijua.mitofus.feature.bestiary.client.TargetDisplay::onClientTick);
        NeoForge.EVENT_BUS.addListener(MitofusTooltips::onTooltipColor);
        NeoForge.EVENT_BUS.addListener(MitofusShop::onScreenOpening);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientNotifications.clear());
        // Definitions a /reload sent belong to that world only.
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> com.orijua.mitofus.core.registry.DefinitionOverlay.clearClient());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> com.orijua.mitofus.feature.economy.ClientOffer.clear());
    }

    private static KeyMapping key(String name, int defaultKey) {
        return new KeyMapping("key.mitofus." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, defaultKey, KEY_CATEGORY);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_STATUS);
        SKILL_KEYS.forEach(event::register);
        event.register(WEAPON_SKILL);
        event.register(COMBAT_MODE);
        event.register(NEXT_PAGE);
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SMITHING_ANVIL.get(), SmithingAnvilScreen::new);
        event.register(ModMenus.SMELTER.get(), SmelterScreen::new);
        event.register(ModMenus.COOKING_POT.get(), com.orijua.mitofus.feature.cooking.client.CookingScreen::new);
        event.register(ModMenus.SMITH_SHOP.get(), com.orijua.mitofus.feature.npc.client.SmithShopScreen::new);
        event.register(ModMenus.MATERIALS_BAG.get(), net.minecraft.client.gui.screens.inventory.ContainerScreen::new);
        event.register(ModMenus.GENERAL_MERCHANT.get(), com.orijua.mitofus.feature.npc.client.GeneralMerchantScreen::new);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.orijua.mitofus.core.registry.ModBlockEntities.CUTTING_BLOCK.get(),
                com.orijua.mitofus.feature.woodcutting.client.CuttingBlockRenderer::new);
        event.registerBlockEntityRenderer(com.orijua.mitofus.core.registry.ModBlockEntities.PORTAL.get(),
                com.orijua.mitofus.feature.portal.client.PortalRenderer::new);
        // Arrows from named bows and crossbows show the weapon's look; every other arrow draws as vanilla.
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.ARROW, com.orijua.mitofus.feature.weapon.client.SignatureArrowRenderer::new);
        event.registerEntityRenderer(ModEntities.BLACKSMITH.get(), context -> new NpcRenderer<>(context, NpcRenderer.BLACKSMITH, NpcModel.Manner.BLACKSMITH));
        event.registerEntityRenderer(ModEntities.VILLAGE_CHIEF.get(), context -> new NpcRenderer<>(context, NpcRenderer.VILLAGE_CHIEF, NpcModel.Manner.CHIEF));
        event.registerEntityRenderer(ModEntities.COACHMAN.get(), context -> new NpcRenderer<>(context, NpcRenderer.COACHMAN, NpcModel.Manner.COACHMAN));
        event.registerEntityRenderer(ModEntities.STOREKEEPER.get(), context -> new NpcRenderer<>(context, NpcRenderer.STOREKEEPER));
        event.registerEntityRenderer(ModEntities.BONE_LORD.get(), BoneLordRenderer::new);
        event.registerEntityRenderer(ModEntities.APPRENTICE_SMITH.get(), context -> new NpcRenderer<>(context, NpcRenderer.APPRENTICE_SMITH, NpcModel.Manner.APPRENTICE));
        event.registerEntityRenderer(ModEntities.CONDE_NUNO.get(), NunoRenderer::nuno);
        event.registerEntityRenderer(ModEntities.MESNADERO.get(), NunoRenderer::knight);
        event.registerEntityRenderer(ModEntities.DUEL_CHAMPION.get(), com.orijua.mitofus.feature.trial.client.DuelChampionRenderer::new);
        event.registerEntityRenderer(ModEntities.SPELL_BOLT.get(),
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 0.75f, true));
        event.registerEntityRenderer(ModEntities.VELASCO.get(), context -> new NpcRenderer<>(context, NpcRenderer.VELASCO));
        event.registerEntityRenderer(ModEntities.EXPLORER.get(), context -> new NpcRenderer<>(context, NpcRenderer.EXPLORER));
        // A borrowed look until the merchant has an approved one of its own.
        event.registerEntityRenderer(ModEntities.GENERAL_MERCHANT.get(), context -> new NpcRenderer<>(context, NpcRenderer.STOREKEEPER));
        event.registerEntityRenderer(ModEntities.LEVANTE_THUG.get(), LevanteThugRenderer::new);
        event.registerEntityRenderer(ModEntities.MENCIA.get(), MenciaRenderer::new);
        event.registerEntityRenderer(ModEntities.GUESTIA_WANDERER.get(), com.orijua.mitofus.feature.region.client.GuestiaWandererRenderer::new);
        event.registerEntityRenderer(ModEntities.LOBISHOME.get(), com.orijua.mitofus.feature.region.client.LobishomeRenderer::new);
        event.registerEntityRenderer(ModEntities.LAVANDEIRA.get(), com.orijua.mitofus.feature.region.client.LavandeiraRenderer::new);
        event.registerEntityRenderer(ModEntities.TARASCA.get(), com.orijua.mitofus.feature.mob.client.TarascaRenderer::new);
        event.registerEntityRenderer(ModEntities.CUELEBRE.get(), com.orijua.mitofus.feature.mob.client.CuelebreRenderer::new);
        event.registerEntityRenderer(ModEntities.XANA.get(), com.orijua.mitofus.feature.mob.client.XanaRenderer::new);
        event.registerEntityRenderer(ModEntities.COVADONGA_BANDIT.get(), com.orijua.mitofus.feature.mob.client.CovadongaBanditRenderer::new);
        event.registerEntityRenderer(ModEntities.TRAINING_DUMMY.get(), com.orijua.mitofus.feature.training.client.TrainingDummyRenderer::new);
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        // Under the crosshair and every bar.
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Mitofus.id("hit_text"), com.orijua.mitofus.feature.vfx.client.HitText::render);
        event.registerAbove(Mitofus.id("hit_text"), Mitofus.id("damage_numbers"), com.orijua.mitofus.feature.training.client.DamageNumbers::render);
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, Mitofus.id("mana"), new ManaHudLayer());
        event.registerAbove(Mitofus.id("mana"), Mitofus.id("xp"), new XpHudLayer());
        event.registerAbove(Mitofus.id("xp"), Mitofus.id("form"), new FormHudLayer());
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Mitofus.id("cutting"), new com.orijua.mitofus.feature.woodcutting.client.CuttingHudLayer());
        event.registerAbove(VanillaGuiLayers.HOTBAR, Mitofus.id("skill_slots"), new SkillSlotsHudLayer());
        event.registerAbove(Mitofus.id("skill_slots"), Mitofus.id("durability"), new com.orijua.mitofus.feature.equipment.client.DurabilityHudLayer());
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Mitofus.id("job_xp"), new JobXpHudLayer());
        event.registerAboveAll(Mitofus.id("impact_frame"), com.orijua.mitofus.feature.vfx.client.VfxImpact::render);
        event.registerAboveAll(Mitofus.id("crossing"), com.orijua.mitofus.feature.portal.client.CrossingEffect::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Mitofus.id("quest_tracker"), new QuestTrackerHudLayer());
        event.registerAbove(Mitofus.id("quest_tracker"), Mitofus.id("system_notification"), new SystemNotificationHudLayer());
        event.registerAbove(Mitofus.id("system_notification"), Mitofus.id("final_class_reveal"),
                new com.orijua.mitofus.feature.notification.client.FinalClassRevealLayer());
    }

    /**
     * Before the game reads the keys: in combat mode the number keys are the skill slots, so their clicks are taken here
     * and the hotbar never sees them.
     */
    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !com.orijua.mitofus.feature.skill.client.ClientCombat.active()) {
            return;
        }
        int page = com.orijua.mitofus.feature.skill.client.ClientCombat.pageFor(
                com.orijua.mitofus.feature.progression.ProgressionService.get(minecraft.player).level());
        for (int i = 0; i < com.orijua.mitofus.feature.skill.SlotRules.PAGE_SIZE; i++) {
            while (minecraft.options.keyHotbarSlots[i].consumeClick()) {
                PacketDistributor.sendToServer(new UseSkillPayload(page * com.orijua.mitofus.feature.skill.SlotRules.PAGE_SIZE + i));
            }
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        while (OPEN_STATUS.consumeClick()) {
            // Held still, the screen would be closed in the same tick: do not open it.
            if (!Restraint.isRestrained(minecraft.player)) {
                minecraft.setScreen(MitofusTabs.createScreen());
                PacketDistributor.sendToServer(StatusOpenedPayload.INSTANCE);
            }
        }
        for (int slot = 0; slot < PlayerSkills.SLOT_COUNT; slot++) {
            while (SKILL_KEYS.get(slot).consumeClick()) {
                PacketDistributor.sendToServer(new UseSkillPayload(slot));
            }
        }
        while (WEAPON_SKILL.consumeClick()) {
            PacketDistributor.sendToServer(new UseSkillPayload(SkillService.WEAPON_SLOT));
        }
        while (COMBAT_MODE.consumeClick()) {
            com.orijua.mitofus.feature.skill.client.ClientCombat.toggle();
        }
        while (NEXT_PAGE.consumeClick()) {
            if (com.orijua.mitofus.feature.skill.client.ClientCombat.active()) {
                int level = com.orijua.mitofus.feature.progression.ProgressionService.get(minecraft.player).level();
                // Shift + the page key goes back instead of forward.
                if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
                    com.orijua.mitofus.feature.skill.client.ClientCombat.previousPage(level);
                } else {
                    com.orijua.mitofus.feature.skill.client.ClientCombat.nextPage(level);
                }
            }
        }
    }
}
