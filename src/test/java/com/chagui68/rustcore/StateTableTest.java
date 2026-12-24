package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Lists;
import com.google.common.collect.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class StateTableTest {
	private static final Map<Object, List<Object>> FURNACE = new TreeMap<>(Map.of("facing", List.of("north", "south", "west", "east"),
			"level", List.of(0, 1, 2), "lit", List.of(true, false), "one", List.of("only")));

	/** All states of a block in the order in which WorldEdit makes them. */
	private static Map<Map<Object, Object>, Object> states(Map<Object, List<Object>> properties) {
		ImmutableMap.Builder<Map<Object, Object>, Object> states = ImmutableMap.builder();
		for (List<Object> values : Lists.cartesianProduct(List.copyOf(properties.values()))) {
			ImmutableMap.Builder<Object, Object> state = ImmutableMap.builder();
			for (Object property : properties.keySet()) {
				state.put(property, values.get(List.copyOf(properties.keySet()).indexOf(property)));
			}
			states.put(state.build(), "state " + values);
		}
		return states.build();
	}

	/** The table that WorldEdit makes for a state. */
	private static Table<Object, Object, Object> original(Map<Map<Object, Object>, Object> states, Map<Object, Object> state) {
		ImmutableTable.Builder<Object, Object, Object> table = ImmutableTable.builder();
		state.forEach((property, own) -> FURNACE.get(property).stream().filter(value -> !value.equals(own)).forEach(value -> {
			Map<Object, Object> other = new HashMap<>(state);
			other.put(property, value);
			table.put(property, value, states.get(other));
		}));
		return table.build();
	}

	@Test
	void everyStateFindsTheSameOthers() {
		Map<Map<Object, Object>, Object> states = states(FURNACE);
		List<StateTable> tables = StateTable.of(states);
		assertEquals(24, tables.size());
		int i = 0;
		for (Map<Object, Object> state : states.keySet()) {
			Table<Object, Object, Object> original = original(states, state);
			StateTable table = tables.get(i++);
			FURNACE.forEach((property, values) ->
					values.forEach(value -> assertSame(original.get(property, value), table.get(property, value))));
			assertEquals(original, table);
			assertNull(table.get("facing", "up"), "no such value");
			assertNull(table.get("waterlogged", true), "no such property");
		}
	}

	@Test
	void aBlockWithoutPropertiesHasOneState() {
		List<StateTable> tables = StateTable.of(ImmutableMap.of(ImmutableMap.of(), "stone"));
		assertEquals(1, tables.size());
		assertNull(tables.get(0).get("facing", "north"));
	}

	/** Then WorldEdit makes its tables itself. */
	@Test
	void statesInAnotherOrderHaveNoTables() {
		List<Map.Entry<Map<Object, Object>, Object>> states = new ArrayList<>(states(FURNACE).entrySet());
		assertEquals(List.of(), StateTable.of(ImmutableMap.copyOf(states.subList(0, 23))), "one state is missing");
		Collections.swap(states, 4, 11);
		assertEquals(List.of(), StateTable.of(ImmutableMap.copyOf(states)), "two states have changed places");
	}
}
