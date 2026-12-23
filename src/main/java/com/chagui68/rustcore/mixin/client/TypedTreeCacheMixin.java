package com.chagui68.rustcore.mixin.client;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The shader parser of Iris and Oculus keeps the syntax tree of every source it read, over a million tokens for a large
 * shader pack. Nobody reads them once the shaders are built: Iris has another cache for the finished shaders.
 */
@Pseudo
@Mixin(targets = "io.github.douira.glsl_transformer.ast.data.TypedTreeCache", remap = false)
abstract class TypedTreeCacheMixin extends LinkedHashMap<Object, Object> {
	@Unique
	private boolean rustcore$used;
	@Unique
	private boolean rustcore$waiting;

	@Inject(method = {"cachedGet*", "cachedGetHydrateHit*"}, at = @At("HEAD"), require = 0)
	private void rustcore$use(CallbackInfoReturnable<Object> info) {
		rustcore$used = true;
		if (!rustcore$waiting) {
			rustcore$sweepLater();
		}
	}

	/** On the render thread, which is also the one that parses: the cache is not made for two threads. */
	@Unique
	private void rustcore$sweepLater() {
		rustcore$waiting = true;
		CompletableFuture.delayedExecutor(1, TimeUnit.MINUTES, sweep -> Minecraft.getInstance().execute(sweep)).execute(() -> rustcore$sweep());
	}

	@Unique
	private void rustcore$sweep() {
		if (rustcore$used) {
			rustcore$used = false;
			rustcore$sweepLater();
		} else {
			rustcore$waiting = false;
			clear();
		}
	}
}
