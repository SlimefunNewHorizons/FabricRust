package com.sk89q.worldedit.world.block;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Table;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Stands in for the class of WorldEdit, so the tests need no other mod. */
public class BlockState {
	private final Map<Object, Object> values = new LinkedHashMap<>();
	private Table<Object, Object, BlockState> states;

	/** The four states of a block with two properties. */
	public static Map<Map<Object, Object>, BlockState> generateStateMap() {
		ImmutableMap.Builder<Map<Object, Object>, BlockState> block = ImmutableMap.builder();
		for (Object facing : List.of("north", "south")) {
			for (Object lit : List.of(true, false)) {
				BlockState state = new BlockState();
				state.values.put("facing", facing);
				state.values.put("lit", lit);
				block.put(ImmutableMap.copyOf(state.values), state);
			}
		}
		Map<Map<Object, Object>, BlockState> all = block.build();
		all.values().forEach(state -> state.populate(all));
		return all;
	}

	private void populate(Map<Map<Object, Object>, BlockState> block) {
		states = HashBasedTable.create();
		block.forEach((other, state) -> other.forEach((property, value) -> {
			Map<Object, Object> changed = new LinkedHashMap<>(values);
			changed.put(property, value);
			if (state != this && changed.equals(other)) {
				states.put(property, value, state);
			}
		}));
	}

	public BlockState with(Object property, Object value) {
		BlockState state = states.get(property, value);
		return state == null ? this : state;
	}

	public Map<Object, Object> getStates() {
		return values;
	}

	public Object table() {
		return states;
	}
}
