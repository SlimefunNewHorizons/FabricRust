package com.chagui68.rustcore;

import com.google.common.collect.ForwardingMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * A map by name that does not keep the names of block states, because such a name says which state it is. With many mods
 * there are hundreds of thousands, and after loading hardly anything looks one up.
 */
public final class NamelessMap<K, S, V> extends ForwardingMap<K, V> {
	private final Function<S, ? extends K> name;
	private final Function<Object, S> find;
	private volatile Map<K, V> others;
	/** Null once something needed the names after all. */
	private volatile Map<S, V> byState;

	private NamelessMap(Map<K, V> from, Iterable<S> all, Function<S, ? extends K> name, Function<Object, S> find) {
		this.name = name;
		this.find = find;
		Map<K, V> rest = new HashMap<>(from);
		Map<S, V> states = new IdentityHashMap<>();
		for (S state : all) {
			V value = rest.remove(name.apply(state));
			if (value != null) {
				states.put(state, value);
			}
		}
		others = new HashMap<>(rest); // a map does not shrink when it loses entries
		byState = states;
	}

	/** Leaves other kinds of maps alone: mods such as ModernFix bring one that does more. */
	public static <K, S, V> Map<K, V> of(Map<K, V> from, Iterable<S> all, Function<S, ? extends K> name, Function<Object, S> find) {
		return from.getClass() == HashMap.class ? new NamelessMap<>(from, all, name, find) : from;
	}

	@Override
	public V get(Object key) {
		Map<S, V> states = byState; // read before the others, because delegate() writes it after them
		V value = others.get(key);
		return value != null || states == null ? value : states.get(find.apply(key));
	}

	@Override
	public boolean containsKey(Object key) {
		return get(key) != null;
	}

	@Override
	public V put(K key, V value) {
		Map<S, V> states = byState;
		S state = states == null || others.containsKey(key) ? null : find.apply(key);
		return state == null ? others.put(key, value) : states.put(state, value);
	}

	/** Everything else, such as going through all of them, gets a normal map with all names. */
	@Override
	protected synchronized Map<K, V> delegate() {
		Map<S, V> states = byState;
		if (states != null) {
			Map<K, V> all = new HashMap<>(others);
			states.forEach((state, value) -> all.put(name.apply(state), value));
			others = all;
			byState = null;
		}
		return others;
	}
}
