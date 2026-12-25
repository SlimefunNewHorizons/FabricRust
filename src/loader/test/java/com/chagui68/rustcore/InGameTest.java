package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.ishland.c2me.opts.worldgen.dfc.DfcCompiler;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.serialization.Dynamic;
import com.teamresourceful.resourcefullib.client.highlights.HighlightHandler;
import com.google.common.collect.ImmutableMap;
import dev.latvian.mods.kubejs.recipe.RecipeEventJS;
import dev.latvian.mods.kubejs.recipe.RecipesEventJS;
import fuzs.puzzleslib.impl.client.event.ForgeClientEventInvokers;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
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
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.zip.InflaterInputStream;
import me.pepperbell.continuity.client.resource.ModelWrappingHandler;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.IdMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.BitStorage;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import shcm.shsupercm.fabric.citresewn.cit.CITCache;
import sun.misc.Unsafe;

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
	@ValueSource(strings = {"client.resources.language.ClientLanguage", "client.resources.model.ModelManager", "client.sounds.SoundEngine",
			"commands.Commands",			"world.item.ItemStack", "world.level.chunk.PalettedContainer",
			"world.level.levelgen.structure.templatesystem.StructureTemplate"})
	void mixinsFit(String target) {
		assumeTrue(Platform.isClient() || !target.startsWith("client."));
		assertDoesNotThrow(() -> Class.forName("net.minecraft." + target));
	}

	@Test
	void compoundsAreSmallAndHoldTheSame() throws Exception {
		CompoundTag small = new CompoundTag();
		small.putString("id", "minecraft:chest");
		small.put("tag", new CompoundTag());
		CompoundTag large = new CompoundTag();
		for (int i = 0; i < 50; i++) {
			large.putInt("number" + i, i);
		}
		large.put("small", small);
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		NbtIo.write(large, new DataOutputStream(file));
		CompoundTag read = NbtIo.read(new DataInputStream(new ByteArrayInputStream(file.toByteArray())));
		assertEquals(large, read);
		assertEquals(large, large.copy());
		assertEquals(small.toString(), small.copy().toString());
		for (CompoundTag compound : List.of(small, small.copy(), (CompoundTag) read.get("small"), large, large.copy())) {
			assertInstanceOf(SmallMap.class, tags(compound));
		}
	}

	/** Some mods hand over a map that keeps an order or never changes, and count on it. */
	@Test
	void specialMapsOfCompoundsStay() throws ReflectiveOperationException {
		Constructor<CompoundTag> constructor = CompoundTag.class.getDeclaredConstructor(Map.class);
		constructor.setAccessible(true);
		for (Map<String, Tag> special : List.of(new LinkedHashMap<String, Tag>(), Map.<String, Tag>of())) {
			assertSame(special, tags(constructor.newInstance(special)));
		}
	}

	private static Object tags(CompoundTag compound) throws ReflectiveOperationException {
		Field tags = CompoundTag.class.getDeclaredField("tags");
		tags.setAccessible(true);
		return tags.get(compound);
	}

	@Test
	void sectionsWithOneBlockShareTheirParts() throws ReflectiveOperationException {
		Class<?> data = Class.forName("net.minecraft.world.level.chunk.PalettedContainer$Data");
		Constructor<?> constructor = data.getDeclaredConstructors()[0];
		Method storage = data.getDeclaredMethod("storage");
		constructor.setAccessible(true);
		storage.setAccessible(true);
		for (int size : new int[] {64, 4096}) {
			Object shared = storage.invoke(constructor.newInstance(null, new ZeroBitStorage(size), null));
			assertEquals(size, ((BitStorage) shared).getSize());
			assertSame(shared, storage.invoke(constructor.newInstance(null, new ZeroBitStorage(size), null)));
			BitStorage full = new SimpleBitStorage(4, size);
			assertSame(full, storage.invoke(constructor.newInstance(null, full, null)));
		}
		Class<?> strategy;
		try {
			strategy = Class.forName("net.minecraft.world.level.chunk.PalettedContainer$Strategy");
		} catch (ClassNotFoundException e) {
			return; // Minecraft 26 shares the other part itself
		}
		Method configuration = strategy.getDeclaredMethod("getConfiguration", IdMap.class, int.class);
		configuration.setAccessible(true);
		for (String kind : List.of("SECTION_STATES", "SECTION_BIOMES")) {
			for (int bits : new int[] {0, 2, 5, 9}) {
				assertSame(configuration.invoke(strategy.getField(kind).get(null), Block.BLOCK_STATE_REGISTRY, bits),
						configuration.invoke(strategy.getField(kind).get(null), Block.BLOCK_STATE_REGISTRY, bits));
			}
		}
	}

	@Test
	void identifiersShareTheNameOfTheirMod() throws ReflectiveOperationException {
		Class<?> identifier;
		try {
			identifier = Class.forName("net.minecraft.resources.ResourceLocation");
		} catch (ClassNotFoundException e) {
			identifier = Class.forName("net.minecraft.resources.Identifier");
		}
		Method parse = identifier.getMethod("tryParse", String.class);
		Method namespace = identifier.getMethod("getNamespace");
		Object one = parse.invoke(null, "some_mod:one");
		Object two = parse.invoke(null, "some_mod:two");
		assertEquals("some_mod:one some_mod:two", one + " " + two);
		assertSame(namespace.invoke(one), namespace.invoke(two));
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

	@Test
	void packedStructuresBehaveLikeVanilla() throws ReflectiveOperationException {
		CompoundTag chest = new CompoundTag();
		List<StructureBlockInfo> vanilla = new ArrayList<>();
		for (int i = 0; i < 5000; i++) {
			vanilla.add(new StructureBlockInfo(new BlockPos(i % 48, i / 48 % 48, 1023 - i / 2304),
					(i % 3 == 0 ? Blocks.STONE : Blocks.OAK_LOG).defaultBlockState(), i < 4000 || i % 5 == 0 ? null : chest));
		}
		List<StructureBlockInfo> packed = palette(new ArrayList<>(vanilla)).blocks();
		assertInstanceOf(PackedBlocks.class, packed);
		assertEquals(vanilla.toString(), packed.toString());
		assertEquals(1667, palette(new ArrayList<>(vanilla)).blocks(Blocks.STONE).size());

		// Mods may change the list they get.
		for (List<StructureBlockInfo> list : List.of(vanilla, packed)) {
			list.removeIf(block -> block.toString().contains("oak_log"));
			list.add(new StructureBlockInfo(new BlockPos(-1, 5000, 0), Blocks.DIRT.defaultBlockState(), chest));
			list.set(0, list.get(1));
			list.remove(3);
		}
		assertEquals(vanilla.toString(), packed.toString());
	}

	/** The game goes through all blocks of a structure again for every chunk that it touches. */
	@Test
	void structuresInUseAreUnpackedOnce() throws ReflectiveOperationException {
		List<StructureBlockInfo> blocks = new ArrayList<>();
		for (int x = 0; x < 100; x++) {
			blocks.add(new StructureBlockInfo(new BlockPos(x, 0, 0), Blocks.STONE.defaultBlockState(), null));
		}
		List<StructureBlockInfo> packed = palette(blocks).blocks();
		Iterator<StructureBlockInfo> first = packed.iterator();
		Iterator<StructureBlockInfo> second = packed.iterator();
		while (first.hasNext()) {
			assertSame(first.next(), second.next());
		}
		assertFalse(second.hasNext());
	}

	@Test
	void structuresTooLargeToPackAreLeftAlone() throws ReflectiveOperationException {
		for (int far : new int[] {-1, 1024}) {
			List<StructureBlockInfo> blocks = new ArrayList<>(
					List.of(new StructureBlockInfo(new BlockPos(0, far, 0), Blocks.STONE.defaultBlockState(), null)));
			assertSame(blocks, palette(blocks).blocks());
		}
	}

	private static StructureTemplate.Palette palette(List<StructureBlockInfo> blocks) throws ReflectiveOperationException {
		Constructor<?> constructor = StructureTemplate.Palette.class.getDeclaredConstructor(List.class);
		constructor.setAccessible(true);
		return (StructureTemplate.Palette) constructor.newInstance(blocks);
	}

	/** The class has another constructor since Minecraft 1.21, and the tests of 1.18.2 run without LWJGL's own library. */
	@Test
	void largeVertexBuffersStartSmallAndGrow() throws ReflectiveOperationException {
		assumeTrue(Feature.SMALL_BUFFERS.on() && !Platform.versions().contains("1.18.2"));
		Class<?> type = Class.forName("com.mojang.blaze3d.vertex.BufferBuilder");
		Field buffer = type.getDeclaredField("buffer");
		buffer.setAccessible(true);
		Method grow = type.getDeclaredMethod("ensureCapacity", int.class);
		grow.setAccessible(true);
		Object small = type.getConstructor(int.class).newInstance(256);
		assertEquals(6 * 256, ((ByteBuffer) buffer.get(small)).capacity());
		Object large = type.getConstructor(int.class).newInstance(2 << 20);
		assertEquals(2 << 20, ((ByteBuffer) buffer.get(large)).capacity());
		grow.invoke(large, 3 << 20);
		assertTrue(((ByteBuffer) buffer.get(large)).capacity() >= 3 << 20);
	}

	/** The timer calls the same method every two minutes. */
	@Test
	void recipesForgetItemsNobodyAsksFor() throws ReflectiveOperationException {
		assumeTrue(Feature.EXPIRE_INGREDIENTS.on());
		Class<?> type = Class.forName("net.minecraft.world.item.crafting.Ingredient");
		Object ingredient = type.getMethod("of", ItemLike[].class).invoke(null, (Object) new ItemLike[] {Blocks.STONE, Blocks.DIRT});
		Method getItems = type.getMethod("getItems");
		Method sweep = type.getDeclaredMethod("rustcore$sweep");
		sweep.setAccessible(true);
		Field items = type.getDeclaredField("itemStacks");
		items.setAccessible(true);

		Object[] first = (Object[]) getItems.invoke(ingredient);
		sweep.invoke(null);
		assertSame(first, getItems.invoke(ingredient), "used since the last sweep");
		sweep.invoke(null);
		assertSame(first, items.get(ingredient), "used since the last sweep");
		sweep.invoke(null);
		assertNull(items.get(ingredient));
		assertEquals(Arrays.toString(first), Arrays.toString((Object[]) getItems.invoke(ingredient)));
	}

	/** Iris and Oculus bring this library. The timer calls the same method every minute. */
	@Test
	void parsedShadersAreForgotten() throws ReflectiveOperationException {
		assumeTrue(Feature.EXPIRE_SHADERS.on());
		Class<?> type = Class.forName("io.github.douira.glsl_transformer.ast.data.TypedTreeCache");
		Map<?, ?> cache = (Map<?, ?>) type.getConstructor().newInstance();
		Method get = type.getMethod("cachedGet", String.class, Class.class, Supplier.class);
		Method sweep = type.getDeclaredMethod("rustcore$sweep");
		sweep.setAccessible(true);
		Supplier<Object> parser = Object::new;

		Object tree = get.invoke(cache, "void main() {}", null, parser);
		sweep.invoke(cache);
		assertSame(tree, get.invoke(cache, "void main() {}", null, parser), "used since the last sweep");
		sweep.invoke(cache);
		assertEquals(1, cache.size(), "used since the last sweep");
		sweep.invoke(cache);
		assertTrue(cache.isEmpty());
	}

	@Test
	void c2meForgetsTheNoiseOfFinishedChunks() {
		assumeTrue(Feature.FREE_NOISE.on());
		Object noise = new Object();
		DfcCompiler.CONTAINS_BEARDIFIER.put(noise, true);
		WeakReference<Object> finished = new WeakReference<>(noise);
		noise = null;
		DfcCompiler.CONTAINS_BEARDIFIER.put(this, true);
		System.gc();
		assertNull(finished.get());
		assertTrue(DfcCompiler.CONTAINS_BEARDIFIER.get(this));
		DfcCompiler.OTHER.put("equal", true);
		assertTrue(DfcCompiler.OTHER.get(new StringBuilder("equal").toString()));
	}

	/** Building a real chunk needs a whole world, and only one field matters here. */
	@Test
	void chunksForgetTheirNoiseAfterTheCarvers() throws ReflectiveOperationException {
		assumeTrue(Feature.FREE_NOISE.on());
		Object chunk = allocate(ProtoChunk.class);
		Field noise = ChunkAccess.class.getDeclaredField("noiseChunk");
		noise.setAccessible(true);
		noise.set(chunk, allocate(noise.getType()));
		Method setStatus = Stream.of(ProtoChunk.class.getMethods())
				.filter(method -> method.getName().matches("set(Persisted)?Status")).findFirst().orElseThrow();
		for (String status : List.of("BIOMES", "NOISE", "SURFACE", "CARVERS")) {
			assertNotNull(noise.get(chunk), "gone before " + status);
			setStatus.invoke(chunk, setStatus.getParameterTypes()[0].getField(status).get(null));
		}
		assertNull(noise.get(chunk));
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
						.map(type -> type == CommandSource.class ? chat : type == int.class ? (Object) 0 : type == boolean.class ? false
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

	@Test
	void highlightsOfOneBlockAreShared() {
		assumeTrue(Feature.TIDY_MODS.on());
		new HighlightHandler() {
		}.apply(Map.of("north", new ArrayList<>(List.of(1)), "south", new ArrayList<>(List.of(1)), "west", new ArrayList<>(List.of(2))));
		assertEquals(List.of(1), HighlightHandler.get("north"));
		assertSame(HighlightHandler.get("north"), HighlightHandler.get("south"));
		assertEquals(List.of(2), HighlightHandler.get("west"));
	}

	@Test
	void theModelListOfPuzzlesLibExpires() {
		assumeTrue(Feature.TIDY_MODS.on());
		assertInstanceOf(Leftovers.Expiring.class, ForgeClientEventInvokers.TOP_LEVEL_MODEL_LOCATIONS);
		assertEquals(Set.of("stone#"), ForgeClientEventInvokers.TOP_LEVEL_MODEL_LOCATIONS.get());
	}

	@Test
	void itemsMakeTheCachesOfCitResewnLater() throws IOException {
		ClassNode item = new ClassNode();
		new ClassReader(CITCache.Item.class.getResourceAsStream("CITCache$Item.class")).accept(item, 0);
		new MixinPlugin().postApply("", item, "com.chagui68.rustcore.mixin.client.ItemStackMixin", null);
		for (MethodNode method : item.methods) {
			boolean makes = Arrays.stream(method.instructions.toArray()).anyMatch(code -> code.getOpcode() == Opcodes.NEW);
			assertEquals(method.name.equals("cache"), makes, method.name);
		}
	}

	/** A script that changes the result of a recipe keeps the event of KubeJS for as long as the world is open. */
	@Test
	void recipeEventsOfKubeJsForgetTheirRecipes() {
		assumeTrue(Feature.TIDY_MODS.on());
		Map<Object, Object> result = new HashMap<>();
		RecipeEventJS old = new RecipeEventJS();
		old.post(null, result);
		assertEquals(Map.of("stick", "changed", "torch", "added"), result);
		assertEquals(List.of(List.of(), List.of(), Set.of("shaped")), old.kept());

		result.clear();
		RecipesEventJS event = new RecipesEventJS();
		event.post(null, result);
		assertEquals(Map.of("stick", "changed", "torch", "added"), result);
		assertEquals(List.of(Map.of(), List.of(), Map.of(), Set.of("shaped")), event.kept());
	}

	@Test
	void statesOfWorldEditShareWhatTheyKnow() {
		var block = com.sk89q.worldedit.world.block.BlockState.generateStateMap();
		block.forEach((values, state) -> {
			for (Object lit : List.of(true, false)) {
				assertSame(block.get(Map.of("facing", values.get("facing"), "lit", lit)), state.with("lit", lit));
			}
			for (Object facing : List.of("north", "south")) {
				assertSame(block.get(Map.of("facing", facing, "lit", values.get("lit"))), state.with("facing", facing));
			}
			assertSame(state, state.with("facing", "up"));
			assertEquals(Feature.TIDY_MODS.on(), state.table() instanceof StateTable);
			assertEquals(Feature.TIDY_MODS.on(), state.getStates() == values);
		});
	}

	/** Block{minecraft:furnace}[facing=north,lit=false] has the model minecraft:furnace#facing=north,lit=false */
	private static ImmutableMap<Object, Object> modelNames() {
		ImmutableMap.Builder<Object, Object> names = ImmutableMap.builder();
		Block.BLOCK_STATE_REGISTRY.forEach(state ->
				names.put(state.toString().replace("Block{", "").replaceFirst("}\\[?", "#").replace("]", ""), state));
		ImmutableMap<Object, Object> all = names.build();
		assertTrue(all.containsKey("minecraft:furnace#facing=north,lit=false") && all.containsKey("minecraft:stone#"));
		return all;
	}

	private static final List<String> OTHER_MODELS = List.of("minecraft:chest#inventory", "minecraft:item_frame#map=true",
			"minecraft:furnace#facing=north", "minecraft:furnace#facing=up,lit=false", "nobody:nothing#", "minecraft:furnace");

	private static Object allocate(Class<?> type) throws ReflectiveOperationException {
		Field unsafe = Unsafe.class.getDeclaredField("theUnsafe");
		unsafe.setAccessible(true);
		return ((Unsafe) unsafe.get(null)).allocateInstance(type);
	}

	private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	/** Balm and Porting Lib, which is part of Create, keep the model loader. Nothing of ours may keep it too. */
	@Test
	void aKeptModelLoaderForgetsWhatOnlyLoadingNeeded() throws ReflectiveOperationException {
		assumeTrue(Feature.SLIM_MODELS.on());
		Class<?> loaderType = Class.forName("net.minecraft.client.resources.model.ModelBakery");
		Class<?> managerType = Class.forName("net.minecraft.client.resources.model.ModelManager");
		Object furnace = Class.forName("net.minecraft.client.renderer.block.BlockModelShaper")
				.getMethod("stateToModelLocation", BlockState.class).invoke(null, Blocks.FURNACE.defaultBlockState());
		Object loader = allocate(loaderType);
		for (String map : List.of("bakedCache", "topLevelModels", "unbakedCache", "bakedTopLevelModels")) {
			field(loaderType, map).set(loader, new HashMap<>(Map.of(furnace, "furnace", "item/stick", "stick")));
		}
		Object manager = allocate(managerType);
		field(managerType, "bakedRegistry").set(manager, field(loaderType, "bakedTopLevelModels").get(loader));
		loaderType.getMethod("getModelGroups").invoke(loader);
		Method end = Stream.of(managerType.getDeclaredMethods()).filter(method -> method.getName().endsWith("rustcore$dropNames")).findFirst().orElseThrow();
		end.setAccessible(true);
		end.invoke(manager, (Object) null);

		assertEquals(Map.of(), field(loaderType, "bakedCache").get(loader));
		assertEquals(Map.of(), field(loaderType, "topLevelModels").get(loader));
		assertSame(field(managerType, "bakedRegistry").get(manager), field(loaderType, "bakedTopLevelModels").get(loader));
		Map<?, ?> models = assertInstanceOf(NamelessMap.class, field(loaderType, "unbakedCache").get(loader));
		assertEquals("furnace", models.get(furnace));
		assertEquals("stick", models.get("item/stick"));

		WeakReference<Object> left = new WeakReference<>(loader);
		loader = null;
		for (int i = 0; i < 10 && left.get() != null; i++) {
			System.gc();
		}
		assertNull(left.get(), "still in memory without the other mods");
	}

	/** Versions whose models have no such names do not have the class. */
	@Test
	void namesTellTheirBlockState() throws ReflectiveOperationException {
		assumeTrue(Feature.MODEL_NAMES.on());
		Method find = Class.forName("com.chagui68.rustcore.StateNames").getMethod("find", Object.class);
		for (Map.Entry<Object, Object> model : modelNames().entrySet()) {
			assertSame(model.getValue(), find.invoke(null, model.getKey()));
		}
		for (String other : OTHER_MODELS) {
			assertNull(find.invoke(null, other), other);
		}
	}

	@Test
	void continuityFindsEveryBlockStateWithoutItsList() {
		assumeTrue(Feature.MODEL_STATES.on());
		ImmutableMap<Object, Object> all = modelNames();
		ModelWrappingHandler handler = new ModelWrappingHandler(all);
		all.forEach((name, state) -> assertSame(state, handler.wrap(name)));
		assertEquals(0, handler.listed());
		OTHER_MODELS.forEach(other -> assertNull(handler.wrap(other), other));
	}
}
