package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class SmallMapTest {
	/** Mods use the map of a compound in every way that Java offers, so each way has to give what a HashMap gives. */
	@Test
	void behavesLikeAHashMap() {
		Random random = new Random(1);
		for (int round = 0; round < 2000; round++) {
			Map<String, Integer> expected = new HashMap<>();
			for (int i = random.nextInt(14); i > 0; i--) {
				expected.put("key" + random.nextInt(20), i);
			}
			Map<String, Integer> map = new SmallMap<>(expected);
			for (int step = 0; step < 40; step++) {
				String key = random.nextInt(50) == 0 ? null : "key" + random.nextInt(20);
				Integer value = random.nextInt(50) == 0 ? null : step;
				switch (random.nextInt(9)) {
					case 0, 1, 2 -> assertEquals(expected.put(key, value), map.put(key, value));
					case 3, 4 -> assertEquals(expected.remove(key), map.remove(key));
					case 5 -> assertEquals(expected.merge("sum", 1, Integer::sum), map.merge("sum", 1, Integer::sum));
					case 6 -> assertEquals(expected.keySet().removeIf(k -> k != null && k.endsWith("7")), map.keySet().removeIf(k -> k != null && k.endsWith("7")));
					case 7 -> {
						expected.entrySet().forEach(entry -> entry.setValue(1));
						map.entrySet().forEach(entry -> entry.setValue(1));
					}
					default -> {
						if (random.nextInt(10) == 0) {
							expected.clear();
							map.clear();
						}
					}
				}
				assertEquals(expected.get(key), map.get(key));
				assertEquals(expected.containsKey(key), map.containsKey(key));
				assertEquals(expected.size(), map.size());
			}
			assertEquals(expected, map);
			assertEquals(map, expected);
			assertEquals(expected.hashCode(), map.hashCode());
			assertEquals(map, new SmallMap<>(map));
			assertEquals(expected, new HashMap<>(map));
		}
	}

	@Test
	void changesWhileItIsRead() {
		Map<String, Integer> map = new SmallMap<>(Map.of("a", 1, "b", 2, "c", 3));
		var entries = map.entrySet();
		for (Iterator<Map.Entry<String, Integer>> i = entries.iterator(); i.hasNext();) {
			if (i.next().getValue() == 2) {
				i.remove();
			}
		}
		assertEquals(Map.of("a", 1, "c", 3), map);
		for (int i = 0; i < 20; i++) {
			map.put("more" + i, i);
		}
		assertEquals(22, entries.size(), "a view shows what comes later");
		assertEquals(map, Map.ofEntries(entries.toArray(new Map.Entry[0])));
		assertNull(map.get(new Object()));
	}

	/** Every compound read from a file brings its own copy of names like "id". */
	@Test
	void keepsEachNameOnce() {
		Map<String, Integer> one = new SmallMap<>(Map.of(new String("Count"), 1));
		Map<String, Integer> other = new SmallMap<>(Map.of());
		other.put(new String("Count"), 2);
		assertSame(one.keySet().iterator().next(), other.keySet().iterator().next());
	}

	/** Two tags are the usual case: an item in a chest, or a block with one property. */
	@Test
	void takesLessThanHalfOfTheMemory() {
		Map<String, Integer> item = new HashMap<>(Map.of("id", 1, "Count", 2, "Slot", 3, "tag", 4));
		long small = bytes(() -> new SmallMap<>(item)), large = bytes(() -> {
			Map<String, Integer> map = new HashMap<>();
			item.forEach(map::put); // one by one, as the game reads them
			return map;
		});
		assertTrue(small * 2 < large, small + " bytes against " + large);
	}

	/** What this thread reserves. The size of the heap would also count what the threads of the game do. */
	private static long bytes(Supplier<Map<String, Integer>> maker) {
		Object[] keep = new Object[1000];
		keep[0] = maker.get(); // loads the classes
		ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
		long before = threads.getCurrentThreadAllocatedBytes();
		for (int i = 0; i < keep.length; i++) {
			keep[i] = maker.get();
		}
		return threads.getCurrentThreadAllocatedBytes() - before;
	}
}
