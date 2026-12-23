package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OpenJarsTest {
	@Test
	void copiesShareOneArrayAndOneIndexAndStayReadable(@TempDir Path dir) throws Throwable {
		byte[] data = new byte[100_000];
		new Random(1).nextBytes(data);
		byte[] nested = zip(data);
		byte[] other = zip(new byte[] {1});
		Path mod = Files.write(dir.resolve("mod.jar"), zip(nested, nested, other));
		try (FileSystem outer = FileSystems.newFileSystem(mod);
				FileSystem outerAgain = FileSystems.newFileSystem(mod);
				FileSystem first = FileSystems.newFileSystem(outer.getPath("0"));
				FileSystem again = FileSystems.newFileSystem(outer.getPath("0"));
				FileSystem equal = FileSystems.newFileSystem(outer.getPath("1"));
				FileSystem different = FileSystems.newFileSystem(outer.getPath("2"))) {
			assertTrue(OpenJars.shareCopies() > 2L * nested.length);
			assertEquals(0, OpenJars.shareCopies());
			assertSame(index(outer), index(outerAgain));
			assertSame(index(first), index(again));
			assertSame(index(first), index(equal));
			assertNotSame(index(first), index(different));
			Object shared = index(outer);
			try (FileSystem late = FileSystems.newFileSystem(mod)) {
				OpenJars.shareCopies();
				assertSame(shared, index(late));
				assertSame(shared, index(outer));
			}
			again.close();
			assertArrayEquals(nested, Files.readAllBytes(outerAgain.getPath("1")));
			for (FileSystem each : List.of(first, equal)) {
				assertArrayEquals(data, Files.readAllBytes(each.getPath("0")));
			}
			assertArrayEquals(new byte[] {1}, Files.readAllBytes(different.getPath("0")));
		}
	}

	@Test
	void aZipThatSomebodyEditsKeepsItsOwnIndex(@TempDir Path dir) throws Throwable {
		byte[] content = zip(new byte[] {1});
		Path file = Files.write(dir.resolve("file.zip"), content);
		Path copy = Files.write(dir.resolve("copy.zip"), content);
		Map<String, String> create = Map.of("create", "true");
		try (FileSystem again = FileSystems.newFileSystem(file);
				FileSystem edited = FileSystems.newFileSystem(copy);
				FileSystem empty = FileSystems.newFileSystem(dir.resolve("empty.zip"), create);
				FileSystem alsoEmpty = FileSystems.newFileSystem(dir.resolve("also empty.zip"), create)) {
			OpenJars.shareCopies();
			Files.write(edited.getPath("new"), new byte[] {2});
			Files.write(empty.getPath("new"), new byte[] {2});
			try (FileSystem editedAgain = FileSystems.newFileSystem(copy)) {
				OpenJars.shareCopies();
				for (FileSystem other : List.of(again, alsoEmpty, editedAgain)) {
					assertFalse(Files.exists(other.getPath("new")));
				}
			}
			assertArrayEquals(new byte[] {2}, Files.readAllBytes(edited.getPath("new")));
		}
	}

	private static Object index(FileSystem zip) throws Throwable {
		return OpenJars.unlimitedLookup().findGetter(zip.getClass(), "inodes", LinkedHashMap.class).invoke(zip);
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
