//! Read-only string table for translations: sorted, LZ4-packed in small blocks, found by hash.

/// Entries per block. Bigger packs tighter, smaller unpacks faster on a lookup.
const BLOCK: usize = 64;
/// A slot holds a hash tag (high bits) and entry number + 1 (low bits). Zero is empty.
const ENTRY_BITS: u32 = 22;
const ENTRY_MASK: u32 = (1 << ENTRY_BITS) - 1;

pub struct Table {
    blocks: Vec<Box<[u8]>>,
    slots: Box<[u32]>,
}

/// Splits one `u32 length + bytes` field off the front.
fn take<'a>(data: &mut &'a [u8]) -> Option<&'a [u8]> {
    let (len, rest) = data.split_first_chunk::<4>()?;
    let (value, rest) = rest.split_at_checked(u32::from_be_bytes(*len) as usize)?;
    *data = rest;
    Some(value)
}

fn put(out: &mut Vec<u8>, value: &[u8]) {
    out.extend_from_slice(&(value.len() as u32).to_be_bytes());
    out.extend_from_slice(value);
}

/// FNV-1a, finished with a mix so both the slot and the tag use well-spread bits.
fn hash(key: &[u8]) -> u64 {
    let h = key.iter().fold(0xcbf2_9ce4_8422_2325, |h, b| (h ^ *b as u64).wrapping_mul(0x100_0000_01b3));
    (h ^ (h >> 32)).wrapping_mul(0x9e37_79b9_7f4a_7c15)
}

fn tag(hash: u64) -> u32 {
    (hash >> 32) as u32 & !ENTRY_MASK
}

impl Table {
    /// `data` is key, value, key, value... each with its length in front. Keys must be unique.
    pub fn new(mut data: &[u8]) -> Option<Table> {
        let mut entries = Vec::new();
        while !data.is_empty() {
            entries.push((take(&mut data)?, take(&mut data)?));
        }
        if entries.len() >= ENTRY_MASK as usize {
            return None;
        }
        entries.sort_unstable_by_key(|e| e.0);

        // At most half full, so there is always an empty slot to stop a search.
        let mut slots = vec![0u32; (entries.len() * 2 + 1).next_power_of_two()].into_boxed_slice();
        let mask = slots.len() - 1;
        for (n, (key, _)) in entries.iter().enumerate() {
            let h = hash(key);
            let mut slot = h as usize & mask;
            while slots[slot] != 0 {
                slot = (slot + 1) & mask;
            }
            slots[slot] = tag(h) | (n as u32 + 1);
        }
        let blocks = entries
            .chunks(BLOCK)
            .map(|chunk| {
                let mut raw = Vec::new();
                for (key, value) in chunk {
                    put(&mut raw, key);
                    put(&mut raw, value);
                }
                lz4_flex::block::compress_prepend_size(&raw).into_boxed_slice()
            })
            .collect();
        Some(Table { blocks, slots })
    }

    pub fn get(&self, key: &[u8]) -> Option<Vec<u8>> {
        let h = hash(key);
        let mask = self.slots.len() - 1;
        let mut slot = h as usize & mask;
        while self.slots[slot] != 0 {
            if self.slots[slot] & !ENTRY_MASK == tag(h) {
                let entry = (self.slots[slot] & ENTRY_MASK) as usize - 1;
                let raw = self.block(entry / BLOCK);
                let mut rest = &raw[..];
                for _ in 0..entry % BLOCK {
                    take(&mut rest)?;
                    take(&mut rest)?;
                }
                if take(&mut rest)? == key {
                    return take(&mut rest).map(<[u8]>::to_vec);
                }
            }
            slot = (slot + 1) & mask;
        }
        None
    }

    /// Every entry in the format `new` takes.
    pub fn dump(&self) -> Vec<u8> {
        (0..self.blocks.len()).flat_map(|b| self.block(b)).collect()
    }

    fn block(&self, index: usize) -> Vec<u8> {
        lz4_flex::block::decompress_size_prepended(&self.blocks[index]).expect("we packed this block ourselves")
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;

    fn encode(entries: &HashMap<String, String>) -> Vec<u8> {
        let mut out = Vec::new();
        for (k, v) in entries {
            put(&mut out, k.as_bytes());
            put(&mut out, v.as_bytes());
        }
        out
    }

    #[test]
    fn finds_every_key_and_nothing_else() {
        let entries: HashMap<_, _> =
            (0..20_000).map(|i| (format!("block.mod{}.thing_{i}", i % 50), format!("Cosa ñ {i} \u{1F9CA}"))).collect();
        let table = Table::new(&encode(&entries)).unwrap();
        for (k, v) in &entries {
            assert_eq!(table.get(k.as_bytes()).as_deref(), Some(v.as_bytes()), "{k}");
        }
        for i in 0..20_000 {
            assert_eq!(table.get(format!("item.missing_{i}").as_bytes()), None);
        }
        assert_eq!(Table::new(&table.dump()).unwrap().dump(), table.dump());
        assert_eq!(table.dump().len(), encode(&entries).len());
    }

    #[test]
    fn handles_empty_tables_empty_strings_and_bad_input() {
        assert_eq!(Table::new(&[]).unwrap().get(b"x"), None);
        let mut one = Vec::new();
        put(&mut one, b"");
        put(&mut one, b"");
        assert_eq!(Table::new(&one).unwrap().get(b"").as_deref(), Some(&b""[..]));
        assert!(Table::new(&one[..5]).is_none());
        assert!(Table::new(&[255; 8]).is_none());
    }
}
