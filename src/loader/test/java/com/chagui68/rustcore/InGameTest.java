package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.serialization.Dynamic;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.zip.InflaterInputStream;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.storage.IOWorker;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Runs inside Fabric Loader, so these are the real game classes with the mixins applied. */
class InGameTest {
	private static final int CHUNKS = 200;

	@BeforeAll
	static void startGame() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void everyFeatureOfThisVersionIsOn() {
		for (Feature feature : Feature.values()) {
			String reason = feature.offReason;
			assertTrue(reason == null || reason.startsWith("not needed") || !Platform.isClient() && reason.equals("client only"),
					feature + ": " + reason);
		}
	}

	/** Mixin checks a class when it loads. No other test here loads these. */
	@ParameterizedTest
	@ValueSource(strings = {"client.resources.language.ClientLanguage", "client.sounds.SoundEngine", "commands.Commands",
			"world.level.chunk.PalettedContainer", "world.level.levelgen.structure.templatesystem.StructureTemplate"})
	void mixinsFit(String target) {
		assumeTrue(Platform.isClient() || !target.startsWith("client."));
		assertDoesNotThrow(() -> Class.forName("net.minecraft." + target));
	}

	@Test
	void structuresExpire() throws ClassNotFoundException {
		String name = "net.minecraft.world.level.levelgen.structure.templatesystem.Structure%sManager";
		Class<?> manager;
		try {
			manager = Class.forName(name.formatted("Template"));
		} catch (ClassNotFoundException e) {
			manager = Class.forName(name.formatted(""));
		}
		assertTrue(Stream.of(manager.getDeclaredMethods()).anyMatch(method -> method.getName().contains("rustcore$expire")));
	}

	@ParameterizedTest
	@ValueSource(strings = {"status", "memory", "diagnostics"})
	void commandsAnswer(String name) throws Exception {
		CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
		RustCore.register(dispatcher);
		StringBuilder answer = new StringBuilder();
		// The game itself asks with a source that has neither a server nor permissions.
		assertFalse(dispatcher.getRoot().getChild(Platform.ID).canUse(sender(answer)));
		CommandNode<CommandSourceStack> command = dispatcher.getRoot().getChild(Platform.ID).getChild(name);
		command.getCommand().run(new CommandContextBuilder<>(dispatcher, sender(answer), command, 0).build(name));
		String expected = Map.of("status", "lazy-data-fixer: on", "memory", "Rust library: ", "diagnostics", "Minecraft ").get(name);
		assertTrue(answer.indexOf(expected) >= 0, answer::toString);
	}

	private static CommandSourceStack sender(StringBuilder answer) throws ReflectiveOperationException {
		Object chat = Proxy.newProxyInstance(CommandSource.class.getClassLoader(), new Class<?>[] {CommandSource.class}, (self, method, arguments) -> {
			if (arguments != null && arguments[0] instanceof Component line) {
				answer.append(line.getString()).append('\n');
			}
			return method.getReturnType() == boolean.class ? true : null;
		});
		for (Constructor<?> constructor : CommandSourceStack.class.getConstructors()) {
			try {
				return (CommandSourceStack) constructor.newInstance(Stream.of(constructor.getParameterTypes())
						.map(type -> type == CommandSource.class ? chat : type == int.class ? (Object) 0
								: type.getSimpleName().equals("PermissionSet") ? noPermissions(type) : null).toArray());
			} catch (InvocationTargetException e) {
				// This one needs a player.
			}
		}
		throw new AssertionError("every constructor needs a player");
	}

	/** The type exists since Minecraft 1.21.11. Older versions use a number. */
	private static Object noPermissions(Class<?> type) {
		return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, arguments) -> false);
	}

	@Test
	void buildsTheDataFixerOnlyForOldData() {
		LazyDataFixer fixer = assertInstanceOf(LazyDataFixer.class, DataFixers.getDataFixer());
		assertFalse(fixer.isBuilt(), "something at startup needed the data fixer");
		CompoundTag old = new CompoundTag();
		old.putString("id", "minecraft:reeds");
		Dynamic<Tag> fixed = fixer.update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, old), 100, 1952);
		assertEquals("minecraft:sugar_cane", fixed.get("id").asString(""));
		assertTrue(fixer.isBuilt());
	}

	@Test
	void evenLightBehavesLikeVanillaWithoutItsArray() throws ReflectiveOperationException {
		for (int level : new int[] {0, 7, 15}) {
			byte[] bytes = new byte[2048];
			Arrays.fill(bytes, (byte) (level * 17));
			DataLayer layer = new DataLayer(bytes.clone());
			for (DataLayer each : List.of(layer, layer.copy(), layer.copy().copy())) {
				assertFalse(hasArray(each));
				assertFalse(each.isEmpty(), "vanilla would stop saving this layer");
				assertEquals(level, each.get(3, 5, 7));
				assertArrayEquals(bytes, each.copy().getData());
				assertFalse(hasArray(each), "sending a copy must not unpack the layer");
			}
			layer.set(2, 0, 0, 4);
			bytes[1] = (byte) (level << 4 | 4);
			assertEquals(4, layer.get(2, 0, 0));
			assertArrayEquals(bytes, layer.getData());
			assertArrayEquals(bytes, layer.copy().getData());
		}
	}

	/** The light engine of 1.18 and 1.19 lights whole sections this way. */
	@Test
	void lightWrittenIntoTheArrayStays() {
		for (DataLayer layer : List.of(new DataLayer(), new DataLayer(new byte[2048]), new DataLayer(new byte[2048]).copy())) {
			Arrays.fill(layer.getData(), (byte) -1);
			assertEquals(15, layer.get(3, 5, 7));
			assertEquals(15, layer.copy().get(3, 5, 7));
		}
	}

	@Test
	void otherLightIsLeftAlone() throws ReflectiveOperationException {
		byte[] bytes = new byte[2048];
		new Random(1).nextBytes(bytes);
		DataLayer layer = new DataLayer(bytes.clone());
		assertTrue(hasArray(layer));
		assertArrayEquals(bytes, layer.getData());
		assertTrue(new DataLayer().isEmpty());
		assertTrue(new DataLayer().copy().isEmpty());
		assertEquals(0, new DataLayer().get(1, 1, 1));
		DataLayer changed = new DataLayer();
		changed.set(1, 1, 1, 9);
		assertEquals(9, changed.get(1, 1, 1));
		assertEquals(0, changed.get(0, 0, 0));
	}

	private static boolean hasArray(DataLayer layer) throws ReflectiveOperationException {
		Field data = DataLayer.class.getDeclaredField("data");
		data.setAccessible(true);
		return data.get(layer) != null;
	}

	@Test
	void chunksSurviveTheTripToDisk(@TempDir Path dir) throws Exception {
		try (IOWorker worker = open(dir)) {
			List<CompletableFuture<?>> writes = new ArrayList<>();
			for (int i = 0; i < CHUNKS; i++) {
				writes.add(store(worker, position(i), chunk(i)));
			}
			CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new)).join();
			assertTrue(Files.exists(dir.resolve("c.0.0.mcc")), "chunk 0 should be too big for the region file");

			List<CompletableFuture<?>> reads = new ArrayList<>();
			for (int i = 0; i < CHUNKS; i++) {
				reads.add(load(worker, position(i)));
			}
			for (int i = 0; i < CHUNKS; i++) {
				assertEquals(chunk(i), unwrap(reads.get(i).join()));
			}
			assertNull(unwrap(load(worker, new ChunkPos(31, 31)).join()));
		}
		ByteBuffer region = ByteBuffer.wrap(Files.readAllBytes(dir.resolve("r.0.0.mca")));
		for (int i = 1; i < CHUNKS; i++) {
			int start = (region.getInt(i * 4) >> 8) * 4096;
			assertEquals(2, region.get(start + 4), "vanilla's own compression id");
			ByteArrayInputStream packed = new ByteArrayInputStream(region.array(), start + 5, region.getInt(start) - 1);
			assertEquals(chunk(i), NbtIo.read(new DataInputStream(new InflaterInputStream(packed))));
		}
	}

	@Test
	void damagedChunksFailLikeInVanilla(@TempDir Path dir) throws Exception {
		try (IOWorker worker = open(dir)) {
			store(worker, position(1), chunk(1)).join();
		}
		Path file = dir.resolve("r.0.0.mca");
		byte[] region = Files.readAllBytes(file);
		Arrays.fill(region, 8192 + 5 + 20, region.length, (byte) 0x55);
		Files.write(file, region);
		try (IOWorker worker = open(dir)) {
			assertTrue(load(worker, position(1)).handle((chunk, error) -> error instanceof Exception).join());
		}
	}

	private static ChunkPos position(int i) {
		return new ChunkPos(i & 31, i >> 5);
	}

	private static CompoundTag chunk(int i) {
		byte[] blocks = new byte[i == 0 ? 2_000_000 : 5000 + i];
		new Random(i).nextBytes(blocks);
		CompoundTag chunk = new CompoundTag();
		chunk.putInt("number", i);
		chunk.putByteArray("blocks", blocks);
		chunk.putString("name", "chunk ñ " + i);
		return chunk;
	}

	private static Object unwrap(Object loaded) {
		return loaded instanceof Optional<?> chunk ? chunk.orElse(null) : loaded;
	}

	/** The three methods below exist in every version, but with other parameters or not public. */
	private static IOWorker open(Path dir) throws ReflectiveOperationException {
		Constructor<?> constructor = IOWorker.class.getDeclaredConstructors()[0];
		constructor.setAccessible(true);
		Class<?> first = constructor.getParameterTypes()[0];
		return (IOWorker) (first == Path.class ? constructor.newInstance(dir, false, "test")
				: constructor.newInstance(first.getConstructors()[0].newInstance("test", null, "chunk"), dir, false));
	}

	private static CompletableFuture<?> store(IOWorker worker, ChunkPos pos, CompoundTag chunk) throws ReflectiveOperationException {
		for (Method method : IOWorker.class.getDeclaredMethods()) {
			if (method.getName().equals("store") && method.getParameterCount() == 2) {
				method.setAccessible(true);
				Object argument = method.getParameterTypes()[1] == CompoundTag.class ? chunk : (Supplier<CompoundTag>) () -> chunk;
				return (CompletableFuture<?>) method.invoke(worker, pos, argument);
			}
		}
		throw new NoSuchMethodException("store");
	}

	private static CompletableFuture<?> load(IOWorker worker, ChunkPos pos) throws ReflectiveOperationException {
		Method method = IOWorker.class.getDeclaredMethod("loadAsync", ChunkPos.class);
		method.setAccessible(true);
		return (CompletableFuture<?>) method.invoke(worker, pos);
	}
}
