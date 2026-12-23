package com.chagui68.rustcore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import org.junit.jupiter.api.Test;

class ZlibStreamsTest {
	private static final byte[] DATA = sample();

	private static byte[] sample() {
		byte[] data = new byte[100_000];
		Random random = new Random(1);
		for (int i = 0; i < data.length; i++) {
			data[i] = (byte) (i % 7 == 0 ? random.nextInt(256) : i >> 6);
		}
		return data;
	}

	private static byte[] javaZlib(byte[] data) throws IOException {
		ByteArrayOutputStream packed = new ByteArrayOutputStream();
		try (OutputStream out = new DeflaterOutputStream(packed)) {
			out.write(data);
		}
		return packed.toByteArray();
	}

	@Test
	void vanillaReadsWhatRustWrites() throws IOException {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		try (OutputStream out = new ZlibOutput(file)) {
			out.write(DATA, 0, 100);
			out.write(DATA[100]);
			out.write(DATA, 101, DATA.length - 101);
		}
		assertTrue(file.size() < DATA.length / 2, "not compressed: " + file.size());
		assertArrayEquals(DATA, new InflaterInputStream(new ByteArrayInputStream(file.toByteArray())).readAllBytes());
	}

	@Test
	void rustReadsWhatVanillaWrites() throws IOException {
		DataInputStream in = new DataInputStream(new ZlibInput(new ByteArrayInputStream(javaZlib(DATA))));
		assertEquals(DATA[0], in.readByte());
		byte[] rest = new byte[DATA.length - 1];
		in.readFully(rest);
		assertArrayEquals(Arrays.copyOfRange(DATA, 1, DATA.length), rest);
		assertEquals(-1, in.read());
	}

	@Test
	void leavesTheFileAloneUntilTheFirstRead() throws IOException {
		ByteArrayInputStream file = new ByteArrayInputStream(javaZlib(DATA));
		int size = file.available();
		ZlibInput in = new ZlibInput(file);
		assertEquals(size, file.available());
		assertEquals(DATA[0] & 255, in.read());
		assertNotEquals(size, file.available());
	}

	/** Vanilla can still read part of a damaged chunk, so this must get exactly as far. */
	@Test
	void damagedChunksReadAsFarAsInVanilla() throws IOException {
		byte[] packed = javaZlib(DATA);
		byte[] badChecksum = packed.clone();
		badChecksum[packed.length - 1] ^= 1;
		for (byte[] damaged : List.of(badChecksum, Arrays.copyOf(packed, packed.length / 2))) {
			int vanilla = readable(new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(damaged))));
			assertTrue(vanilla > 0);
			assertEquals(vanilla, readable(new ZlibInput(new ByteArrayInputStream(damaged))));
		}
	}

	private static int readable(InputStream in) {
		int count = 0;
		try {
			while (in.read() >= 0) {
				count++;
			}
		} catch (IOException e) {
			// The damage starts here.
		}
		return count;
	}

	/** Closing the file saves what it has so far, which would replace a good chunk with a broken one. */
	@Test
	void doesNotSaveAChunkThatFailed() {
		boolean[] saved = {false};
		OutputStream out = new ZlibOutput(new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				throw new IOException("no space");
			}

			@Override
			public void close() {
				saved[0] = true;
			}
		});
		assertThrows(IOException.class, out::close);
		assertFalse(saved[0]);
	}

	@Test
	void writesOnlyOnceWhenClosedTwice() throws IOException {
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		OutputStream out = new ZlibOutput(file);
		out.write(DATA);
		out.close();
		int size = file.size();
		out.close();
		assertTrue(size > 0);
		assertEquals(size, file.size());
	}
}
