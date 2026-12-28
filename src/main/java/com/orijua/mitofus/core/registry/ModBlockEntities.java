package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.cooking.CookingPotBlockEntity;
import com.orijua.mitofus.feature.portal.PortalBlockEntity;
import com.orijua.mitofus.feature.smelting.SmelterBlockEntity;
import com.orijua.mitofus.feature.woodcutting.CuttingBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocks that keep state of their own (items, heat) between ticks and saves. */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Mitofus.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmelterBlockEntity>> SMELTER =
            BLOCK_ENTITIES.register("smelter", () -> BlockEntityType.Builder.of(SmelterBlockEntity::new, ModBlocks.SMELTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CuttingBlockEntity>> CUTTING_BLOCK =
            BLOCK_ENTITIES.register("cutting_block", () -> BlockEntityType.Builder.of(CuttingBlockEntity::new, ModBlocks.CUTTING_BLOCK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortalBlockEntity>> PORTAL =
            BLOCK_ENTITIES.register("portal", () -> BlockEntityType.Builder.of(PortalBlockEntity::new, ModBlocks.PORTAL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CookingPotBlockEntity>> COOKING_POT =
            BLOCK_ENTITIES.register("cooking_pot", () -> BlockEntityType.Builder.of(CookingPotBlockEntity::new, ModBlocks.COOKING_POT.get()).build(null));

    private ModBlockEntities() {
    }
}
