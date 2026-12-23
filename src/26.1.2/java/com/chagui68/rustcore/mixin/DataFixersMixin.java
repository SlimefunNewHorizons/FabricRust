package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.LazyDataFixer;
import com.chagui68.rustcore.LazyFileFixer;
import com.google.common.base.Suppliers;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DataFixerBuilder;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.filefix.FileFixerUpper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DataFixers.class)
abstract class DataFixersMixin {
	@Shadow
	@Final
	private static DataFixerBuilder.Result DATA_FIXER;

	@Unique
	private static final Supplier<Map.Entry<DataFixer, FileFixerUpper>> RUSTCORE$REAL = Suppliers.memoize(() -> {
		int version = SharedConstants.getCurrentVersion().dataVersion().version();
		DataFixerBuilder data = new DataFixerBuilder(version);
		FileFixerUpper.Builder files = new FileFixerUpper.Builder(version);
		addFixers(data, files);
		DataFixerBuilder.Result built = data.build();
		return Map.entry(built.fixer(), files.build(built));
	});
	@Unique
	private static final DataFixer RUSTCORE$DATA = new LazyDataFixer(() -> RUSTCORE$REAL.get().getKey());
	@Unique
	private static final FileFixerUpper RUSTCORE$FILES = new LazyFileFixer(DATA_FIXER, () -> RUSTCORE$REAL.get().getValue());

	@Shadow
	private static void addFixers(DataFixerBuilder data, FileFixerUpper.Builder files) {
	}

	/** Leaves vanilla's own two fixers empty. Nobody sees them. */
	@Redirect(method = "<clinit>", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/util/datafix/DataFixers;addFixers(Lcom/mojang/datafixers/DataFixerBuilder;Lnet/minecraft/util/filefix/FileFixerUpper$Builder;)V"))
	private static void rustcore$postpone(DataFixerBuilder data, FileFixerUpper.Builder files) {
	}

	@Inject(method = "getDataFixer", at = @At("HEAD"), cancellable = true)
	private static void rustcore$dataStandIn(CallbackInfoReturnable<DataFixer> cir) {
		cir.setReturnValue(RUSTCORE$DATA);
	}

	@Inject(method = "getFileFixer", at = @At("HEAD"), cancellable = true)
	private static void rustcore$fileStandIn(CallbackInfoReturnable<FileFixerUpper> cir) {
		cir.setReturnValue(RUSTCORE$FILES);
	}

	@Inject(method = "optimize", at = @At("HEAD"), cancellable = true)
	private static void rustcore$skipOptimizing(Set<DSL.TypeReference> types, CallbackInfoReturnable<CompletableFuture<?>> cir) {
		cir.setReturnValue(CompletableFuture.completedFuture(null));
	}
}
