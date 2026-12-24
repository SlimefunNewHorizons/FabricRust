package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class NamelessMapTest {
	/** Stands for the block states: the one with the name "state#7" is STATES[7]. */
	private static final Object[] STATES = new Object[500];

	static {
		for (int i = 0; i < STATES.length; i++) {
			STATES[i] = new int[] {i};
		}
	}

	private static Object find(Object name) {
		String text = String.valueOf(name);
		return text.startsWith("state#") ? STATES[Integer.parseInt(text.substring(6))] : null;
	}

	private static String name(Object state) {
		return "state#" + ((int[]) state)[0];
	}

	private static Map<String, String> models() {
		Map<String, String> models = new HashMap<>();
		for (int i = 0; i < STATES.length - 1; i++) {
			models.put("state#" + i, "model " + i);
			models.put("state#0" + i, "the same state by another name");
		}
		models.put("item", "item model");
		return models;
	}

	private static Map<String, String> nameless(Map<String, String> models) {
		return NamelessMap.of(models, Arrays.asList(STATES), NamelessMapTest::name, NamelessMapTest::find);
	}

	@Test
	void findsWhatTheMapHad() {
		Map<String, String> expected = models(), map = nameless(models());
		assertNotNull(map.get("state#7"));
		for (String name : expected.keySet()) {
			assertEquals(expected.get(name), map.get(name), name);
			assertTrue(map.containsKey(name), name);
		}
		assertNull(map.get("state#499")); // a state without a model
		assertNull(map.get("nothing"));
		assertEquals("missing", map.getOrDefault("nothing", "missing"));
		assertEquals(expected, new TreeMap<>(map)); // goes through all of them, so now it needs the names
		assertEquals("model 7", map.get("state#7"));
		assertEquals(expected, map);
	}

	@Test
	void takesNewModels() {
		Map<String, String> expected = models(), map = nameless(models());
		for (int round = 0; round < 2; round++) {
			for (String name : new String[] {"state#1", "state#499", "state#07", "item", "new item"}) {
				assertEquals(expected.put(name, "new " + round), map.put(name, "new " + round), name);
				assertEquals("new " + round, map.get(name));
			}
			assertEquals(expected.size(), map.size());
			assertEquals(expected, map);
		}
		assertEquals(expected.remove("state#3"), map.remove("state#3"));
		assertNull(map.get("state#3"));
	}

	@Test
	void letsGoOfTheNames() {
		Map<String, String> models = new HashMap<>();
		String name = new String("state#1"), other = new String("item");
		models.put(name, "model 1");
		models.put(other, "item model");
		Map<String, String> map = nameless(models);
		WeakReference<String> state = new WeakReference<>(name), item = new WeakReference<>(other);
		models = null;
		name = other = null;
		for (int i = 0; i < 50 && state.get() != null; i++) {
			System.gc();
		}
		assertNull(state.get());
		assertNotNull(item.get());
		assertEquals("model 1", map.get("state#1"));
	}

	@Test
	void leavesTheMapsOfOtherModsAlone() {
		Map<String, String> map = new TreeMap<>(models());
		assertSame(map, nameless(map));
	}

	/** Chunks are built on many threads, and a mod may go through all models at the same moment. */
	@Test
	void findsModelsWhileTheNamesComeBack() throws InterruptedException {
		for (int round = 0; round < 300; round++) {
			Map<String, String> map = nameless(models());
			CountDownLatch reading = new CountDownLatch(1);
			AtomicBoolean done = new AtomicBoolean();
			AtomicInteger lost = new AtomicInteger();
			Thread reader = new Thread(() -> {
				for (int i = 0; !done.get(); i++) {
					if (map.get("state#1") == null) {
						lost.incrementAndGet();
					}
					if (i == 100) {
						reading.countDown();
					}
				}
			});
			reader.start();
			reading.await();
			assertEquals(models().size(), map.entrySet().size());
			done.set(true);
			reader.join();
			assertEquals(0, lost.get(), "round " + round);
		}
	}
}
