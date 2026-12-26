package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * A staff with a flask (the Alchemist's Staff). Held in the main hand, sneaking and using it pours the off-hand bucket into the
 * flask: a bucket of the signature's {@code flask} fills or changes it, an empty bucket empties it and stays empty. The
 * click ends here even when nothing changes, so that bucket is never emptied into the world or filled from it.
 */
public class FlaskStaffItem extends SwordItem {
    public FlaskStaffItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack staff = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()) {
            return super.use(level, player, hand);
        }
        ItemStack bucket = player.getOffhandItem();
        Optional<SignatureDefinition.Fill> fill = SignatureDefinition.flaskFillFrom(staff, bucket);
        if (fill.isEmpty() && !bucket.is(Items.BUCKET)) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide) {
            fill.ifPresentOrElse(liquid -> fill(player, staff, bucket, liquid), () -> empty(player, staff));
        }
        return InteractionResultHolder.sidedSuccess(staff, level.isClientSide);
    }

    private static void fill(Player player, ItemStack staff, ItemStack bucket, SignatureDefinition.Fill liquid) {
        if (SignatureDefinition.flaskFill(staff).filter(now -> now.element().equals(liquid.element())).isPresent()) {
            return; // already holds it: the bucket is not spent
        }
        SoundEvent sound = bucket.is(Items.LAVA_BUCKET) ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY;
        staff.set(ModDataComponents.FLASK, liquid.element());
        if (!player.hasInfiniteMaterials()) {
            player.setItemInHand(InteractionHand.OFF_HAND, ItemUtils.createFilledResult(bucket, player, new ItemStack(Items.BUCKET)));
        }
        play(player, sound);
    }

    private static void empty(Player player, ItemStack staff) {
        if (staff.remove(ModDataComponents.FLASK) != null) {
            play(player, SoundEvents.BOTTLE_EMPTY);
        }
    }

    private static void play(Player player, SoundEvent sound) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}
