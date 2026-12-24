package com.chagui68.rustcore;

import com.google.common.collect.ForwardingTable;
import com.google.common.collect.ImmutableTable;
import com.google.common.collect.Iterables;
import com.google.common.collect.Table;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a block state of WorldEdit knows about its block: the states that differ from it in one property. WorldEdit makes
 * all states of a block in the order of every combination of values, so the place of a state is enough to find the others.
 */
public final class StateTable extends ForwardingTable<Object, Object, Object> {
	private static Object last;
	private static boolean filled;

	private final Object[] states;
	private final Map<Object, List<Object>> values;
	private final int index;

	private StateTable(Object[] states, Map<Object, List<Object>> values, int index) {
		this.states = states;
		this.values = values;
		this.index = index;
	}

	/** WorldEdit calls this for every state of a block in a row, and the first call does all of them. False if it cannot. */
	public static synchronized boolean fill(Map<Map<Object, Object>, Object> block) {
		if (block != last) {
			last = block;
			filled = Fields.TABLE != null && Fields.VALUES != null && give(of(block), block);
		}
		return filled;
	}

	private static boolean give(List<StateTable> tables, Map<Map<Object, Object>, Object> block) {
		if (tables.isEmpty()) {
			return false;
		}
		try {
			for (Map.Entry<Map<Object, Object>, Object> state : block.entrySet()) {
				// The block knows the values of every state too. Their order is the one in which a state is written.
				Map<?, ?> values = (Map<?, ?>) Fields.VALUES.get(state.getValue());
				if (Iterables.elementsEqual(values.entrySet(), state.getKey().entrySet())) {
					Fields.VALUES.set(state.getValue(), state.getKey());
				}
			}
			for (StateTable table : tables) {
				Fields.TABLE.set(table.states[table.index], table);
			}
			return true;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Platform.LOG.warn("Cannot share what the block states of WorldEdit know", e);
			return false;
		}
	}

	/** The tables of all states of a block, or none if the states are not in the order of every combination. */
	static List<StateTable> of(Map<Map<Object, Object>, Object> block) {
		Object[] states = block.values().toArray();
		Map<Object, List<Object>> values = new LinkedHashMap<>();
		block.keySet().forEach(state -> state.forEach((property, value) -> {
			List<Object> known = values.computeIfAbsent(property, p -> new ArrayList<>(2));
			if (!known.contains(value)) {
				known.add(value);
			}
		}));
		List<StateTable> tables = new ArrayList<>(states.length);
		for (Map<Object, Object> state : block.keySet()) {
			int step = states.length;
			for (Map.Entry<Object, List<Object>> property : values.entrySet()) {
				List<Object> all = property.getValue();
				step /= all.size();
				if (step == 0 || !all.get(tables.size() / step % all.size()).equals(state.get(property.getKey()))) {
					return List.of();
				}
			}
			tables.add(new StateTable(states, values, tables.size()));
		}
		return tables;
	}

	/** The state with another value, or null if there is none or if it is the value of this state. */
	@Override
	public Object get(Object property, Object value) {
		int step = states.length;
		for (Map.Entry<Object, List<Object>> entry : values.entrySet()) {
			List<Object> all = entry.getValue();
			step /= all.size();
			if (entry.getKey().equals(property)) {
				int own = index / step % all.size();
				int other = all.indexOf(value);
				return other < 0 || other == own ? null : states[index + (other - own) * step];
			}
		}
		return null;
	}

	/** WorldEdit only uses get, but a table has more methods. */
	@Override
	protected Table<Object, Object, Object> delegate() {
		ImmutableTable.Builder<Object, Object, Object> table = ImmutableTable.builder();
		values.forEach((property, all) -> all.forEach(value -> {
			Object state = get(property, value);
			if (state != null) {
				table.put(property, value, state);
			}
		}));
		return table.build();
	}

	/** Apart, so nobody looks for them in the versions of WorldEdit that no longer have them. */
	private static final class Fields {
		static final String STATE = "com.sk89q.worldedit.world.block.BlockState";
		static final Field TABLE = Leftovers.field(STATE, "states");
		static final Field VALUES = Leftovers.field(STATE, "values");
	}
}
