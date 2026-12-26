package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.quest.client.NpcQuestScreen;
import com.orijua.mitofus.feature.rumor.Rumors;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.board.BoardState;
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
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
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
 * away from home when his chunk loads (a walk cut short) is put back there. He opens and closes doors. On his way home, if he
 * makes no progress he recalculates his path, and when the stuck recovery would skip a stop he is put back home instead.
 * When a board is put back up in his village while he holds its commissions, he takes them there ({@link ChiefPosting}),
 * after any welcome walk he is on.
 */
public class VillageChiefNpc extends PathfinderMob implements PeacefulNpc {
    private static final String HOME = "home";
    /** Farther than this from home with no walk: he walks back; on loading, he is put back. */
    private static final double AWAY = 2.0;

    private BlockPos home;
    private boolean homeChecked;
    private ChiefWalk walk;
    /** Bringing the commissions to a board put back up, or null. */
    private ChiefPosting posting;
    /** The board he could not reach to post at: he does not try it again (the fallback posts there). */
    /** The board generation he could not reach; a board put back later, even at the same spot, is a new generation. */
    private int gaveUpGeneration = -1;
    private final ChiefWalk.Progress homeProgress = new ChiefWalk.Progress();

    public VillageChiefNpc(EntityType<? extends VillageChiefNpc> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    /** The last resort of the stuck recovery: straight back to his home spot. */
    void putBackHome() {
        getNavigation().stop();
        teleportTo(home().getX() + 0.5, home().getY(), home().getZ() + 0.5);
        homeProgress.reset();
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

    /** Whether he is on his way to post the commissions on a board, or posting them. */
    public boolean isPosting() {
        return posting != null;
    }

    /** For tests: as if he had given up on the board of {@code generation}. */
    public void gaveUpOn(int generation) {
        gaveUpGeneration = generation;
    }

    void setPosting(ChiefPosting posting) {
        this.posting = posting;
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
            return;
        }
        if (posting == null && tickCount % 20 == 0) {
            posting = ChiefPosting.wanted(this, gaveUpGeneration).orElse(null);
        }
        if (posting != null) {
            ChiefPosting current = posting;
            if (!current.tick(this)) {
                posting = null;
                if (!current.posting() && CommissionBoards.state(level().getServer()) == BoardState.WAITING) {
                    gaveUpGeneration = current.generation();
                }
            }
            return;
        }
        if (!blockPosition().closerToCenterThan(home.getCenter(), AWAY)) {
            walkHome();
        } else {
            homeProgress.reset();
        }
    }

    /** Back home after a walk, recovering if he gets stuck on the way. */
    private void walkHome() {
        CovadongaBalance balance = CovadongaBalance.current();
        switch (balance.stuck().step(homeProgress.tick(this, home))) {
            case RECALCULATE, ALTERNATIVE -> getNavigation().stop();
            case SKIP -> {
                putBackHome();
                return;
            }
            case NONE -> {
            }
        }
        if (getNavigation().isDone() && tickCount % 20 == 0) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, balance.walkSpeed());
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

    /** Vanilla only advances the arm swing of players and monsters. */
    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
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
        if (CommissionBoards.state(player.server) != BoardState.STANDING) {
            return false;
        }
        var quests = QuestService.get(player);
        return quests.active().keySet().stream().anyMatch(id -> Definitions.get(level(), ModDatapackRegistries.QUEST, id)
                .filter(quest -> quest.atBoard(BoardState.STANDING) && quest.isGivenBy(ModEntities.VILLAGE_CHIEF.get())).isPresent());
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
