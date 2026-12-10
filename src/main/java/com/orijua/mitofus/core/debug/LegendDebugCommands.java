package com.orijua.mitofus.core.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.combination.LegendService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Operator commands for the final class talents and legendaries: {@code give legendary <combination>}, {@code reset legendary}. */
final class LegendDebugCommands {
    private static final SuggestionProvider<CommandSourceStack> LEGENDARIES = (ctx, builder) -> SharedSuggestionProvider.suggestResource(
            Definitions.all(ctx.getSource().getLevel(), ModDatapackRegistries.COMBINATION).stream()
                    .filter(entry -> !entry.value().talents().isEmpty()).map(Definitions.Entry::id), builder);

    private LegendDebugCommands() {
    }

    static List<LiteralArgumentBuilder<CommandSourceStack>> nodes() {
        return List.of(
                Commands.literal("give")
                        .then(Commands.literal("legendary")
                                .then(Commands.argument("combination", ResourceLocationArgument.id()).suggests(LEGENDARIES)
                                        .executes(LegendDebugCommands::giveLegendary))),
                Commands.literal("reset")
                        .then(Commands.literal("legendary").executes(LegendDebugCommands::resetLegendary)));
    }

    private static int giveLegendary(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "combination");
        if (!LegendService.giveAll(player, id)) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_legendary_unknown", id.toString()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_legendary_given", id.toString()), false);
        return 1;
    }

    private static int resetLegendary(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        LegendService.reset(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_legendary_reset"), false);
        return 1;
    }
}
