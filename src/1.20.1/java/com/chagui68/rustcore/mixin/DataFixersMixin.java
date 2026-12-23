package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.LazyDataFixer;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import java.util.Set;
import net.minecraft.util.datafix.DataFixers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DataFixers.class)
abstract class DataFixersMixin {
	@Unique
	private static boolean rustcore$postponed;

	@Shadow
	private static DataFixer createFixerUpper(Set<DSL.TypeReference> typesToOptimize) {
		throw new AssertionError();
	}

	/** The first call comes from the static initializer, the second one from the stand-in when old data shows up. */
	@Inject(method = "createFixerUpper", at = @At("HEAD"), cancellable = true)
	private static void rustcore$postpone(Set<DSL.TypeReference> typesToOptimize, CallbackInfoReturnable<DataFixer> cir) {
		if (!rustcore$postponed) {
			rustcore$postponed = true;
			cir.setReturnValue(new LazyDataFixer(() -> createFixerUpper(typesToOptimize)));
		}
	}
}
