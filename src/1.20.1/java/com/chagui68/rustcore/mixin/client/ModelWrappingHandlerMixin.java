package com.chagui68.rustcore.mixin.client;

import com.chagui68.rustcore.Leftovers;
import com.google.common.collect.ImmutableMap;
import java.lang.reflect.Field;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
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
		String name = String.valueOf(model);
		int end = name.indexOf('#');
		Block block = end < 0 ? null : BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(name.substring(0, end))).orElse(null);
		if (block == null) {
			return null;
		}
		BlockState state = block.defaultBlockState();
		String[] pairs = name.endsWith("#") ? new String[0] : name.substring(end + 1).split(",");
		for (String pair : pairs) {
			int value = pair.indexOf('=');
			Property<?> property = value < 0 ? null : block.getStateDefinition().getProperty(pair.substring(0, value));
			state = property == null ? null : rustcore$with(state, property, pair.substring(value + 1));
			if (state == null) {
				return null;
			}
		}
		return pairs.length == state.getProperties().size() ? state : null;
	}

	@Unique
	private static <T extends Comparable<T>> BlockState rustcore$with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(found -> state.setValue(property, found)).orElse(null);
	}
}
