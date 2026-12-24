package com.chagui68.rustcore;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;

/** What the loader entry point and the command share. */
public final class RustCore {
	private RustCore() {
	}

	public static void init() {
		Feature.Settings.save();
		if (Feature.SHRINK_HEAP.on()) {
			Heap.letItShrink();
		}
		slimLoader();
		List<String> off = Stream.of(Feature.values()).filter(f -> !f.on()).map(f -> f.key() + " (" + f.offReason + ")").toList();
		Platform.LOG.info("{} of {} optimizations on, Rust library {}. Off: {}", Feature.values().length - off.size(),
				Feature.values().length, Native.ACTIVE ? "loaded" : "not loaded", off.isEmpty() ? "none" : String.join(", ", off));
	}

	/** Helps the game to start with less memory, and runs again for every world, when all mods have loaded. */
	private static void slimLoader() {
		if (Feature.SLIM_LOADER.on()) {
			new Thread(() -> {
				try {
					long freed = OpenJars.shareCopies() + EventLists.pack();
					if (freed >= 1 << 20) {
						Platform.LOG.info("Freed {} that Forge kept twice or empty", size(freed));
					}
				} catch (Throwable e) {
					Platform.LOG.warn("Forge keeps some of its memory twice or empty", e);
				}
			}, "Slim loader").start();
		}
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		slimLoader();
		// Like vanilla's /seed: free to use in your own world, operators only on a server. Newer versions also ask
		// with a source that has no server, to tell the client which commands are restricted.
		LiteralArgumentBuilder<CommandSourceStack> root = LiteralArgumentBuilder.<CommandSourceStack>literal(Platform.ID)
				.requires(source -> Chat.isOperator(source) || source.getServer() != null && !source.getServer().isDedicatedServer());
		add(root, "status", RustCore::status);
		add(root, "memory", RustCore::memory);
		add(root, "diagnostics", RustCore::diagnostics);
		dispatcher.register(root);
	}

	private static void add(LiteralArgumentBuilder<CommandSourceStack> root, String name, Supplier<List<String>> lines) {
		root.then(LiteralArgumentBuilder.<CommandSourceStack>literal(name).executes(context -> {
			lines.get().forEach(line -> Chat.reply(context.getSource(), line));
			return 1;
		}));
	}

	private static List<String> status() {
		return Stream.of(Feature.values()).map(f -> f.key() + ": " + (f.on() ? "on" : f.offReason)).toList();
	}

	private static List<String> memory() {
		MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		return List.of("Java heap in use: " + size(heap.getUsed()),
				"Java heap reserved: " + size(heap.getCommitted()) + " of " + size(heap.getMax()),
				"Rust library: " + (Native.ACTIVE ? size(Native.liveBytes()) : "not loaded"));
	}

	private static List<String> diagnostics() {
		return Stream.concat(Stream.of(Platform.versions(),
				"Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + "), "
						+ String.join(", ", ManagementFactory.getGarbageCollectorMXBeans().stream().map(gc -> gc.getName()).toList()),
				System.getProperty("os.name") + " " + System.getProperty("os.arch") + ", "
						+ Runtime.getRuntime().availableProcessors() + " threads, Rust library "
						+ (Native.ACTIVE ? "loaded" : "not loaded")), Stream.concat(status().stream(), memory().stream())).toList();
	}

	private static String size(long bytes) {
		return bytes < 10 << 20 ? bytes / 1024 + " KB" : bytes / (1 << 20) + " MB";
	}
}
