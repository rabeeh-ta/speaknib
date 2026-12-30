//! What Engine.swift calls (declared in speaknib.h). Handles are pointers from `Box::into_raw`; Engine.swift frees each
//! once and uses it from one thread at a time. Returned strings are freed with `speaknib_free_text`.

use std::ffi::{CStr, CString, c_char};
use std::ptr::null_mut;
use std::slice;
use std::sync::Arc;

use tinyasr::Models;

use crate::{Dictation, load};

/// Null: the file is missing or damaged.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_load_model(path: *const c_char) -> *mut Arc<Models> {
    let path = unsafe { CStr::from_ptr(path) }.to_string_lossy();
    let model = std::fs::read(&*path).ok().and_then(|b| load(&b).ok());
    model.map_or(null_mut(), |m| Box::into_raw(Box::new(Arc::new(m))))
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_free_model(model: *mut Arc<Models>) {
    drop(unsafe { Box::from_raw(model) });
}

/// Null: the model does not know the language. The dictation keeps the model alive, so the model may be freed first.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_start(model: *const Arc<Models>, lang: *const c_char) -> *mut Dictation {
    let lang = unsafe { CStr::from_ptr(lang) }.to_string_lossy();
    Dictation::new(unsafe { &*model }.clone(), &lang).map_or(null_mut(), |d| Box::into_raw(Box::new(d)))
}

/// Takes 16 kHz audio and returns the text so far.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_push(dictation: *mut Dictation, pcm: *const f32, n: usize) -> *mut c_char {
    let d = unsafe { &mut *dictation };
    d.push(unsafe { slice::from_raw_parts(pcm, n) });
    text(d)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_finish(dictation: *mut Dictation) -> *mut c_char {
    let d = unsafe { &mut *dictation };
    d.finish();
    text(d)
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_free(dictation: *mut Dictation) {
    drop(unsafe { Box::from_raw(dictation) });
}

#[unsafe(no_mangle)]
pub unsafe extern "C" fn speaknib_free_text(text: *mut c_char) {
    drop(unsafe { CString::from_raw(text) });
}

fn text(d: &Dictation) -> *mut c_char {
    CString::new(d.text().replace('\0', "")).unwrap_or_default().into_raw()
}
