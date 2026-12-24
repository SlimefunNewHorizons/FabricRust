package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.Leftovers;
import com.google.common.base.Supplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Puzzles Lib lists the model of every block state while the game loads its models, and never lets go of the list. */
@Pseudo
@Mixin(targets = "fuzs.puzzleslib.impl.client.event.ForgeClientEventInvokers", remap = false)
abstract class ForgeClientEventInvokersMixin {
	@Redirect(method = "<clinit>", require = 0, at = @At(value = "INVOKE",
			target = "Lcom/google/common/base/Suppliers;memoize(Lcom/google/common/base/Supplier;)Lcom/google/common/base/Supplier;"))
	private static Supplier<Object> rustcore$expire(Supplier<Object> maker) {
		return new Leftovers.Expiring<>(maker);
	}
}
