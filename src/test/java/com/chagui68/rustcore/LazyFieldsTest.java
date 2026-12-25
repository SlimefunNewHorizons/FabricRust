package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.ClassNode;

/** Public, because the changed classes live in a class loader of their own. */
public class LazyFieldsTest {
	public static final Map<String, String> TEXTURES = Map.of("sword", "golden sword");

	public static class Cache {
		static int made;
		final Function<Object, Object> find;

		public Cache(Function<Object, Object> find) {
			this.find = find;
			made++;
		}
	}

	public static class Counted extends Cache {
		public Counted(Function<Object, Object> find) {
			super(find);
		}
	}

	/** What CIT Resewn makes of an item: caches that every constructor makes, and a method to read each. */
	public static class Item {
		private final Cache sword = new Cache(TEXTURES::get);
		private final Counted armor = new Counted(TEXTURES::get);
		public final int count;

		public Item() {
			this(1);
		}

		public Item(int count) {
			this.count = count;
		}

		public Item(String name) {
			count = name.length();
		}

		public Cache sword() {
			return sword;
		}

		public Cache armor() {
			return count > 64 ? null : armor;
		}
	}

	/** The cache depends on what the constructor gets. */
	public static class Named {
		private final Cache cache;

		public Named(String name) {
			cache = new Cache(key -> name);
		}

		public Cache cache() {
			return cache;
		}
	}

	/** The same class after the change, in a class loader of its own. */
	private static Class<?> lazy(Class<?> original) throws IOException {
		ClassNode node = new ClassNode();
		try (InputStream in = original.getResourceAsStream('/' + original.getName().replace('.', '/') + ".class")) {
			new ClassReader(in.readAllBytes()).accept(node, 0);
		}
		LazyFields.apply(node, "Lcom/chagui68/rustcore/LazyFieldsTest$C");
		ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
		node.accept(out);
		byte[] bytes = out.toByteArray();
		return new ClassLoader(original.getClassLoader()) {
			Class<?> define() {
				return defineClass(original.getName(), bytes, 0, bytes.length);
			}
		}.define();
	}

	private static Object read(Object item, String method) throws ReflectiveOperationException {
		return item.getClass().getMethod(method).invoke(item);
	}

	@BeforeEach
	void start() {
		Cache.made = 0;
	}

	@Test
	void makesACacheWhenSomebodyAsksForIt() throws Exception {
		Class<?> type = lazy(Item.class);
		for (Object item : new Object[] {type.getConstructor().newInstance(), type.getConstructor(int.class).newInstance(3),
				type.getConstructor(String.class).newInstance("sword")}) {
			assertEquals(0, Cache.made);
			Cache cache = (Cache) read(item, "sword");
			assertEquals("golden sword", cache.find.apply("sword"));
			assertSame(cache, read(item, "sword"));
			assertEquals(1, Cache.made);
			assertEquals(Counted.class, read(item, "armor").getClass());
			assertSame(read(item, "armor"), read(item, "armor"));
			assertEquals(2, Cache.made);
			Cache.made = 0;
		}
	}

	@Test
	void everyItemHasItsOwnCaches() throws Exception {
		Class<?> type = lazy(Item.class);
		assertNotSame(read(type.getConstructor().newInstance(), "sword"), read(type.getConstructor().newInstance(), "sword"));
	}

	@Test
	void aCacheThatNeedsAValueOfTheConstructorStays() throws Exception {
		Object item = lazy(Named.class).getConstructor(String.class).newInstance("mine");
		assertEquals(1, Cache.made);
		assertEquals("mine", ((Cache) read(item, "cache")).find.apply("any"));
	}
}
