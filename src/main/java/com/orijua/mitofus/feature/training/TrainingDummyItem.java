package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.core.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Puts down a {@link TrainingDummy} that belongs to whoever placed it, by the rules of an armor stand. */
public class TrainingDummyItem extends Item {
    public TrainingDummyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (context.getClickedFace() == Direction.DOWN || player == null) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        BlockPos at = new BlockPlaceContext(context).getClickedPos();
        Vec3 feet = Vec3.atBottomCenterOf(at);
        AABB room = ModEntities.TRAINING_DUMMY.get().getDimensions().makeBoundingBox(feet);
        if (!player.mayUseItemAt(at, context.getClickedFace(), context.getItemInHand()) || !level.noCollision(null, room)
                || !level.getEntities(null, room).isEmpty()) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            TrainingDummy dummy = ModEntities.TRAINING_DUMMY.get().create(server);
            if (dummy == null) {
                return InteractionResult.FAIL;
            }
            float facing = Mth.floor((Mth.wrapDegrees(context.getRotation() - 180.0f) + 22.5f) / 45.0f) * 45.0f;
            dummy.moveTo(feet.x, feet.y, feet.z, facing, 0.0f);
            dummy.setYBodyRot(facing);
            dummy.setYHeadRot(facing);
            dummy.setOwner(player.getUUID());
            if (!server.addFreshEntity(dummy)) {
                return InteractionResult.FAIL; // refused by the world: the item stays in the hand
            }
            level.playSound(null, at, SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 0.75f, 0.8f);
            dummy.gameEvent(GameEvent.ENTITY_PLACE, player);
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String line : List.of("measure", "profile", "retry", "recover")) {
            lines.add(Component.translatable("tooltip.mitofus.training_dummy." + line).withStyle(ChatFormatting.GRAY));
        }
    }
}
