package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.Leftovers;
import com.chagui68.rustcore.StateNames;
import com.google.common.collect.ImmutableMap;
import java.lang.reflect.Field;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Continuity keeps the model names of all block states to find the state of a model, and a large pack has millions of
 * them. The name itself says which state it is, such as minecraft:furnace#facing=north,lit=false.
 */
@Pseudo
@Mixin(targets = "me.pepperbell.continuity.client.resource.ModelWrappingHandler", remap = false)
abstract class ModelWrappingHandlerMixin {
	@Unique
	private static final Field RUSTCORE$LIST = Leftovers.field("me.pepperbell.continuity.client.resource.ModelWrappingHandler", "blockStateModelIds");

	@Redirect(method = "wrap", require = 0, at = @At(value = "INVOKE",
			target = "Lcom/google/common/collect/ImmutableMap;get(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object rustcore$find(ImmutableMap<?, ?> states, Object model) throws IllegalAccessException {
		if (RUSTCORE$LIST == null) {
			return states.get(model);
		}
		if (!states.isEmpty()) {
			RUSTCORE$LIST.set(this, ImmutableMap.of());
		}
		return StateNames.find(model);
	}
}
