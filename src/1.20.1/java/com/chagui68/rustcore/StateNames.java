package com.chagui68.rustcore;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** The names that the game gives the models of block states, such as minecraft:furnace#facing=north,lit=false. */
public final class StateNames {
	public static final Consumer<Map<Object, Object>> NONE = models -> { };
	/** Forge and some mods keep the model loader, which has the same map of models as the game. */
	public static Consumer<Map<Object, Object>> loader = NONE;

	private StateNames() {
	}

	/** Null for the names of anything else. */
	public static BlockState find(Object model) {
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
			state = property == null ? null : with(state, property, pair.substring(value + 1));
			if (state == null) {
				return null;
			}
		}
		return pairs.length == state.getProperties().size() ? state : null;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return property.getValue(value).map(found -> state.setValue(property, found)).orElse(null);
	}

	/** The same models by the same names, without a list of the names. */
	public static Map<Object, Object> drop(Map<Object, Object> models) {
		return NamelessMap.of(models, Block.BLOCK_STATE_REGISTRY, BlockModelShaper::stateToModelLocation, StateNames::find);
	}
}
