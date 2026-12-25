package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LeftoversTest {
	private static final Map<String, List<Integer>> STATES = new HashMap<>();

	/** Resourceful Lib makes the lines around a block again for every state of the block. */
	@Test
	void equalValuesBecomeOne() {
		STATES.put("facing=north", new ArrayList<>(List.of(1, 2)));
		STATES.put("facing=south", new ArrayList<>(List.of(1, 2)));
		STATES.put("facing=west", new ArrayList<>(List.of(3)));
		Map<String, List<Integer>> before = new HashMap<>(STATES);
		Leftovers.shareEqual(LeftoversTest.class.getName(), "STATES");
		assertEquals(before, STATES);
		assertSame(STATES.get("facing=north"), STATES.get("facing=south"));
	}

	@Test
	void anotherVersionOfAModOnlyLosesTheSaving() {
		Leftovers.shareEqual(LeftoversTest.class.getName(), "RENAMED");
		Leftovers.shareEqual("no.such.Mod", "STATES");
	}

	private static final class Event {
		private final List<Integer> recipes = new ArrayList<>(List.of(1, 2));
		private final Map<Integer, Integer> ids = new HashMap<>(Map.of(1, 2));
		private final List<Integer> fixed = List.of(1);
		private final List<Integer> functions = new ArrayList<>(List.of(3));
	}

	@Test
	void onlyTheNamedListsAreEmptied() {
		Event event = new Event();
		Leftovers.empty(event, "fixed", "recipes", "ids", "renamed");
		assertEquals(List.of(), event.recipes);
		assertEquals(Map.of(), event.ids);
		assertEquals(List.of(1), event.fixed, "a list that refuses is not worth a crash");
		assertEquals(List.of(3), event.functions);
	}

	@Test
	void aForgottenListIsMadeAgain() {
		AtomicInteger made = new AtomicInteger();
		Leftovers.Expiring<Integer> list = new Leftovers.Expiring<>(made::incrementAndGet);
		assertEquals(1, list.get());
		list.sweep();
		assertEquals(1, list.get(), "used since the last sweep");
		list.sweep();
		list.sweep();
		assertEquals(2, list.get());
	}
}
