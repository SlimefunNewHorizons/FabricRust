package com.chagui68.rustcore.mixin;

import com.google.common.collect.MapMaker;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * C2ME for Forge remembers a yes or no about every noise function it ever saw. The functions are the keys, so the noise
 * of every chunk generated since the start stays in memory. Weak keys keep the answers without keeping the chunks.
 */
@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.worldgen.dfc.DfcCompiler", remap = false)
abstract class DfcCompilerMixin {
	@Redirect(method = "<clinit>", require = 0, at = @At(value = "INVOKE",
			target = "Ljava/util/Collections;synchronizedMap(Ljava/util/Map;)Ljava/util/Map;"))
	private static Map<?, ?> rustcore$useWeakKeys(Map<?, ?> map) {
		return map instanceof IdentityHashMap ? new MapMaker().weakKeys().makeMap() : Collections.synchronizedMap(map);
	}
}
