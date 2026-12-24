package com.chagui68.rustcore;

import net.minecraft.client.Minecraft;

/** Only for clients. */
final class Loading {
	private Loading() {
	}

	static boolean isOver() {
		Minecraft game = Minecraft.getInstance();
		return game != null && game.getOverlay() == null && (game.screen != null || game.level != null);
	}
}
