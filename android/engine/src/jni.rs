//! What `dev.zameel.speaknib.Engine` calls. An error or a panic here becomes a Java exception.

use jni::errors::{Error, ThrowRuntimeExAndDefault};
use jni::objects::{JClass, JFloatArray, JObject, JObjectArray, JString};
use jni::{Env, EnvUnowned, JValue, jni_mangle, jni_sig, jni_str};

use crate::names::Names;
use crate::{Heard, Io, Language, dictate, load, unload};

struct Failed(String);

impl From<String> for Failed {
    fn from(s: String) -> Failed {
        Failed(s)
    }
}

impl From<Error> for Failed {
    fn from(e: Error) -> Failed {
        Failed(e.to_string())
    }
}

/// Samples taken from Java at a time.
const CHUNK: usize = 1600;

struct Java<'a, 'l> {
    env: &'a mut Env<'l>,
    io: &'a JObject<'l>,
    chunk: JFloatArray<'l>,
    buf: Vec<f32>,
}

impl Io for Java<'_, '_> {
    type Error = Failed;

    fn read(&mut self, into: &mut Vec<f32>) -> Result<Heard, Failed> {
        let n = self.env.call_method(self.io, jni_str!("read"), jni_sig!("([F)I"), &[JValue::Object(&self.chunk)])?.i()?;
        Ok(match n {
            -1 => Heard::End,
            n if n < 0 => Heard::Cancel,
            n => {
                let part = &mut self.buf[..(n as usize).min(CHUNK)];
                self.chunk.get_region(self.env, 0, part)?;
                into.extend_from_slice(part);
                Heard::Audio
            }
        })
    }

    fn text(&mut self, done: &str, open: &str) -> Result<(), Failed> {
        let io = self.io;
        self.env.with_local_frame(8, |env| -> Result<(), Error> {
            let (done, open) = (env.new_string(done)?, env.new_string(open)?);
            env.call_method(io, jni_str!("text"), jni_sig!("(Ljava/lang/String;Ljava/lang/String;)V"), &[JValue::Object(&done), JValue::Object(&open)])?;
            Ok(())
        })?;
        Ok(())
    }
}

fn strings(env: &mut Env, a: &JObjectArray<JString>) -> Result<Vec<String>, Error> {
    let n = a.len(env)?;
    let mut out = Vec::with_capacity(n);
    for i in 0..n {
        // contacts can be thousands: each reference goes at once
        out.push(env.with_local_frame(4, |env| -> Result<String, Error> {
            let s: JString = a.get_element(env, i)?;
            s.try_to_string(env)
        })?);
    }
    Ok(out)
}

fn thrown(env: &mut Env, e: Failed) -> Error {
    // a Java exception that is already on its way says more than ours
    if !env.exception_check() {
        let _ = env.throw_new(jni_str!("java/io/IOException"), jni::strings::JNIString::from(e.0));
    }
    Error::JavaException
}

#[jni_mangle("dev.zameel.speaknib.Engine")]
pub fn dictate_native<'l>(
    mut env: EnvUnowned<'l>,
    _class: JClass<'l>,
    models: JObjectArray<'l, JString<'l>>,
    langs: JObjectArray<'l, JString<'l>>,
    names: JObjectArray<'l, JString<'l>>,
    io: JObject<'l>,
) -> JString<'l> {
    env.with_env(|env| -> Result<JString<'l>, Error> {
        let among: Vec<Language> = strings(env, &models)?.into_iter().zip(strings(env, &langs)?).map(|(model, lang)| Language { model, lang }).collect();
        let names = Names::new(strings(env, &names)?);
        let chunk = JFloatArray::new(env, CHUNK)?;
        let said = dictate(&mut Java { env, io: &io, chunk, buf: vec![0.0; CHUNK] }, &among, &names);
        match said {
            Ok(Some(s)) => env.new_string(s),
            Ok(None) => Ok(JString::null()),
            Err(e) => Err(thrown(env, e)),
        }
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

/// Loads a model ahead of its first use.
#[jni_mangle("dev.zameel.speaknib.Engine")]
pub fn load_native<'l>(mut env: EnvUnowned<'l>, _class: JClass<'l>, model: JString<'l>) {
    env.with_env(|env| -> Result<(), Error> {
        let path = model.try_to_string(env)?;
        load(&path).map(drop).map_err(|e| thrown(env, Failed(e)))
    })
    .resolve::<ThrowRuntimeExAndDefault>()
}

#[jni_mangle("dev.zameel.speaknib.Engine")]
pub fn unload_native<'l>(_env: EnvUnowned<'l>, _class: JClass<'l>) {
    unload();
}
