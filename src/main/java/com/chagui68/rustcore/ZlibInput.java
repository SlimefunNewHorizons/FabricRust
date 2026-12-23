package com.chagui68.rustcore;

import it.unimi.dsi.fastutil.io.FastByteArrayInputStream;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.InflaterInputStream;

/** Unpacks a whole chunk on the first read, on the thread that parses it. */
public final class ZlibInput extends InputStream {
	private final InputStream file;
	private InputStream data;

	public ZlibInput(InputStream file) {
		this.file = file;
	}

	private InputStream data() throws IOException {
		if (data == null) {
			byte[] packed = file.readAllBytes();
			byte[] unpacked = Native.inflate(packed);
			// Rust only accepts perfect chunks. Java reads a damaged one as far as it goes, like vanilla.
			data = unpacked != null ? new FastByteArrayInputStream(unpacked)
					: new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(packed)));
		}
		return data;
	}

	@Override
	public int read() throws IOException {
		return data().read();
	}

	@Override
	public int read(byte[] target, int offset, int length) throws IOException {
		return data().read(target, offset, length);
	}

	@Override
	public long skip(long count) throws IOException {
		return data().skip(count);
	}

	@Override
	public int available() throws IOException {
		return data().available();
	}

	@Override
	public void close() throws IOException {
		file.close();
	}
}
