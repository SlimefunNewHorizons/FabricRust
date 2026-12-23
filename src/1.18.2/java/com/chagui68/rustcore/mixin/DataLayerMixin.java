package com.chagui68.rustcore.mixin;

import java.util.Arrays;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In these versions a layer without an array is always dark. This one remembers which level it had. */
@Mixin(DataLayer.class)
abstract class DataLayerMixin {
	@Shadow
	protected byte[] data;
	/** Two equal light levels, like every byte of the array this layer was made from. */
	@Unique
	private byte rustcore$pair;
	@Unique
	private boolean rustcore$packed;

	@Inject(method = "<init>([B)V", at = @At("TAIL"))
	private void rustcore$pack(byte[] bytes, CallbackInfo ci) {
		if ((bytes[0] & 15) == (bytes[0] >> 4 & 15) && Arrays.mismatch(bytes, 0, 2047, bytes, 1, 2048) < 0) {
			rustcore$pair = bytes[0];
			rustcore$packed = true;
			data = null;
		}
	}

	@ModifyConstant(method = "get(I)I", constant = @Constant(intValue = 0))
	private int rustcore$level(int dark) {
		return rustcore$pair & 15;
	}

	@Inject(method = "set(II)V", at = @At("HEAD"))
	private void rustcore$unpackToChange(CallbackInfo ci) {
		rustcore$unpack();
	}

	/** The light engine writes into this array, so it has to be the layer's own one. */
	@Inject(method = "getData", at = @At("HEAD"))
	private void rustcore$unpackToShare(CallbackInfoReturnable<byte[]> cir) {
		rustcore$unpack();
	}

	@Unique
	private void rustcore$unpack() {
		if (data == null && rustcore$pair != 0) {
			byte[] bytes = new byte[2048];
			Arrays.fill(bytes, rustcore$pair);
			data = bytes;
		}
	}

	@Inject(method = "copy", at = @At("RETURN"))
	private void rustcore$copy(CallbackInfoReturnable<DataLayer> cir) {
		if (data == null) {
			DataLayerMixin copy = (DataLayerMixin) (Object) cir.getReturnValue();
			copy.rustcore$pair = rustcore$pair;
			copy.rustcore$packed = rustcore$packed;
		}
	}

	/** Vanilla does not save empty layers, and after loading it guesses their light from the section above. */
	@Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
	private void rustcore$isSaved(CallbackInfoReturnable<Boolean> cir) {
		if (rustcore$packed) {
			cir.setReturnValue(false);
		}
	}
}
