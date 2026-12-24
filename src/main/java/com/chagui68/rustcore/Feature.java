package com.chagui68.rustcore;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Every optimization in one list: the config file, the mixin plugin and the status command all read it. */
public enum Feature {
	REGION_ZLIB("Compress and decompress region files with Rust. The files stay readable by vanilla.",
			true, List.of("RegionFileVersionMixin"), "c2me", "moonrise"),
	PARALLEL_CHUNK_READS("Unpack saved chunks on worker threads instead of the single I/O thread.",
			false, List.of("IOWorkerMixin", "RegionFileMixin", "RegionFileStorageMixin"), "c2me", "moonrise"),
	PACKED_TRANSLATIONS("Keep translations compressed outside the Java heap.",
			true, List.of("client.ClientLanguageMixin")),
	LAZY_DATA_FIXER("Build the converter for old worlds only when old data shows up.",
			false, List.of("DataFixersMixin", "SharedConstantsMixin"), "lazydfu", "modernfix"),
	COMPACT_LIGHT("Store a section's light as one number when every block in it has the same level.",
			false, List.of("DataLayerMixin"), "starlight", "moonrise"),
	LOCK_FREE_SECTIONS("Drop the debug lock that vanilla keeps in every block and biome container.",
			false, List.of("PalettedContainerMixin")),
	SHARED_SECTIONS("Let chunk sections of a single block or biome share the parts that are the same in all of them.",
			false, List.of("SectionDataMixin", "SectionStrategyMixin")),
	COMPACT_NBT("Store the data of items and blocks without empty space around it.",
			false, List.of("CompoundTagMixin")),
	SHARED_NAMES("Keep the name of a mod once, not again in every identifier.",
			false, List.of("ResourceLocationMixin")),
	PACKED_STRUCTURES("Keep structure templates packed instead of as two objects per block.",
			false, List.of("StructurePaletteMixin", "StructureBlockInfoAccessor")),
	FREE_NOISE("Forget the noise of a chunk once its terrain is finished, like Minecraft 26.3 does.",
			false, List.of("ProtoChunkMixin", "DfcCompilerMixin")),
	SMALL_BUFFERS("Reserve memory for building chunks when it is needed, not 27 MB per thread in advance.",
			false, List.of("client.BufferBuilderMixin")),
	SLIM_LOADER("Free what Forge keeps in memory twice or empty: JARs, their indexes and event lists.",
			false, List.of()),
	SLIM_MODELS("Free what Forge's model loader keeps after loading: finished models and the JSON of every block.",
			false, List.of("client.ModelBakeryMixin")),
	TIDY_MODS("Free or share what Puzzles Lib, Resourceful Lib and CIT Resewn keep in memory for nothing.",
			false, List.of("client.ForgeClientEventInvokersMixin", "client.HighlightHandlerMixin", "client.ItemStackMixin")),
	MODEL_NAMES("Find the model of a block state by its name without a list of the names of all states.",
			false, List.of("client.ModelManagerMixin")),
	MODEL_STATES("Let Continuity read the block state from a model's name, not from a list of all names.",
			false, List.of("client.ModelWrappingHandlerMixin")),
	EXPIRE_STRUCTURES("Forget structure templates that nothing has used for five minutes.",
			false, List.of("StructureTemplateManagerMixin", "StructureTemplateMixin")),
	EXPIRE_INGREDIENTS("Forget the items a recipe takes from its tags when nobody asked for them in two minutes.",
			false, List.of("IngredientMixin")),
	EXPIRE_SHADERS("Forget the parsed source of shader packs a minute after Iris or Oculus built them.",
			false, List.of("client.TypedTreeCacheMixin")),
	FREE_SOUNDS("Free decoded sounds when you leave a world.",
			false, List.of("client.SoundEngineMixin")),
	SHRINK_HEAP("Give memory that the game no longer uses back to the system. Your own JVM flags always win.",
			false, List.of());

	/** Null while the feature runs, otherwise the reason it does not. */
	public final String offReason;
	final List<String> mixins;
	private final String comment;

	Feature(String comment, boolean needsNative, List<String> mixins, String... coveredBy) {
		this.comment = comment;
		this.mixins = mixins;
		this.offReason = !Settings.isOn(key()) ? "off in the config"
				: !mixins.stream().allMatch(MixinPlugin::exists) ? "not needed or not available on this version"
				: !Platform.isClient() && mixins.stream().allMatch(name -> name.startsWith("client.")) && !mixins.isEmpty() ? "client only"
				: needsNative && !Native.ACTIVE ? "needs the Rust library"
				: name().equals("SHRINK_HEAP") && !Heap.canShrink() ? "not needed without G1 or ZGC"
				// Asks the class loader, because on Forge a class only finds what is in its own mod.
				: name().equals("EXPIRE_SHADERS") && Feature.class.getClassLoader().getResource("io/github/douira/glsl_transformer/ast/data/TypedTreeCache.class") == null
						? "not needed without Iris or Oculus"
				: name().equals("SLIM_LOADER") && !Platform.LOADER_KEEPS_COPIES ? "not needed on this loader"
				: List.of(coveredBy).stream().filter(Platform::hasMod).findFirst().map(id -> "left to " + id).orElse(null);
	}

	public boolean on() {
		return offReason == null;
	}

	public String key() {
		return name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

	/** A separate class because an enum constructor cannot read the enum's own static fields. */
	static final class Settings {
		static final String NATIVE = "native";
		private static final Path FILE = Platform.gameDir().resolve("config").resolve(Platform.ID + ".properties");
		private static final Properties VALUES = new Properties();

		static {
			if (Files.exists(FILE)) {
				try (Reader in = Files.newBufferedReader(FILE)) {
					VALUES.load(in);
				} catch (IOException | IllegalArgumentException e) {
					Platform.LOG.warn("Cannot read {}, using defaults", FILE, e);
				}
			}
		}

		static boolean isOn(String key) {
			return !"false".equalsIgnoreCase(VALUES.getProperty(key, "true").trim());
		}

		/** Writes the file when it is new or when an update added options, keeping the values already there. */
		static void save() {
			if (VALUES.containsKey(NATIVE) && List.of(values()).stream().allMatch(f -> VALUES.containsKey(f.key()))) {
				return;
			}
			List<String> lines = new ArrayList<>(List.of("# " + Platform.NAME + " settings. Restart the game after a change.",
					"", "# Load the bundled Rust library.", NATIVE + "=" + isOn(NATIVE)));
			for (Feature f : values()) {
				lines.addAll(List.of("", "# " + f.comment, f.key() + "=" + isOn(f.key())));
			}
			try {
				Files.createDirectories(FILE.getParent());
				Files.write(FILE, lines);
			} catch (IOException e) {
				Platform.LOG.warn("Cannot write {}", FILE, e);
			}
		}
	}
}
