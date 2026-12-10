package com.orijua.mitofus.feature.trial;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.mob.AltamiraKeeper;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.world.Altamira;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The brazier trial of a quest ({@link BrazierTrial}), in the Altamira sanctum. A spell (a mage projectile) that hits an unlit
 * brazier (campfire) there lights it. When the player has such a quest active and the braziers around are all lit, the Golden
 * Guardian comes: a stronger Keeper of Altamira, with its frost burst, levelled above that player. Defeating it is the milestone
 * {@link #GUARDIAN_DEFEATED}, the quest's goal, and puts the braziers out again so the trial can be played again.
 */
public final class BrazierService {
    public static final ResourceLocation GUARDIAN_DEFEATED = Mitofus.id("golden_guardian_defeated");
    /** Entity tag of the Golden Guardian (it also carries the Keeper's, for the frost burst). */
    public static final String GUARDIAN_TAG = Mitofus.MODID + ".golden_guardian";
    /** How far from a brazier the others of the same trial are. */
    public static final int RADIUS = 8;
    private static final String ORIGIN = "mitofus.brazier_origin";
    private static final ResourceLocation HEALTH_ID = Mitofus.id("golden_guardian_health");

    private BrazierService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(BrazierService::onImpact);
        gameBus.addListener(BrazierService::onDeath);
    }

    private static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof SmallFireball spell) || !(spell.getOwner() instanceof ServerPlayer player)
                || !(event.getRayTraceResult() instanceof BlockHitResult hit) || !(spell.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (isUnlitBrazier(level.getBlockState(pos)) && inAltamira(level, pos)) {
            light(player, pos);
        }
    }

    private static boolean inAltamira(ServerLevel level, BlockPos pos) {
        return level.registryAccess().registry(net.minecraft.core.registries.Registries.STRUCTURE)
                .flatMap(registry -> registry.getHolder(Altamira.KEY))
                .map(structure -> level.structureManager().getStructureWithPieceAt(pos, structure.value()).isValid())
                .orElse(false);
    }

    static boolean isUnlitBrazier(BlockState state) {
        return state.getBlock() instanceof CampfireBlock && !state.getValue(CampfireBlock.LIT) && !state.getValue(CampfireBlock.WATERLOGGED);
    }

    /** The brazier trial of the quests {@code player} has active and not done yet, with its quest. */
    public static Optional<Map.Entry<ResourceLocation, BrazierTrial>> activeTrial(ServerPlayer player) {
        for (ResourceLocation quest : QuestService.get(player).active().keySet()) {
            Optional<BrazierTrial> trial = Definitions.get(player.level(), ModDatapackRegistries.QUEST, quest).flatMap(q -> q.braziers());
            if (trial.isPresent() && !QuestService.progressDone(player, quest)) {
                return Optional.of(Map.entry(quest, trial.get()));
            }
        }
        return Optional.empty();
    }

    /**
     * {@code player}'s spell lights the brazier at {@code pos}. With a brazier trial active, they are told how many are lit
     * around, and when that is the trial's count the Golden Guardian comes. @return the guardian, or null if none came.
     */
    @Nullable
    public static Mob light(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!isUnlitBrazier(state)) {
            return null;
        }
        level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, true));
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
        Optional<Map.Entry<ResourceLocation, BrazierTrial>> trial = activeTrial(player);
        if (trial.isEmpty()) {
            return null;
        }
        List<BlockPos> braziers = braziersAround(level, pos);
        int lit = (int) braziers.stream().filter(at -> level.getBlockState(at).getValue(CampfireBlock.LIT)).count();
        int count = trial.get().getValue().count();
        player.displayClientMessage(Component.translatable("message.mitofus.brazier_lit", Math.min(lit, count), count), true);
        if (lit < count || guardianNear(level, pos)) {
            return null;
        }
        return callGuardian(player, centre(braziers), trial.get().getValue());
    }

    /** Every brazier (lit or not) within {@link #RADIUS} of {@code pos}. */
    static List<BlockPos> braziersAround(ServerLevel level, BlockPos pos) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-RADIUS, -2, -RADIUS), pos.offset(RADIUS, 2, RADIUS))) {
            if (level.getBlockState(at).getBlock() instanceof CampfireBlock) {
                result.add(at.immutable());
            }
        }
        return result;
    }

    private static BlockPos centre(List<BlockPos> braziers) {
        double x = 0;
        double z = 0;
        int y = Integer.MAX_VALUE;
        for (BlockPos at : braziers) {
            x += at.getX();
            z += at.getZ();
            y = Math.min(y, at.getY());
        }
        return BlockPos.containing(x / braziers.size(), y, z / braziers.size());
    }

    private static boolean guardianNear(ServerLevel level, BlockPos pos) {
        return !level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(RADIUS * 3), BrazierService::isGuardian).isEmpty();
    }

    public static boolean isGuardian(Mob mob) {
        return mob.getTags().contains(GUARDIAN_TAG);
    }

    /** The Golden Guardian, at {@code at}, levelled above {@code player}. */
    @Nullable
    static Mob callGuardian(ServerPlayer player, BlockPos at, BrazierTrial trial) {
        ServerLevel level = player.serverLevel();
        Stray guardian = EntityType.STRAY.create(level);
        if (guardian == null) {
            return null;
        }
        guardian.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        guardian.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        guardian.addTag(GUARDIAN_TAG);
        guardian.addTag(AltamiraKeeper.TAG);
        guardian.setCustomName(Component.translatable("entity.mitofus.golden_guardian"));
        guardian.setPersistenceRequired();
        guardian.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        guardian.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            guardian.setDropChance(slot, 0.0f);
        }
        guardian.getPersistentData().putLong(ORIGIN, at.asLong());
        // Levelled here, so the Keeper's own levelling (on joining the world) leaves it as it is and only adds the frost burst.
        MobLevelService.assign(guardian, new MobLevel(ProgressionService.get(player).level() + trial.guardianLevelsAbovePlayer(), true),
                MobBalance.current());
        AttributeInstance health = guardian.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && trial.guardianHealthMultiplier() > 1.0) {
            health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_ID, trial.guardianHealthMultiplier() - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        guardian.setHealth(guardian.getMaxHealth());
        guardian.setTarget(player);
        level.addFreshEntity(guardian);
        player.sendSystemMessage(Component.translatable("message.mitofus.guardian_comes"));
        level.playSound(null, at, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7f, 1.4f);
        return guardian;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob guardian) || !isGuardian(guardian) || !(guardian.level() instanceof ServerLevel level)) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player && activeTrial(player).isPresent()) {
            GoalTracker.milestone(player, GUARDIAN_DEFEATED);
            player.sendSystemMessage(Component.translatable("message.mitofus.guardian_defeated"));
        }
        // The braziers go out, ready for the next one who comes.
        BlockPos origin = BlockPos.of(guardian.getPersistentData().getLong(ORIGIN));
        for (BlockPos at : braziersAround(level, origin)) {
            BlockState state = level.getBlockState(at);
            if (state.getValue(CampfireBlock.LIT)) {
                level.setBlockAndUpdate(at, state.setValue(CampfireBlock.LIT, false));
            }
        }
    }
}
