//! What Engine.kt calls. Handles are pointers from `Box::into_raw`; Engine.kt frees each once and uses it from one thread at a time.

use std::sync::Arc;

use jni::JNIEnv;
use jni::objects::{JClass, JFloatArray, JString};
use jni::sys::{jint, jlong, jstring};
use tinyasr::Models;

use crate::{Dictation, load};

fn or_throw<T>(env: &mut JNIEnv, r: Result<T, String>, other: T) -> T {
    r.unwrap_or_else(|e| {
        // fails only when another exception is already on its way
        let _ = env.throw_new("java/lang/IllegalStateException", e);
        other
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_loadModel(mut env: JNIEnv, _: JClass, path: JString) -> jlong {
    let r = env.get_string(&path).map(String::from).map_err(|e| e.to_string());
    let r = r.and_then(|p| std::fs::read(p).map_err(|e| e.to_string())).and_then(|b| load(&b));
    or_throw(&mut env, r.map(|m| Box::into_raw(Box::new(Arc::new(m))) as jlong), 0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_freeModel(_: JNIEnv, _: JClass, model: jlong) {
    drop(unsafe { Box::from_raw(model as *mut Arc<Models>) });
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_start(mut env: JNIEnv, _: JClass, model: jlong, lang: JString) -> jlong {
    let models = unsafe { &*(model as *const Arc<Models>) }.clone();
    let r = env.get_string(&lang).map(String::from).map_err(|e| e.to_string());
    let r = r.and_then(|l| Dictation::new(models, &l));
    or_throw(&mut env, r.map(|d| Box::into_raw(Box::new(d)) as jlong), 0)
}

/// Takes the first `n` samples and returns the text so far.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_push(mut env: JNIEnv, _: JClass, dictation: jlong, pcm: JFloatArray, n: jint) -> jstring {
    let d = unsafe { &mut *(dictation as *mut Dictation) };
    let mut buf = vec![0f32; n.max(0) as usize];
    let r = env.get_float_array_region(&pcm, 0, &mut buf).map_err(|e| e.to_string());
    if r.is_ok() {
        d.push(&buf);
    }
    text(&mut env, r, d)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_finish(mut env: JNIEnv, _: JClass, dictation: jlong) -> jstring {
    let d = unsafe { &mut *(dictation as *mut Dictation) };
    d.finish();
    text(&mut env, Ok(()), d)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_zameel_speaknib_voice_Engine_free(_: JNIEnv, _: JClass, dictation: jlong) {
    drop(unsafe { Box::from_raw(dictation as *mut Dictation) });
}

fn text(env: &mut JNIEnv, r: Result<(), String>, d: &Dictation) -> jstring {
    let r = r.and_then(|()| env.new_string(d.text()).map(|s| s.into_raw()).map_err(|e| e.to_string()));
    or_throw(env, r, std::ptr::null_mut())
}
