package com.chagui68.rustcore.mixin;

import java.util.Arrays;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

	@Unique
	private byte[] rustcore$unpack() {
		byte[] bytes = new byte[2048];
		Arrays.fill(bytes, (byte) (defaultValue * 17));
		return bytes;
	}

	@Redirect(method = "set(II)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/DataLayer;getData()[B"))
	private byte[] rustcore$unpackToChange(DataLayer self) {
		if (data == null) {
			data = rustcore$unpack();
		}
		return data;
	}

	/** Whoever asks for the bytes only wants to save or send them, so the layer itself stays packed. */
	@Inject(method = "getData", at = @At("HEAD"), cancellable = true)
	private void rustcore$unpackCopy(CallbackInfoReturnable<byte[]> cir) {
		if (data == null) {
			cir.setReturnValue(rustcore$unpack());
		}
	}

	@Inject(method = "copy", at = @At("RETURN"))
	private void rustcore$copy(CallbackInfoReturnable<DataLayer> cir) {
		((DataLayerMixin) (Object) cir.getReturnValue()).rustcore$packed |= rustcore$packed && data == null;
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
