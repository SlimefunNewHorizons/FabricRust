package com.chagui68.rustcore.mixin;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla makes a new configuration for every section, although there are about ten. Minecraft 26 keeps those itself. */
@Pseudo
@Mixin(targets = {"net.minecraft.world.level.chunk.PalettedContainer$Strategy$1", "net.minecraft.world.level.chunk.PalettedContainer$Strategy$2"})
abstract class SectionStrategyMixin {
	@Unique
	private static final Map<Object, Object> RUSTCORE$SHARED = new ConcurrentHashMap<>();

	/** Both classes have no name of their own, so Forge's build cannot translate this one: m_ is its name in a Forge game. */
	@Inject(method = {"getConfiguration", "m_183248_"}, at = @At("RETURN"), cancellable = true)
	private void rustcore$share(CallbackInfoReturnable<Object> info) {
		Object made = info.getReturnValue();
		Object shared = RUSTCORE$SHARED.putIfAbsent(made, made);
		if (shared != null) {
			info.setReturnValue(shared);
		}
	}
}
