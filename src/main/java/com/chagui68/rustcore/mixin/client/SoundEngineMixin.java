package com.chagui68.rustcore.mixin.client;

import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
	@Shadow
	@Final
	private SoundBufferLibrary soundBuffers;
	@Shadow
	private boolean loaded;

	/** Every channel is closed by now. Vanilla frees the buffers in the same order, but only when resources reload. */
	@Inject(method = "stopAll", at = @At("TAIL"))
	private void rustcore$freeBuffers(CallbackInfo ci) {
		if (loaded) {
			soundBuffers.clear();
		}
	}
}
