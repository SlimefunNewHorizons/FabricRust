package com.chagui68.rustcore;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.TextComponent;

/** Chat and permissions, which Mojang changes often. */
final class Chat {
	private Chat() {
	}

	static void reply(CommandSourceStack source, String line) {
		source.sendSuccess(new TextComponent(line), false);
	}

	static boolean isOperator(CommandSourceStack source) {
		return source.hasPermission(2);
	}
}
