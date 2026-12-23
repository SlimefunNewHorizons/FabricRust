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
		if (Feature.SHARED_JARS.on()) {
			new Thread(RustCore::shareJars, "Nested JARs").start();
		}
		Platform.LOG.info("{} of {} optimizations on, Rust library {}", Stream.of(Feature.values()).filter(Feature::on).count(),
				Feature.values().length, Native.ACTIVE ? "loaded" : "not loaded");
	}

	private static void shareJars() {
		try {
			Platform.LOG.info("Freed {} of copies of nested JARs", size(NestedJars.shareCopies()));
		} catch (Throwable e) {
			Platform.LOG.warn("Nested JARs stay in memory twice", e);
		}
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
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
