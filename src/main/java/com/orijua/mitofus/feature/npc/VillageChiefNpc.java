package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.feature.quest.client.NpcQuestScreen;
import com.orijua.mitofus.feature.rumor.Rumors;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The village chief of Covadonga (own design): gives the quests that aren't smithing. Right-click opens the
 * chief's quest window. Like the blacksmith, it stays where it is placed, never despawns and only takes damage from
 * creative players or /kill.
 * <p>
 * He has a home, the spot where he stands in his house (saved; a chief from before it was saved takes the spot where he
 * first stands). He leaves it only for his welcome walk ({@link ChiefWalk}), walks back when it is over, and a chief found
 * away from home when his chunk loads (a walk cut short) is put back there.
 */
public class VillageChiefNpc extends PathfinderMob implements PeacefulNpc {
    private static final String HOME = "home";
    /** Farther than this from home with no walk: he walks back; on loading, he is put back. */
    private static final double AWAY = 2.0;

    private BlockPos home;
    private boolean homeChecked;
    private ChiefWalk walk;

    public VillageChiefNpc(EntityType<? extends VillageChiefNpc> type, Level level) {
        super(type, level);
    }

    /** Where he lives: where he goes back to after a walk. */
    public BlockPos home() {
        return home != null ? home : blockPosition();
    }

    /** The walk he is on, or null. */
    public ChiefWalk walk() {
        return walk;
    }

    void setWalk(ChiefWalk walk) {
        this.walk = walk;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) {
            home = blockPosition();
        }
        if (!homeChecked) {
            homeChecked = true;
            if (!blockPosition().closerToCenterThan(home.getCenter(), AWAY)) {
                moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, getYRot(), getXRot());
            }
        }
        if (walk != null) {
            walk.tick(this);
        } else if (!blockPosition().closerToCenterThan(home.getCenter(), AWAY) && getNavigation().isDone() && tickCount % 20 == 0) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5,
                    com.orijua.mitofus.core.config.CovadongaBalance.current().walkSpeed());
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.put(HOME, NbtUtils.writeBlockPos(home));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, HOME).ifPresent(pos -> home = pos);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive()) {
            return super.mobInteract(player, hand);
        }
        if (level().isClientSide) {
            // Only runs on the client, so the client-only class is never loaded on a server.
            NpcQuestScreen.openChief(this);
        } else if (player instanceof ServerPlayer serverPlayer) {
            Rumors.hear(serverPlayer, getType());
            if (hasMovedCommission(serverPlayer)) {
                ChiefWalk.say(this, serverPlayer, "board_moved");
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** The player has a commission of his that the board has taken while they had it active. */
    private boolean hasMovedCommission(ServerPlayer player) {
        if (!CommissionBoards.standing(player.server)) {
            return false;
        }
        var quests = QuestService.get(player);
        return quests.active().keySet().stream().anyMatch(id -> Definitions.get(level(), ModDatapackRegistries.QUEST, id)
                .filter(quest -> quest.atBoard(true) && quest.isGivenBy(ModEntities.VILLAGE_CHIEF.get())).isPresent());
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return NpcRules.isInvulnerableTo(source);
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
