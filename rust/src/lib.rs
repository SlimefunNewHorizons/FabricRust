//! JNI entry points for `com.chagui68.rustcore.Native`. Java owns each handle and frees it once.
mod table;
mod zlib;

use jni::EnvUnowned;
use jni::errors::{Result, ThrowRuntimeExAndDefault};
use jni::objects::{JByteArray, JClass};
use jni::sys::{jboolean, jint, jlong};
use std::alloc::{GlobalAlloc, Layout, System};
use std::sync::atomic::{AtomicUsize, Ordering::Relaxed};
use table::Table;

/// The system allocator plus a live byte count, so the memory command reports real numbers.
struct Counting;
static LIVE_BYTES: AtomicUsize = AtomicUsize::new(0);

unsafe impl GlobalAlloc for Counting {
    unsafe fn alloc(&self, layout: Layout) -> *mut u8 {
        LIVE_BYTES.fetch_add(layout.size(), Relaxed);
        unsafe { System.alloc(layout) }
    }
    unsafe fn dealloc(&self, ptr: *mut u8, layout: Layout) {
        LIVE_BYTES.fetch_sub(layout.size(), Relaxed);
        unsafe { System.dealloc(ptr, layout) }
    }
}

#[global_allocator]
static ALLOCATOR: Counting = Counting;

/// `None` becomes a Java null.
fn array<'l>(env: &mut jni::Env<'l>, bytes: Option<Vec<u8>>) -> Result<JByteArray<'l>> {
    match bytes {
        Some(bytes) => env.byte_array_from_slice(&bytes),
        None => Ok(JByteArray::null()),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_liveBytes(_env: EnvUnowned, _class: JClass) -> jlong {
    LIVE_BYTES.load(Relaxed) as jlong
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_deflate<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    src: JByteArray<'l>,
    len: jint,
    level: jint,
) -> JByteArray<'l> {
    env.with_env(|env| -> Result<_> {
        let mut raw = vec![0i8; len as usize];
        src.get_region(env, 0, &mut raw)?;
        // SAFETY: i8 and u8 have the same layout.
        let raw = unsafe { std::slice::from_raw_parts(raw.as_ptr().cast(), raw.len()) };
        array(env, zlib::deflate(raw, level))
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_inflate<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    src: JByteArray<'l>,
) -> JByteArray<'l> {
    env.with_env(|env| -> Result<_> {
        let packed = env.convert_byte_array(&src)?;
        array(env, zlib::inflate(&packed))
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

/// Returns 0 when the data is malformed.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_tableNew<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    entries: JByteArray<'l>,
) -> jlong {
    env.with_env(|env| -> Result<_> {
        let entries = env.convert_byte_array(&entries)?;
        Ok(Table::new(&entries).map_or(0, |table| Box::into_raw(Box::new(table)) as jlong))
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

// SAFETY for the three table functions: `table` is a live handle from `tableNew`, freed once by Java.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_tableGet<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    table: jlong,
    key: JByteArray<'l>,
) -> JByteArray<'l> {
    env.with_env(|env| -> Result<_> {
        let key = env.convert_byte_array(&key)?;
        array(env, unsafe { &*(table as *const Table) }.get(&key))
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_tableDump<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    table: jlong,
) -> JByteArray<'l> {
    env.with_env(|env| -> Result<_> { array(env, Some(unsafe { &*(table as *const Table) }.dump())) })
        .resolve::<ThrowRuntimeExAndDefault>()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_tableFree(_env: EnvUnowned, _class: JClass, table: jlong) {
    drop(unsafe { Box::from_raw(table as *mut Table) });
}

/// Packs `len` bytes at `address`. The caller keeps ownership of that memory.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_pixelsPack(
    _env: EnvUnowned,
    _class: JClass,
    address: jlong,
    len: jint,
) -> jlong {
    // SAFETY: Java passes a live NativeImage buffer and its exact size.
    let raw = unsafe { std::slice::from_raw_parts(address as *const u8, len as usize) };
    Box::into_raw(Box::new(lz4_flex::block::compress(raw).into_boxed_slice())) as jlong
}

/// Unpacks into `address` and frees the handle.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_pixelsUnpack(
    _env: EnvUnowned,
    _class: JClass,
    handle: jlong,
    address: jlong,
    len: jint,
) -> jboolean {
    // SAFETY: `handle` comes from pixelsPack and `address` has the same `len` bytes it was given.
    let packed = unsafe { Box::from_raw(handle as *mut Box<[u8]>) };
    let raw = unsafe { std::slice::from_raw_parts_mut(address as *mut u8, len as usize) };
    matches!(lz4_flex::block::decompress_into(&packed, raw), Ok(n) if n == raw.len()).into()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_chagui68_rustcore_Native_pixelsFree(_env: EnvUnowned, _class: JClass, handle: jlong) {
    drop(unsafe { Box::from_raw(handle as *mut Box<[u8]>) });
}
