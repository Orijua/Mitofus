package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.JobPerkBalance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The blacksmith's milestone perk: the combat gear the player uses wears more slowly, forged or found, in every world. It follows
 * {@link BlacksmithLevel#base()}, the level earned with XP, so the job's temporary bonus never unlocks it and changing jobs keeps it.
 */
public final class BlacksmithPerks {
    /** Weapons, armor and shields. Gathering tools and smithing hammers are not in it. */
    public static final TagKey<Item> COMBAT_GEAR = ItemTags.create(Mitofus.id("combat_gear"));

    private BlacksmithPerks() {
    }

    /** What {@code stack} really loses of {@code wear} points (already reduced by Unbreaking) when {@code user} wears it. */
    public static int wear(ItemStack stack, @Nullable LivingEntity user, int wear) {
        if (wear <= 0 || !(user instanceof ServerPlayer player) || !stack.is(COMBAT_GEAR)) {
            return wear;
        }
        return JobPerkBalance.blacksmith().active(ProgressionService.blacksmith(player).base())
                .map(tier -> wear(wear, tier.percent(), player.getRandom()))
                .orElse(wear);
    }

    /** Each point has {@code percent} chances in 100 of being spared, as Unbreaking does: most uses wear a single point. */
    static int wear(int points, int percent, RandomSource random) {
        int worn = 0;
        for (int i = 0; i < points; i++) {
            if (random.nextInt(100) >= percent) {
                worn++;
            }
        }
        return worn;
    }

    /** One line for the Profile: the tiers earned, what is active and the next milestone. */
    public static Component summary(JobPerkBalance perks, int level) {
        MutableComponent line = Component.translatable("screen.mitofus.blacksmith_perk.earned", perks.earned(level), perks.slowerWear().size());
        perks.active(level).ifPresent(tier -> line.append(" · ")
                .append(Component.translatable("screen.mitofus.blacksmith_perk.wear", tier.percent())));
        perks.next(level).ifPresent(tier -> line.append(" · ")
                .append(Component.translatable("screen.mitofus.blacksmith_perk.next_level", tier.level())));
        return line;
    }

    /** The detail: the active benefit, the gear it covers, the next tier and what it replaces, and which level counts. */
    public static List<Component> tooltip(JobPerkBalance perks, int level) {
        Optional<JobPerkBalance.Tier> active = perks.active(level);
        Optional<JobPerkBalance.Tier> next = perks.next(level);
        List<Component> lines = new ArrayList<>();
        lines.add(active.map(tier -> Component.translatable("screen.mitofus.blacksmith_perk.active", tier.percent()))
                .orElseGet(() -> Component.translatable("screen.mitofus.blacksmith_perk.none")));
        lines.add(Component.translatable("screen.mitofus.blacksmith_perk.gear"));
        next.ifPresent(tier -> lines.add(active
                .map(now -> Component.translatable("screen.mitofus.blacksmith_perk.next_replaces", tier.level(), tier.percent(), now.percent()))
                .orElseGet(() -> Component.translatable("screen.mitofus.blacksmith_perk.next", tier.level(), tier.percent()))));
        lines.add(Component.translatable("screen.mitofus.blacksmith_perk.level"));
        return lines;
    }
}
