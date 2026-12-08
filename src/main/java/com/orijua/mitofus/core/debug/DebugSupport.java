package com.orijua.mitofus.core.debug;

import net.minecraft.commands.CommandSourceStack;

import java.util.function.Predicate;

/** What every operator subcommand of {@code /mitofus} shares: who may run it and the warning outside Mitofus. */
final class DebugSupport {
    /** Permission level 2, as {@code /gamemode}. */
    static final Predicate<CommandSourceStack> OPERATOR = source -> source.hasPermission(2);

    private DebugSupport() {
    }

}
