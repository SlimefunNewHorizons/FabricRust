package com.chagui68.rustcore;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

/** Chat and permissions, which Mojang changes often. */
final class Chat {
	private Chat() {
	}

	static void reply(CommandSourceStack source, String line) {
		source.sendSuccess(() -> Component.literal(line), false);
	}

	static boolean isOperator(CommandSourceStack source) {
		return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}
}
