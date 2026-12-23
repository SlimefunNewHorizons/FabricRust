package com.chagui68.rustcore;

import java.lang.ref.Cleaner;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** A read-only copy of a string map that lives compressed in Rust. Strings in use stay cached in Java. */
public final class StringTable extends AbstractMap<String, String> {
	private static final Cleaner CLEANER = Cleaner.create();
	private static final int CACHE_LIMIT = 4096;

	private final Map<String, String> cache = new ConcurrentHashMap<>();
	private final long table;
	private final int size;

	private StringTable(long table, int size) {
		this.table = table;
		this.size = size;
		CLEANER.register(this, () -> Native.tableFree(table));
	}

	/** Returns the map itself when it cannot be stored without loss. */
	public static Map<String, String> of(Map<String, String> source) {
		int length = 0;
		byte[][] parts = new byte[source.size() * 2][];
		int n = 0;
		for (Entry<String, String> entry : source.entrySet()) {
			for (String s : new String[] {entry.getKey(), entry.getValue()}) {
				byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
				// Half a surrogate pair does not survive UTF-8.
				if (!new String(utf8, StandardCharsets.UTF_8).equals(s)) {
					return source;
				}
				parts[n++] = utf8;
				length = Math.addExact(length, utf8.length + 4);
			}
		}
		ByteBuffer entries = ByteBuffer.allocate(length);
		for (byte[] part : parts) {
			entries.putInt(part.length).put(part);
		}
		long table = Native.tableNew(entries.array());
		return table == 0 ? source : new StringTable(table, source.size());
	}

	@Override
	public String get(Object key) {
		if (!(key instanceof String s)) {
			return null;
		}
		String value = cache.get(s);
		if (value == null) {
			byte[] utf8 = Native.tableGet(table, s.getBytes(StandardCharsets.UTF_8));
			java.lang.ref.Reference.reachabilityFence(this);
			if (utf8 == null) {
				return null;
			}
			value = new String(utf8, StandardCharsets.UTF_8);
			if (cache.size() >= CACHE_LIMIT) {
				cache.clear();
			}
			cache.put(s, value);
		}
		return value;
	}

	@Override
	public boolean containsKey(Object key) {
		return get(key) != null;
	}

	@Override
	public int size() {
		return size;
	}

	@Override
	public Set<Entry<String, String>> entrySet() {
		ByteBuffer entries = ByteBuffer.wrap(Native.tableDump(table));
		java.lang.ref.Reference.reachabilityFence(this);
		Map<String, String> copy = new HashMap<>(size * 2);
		while (entries.hasRemaining()) {
			copy.put(next(entries), next(entries));
		}
		return Map.copyOf(copy).entrySet();
	}

	private static String next(ByteBuffer entries) {
		byte[] utf8 = new byte[entries.getInt()];
		entries.get(utf8);
		return new String(utf8, StandardCharsets.UTF_8);
	}
}
