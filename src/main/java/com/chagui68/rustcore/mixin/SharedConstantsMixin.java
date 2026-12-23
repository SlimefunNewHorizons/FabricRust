package com.chagui68.rustcore.mixin;

import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SharedConstants.class)
abstract class SharedConstantsMixin {
	@Shadow
	public static boolean CHECK_DATA_FIXER_SCHEMA;

	/** This check builds the whole data fixer at startup, only to log which entities it does not know. */
	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void rustcore$skipCheck(CallbackInfo ci) {
		CHECK_DATA_FIXER_SCHEMA = false;
	}
}
