package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.LazyDataFixer;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerBuilder;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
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
	private static final DataFixer RUSTCORE$LAZY = new LazyDataFixer(() -> createFixerUpper().fixer());
	@Unique
	private static boolean rustcore$postponed;

	@Shadow
	private static DataFixerBuilder.Result createFixerUpper() {
		throw new AssertionError();
	}

	/** The first call comes from the static initializer, the second one from the stand-in when old data shows up. */
	@Inject(method = "createFixerUpper", at = @At("HEAD"), cancellable = true)
	private static void rustcore$postpone(CallbackInfoReturnable<DataFixerBuilder.Result> cir) {
		if (!rustcore$postponed) {
			rustcore$postponed = true;
			cir.setReturnValue(null);
		}
	}

	@Inject(method = "getDataFixer", at = @At("HEAD"), cancellable = true)
	private static void rustcore$standIn(CallbackInfoReturnable<DataFixer> cir) {
		cir.setReturnValue(RUSTCORE$LAZY);
	}

	@Inject(method = "optimize", at = @At("HEAD"), cancellable = true)
	private static void rustcore$skipOptimizing(Set<DSL.TypeReference> types, CallbackInfoReturnable<CompletableFuture<?>> cir) {
		cir.setReturnValue(CompletableFuture.completedFuture(null));
	}
}
