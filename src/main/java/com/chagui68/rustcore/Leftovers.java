package com.chagui68.rustcore;

import com.google.common.base.Supplier;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** What other mods keep in memory twice, or after they needed it. */
public final class Leftovers {
	public static final WeakReference<Object> NOTHING = new WeakReference<>(null);

	private Leftovers() {
	}

	/** Finds a field of another mod, or null: if the mod changes, only the saving is lost. */
	public static Field field(String owner, String name) {
		try {
			Field field = Class.forName(owner, false, Leftovers.class.getClassLoader()).getDeclaredField(name);
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Platform.LOG.warn("This version of {} has no {}, so nothing is freed there", owner, name);
			return null;
		}
	}

	/** Leaves one of all equal values in a map. */
	@SuppressWarnings("unchecked")
	public static void shareEqual(String owner, String name) {
		Field field = field(owner, name);
		if (field == null) {
			return;
		}
		try {
			Map<Object, Object> seen = new HashMap<>();
			((Map<Object, Object>) field.get(null)).replaceAll((key, value) -> seen.computeIfAbsent(value, first -> first));
		} catch (ReflectiveOperationException | RuntimeException e) {
			Platform.LOG.warn("Cannot share the equal values of {}", owner, e);
		}
	}

	/** Empties the lists and maps with these names. A version of the mod without them loses only the saving. */
	public static void empty(Object owner, String... names) {
		for (Field field : owner.getClass().getDeclaredFields()) {
			if (!List.of(names).contains(field.getName())) {
				continue;
			}
			try {
				field.setAccessible(true);
				if (field.get(owner) instanceof Map<?, ?> map) {
					map.clear();
				} else if (field.get(owner) instanceof Collection<?> list) {
					list.clear();
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				Platform.LOG.warn("Cannot empty {} of {}", field.getName(), owner.getClass().getName(), e);
			}
		}
	}

	/** Forgets its value after a minute or two without use, and makes it again when somebody asks. */
	public static final class Expiring<T> implements Supplier<T> {
		private final Supplier<T> maker;
		private T value;
		private boolean used;

		public Expiring(Supplier<T> maker) {
			this.maker = maker;
		}

		@Override
		public synchronized T get() {
			used = true;
			if (value == null) {
				value = maker.get();
				sweepLater();
			}
			return value;
		}

		private void sweepLater() {
			CompletableFuture.delayedExecutor(1, TimeUnit.MINUTES).execute(this::sweep);
		}

		synchronized void sweep() {
			if (used) {
				used = false;
				sweepLater();
			} else {
				value = null;
			}
		}
	}
}
