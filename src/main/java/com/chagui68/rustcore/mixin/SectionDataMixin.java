package com.chagui68.rustcore.mixin;

import net.minecraft.util.BitStorage;
import net.minecraft.util.ZeroBitStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A section of a single block or biome stores nothing but its size, and there are only two sizes. */
@Mixin(targets = "net.minecraft.world.level.chunk.PalettedContainer$Data")
abstract class SectionDataMixin {
	@Unique
	private static final ZeroBitStorage RUSTCORE$BLOCKS = new ZeroBitStorage(4096);
	@Unique
	private static final ZeroBitStorage RUSTCORE$BIOMES = new ZeroBitStorage(64);

	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static BitStorage rustcore$share(BitStorage storage) {
		if (!(storage instanceof ZeroBitStorage)) {
			return storage;
		}
		return storage.getSize() == 4096 ? RUSTCORE$BLOCKS : storage.getSize() == 64 ? RUSTCORE$BIOMES : storage;
	}
}
