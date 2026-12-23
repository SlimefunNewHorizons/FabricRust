package com.chagui68.rustcore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;

/** The bundled Rust library. Features that need it stay off, and vanilla code runs, when it is not {@link #ACTIVE}. */
public final class Native {
	public static final boolean ACTIVE = load();

	private Native() {
	}

	/** Bytes the library holds right now. */
	public static native long liveBytes();

	/** Zlib-compresses the first {@code len} bytes. */
	public static native byte[] deflate(byte[] src, int len, int level);

	/** Null when the input is damaged or expands past 64 MB. */
	public static native byte[] inflate(byte[] src);

	/** Entries are key, value, key, value... each after its length as a big-endian int. Returns 0 on bad input. */
	static native long tableNew(byte[] entries);

	static native byte[] tableGet(long table, byte[] key);

	static native byte[] tableDump(long table);

	static native void tableFree(long table);

	/** Copies and compresses {@code len} bytes of native memory. */
	public static native long pixelsPack(long address, int len);

	/** Restores the bytes into {@code address} and frees the handle. */
	public static native boolean pixelsUnpack(long handle, long address, int len);

	public static native void pixelsFree(long handle);

	private static String resource() {
		String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
		boolean arm = System.getProperty("os.arch").equals("aarch64");
		boolean x64 = System.getProperty("os.arch").matches("amd64|x86_64");
		if (os.startsWith("mac") && (arm || x64)) {
			return "natives/macos-" + (arm ? "arm64" : "x64") + "/librustcore.dylib";
		}
		return !x64 ? null
				: os.startsWith("windows") ? "natives/windows-x64/rustcore.dll"
				: os.startsWith("linux") ? "natives/linux-x64/librustcore.so" : null;
	}

	private static boolean load() {
		if (!Feature.Settings.isOn(Feature.Settings.NATIVE)) {
			return false;
		}
		String resource = resource();
		try (InputStream in = resource == null ? null : Native.class.getResourceAsStream("/" + resource)) {
			if (in == null) {
				Platform.LOG.info("No Rust library for {} {}, using vanilla code instead",
						System.getProperty("os.name"), System.getProperty("os.arch"));
				return false;
			}
			System.load(extract(in.readAllBytes(), resource.substring(resource.lastIndexOf('/') + 1)).toString());
			return true;
		} catch (IOException | GeneralSecurityException | LinkageError e) {
			Platform.LOG.warn("Cannot load the Rust library, using vanilla code instead", e);
			return false;
		}
	}

	/** The folder is named after the SHA-256 of the bundled file, and a copy that does not match is replaced. */
	private static Path extract(byte[] bundled, String name) throws IOException, GeneralSecurityException {
		String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bundled));
		Path file = Platform.gameDir().resolve("." + Platform.ID).resolve(hash.substring(0, 16)).resolve(name).toAbsolutePath();
		if (Files.exists(file) && Arrays.equals(Files.readAllBytes(file), bundled)) {
			return file;
		}
		Files.createDirectories(file.getParent());
		Path part = Files.createTempFile(file.getParent(), name, ".part");
		Files.write(part, bundled);
		try {
			Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (FileAlreadyExistsException e) {
			Files.delete(part);
			throw e;
		}
		return file;
	}
}
