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

import com.orijua.mitofus.feature.guide.FirstStepsGuide;
import com.mojang.logging.LogUtils;
import com.orijua.mitofus.core.debug.DebugCommands;
import com.orijua.mitofus.core.network.ModNetwork;
import com.orijua.mitofus.core.registry.ModArmorMaterials;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModCreativeTabs;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.core.registry.ModParticles;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModLoot;
import com.orijua.mitofus.core.registry.ModMenus;
import com.orijua.mitofus.core.registry.ModRecipes;
import com.orijua.mitofus.core.registry.ModWorldgen;
import com.orijua.mitofus.core.validation.ContentValidationEvents;
import com.orijua.mitofus.datagen.ModDataGenerators;
import com.orijua.mitofus.feature.vrhelmet.CombatClock;
import com.orijua.mitofus.feature.mob.Restraint;
import com.orijua.mitofus.core.save.SaveMigrations;
import com.orijua.mitofus.feature.vrhelmet.MitofusRespawn;
import com.orijua.mitofus.feature.vrhelmet.WorldSeparation;
import com.orijua.mitofus.feature.equipment.EquipmentEvents;
import com.orijua.mitofus.feature.equipment.LootEvents;
import com.orijua.mitofus.feature.view.Observation;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.mob.MobLevelEvents;
import com.orijua.mitofus.feature.npc.NpcLevels;
import com.orijua.mitofus.feature.mob.StunService;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.npc.ApprenticeAssignments;
import com.orijua.mitofus.feature.npc.ApprenticeRoster;
import com.orijua.mitofus.feature.npc.Illumination;
import com.orijua.mitofus.feature.sancho.NunoBetrayal;
import com.orijua.mitofus.feature.sancho.LegendTitle;
import com.orijua.mitofus.feature.progression.ProgressionEvents;
import com.orijua.mitofus.feature.progression.XpRateService;
import com.orijua.mitofus.feature.quest.LoanGuard;
import com.orijua.mitofus.feature.coach.CoachService;
import com.orijua.mitofus.feature.economy.WalletEvents;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.rumor.MaterialFinds;
import com.orijua.mitofus.feature.effect.TraitEvents;
import com.orijua.mitofus.feature.skill.SkillEvents;
import com.orijua.mitofus.feature.eibar.VelascoContest;
import com.orijua.mitofus.feature.eibar.EibarStory;
import com.orijua.mitofus.feature.world.AltamiraProtection;
import com.orijua.mitofus.feature.world.MitofusOnlyEvents;
import com.orijua.mitofus.feature.world.StartingVillage;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Common entry point (runs on both client and dedicated server).
 * Every registry and event listener is wired here explicitly, so this class is the
 * single place to look to see what the mod plugs into.
 */
@Mod(Mitofus.MODID)
public class Mitofus {
    public static final String MODID = "mitofus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Mitofus(IEventBus modEventBus, ModContainer modContainer) {
        // Registries (mod bus): content must be registered before the game freezes registries.
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModArmorMaterials.ARMOR_MATERIALS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModEffects.EFFECTS.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModRecipes.RECIPE_TYPES.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModLoot.LOOT_FUNCTIONS.register(modEventBus);
        ModLoot.LOOT_MODIFIERS.register(modEventBus);
        ModWorldgen.STRUCTURE_PLACEMENTS.register(modEventBus);
        ModWorldgen.BIOME_SOURCES.register(modEventBus);
        ModWorldgen.DENSITY_FUNCTIONS.register(modEventBus);
        ModWorldgen.PLACEMENT_MODIFIERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        // Mod bus events (JSON registries, networking, creative tabs, entity attributes, datagen).
        modEventBus.addListener(ModDatapackRegistries::register);
        modEventBus.addListener(ModNetwork::register);
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(com.orijua.mitofus.feature.alchemy.InfusionCauldronBlock::registerInteractions));
        modEventBus.addListener(ModCreativeTabs::addToVanillaTabs);
        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(ModEntities::registerSpawnPlacements);
        modEventBus.addListener(ModDataGenerators::gatherData);

        // Game bus events (gameplay: kills, ticks, item attributes...).
        // First: it brings old saved data up to date before the other systems read it.
        SaveMigrations.register(NeoForge.EVENT_BUS);
        EquipmentEvents.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.weapon.Aging.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.effect.ProjectileElement.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.weapon.HomingArrows.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.weapon.ArrowLooks.register(NeoForge.EVENT_BUS);
        ProgressionEvents.register(NeoForge.EVENT_BUS);
        XpRateService.register(NeoForge.EVENT_BUS);
        SkillEvents.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.core.registry.ReloadableDefinitions.register(NeoForge.EVENT_BUS);
        TraitEvents.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.effect.StoneSkinEffect.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.form.FormContributions.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.vfx.VfxCombatEvents.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.form.FormLooks.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.mob.BossLooks.register(NeoForge.EVENT_BUS);
        MobLevelEvents.register(NeoForge.EVENT_BUS);
        CampMobs.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.mob.BossRising.register(NeoForge.EVENT_BUS, com.orijua.mitofus.feature.mob.FallenFieldRising.SITE,
                com.orijua.mitofus.feature.mob.TarascaRising.SITE, com.orijua.mitofus.feature.mob.CuelebreRising.SITE);
        com.orijua.mitofus.feature.mob.FallenFieldReadiness.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.mob.Cuelebre.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.mob.CuelebreHeap.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.region.LavandeiraNight.register(NeoForge.EVENT_BUS);
        AltamiraKeeper.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.mob.ReadableAttacks.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.trial.DuelService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.trial.BrazierService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.effect.MirrorArrow.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.training.TrainingRounds.register(NeoForge.EVENT_BUS);
        NpcLevels.register(NeoForge.EVENT_BUS);
        StunService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.accessory.ExplorerWristband.register(NeoForge.EVENT_BUS);
        LootEvents.register(NeoForge.EVENT_BUS);
        // Our own domain events (event/) have their subscribers on the same game bus.
        GoalTracker.register(NeoForge.EVENT_BUS);
        LoanGuard.register(NeoForge.EVENT_BUS);
        WalletEvents.register(NeoForge.EVENT_BUS);
        CoachService.register(NeoForge.EVENT_BUS);
        ContentValidationEvents.register(NeoForge.EVENT_BUS);
        NotificationEvents.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.danger.DangerNotices.register(NeoForge.EVENT_BUS);
        DebugCommands.register(NeoForge.EVENT_BUS);
        StartingVillage.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.board.CommissionBoards.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.world.CovadongaFixtures.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.world.CovadongaCamp.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.world.ExplorerTrail.register(NeoForge.EVENT_BUS);
        AltamiraProtection.register(NeoForge.EVENT_BUS);
        ApprenticeAssignments.register(NeoForge.EVENT_BUS);
        ApprenticeRoster.register(NeoForge.EVENT_BUS);
        Illumination.register(NeoForge.EVENT_BUS);
        Observation.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.farming.CropQuality.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.bestiary.Bestiary.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.fishing.FishingService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.tailoring.TailoringService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.bag.BagService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.woodcutting.ActiveCuts.register(NeoForge.EVENT_BUS);
        NunoBetrayal.register(NeoForge.EVENT_BUS);
        EibarStory.register(NeoForge.EVENT_BUS);
        VelascoContest.register(NeoForge.EVENT_BUS);
        LegendTitle.register(NeoForge.EVENT_BUS);
        MaterialFinds.register(NeoForge.EVENT_BUS);
        CombatClock.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.portal.PortalService.register(NeoForge.EVENT_BUS);
        com.orijua.mitofus.feature.guide.RouteSteps.register(NeoForge.EVENT_BUS);
        FirstStepsGuide.register(NeoForge.EVENT_BUS);
        WorldSeparation.register(NeoForge.EVENT_BUS);
        Restraint.register(NeoForge.EVENT_BUS);
        MitofusOnlyEvents.register(NeoForge.EVENT_BUS);
        MitofusRespawn.register(NeoForge.EVENT_BUS);

    }

    /** Shorthand for {@code mitofus:<path>}. */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
