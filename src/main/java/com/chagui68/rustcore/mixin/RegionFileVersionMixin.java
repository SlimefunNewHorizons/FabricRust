package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.ZlibInput;
import com.chagui68.rustcore.ZlibOutput;
import java.io.InputStream;
import java.io.OutputStream;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RegionFileVersion.class)
abstract class RegionFileVersionMixin {
	@Unique
	private static final int ZLIB = 2;

	@Shadow
	@Final
	private int id;

	@Inject(method = "wrap(Ljava/io/OutputStream;)Ljava/io/OutputStream;", at = @At("HEAD"), cancellable = true)
	private void rustcore$compress(OutputStream file, CallbackInfoReturnable<OutputStream> cir) {
		if (id == ZLIB) {
			cir.setReturnValue(new ZlibOutput(file));
		}
	}

	@Inject(method = "wrap(Ljava/io/InputStream;)Ljava/io/InputStream;", at = @At("HEAD"), cancellable = true)
	private void rustcore$decompress(InputStream file, CallbackInfoReturnable<InputStream> cir) {
		if (id == ZLIB) {
			cir.setReturnValue(new ZlibInput(file));
		}
	}
}
