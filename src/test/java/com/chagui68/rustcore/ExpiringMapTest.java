package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ExpiringMapTest {
	private final ExpiringMap<String, Object> map = new ExpiringMap<>();
	private final Object template = new Object();

	private void sweepAfter(int minutes) {
		map.sweep(System.nanoTime() + TimeUnit.MINUTES.toNanos(minutes));
	}

	@Test
	void forgetsWhatNobodyUsed() {
		map.computeIfAbsent("used", key -> Optional.of(template));
		map.computeIfAbsent("missing", key -> Optional.empty());
		sweepAfter(4);
		assertEquals(Set.of("used", "missing"), map.keySet());
		sweepAfter(6);
		assertEquals(Set.of(), map.keySet());
	}

	@Test
	void loadsAgainAfterForgetting() {
		map.computeIfAbsent("used", key -> Optional.of(new Object()));
		sweepAfter(6);
		assertSame(template, map.computeIfAbsent("used", key -> Optional.of(template)).get());
	}

	@Test
	void neverForgetsEditedTemplates() {
		map.computeIfAbsent("edited", key -> Optional.of(template));
		ExpiringMap.markEdited(template);
		sweepAfter(60);
		assertEquals(Set.of("edited"), map.keySet());
	}
}
