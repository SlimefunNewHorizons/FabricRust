package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.Platform;
import com.chagui68.rustcore.UnparsedChunks;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IOWorker.class)
abstract class IOWorkerMixin {
	@Shadow
	@Final
	private RegionFileStorage storage;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void rustcore$postponeParsing(CallbackInfo ci) {
		((UnparsedChunks.Storage) (Object) storage).rustcore$postponeParsing();
	}

	@Inject(method = "loadAsync", at = @At("RETURN"), cancellable = true)
	private void rustcore$parseElsewhere(ChunkPos pos, CallbackInfoReturnable<CompletableFuture<Optional<CompoundTag>>> cir) {
		cir.setReturnValue(cir.getReturnValue().thenApplyAsync(chunk -> chunk.map(tag -> {
			try {
				return UnparsedChunks.parse(tag);
			} catch (IOException | RuntimeException e) {
				Platform.LOG.warn("Failed to read chunk {}", pos, e);
				throw new CompletionException(e);
			}
		})));
	}
}
