package com.chagui68.rustcore;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/** A map for the few tags of an NBT compound. A HashMap needs four times the memory, and modpacks keep a million of them. */
@SuppressWarnings("unchecked")
public final class SmallMap<V> extends AbstractMap<String, V> {
	private static final int MOST = 8;

	/** Names and values in turns, with no room to spare. A HashMap once there are more than MOST. */
	private Object content;

	public SmallMap(Map<String, V> from) {
		if (from.size() > MOST) {
			content = new HashMap<>(from);
			return;
		}
		Object[] pairs = new Object[2 * from.size()];
		int i = 0;
		for (Entry<String, V> entry : from.entrySet()) {
			pairs[i++] = Names.share(entry.getKey());
			pairs[i++] = entry.getValue();
		}
		content = pairs;
	}

	private static int find(Object[] pairs, Object name) {
		for (int i = 0; i < pairs.length; i += 2) {
			if (Objects.equals(name, pairs[i])) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public int size() {
		return content instanceof Object[] pairs ? pairs.length / 2 : ((Map<String, V>) content).size();
	}

	@Override
	public boolean containsKey(Object name) {
		return content instanceof Object[] pairs ? find(pairs, name) >= 0 : ((Map<String, V>) content).containsKey(name);
	}

	@Override
	public V get(Object name) {
		if (content instanceof Object[] pairs) {
			int i = find(pairs, name);
			return i < 0 ? null : (V) pairs[i + 1];
		}
		return ((Map<String, V>) content).get(name);
	}

	@Override
	public V put(String name, V value) {
		if (content instanceof Object[] pairs) {
			int i = find(pairs, name);
			if (i >= 0) {
				V old = (V) pairs[i + 1];
				pairs[i + 1] = value;
				return old;
			}
			if (pairs.length < 2 * MOST) {
				pairs = Arrays.copyOf(pairs, pairs.length + 2);
				pairs[pairs.length - 2] = Names.share(name);
				pairs[pairs.length - 1] = value;
				content = pairs;
				return null;
			}
			content = new HashMap<>(this);
		}
		return ((Map<String, V>) content).put(name, value);
	}

	@Override
	public V remove(Object name) {
		if (content instanceof Object[] pairs) {
			int i = find(pairs, name);
			if (i < 0) {
				return null;
			}
			Object[] rest = Arrays.copyOf(pairs, pairs.length - 2);
			System.arraycopy(pairs, i + 2, rest, i, rest.length - i);
			content = rest;
			return (V) pairs[i + 1];
		}
		return ((Map<String, V>) content).remove(name);
	}

	@Override
	public Set<Entry<String, V>> entrySet() {
		return new AbstractSet<>() {
			@Override
			public int size() {
				return SmallMap.this.size();
			}

			@Override
			public Iterator<Entry<String, V>> iterator() {
				return content instanceof Object[] pairs ? new Pairs(pairs) : ((Map<String, V>) content).entrySet().iterator();
			}
		};
	}

	/** Goes through the tags there were at the start. Adding or removing one makes a new array, so nothing moves under it. */
	private final class Pairs implements Iterator<Entry<String, V>> {
		private final Object[] pairs;
		private int next;

		Pairs(Object[] pairs) {
			this.pairs = pairs;
		}

		@Override
		public boolean hasNext() {
			return next < pairs.length;
		}

		@Override
		public Entry<String, V> next() {
			if (!hasNext()) {
				throw new NoSuchElementException();
			}
			next += 2;
			return new SimpleEntry<>((String) pairs[next - 2], (V) pairs[next - 1]) {
				@Override
				public V setValue(V value) {
					put(getKey(), value);
					return super.setValue(value);
				}
			};
		}

		@Override
		public void remove() {
			SmallMap.this.remove(pairs[next - 2]);
		}
	}
}
