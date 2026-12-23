package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NestedJarsTest {
	@Test
	void copiesShareOneArrayAndStayReadable(@TempDir Path dir) throws Throwable {
		byte[] data = new byte[100_000];
		new Random(1).nextBytes(data);
		byte[] nested = zip(data);
		byte[] other = zip(new byte[] {1});
		Path mod = Files.write(dir.resolve("mod.jar"), zip(nested, nested, other));
		try (FileSystem outer = FileSystems.newFileSystem(mod);
				FileSystem first = FileSystems.newFileSystem(outer.getPath("0"));
				FileSystem again = FileSystems.newFileSystem(outer.getPath("0"));
				FileSystem equal = FileSystems.newFileSystem(outer.getPath("1"));
				FileSystem different = FileSystems.newFileSystem(outer.getPath("2"))) {
			assertEquals(2L * nested.length, NestedJars.shareCopies());
			assertEquals(0, NestedJars.shareCopies());
			for (FileSystem each : List.of(first, again, equal)) {
				assertArrayEquals(data, Files.readAllBytes(each.getPath("0")));
			}
			assertArrayEquals(new byte[] {1}, Files.readAllBytes(different.getPath("0")));
		}
	}

	/** A zip file with entries named 0, 1, 2... */
	private static byte[] zip(byte[]... entries) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			for (int i = 0; i < entries.length; i++) {
				zip.putNextEntry(new ZipEntry(String.valueOf(i)));
				zip.write(entries[i]);
			}
		}
		return bytes.toByteArray();
	}
}
