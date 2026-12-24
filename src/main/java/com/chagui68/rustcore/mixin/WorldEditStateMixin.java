package com.chagui68.rustcore.mixin;

import com.chagui68.rustcore.StateTable;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * WorldEdit before 7.4 gives every block state a table with all states that differ from it in one property. A pack with
 * 300,000 block states keeps more than half a gigabyte of tables that way.
 */
@Pseudo
@Mixin(targets = "com.sk89q.worldedit.world.block.BlockState", remap = false)
abstract class WorldEditStateMixin {
	@Inject(method = "populate", at = @At("HEAD"), cancellable = true, require = 0)
	private void rustcore$share(Map<Map<Object, Object>, Object> block, CallbackInfo ci) {
		if (StateTable.fill(block)) {
			ci.cancel();
		}
	}
}
