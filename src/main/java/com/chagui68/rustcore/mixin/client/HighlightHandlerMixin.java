package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.Leftovers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Resourceful Lib makes the lines around a block again for every state of the block. In a pack with Handcrafted and
 * Chipped that is a million lines, and only one in thirty is different.
 */
@Pseudo
@Mixin(targets = "com.teamresourceful.resourcefullib.client.highlights.HighlightHandler", remap = false)
abstract class HighlightHandlerMixin {
	@Inject(method = "apply", at = @At("TAIL"), require = 0)
	private void rustcore$share(CallbackInfo ci) {
		Leftovers.shareEqual("com.teamresourceful.resourcefullib.client.highlights.HighlightHandler", "STATE_CACHE");
	}
}
