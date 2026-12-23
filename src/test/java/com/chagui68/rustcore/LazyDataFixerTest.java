package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class LazyDataFixerTest {
	private final Dynamic<JsonElement> input = new Dynamic<>(JsonOps.INSTANCE, new JsonPrimitive("old"));
	private final Dynamic<JsonElement> fixed = new Dynamic<>(JsonOps.INSTANCE, new JsonPrimitive("new"));
	private int builds;

	private final LazyDataFixer fixer = new LazyDataFixer(() -> {
		builds++;
		return new DataFixer() {
			@Override
			@SuppressWarnings("unchecked")
			public <T> Dynamic<T> update(DSL.TypeReference type, Dynamic<T> data, int version, int newVersion) {
				return (Dynamic<T>) fixed;
			}

			@Override
			public Schema getSchema(int key) {
				return null;
			}
		};
	});

	@Test
	void currentDataNeverBuildsTheFixer() {
		assertSame(input, fixer.update(null, input, 100, 100));
		assertSame(input, fixer.update(null, input, 101, 100));
		assertEquals(0, builds);
	}

	@Test
	void oldDataBuildsItOnce() {
		assertSame(fixed, fixer.update(null, input, 99, 100));
		assertSame(fixed, fixer.update(null, input, 50, 100));
		assertEquals(1, builds);
	}
}
