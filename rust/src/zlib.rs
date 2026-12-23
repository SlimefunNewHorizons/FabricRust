//! One-shot zlib for region files. The output is a normal zlib stream, so vanilla reads it too.
use zlib_rs::{DeflateConfig, Inflate, InflateFlush, ReturnCode, Status};

/// Bigger chunks go back to Java, which streams them instead of buffering everything.
const MAX_INFLATED: usize = 64 << 20;

pub fn deflate(src: &[u8], level: i32) -> Option<Vec<u8>> {
    let mut out = vec![0; zlib_rs::compress_bound(src.len())];
    let (written, code) = zlib_rs::compress_slice(&mut out, src, DeflateConfig::new(level));
    let len = written.len();
    out.truncate(len);
    (code == ReturnCode::Ok).then_some(out)
}

/// `None` means damaged, truncated or huge input: the caller falls back to the JDK.
pub fn inflate(src: &[u8]) -> Option<Vec<u8>> {
    let mut stream = Inflate::new(true, 15);
    let mut out = vec![0; (src.len() * 8).clamp(4096, MAX_INFLATED)];
    loop {
        let (read, written) = (stream.total_in() as usize, stream.total_out() as usize);
        if written == out.len() {
            if written >= MAX_INFLATED {
                return None;
            }
            out.resize((written * 2).min(MAX_INFLATED), 0);
        }
        let status = stream.decompress(&src[read..], &mut out[written..], InflateFlush::NoFlush).ok()?;
        if matches!(status, Status::StreamEnd) {
            out.truncate(stream.total_out() as usize);
            return Some(out);
        }
        if stream.total_in() as usize == read && stream.total_out() as usize == written {
            return None;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample(len: usize) -> Vec<u8> {
        (0..len).map(|i| ((i * i) >> 7) as u8 ^ (i % 13) as u8).collect()
    }

    #[test]
    fn round_trips_every_size_class() {
        for len in [0, 1, 4095, 4096, 100_000, 3_000_000] {
            let raw = sample(len);
            assert_eq!(inflate(&deflate(&raw, 6).unwrap()).as_deref(), Some(&raw[..]), "len {len}");
        }
    }

    #[test]
    fn rejects_damaged_and_truncated_input() {
        let good = deflate(&sample(50_000), 6).unwrap();
        assert_eq!(inflate(&good[..good.len() / 2]), None);
        assert_eq!(inflate(&[]), None);
        assert_eq!(inflate(b"not zlib at all"), None);
        let mut flipped = good.clone();
        *flipped.last_mut().unwrap() ^= 1;
        assert_eq!(inflate(&flipped), None, "checksum must be verified");
    }

    #[test]
    fn refuses_to_expand_past_the_limit() {
        let bomb = deflate(&vec![0; MAX_INFLATED + 1], 9).unwrap();
        assert_eq!(inflate(&bomb), None);
    }
}
