package com.chagui68.rustcore;

import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Everything the shared code asks the mod loader. Works before the game has started. */
public final class Platform {
	public static final String ID = "fabricrust";
	public static final String NAME = "FabricRust";
	public static final Logger LOG = LoggerFactory.getLogger(NAME);

	/** Fabric unpacks JARs inside mod JARs to disk. */
	static final boolean NESTED_JARS_IN_MEMORY = false;

	private Platform() {
	}

	static Path gameDir() {
		return FabricLoader.getInstance().getGameDir();
	}

	static boolean hasMod(String id) {
		return FabricLoader.getInstance().isModLoaded(id);
	}

	static boolean isClient() {
		return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
	}

	static String versions() {
		return NAME + " " + version(ID) + ", Minecraft " + version("minecraft") + ", Fabric Loader " + version("fabricloader");
	}

	private static String version(String id) {
		return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}
}
