package com.orijua.mitofus.feature.alchemy;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.FarmingBalance;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A cauldron of water with a leaf of mountain thyme in it. Over heat it steeps, reaches its point and then turns bitter, for as long as
 * {@link FarmingBalance} says; a bottle takes out what it is at that moment. The leaf is paid once, with the first bottle. Emptied, it is
 * the game's own cauldron again.
 */
public final class InfusionCauldronBlock extends AbstractCauldronBlock {
    public static final MapCodec<InfusionCauldronBlock> CODEC = simpleCodec(InfusionCauldronBlock::new);
    /** What under a cauldron keeps it hot. A block that can be lit, such as a campfire, has to be. */
    public static final TagKey<Block> HEAT = TagKey.create(Registries.BLOCK, Mitofus.id("cauldron_heat"));

    public static final IntegerProperty LEVEL = LayeredCauldronBlock.LEVEL;
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    /** Whether someone already took the first bottle, the one that gives the XP. */
    public static final BooleanProperty CREDITED = BooleanProperty.create("credited");

    private static final CauldronInteraction.InteractionMap INTERACTIONS = CauldronInteraction.newInteractionMap("mitofus_infusion");
    /** Without heat it stays as it is, and looks again this often. */
    private static final int COLD_CHECK_TICKS = 20;

    public enum Stage implements StringRepresentable {
        STEEPING("steeping", 0x86B08C),
        READY("ready", 0xE8B93C),
        BITTER("bitter", 0x553518);

        private final String name;
        private final int color;

        Stage(String name, int color) {
            this.name = name;
            this.color = color;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** The color of the water. */
        public int color() {
            return color;
        }
    }

    public InfusionCauldronBlock(BlockBehaviour.Properties properties) {
        super(properties, INTERACTIONS);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 1).setValue(STAGE, Stage.STEEPING).setValue(CREDITED, false));
    }

    /** What a leaf does in a cauldron of water, and a bottle in one with a leaf. Buckets do what they do in every cauldron. */
    public static void registerInteractions() {
        CauldronInteraction.WATER.map().put(ModItems.MOUNTAIN_THYME_LEAVES.get(), InfusionCauldronBlock::addLeaf);
        CauldronInteraction.addDefaultInteractions(INTERACTIONS.map());
        INTERACTIONS.map().put(Items.GLASS_BOTTLE, InfusionCauldronBlock::fillBottle);
    }

    @Override
    protected MapCodec<InfusionCauldronBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, STAGE, CREDITED);
    }

    static boolean heated(LevelReader level, BlockPos cauldron) {
        BlockState below = level.getBlockState(cauldron.below());
        return below.is(HEAT) && below.getOptionalValue(BlockStateProperties.LIT).orElse(true);
    }

    private static ItemInteractionResult addLeaf(BlockState water, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack leaf) {
        if (!heated(level, pos)) {
            return refuse(level, player, "message.mitofus.infusion_needs_heat");
        }
        if (!level.isClientSide) {
            player.awardStat(Stats.ITEM_USED.get(leaf.getItem()));
            leaf.consume(1, player);
            level.setBlockAndUpdate(pos, ModBlocks.MOUNTAIN_THYME_CAULDRON.get().defaultBlockState().setValue(LEVEL, water.getValue(LEVEL)));
            play(level, pos, SoundEvents.GENERIC_SPLASH, 0.3F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ItemInteractionResult fillBottle(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack bottle) {
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.STEEPING) {
            return refuse(level, player, "message.mitofus.infusion_steeping");
        }
        if (!level.isClientSide) {
            boolean bitter = stage == Stage.BITTER;
            ItemStack infusion = new ItemStack(bitter ? ModItems.BITTER_MOUNTAIN_THYME_INFUSION.get() : ModItems.MOUNTAIN_THYME_INFUSION.get());
            if (!state.getValue(CREDITED) && player instanceof ServerPlayer worker) {
                ProfessionService.worked(worker, bitter ? JobXpBalance.Activity.BITTER_INFUSION : JobXpBalance.Activity.INFUSION_AT_ITS_POINT,
                        reward -> reward.counts(infusion));
            }
            player.awardStat(Stats.USE_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(bottle.getItem()));
            player.setItemInHand(hand, ItemUtils.createFilledResult(bottle, player, infusion));
            int left = state.getValue(LEVEL) - 1;
            level.setBlockAndUpdate(pos, left == 0 ? Blocks.CAULDRON.defaultBlockState() : state.setValue(LEVEL, left).setValue(CREDITED, true));
            play(level, pos, SoundEvents.BOTTLE_FILL, 1);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Nothing happens, and the player reads why. The click ends here, so nothing in the hand is used by mistake. */
    private static ItemInteractionResult refuse(Level level, Player player, String why) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable(why), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    private static void play(Level level, BlockPos pos, SoundEvent sound, float volume) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, 1);
    }

    // ---- Time ----

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        // Taking a bottle does not start the stage again.
        if (!old.is(this) || old.getValue(STAGE) != state.getValue(STAGE)) {
            FarmingBalance.Infusion infusion = FarmingBalance.current().infusion();
            switch (state.getValue(STAGE)) {
                case STEEPING -> level.scheduleTick(pos, this, infusion.steepSeconds() * SharedConstants.TICKS_PER_SECOND);
                case READY -> level.scheduleTick(pos, this, infusion.pointSeconds() * SharedConstants.TICKS_PER_SECOND);
                case BITTER -> {
                }
            }
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && level instanceof ServerLevel server) {
            server.getBlockTicks().clearArea(new BoundingBox(pos)); // or the next leaf here would run on this one's time
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == Stage.BITTER) {
            return;
        }
        if (!heated(level, pos)) {
            level.scheduleTick(pos, this, COLD_CHECK_TICKS);
            return;
        }
        boolean ready = state.getValue(STAGE) == Stage.STEEPING;
        level.setBlockAndUpdate(pos, state.setValue(STAGE, ready ? Stage.READY : Stage.BITTER));
        play(level, pos, ready ? SoundEvents.BREWING_STAND_BREW : SoundEvents.FIRE_EXTINGUISH, ready ? 1 : 0.4F);
    }

    // ---- What a cauldron is ----

    @Override
    public boolean isFull(BlockState state) {
        return state.getValue(LEVEL) == LayeredCauldronBlock.MAX_FILL_LEVEL;
    }

    @Override
    protected double getContentHeight(BlockState state) {
        return (6 + state.getValue(LEVEL) * 3) / 16.0; // as in LayeredCauldronBlock
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(LEVEL);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Items.CAULDRON);
    }

    /** Each stage moves in its own way, so it can be told apart without the color. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
        double y = pos.getY() + getContentHeight(state) + 0.05;
        double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        switch (state.getValue(STAGE)) {
            case STEEPING -> level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0, 0.01, 0);
            case READY -> {
                level.addParticle(ParticleTypes.HAPPY_VILLAGER, x, y + 0.2, z, 0, 0, 0);
                if (random.nextInt(3) == 0) { // a little steam: the golden water has to be seen
                    level.addParticle(ParticleTypes.CLOUD, x, y, z, 0, 0.04, 0);
                }
            }
            case BITTER -> level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.02, 0);
        }
    }
}
