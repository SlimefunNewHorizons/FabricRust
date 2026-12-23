package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StringTableTest {
	private static final Map<String, String> SOURCE = new HashMap<>(Map.of("", "no key", "no.value", ""));

	static {
		for (int i = 0; i < 6000; i++) {
			SOURCE.put("block.test.thing_" + i, "Bloque número " + i + " 漢字 \uD83E\uDDF1");
		}
	}

	@Test
	void findsEveryEntryAndNothingElse() {
		Map<String, String> table = StringTable.of(SOURCE);
		assertInstanceOf(StringTable.class, table);
		SOURCE.forEach((key, value) -> assertEquals(value, table.get(key)));
		assertNull(table.get("missing"));
		assertFalse(table.containsKey("missing"));
		assertEquals("fallback", table.getOrDefault("missing", "fallback"));
	}

	@Test
	void listsTheSameEntries() {
		assertEquals(SOURCE, new HashMap<>(StringTable.of(SOURCE)));
		assertEquals(SOURCE.size(), StringTable.of(SOURCE).size());
	}

	@Test
	void keepsTheOriginalWhenTextWouldChange() {
		Map<String, String> halfAnEmoji = Map.of("key", "\uD83E");
		assertSame(halfAnEmoji, StringTable.of(halfAnEmoji));
	}

	@Test
	void givesItsMemoryBack() throws InterruptedException {
		collectEveryTable(); // the ones of the other tests
		Map<String, String> table = StringTable.of(SOURCE);
		assertTrue(Native.liveBytes() > 0);
		table = null;
		collectEveryTable();
	}

	private static void collectEveryTable() throws InterruptedException {
		for (int i = 0; i < 100 && Native.liveBytes() > 0; i++) {
			System.gc();
			Thread.sleep(20);
		}
		assertEquals(0, Native.liveBytes());
	}
}
