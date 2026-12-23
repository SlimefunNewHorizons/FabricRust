package com.chagui68.rustcore;

import it.unimi.dsi.fastutil.io.FastByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.DeflaterOutputStream;

/** Collects a chunk and compresses it in one go when it is closed. */
public final class ZlibOutput extends OutputStream {
	private static final int VANILLA_LEVEL = 6;

	private final FastByteArrayOutputStream chunk = new FastByteArrayOutputStream(8192);
	private final OutputStream file;
	private boolean closed;

	public ZlibOutput(OutputStream file) {
		this.file = file;
	}

	@Override
	public void write(int b) {
		chunk.write(b);
	}

	@Override
	public void write(byte[] source, int offset, int length) throws IOException {
		chunk.write(source, offset, length);
	}

	@Override
	public void close() throws IOException {
		if (closed) {
			return;
		}
		closed = true;
		byte[] packed = Native.deflate(chunk.array, chunk.length, VANILLA_LEVEL);
		if (packed != null) {
			file.write(packed);
		} else {
			DeflaterOutputStream java = new DeflaterOutputStream(file);
			java.write(chunk.array, 0, chunk.length);
			java.finish();
		}
		// Not in a finally block: closing saves the chunk, and after an error the old one on the disk is better.
		file.close();
	}
}
