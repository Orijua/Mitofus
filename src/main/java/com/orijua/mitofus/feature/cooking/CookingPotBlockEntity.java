package com.orijua.mitofus.feature.cooking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * What the pot cooks on its own, one dish for each cook, so nobody waits for or takes another's. The ingredients are kept here from the
 * start; when its time is over they become the stew, which waits for its cook ({@link CookingMenu} gives it and pays the XP). The dishes
 * are saved with the block, and breaking it gives out what is inside. It has no slots for hoppers or machines.
 */
public class CookingPotBlockEntity extends BlockEntity implements Clearable {
    private static final int CRACKLE_TICKS = 40;
    private static final int STEAM_TICKS = 8;
    private static final int FLAME_TICKS = 3;

    /**
     * One dish: {@code level} is the working level of the cook when it started, which decides its rank.
     *
     * @param ingredients what went in, until it is done; empty from then on
     * @param stew        what came out, empty until it is done
     */
    public record Dish(List<ItemStack> ingredients, Optional<MaterialRank> potato, int level, int ticks, ItemStack stew) {
        private static final Codec<Dish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.listOf().fieldOf("ingredients").forGetter(Dish::ingredients),
                MaterialRank.CODEC.optionalFieldOf("potato").forGetter(Dish::potato),
                Codec.INT.fieldOf("level").forGetter(Dish::level),
                Codec.INT.fieldOf("ticks").forGetter(Dish::ticks),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("stew", ItemStack.EMPTY).forGetter(Dish::stew)
        ).apply(instance, Dish::new));

        public boolean done() {
            return !stew.isEmpty();
        }
    }

    private static final Codec<Map<UUID, Dish>> DISHES = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Dish.CODEC);

    private final Map<UUID, Dish> dishes = new LinkedHashMap<>();
    /** Somebody cooks by hand while this is above 0: their window keeps it up ({@link #keepLit}). */
    private int litByHand;

    public CookingPotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COOKING_POT.get(), pos, state);
    }

    public @Nullable Dish dish(Player cook) {
        return dishes.get(cook.getUUID());
    }

    /** Puts the ingredients on the fire for {@code cook}, who must have no dish here. */
    void cook(Player cook, List<ItemStack> ingredients, @Nullable MaterialRank potato, int level) {
        dishes.put(cook.getUUID(), new Dish(ingredients, Optional.ofNullable(potato), level, 0, ItemStack.EMPTY));
        setChanged();
    }

    /** Takes the finished stew of {@code cook} out, once; empty if there is none. */
    ItemStack collect(Player cook) {
        Dish dish = dishes.get(cook.getUUID());
        if (dish == null || !dish.done()) {
            return ItemStack.EMPTY;
        }
        dishes.remove(cook.getUUID());
        setChanged();
        return dish.stew();
    }

    void keepLit() {
        litByHand = 2;
    }

    /** One server tick of everything on the fire. */
    public void tick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean cooking = false;
        int total = CookingBalance.current().automaticTicks();
        for (Map.Entry<UUID, Dish> entry : dishes.entrySet()) {
            Dish dish = entry.getValue();
            if (dish.done()) {
                continue;
            }
            cooking = true;
            boolean ready = dish.ticks() + 1 >= total;
            entry.setValue(new Dish(ready ? List.of() : dish.ingredients(), dish.potato(), dish.level(), dish.ticks() + 1, ready ? stew(server, dish) : ItemStack.EMPTY));
            setChanged();
            if (ready) {
                tellReady(server, entry.getKey());
            }
        }
        boolean lit = cooking || litByHand > 0;
        litByHand = Math.max(0, litByHand - 1);
        if (getBlockState().getValue(CookingPotBlock.LIT) != lit) {
            server.setBlockAndUpdate(worldPosition, getBlockState().setValue(CookingPotBlock.LIT, lit));
        }
        if (lit) {
            signs(server);
        }
    }

    private static ItemStack stew(ServerLevel level, Dish dish) {
        return CookingMenu.stew(CookingBalance.current().quality().rank(dish.level(), dish.potato().orElse(null), 0, level.random.nextDouble()));
    }

    /** A chime at the pot, and a line for the cook unless the window is open, which gives the stew by itself. */
    private void tellReady(ServerLevel level, UUID owner) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8f, 1.2f);
        ServerPlayer cook = level.getServer().getPlayerList().getPlayer(owner);
        if (cook != null && !(cook.containerMenu instanceof CookingMenu)) {
            cook.displayClientMessage(Component.translatable("message.mitofus.cooking_waiting"), true);
        }
    }

    /** Flames at the four mouths of the hearth, steam and crackling, for everybody near. */
    private void signs(ServerLevel level) {
        long time = level.getGameTime();
        if (time % CRACKLE_TICKS == 0) {
            level.playSound(null, worldPosition, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        if (time % STEAM_TICKS == 0) {
            level.sendParticles(ParticleTypes.WHITE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.95, worldPosition.getZ() + 0.5, 2, 0.15, 0.05, 0.15, 0.01);
        }
        if (time % FLAME_TICKS == 0) {
            double along = 0.3 + level.random.nextDouble() * 0.4;
            double side = level.random.nextBoolean() ? 0.03 : 0.97;
            boolean x = level.random.nextBoolean();
            level.sendParticles(ParticleTypes.SMALL_FLAME, worldPosition.getX() + (x ? along : side), worldPosition.getY() + 0.1,
                    worldPosition.getZ() + (x ? side : along), 1, 0, 0.03, 0, 0.004);
        }
    }

    /** Everything inside, for whoever breaks the pot: the ingredients of what is not done and the stews nobody collected. */
    List<ItemStack> removeContents() {
        List<ItemStack> contents = dishes.values().stream().flatMap(dish -> dish.done() ? Stream.of(dish.stew()) : dish.ingredients().stream()).toList();
        clearContent();
        return contents;
    }

    @Override
    public void clearContent() {
        dishes.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!dishes.isEmpty()) {
            DISHES.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), dishes).resultOrPartial(Mitofus.LOGGER::error).ifPresent(saved -> tag.put("dishes", saved));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        dishes.clear();
        if (tag.contains("dishes", Tag.TAG_COMPOUND)) {
            DISHES.parse(RegistryOps.create(NbtOps.INSTANCE, registries), tag.get("dishes")).resultOrPartial(Mitofus.LOGGER::error).ifPresent(dishes::putAll);
        }
    }
}
