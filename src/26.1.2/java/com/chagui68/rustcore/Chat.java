package com.chagui68.rustcore;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** Chat and permissions, which Mojang changes often. */
final class Chat {
	private Chat() {
	}

	static void reply(CommandSourceStack source, String line) {
		source.sendSuccess(() -> Component.literal(line), false);
	}

	static boolean isOperator(CommandSourceStack source) {
		return Commands.LEVEL_GAMEMASTERS.check(source.permissions());
	}
}
