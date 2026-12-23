package com.chagui68.rustcore;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Structure template cache that forgets what nobody asked for lately. Vanilla loads it again when needed. */
public final class ExpiringMap<K, V> extends ConcurrentHashMap<K, Optional<V>> {
	private static final long KEEP_NANOS = 5 * 60 * 1_000_000_000L;
	/** Templates a structure block changed in memory only: loading them again would lose the change. */
	private static final Set<Object> EDITED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

	private final transient Map<K, Long> lastUsed = new ConcurrentHashMap<>();
	private transient volatile long nextSweep = System.nanoTime() + KEEP_NANOS;

	public static void markEdited(Object template) {
		EDITED.add(template);
	}

	@Override
	public Optional<V> computeIfAbsent(K key, Function<? super K, ? extends Optional<V>> loader) {
		long now = System.nanoTime();
		lastUsed.put(key, now);
		if (now - nextSweep > 0) {
			nextSweep = now + KEEP_NANOS / 5;
			sweep(now);
		}
		return super.computeIfAbsent(key, loader);
	}

	void sweep(long now) {
		lastUsed.forEach((key, used) -> {
			if (now - used > KEEP_NANOS && !get(key).map(EDITED::contains).orElse(false)) {
				lastUsed.remove(key, used);
				remove(key);
			}
		});
	}

	@Override
	public void clear() {
		super.clear();
		lastUsed.clear();
	}
}
