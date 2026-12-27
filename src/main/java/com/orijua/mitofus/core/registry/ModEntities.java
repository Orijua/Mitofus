package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.BoneLord;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.coach.CoachmanNpc;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.storage.StorekeeperNpc;
import com.orijua.mitofus.feature.sancho.Mesnadero;
import com.orijua.mitofus.feature.sancho.CondeNuno;
import com.orijua.mitofus.feature.eibar.MenciaNpc;
import com.orijua.mitofus.feature.eibar.VelascoNpc;
import com.orijua.mitofus.feature.eibar.LevanteThug;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

/** Custom entities. Each living one also needs its attributes (below) and a renderer (MitofusClient). */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Mitofus.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BlacksmithNpc>> BLACKSMITH = ENTITIES.register("blacksmith",
            () -> EntityType.Builder.of(BlacksmithNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("blacksmith"));

    public static final DeferredHolder<EntityType<?>, EntityType<VillageChiefNpc>> VILLAGE_CHIEF = ENTITIES.register("village_chief",
            () -> EntityType.Builder.of(VillageChiefNpc::new, MobCategory.MISC)
                    // Under 1.9375 tall, so on a carpet (1/16) his head still clears a two-block doorway (#426).
                    .sized(0.6f, 1.9f)
                    .clientTrackingRange(10)
                    .build("village_chief"));

    public static final DeferredHolder<EntityType<?>, EntityType<CoachmanNpc>> COACHMAN = ENTITIES.register("coachman",
            () -> EntityType.Builder.of(CoachmanNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("coachman"));

    public static final DeferredHolder<EntityType<?>, EntityType<StorekeeperNpc>> STOREKEEPER = ENTITIES.register("storekeeper",
            () -> EntityType.Builder.of(StorekeeperNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("storekeeper"));

    public static final DeferredHolder<EntityType<?>, EntityType<BoneLord>> BONE_LORD = ENTITIES.register("bone_lord",
            () -> EntityType.Builder.of(BoneLord::new, MobCategory.MONSTER)
                    .sized(0.7f, 2.4f) // the wither skeleton's hitbox; the scale attribute grows it to boss size
                    .clientTrackingRange(10)
                    .build("bone_lord"));

    // An apprentice blacksmith hired with a contract from Smith: forges alone at a smithing anvil (chest in, barrel out).
    public static final DeferredHolder<EntityType<?>, EntityType<ApprenticeSmith>> APPRENTICE_SMITH = ENTITIES.register("apprentice_smith",
            () -> EntityType.Builder.of(ApprenticeSmith::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("apprentice_smith"));

    // Conde Nuno and his knights: peaceful in his manor near Covadonga, hunters once Sancho's book is appraised.
    public static final DeferredHolder<EntityType<?>, EntityType<CondeNuno>> CONDE_NUNO = ENTITIES.register("conde_nuno",
            () -> EntityType.Builder.of(CondeNuno::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("conde_nuno"));

    public static final DeferredHolder<EntityType<?>, EntityType<Mesnadero>> MESNADERO = ENTITIES.register("mesnadero",
            () -> EntityType.Builder.of(Mesnadero::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("mesnadero"));

    // A spell's bolt that is not fire (Flame Bolt with Water in the Alchemist's Staff); sized and tracked like the small fireball.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.effect.SpellBolt>> SPELL_BOLT =
            ENTITIES.register("spell_bolt", () -> EntityType.Builder.<com.orijua.mitofus.feature.effect.SpellBolt>of(
                            com.orijua.mitofus.feature.effect.SpellBolt::new, MobCategory.MISC)
                    .sized(0.3125f, 0.3125f)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("spell_bolt"));

    // The champion of a duel trial: called for one player by a quest (feature.trial.DuelService).
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.trial.DuelChampion>> DUEL_CHAMPION =
            ENTITIES.register("duel_champion", () -> EntityType.Builder.of(com.orijua.mitofus.feature.trial.DuelChampion::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("duel_champion"));

    // Velasco, Eibar's old blacksmith: drinks in his ruined smithy until Sancho's successor comes to help.
    public static final DeferredHolder<EntityType<?>, EntityType<VelascoNpc>> VELASCO = ENTITIES.register("velasco",
            () -> EntityType.Builder.of(VelascoNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("velasco"));

    // The Compañía de Levante's thugs: sent into Velasco's smithy for the player who takes "The Blacksmith's Rage".
    public static final DeferredHolder<EntityType<?>, EntityType<LevanteThug>> LEVANTE_THUG = ENTITIES.register("levante_thug",
            () -> EntityType.Builder.of(LevanteThug::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("levante_thug"));

    // Mencia: the smith the Compañía de Levante hires for the production contest in Eibar's square.
    public static final DeferredHolder<EntityType<?>, EntityType<MenciaNpc>> MENCIA = ENTITIES.register("mencia",
            () -> EntityType.Builder.of(MenciaNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("mencia"));

    // The region mobs of the northern plateau (#403): they spawn only in Mitofus, in Earth biomes, at night.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.region.GuestiaWanderer>> GUESTIA_WANDERER =
            ENTITIES.register("guestia_wanderer", () -> EntityType.Builder.of(com.orijua.mitofus.feature.region.GuestiaWanderer::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f)
                    .eyeHeight(1.74f)
                    .clientTrackingRange(8)
                    .build("guestia_wanderer"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.region.Lobishome>> LOBISHOME =
            ENTITIES.register("lobishome", () -> EntityType.Builder.of(com.orijua.mitofus.feature.region.Lobishome::new, MobCategory.MONSTER)
                    .sized(0.6f, 0.85f) // the wolf's; the scale attribute grows it
                    .eyeHeight(0.68f)
                    .clientTrackingRange(10)
                    .build("lobishome"));

    // The lavandeira: a washerwoman of the night, only at her washing place on the western plains.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.region.Lavandeira>> LAVANDEIRA =
            ENTITIES.register("lavandeira", () -> EntityType.Builder.of(com.orijua.mitofus.feature.region.Lavandeira::new, MobCategory.MONSTER)
                    .sized(0.7f, 1.7f)
                    .eyeHeight(1.45f)
                    .clientTrackingRange(8)
                    .build("lavandeira"));

    // The bandit of Covadonga's smoke camp (#437): the vindicator's body and axe, one readable strike.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.mob.CovadongaBandit>> COVADONGA_BANDIT =
            ENTITIES.register("covadonga_bandit", () -> EntityType.Builder.of(com.orijua.mitofus.feature.mob.CovadongaBandit::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f) // the vindicator's
                    .clientTrackingRange(8)
                    .build("covadonga_bandit"));

    // La Tarasca, the shelled earth boss of the plateau hollow: a wide, low beast.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.mob.Tarasca>> TARASCA =
            ENTITIES.register("tarasca", () -> EntityType.Builder.of(com.orijua.mitofus.feature.mob.Tarasca::new, MobCategory.MONSTER)
                    .sized(2.0f, 1.9f)
                    .eyeHeight(1.4f)
                    .clientTrackingRange(10)
                    .build("tarasca"));

    // The Cuélebre: this is its head, the rest is drawn from its heap. It moves fast on a set path, so it is sent every tick.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.mob.Cuelebre>> CUELEBRE =
            ENTITIES.register("cuelebre", () -> EntityType.Builder.of(com.orijua.mitofus.feature.mob.Cuelebre::new, MobCategory.MONSTER)
                    .sized(1.6f, 1.4f)
                    .eyeHeight(0.9f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build("cuelebre"));

    // The xana of the Cuélebre's cave, only in its ending: never saved, nothing touches her.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.mob.Xana>> XANA =
            ENTITIES.register("xana", () -> EntityType.Builder.of(com.orijua.mitofus.feature.mob.Xana::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .noSave()
                    .noSummon()
                    .build("xana"));

    // A straw figure to measure blows on: placed by a player with its item, never spawned by the world.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.training.TrainingDummy>> TRAINING_DUMMY =
            ENTITIES.register("training_dummy", () -> EntityType.Builder.of(com.orijua.mitofus.feature.training.TrainingDummy::new, MobCategory.MISC)
                    .sized(0.6f, 1.9f)
                    .eyeHeight(1.6f)
                    .clientTrackingRange(10)
                    .build("training_dummy"));

    // The explorer of the wolf-pack trail beyond Covadonga's smoke camp (#563): waits on a rock ledge until the trail is clear.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.npc.ExplorerNpc>> EXPLORER =
            ENTITIES.register("explorer", () -> EntityType.Builder.of(com.orijua.mitofus.feature.npc.ExplorerNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("explorer"));

    // The general merchant (pilot): only an operator command puts one in the world.
    public static final DeferredHolder<EntityType<?>, EntityType<com.orijua.mitofus.feature.npc.GeneralMerchantNpc>> GENERAL_MERCHANT =
            ENTITIES.register("general_merchant", () -> EntityType.Builder.of(com.orijua.mitofus.feature.npc.GeneralMerchantNpc::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f)
                    .clientTrackingRange(10)
                    .build("general_merchant"));

    private ModEntities() {
    }

    /** The NPCs with a quest window: a quest's "giver" must be one of them. */
    public static Set<EntityType<?>> questGivers() {
        return Set.of(BLACKSMITH.get(), VILLAGE_CHIEF.get(), CONDE_NUNO.get(), VELASCO.get(), EXPLORER.get());
    }

    /** Region mobs spawn only in the Mitofus dimension, in the dark, on the ground (where: the biome modifier). */
    public static void registerSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        event.register(GUESTIA_WANDERER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.orijua.mitofus.feature.region.RegionSpawns::canSpawn, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(LOBISHOME.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.orijua.mitofus.feature.region.RegionSpawns::canSpawn, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BLACKSMITH.get(), BlacksmithNpc.createAttributes().build());
        event.put(VILLAGE_CHIEF.get(), VillageChiefNpc.createAttributes().build());
        event.put(COACHMAN.get(), CoachmanNpc.createAttributes().build());
        event.put(STOREKEEPER.get(), StorekeeperNpc.createAttributes().build());
        event.put(BONE_LORD.get(), BoneLord.createAttributes().build());
        event.put(APPRENTICE_SMITH.get(), ApprenticeSmith.createAttributes().build());
        event.put(CONDE_NUNO.get(), CondeNuno.createAttributes().build());
        event.put(MESNADERO.get(), Mesnadero.createAttributes().build());
        event.put(DUEL_CHAMPION.get(), com.orijua.mitofus.feature.trial.DuelChampion.createAttributes().build());
        event.put(VELASCO.get(), VelascoNpc.createAttributes().build());
        event.put(LEVANTE_THUG.get(), LevanteThug.createAttributes().build());
        event.put(MENCIA.get(), MenciaNpc.createAttributes().build());
        event.put(GUESTIA_WANDERER.get(), com.orijua.mitofus.feature.region.GuestiaWanderer.createAttributes().build());
        event.put(LOBISHOME.get(), com.orijua.mitofus.feature.region.Lobishome.createAttributes().build());
        event.put(LAVANDEIRA.get(), com.orijua.mitofus.feature.region.Lavandeira.createAttributes().build());
        event.put(TARASCA.get(), com.orijua.mitofus.feature.mob.Tarasca.createAttributes().build());
        event.put(CUELEBRE.get(), com.orijua.mitofus.feature.mob.Cuelebre.createAttributes().build());
        event.put(XANA.get(), com.orijua.mitofus.feature.mob.Xana.createAttributes().build());
        event.put(EXPLORER.get(), com.orijua.mitofus.feature.npc.ExplorerNpc.createAttributes().build());
        event.put(GENERAL_MERCHANT.get(), com.orijua.mitofus.feature.npc.GeneralMerchantNpc.createAttributes().build());
        event.put(COVADONGA_BANDIT.get(), net.minecraft.world.entity.monster.Vindicator.createAttributes().build());
        event.put(TRAINING_DUMMY.get(), com.orijua.mitofus.feature.training.TrainingDummy.createAttributes().build());
    }
}
