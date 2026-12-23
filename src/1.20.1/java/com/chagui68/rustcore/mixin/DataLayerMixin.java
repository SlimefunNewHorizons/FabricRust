package com.chagui68.rustcore.mixin;

import java.util.Arrays;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla can keep a layer as one number too, but never does it for layers that come from the disk or the server. */
@Mixin(DataLayer.class)
abstract class DataLayerMixin {
	@Shadow
	protected byte[] data;
	@Shadow
	private int defaultValue;
	@Unique
	private boolean rustcore$packed;

	@Inject(method = "<init>([B)V", at = @At("TAIL"))
	private void rustcore$pack(byte[] bytes, CallbackInfo ci) {
		if ((bytes[0] & 15) == (bytes[0] >> 4 & 15) && Arrays.mismatch(bytes, 0, 2047, bytes, 1, 2048) < 0) {
			defaultValue = bytes[0] & 15;
			rustcore$packed = true;
			data = null;
		}
	}

	@Inject(method = "copy", at = @At("RETURN"))
	private void rustcore$copy(CallbackInfoReturnable<DataLayer> cir) {
		if (data == null) {
			((DataLayerMixin) (Object) cir.getReturnValue()).rustcore$packed = rustcore$packed;
		}
	}

	@Inject(method = "fill", at = @At("HEAD"))
	private void rustcore$forget(CallbackInfo ci) {
		rustcore$packed = false;
	}

	/** Vanilla does not save empty layers, and after loading it guesses their light from the section above. */
	@Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
	private void rustcore$isSaved(CallbackInfoReturnable<Boolean> cir) {
		if (rustcore$packed) {
			cir.setReturnValue(false);
		}
	}
}
