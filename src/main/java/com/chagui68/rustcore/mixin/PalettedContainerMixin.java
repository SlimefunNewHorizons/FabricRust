package com.chagui68.rustcore.mixin;

import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The detector only turns a bug in some mod into a clearer crash. It costs about 200 bytes and two locks per container. */
@Mixin(PalettedContainer.class)
abstract class PalettedContainerMixin {
	@Unique
	private static final ThreadingDetector RUSTCORE$SHARED = new ThreadingDetector("PalettedContainer");

	@Mutable
	@Shadow
	@Final
	private ThreadingDetector threadingDetector;

	/** Without remap = false the refmap for Forge would name only one of the constructors. */
	@Inject(method = "<init>*", at = @At("TAIL"), remap = false)
	private void rustcore$shareDetector(CallbackInfo ci) {
		threadingDetector = RUSTCORE$SHARED;
	}

	/**
	 * @author Chagui68
	 * @reason Called for every block change.
	 */
	@Overwrite
	public void acquire() {
	}

	/**
	 * @author Chagui68
	 * @reason Called for every block change.
	 */
	@Overwrite
	public void release() {
	}
}
