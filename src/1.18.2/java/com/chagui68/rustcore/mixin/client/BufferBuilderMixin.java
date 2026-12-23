package com.chagui68.rustcore.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin {
	/** Vanilla reserves six times what it was asked for. The buffer grows by itself when it has to. */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/MemoryTracker;create(I)Ljava/nio/ByteBuffer;"))
	private int rustcore$startSmall(int bytes) {
		return bytes < 3 << 20 ? bytes : bytes / 6;
	}
}
