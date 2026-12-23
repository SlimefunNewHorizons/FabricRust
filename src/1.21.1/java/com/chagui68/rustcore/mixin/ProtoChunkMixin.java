package com.chagui68.rustcore.mixin;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProtoChunk.class)
abstract class ProtoChunkMixin extends ChunkAccess {
	private ProtoChunkMixin() {
		super(null, null, null, null, 0, null, null);
	}

	/** The carvers are the last to ask for it. A mod that still does gets a new one. */
	@Inject(method = "setPersistedStatus", at = @At("TAIL"))
	private void rustcore$forgetNoise(ChunkStatus status, CallbackInfo ci) {
		if (status.isOrAfter(ChunkStatus.CARVERS)) {
			noiseChunk = null;
		}
	}
}
