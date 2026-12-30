//! Dictation for the Android app: audio in, text out, on the calling thread. Nothing here touches the network or the disk
//! other than to read a model.

mod jni;
pub mod names;

use std::sync::{Arc, LazyLock, Mutex};

use names::Names;
use tinyasr::{Event, Files, Models, Options, SAMPLE_RATE, Session, Word, lid};

const VAD: &[u8] = include_bytes!("../../../src-tauri/resources/silero_vad.onnx");
const LID: &[u8] = include_bytes!("../../../src-tauri/resources/tinylid.bin");

/// Speech needed to tell languages apart, in seconds (as on the desktop: src-tauri/src/language.rs).
const ENOUGH: f32 = 2.0;

/// How much to lean towards the names. The engine's own 1.3 changes nothing, and 7 turns other words into names.
const LEAN: f32 = 3.0;

pub enum Heard {
    /// Samples were added.
    Audio,
    /// No more will come: write what was said.
    End,
    /// Throw it away.
    Cancel,
}

/// The app's side of a dictation.
pub trait Io {
    type Error: From<String>;
    /// Waits for audio (16 kHz mono) and appends it.
    fn read(&mut self, into: &mut Vec<f32>) -> Result<Heard, Self::Error>;
    /// Everything said so far: `done` never changes again, `open` may.
    fn text(&mut self, done: &str, open: &str) -> Result<(), Self::Error>;
}

pub struct Language {
    /// Path of the unzipped model.
    pub model: String,
    pub lang: String,
}

/// The last model used stays loaded, so the next dictation starts at once.
static LOADED: Mutex<Option<(String, Arc<Models>)>> = Mutex::new(None);

static DETECTOR: LazyLock<Result<lid::Model, &'static str>> = LazyLock::new(|| {
    let mut m = lid::Model::from_bytes(LID)?;
    m.set_vad(VAD)?;
    Ok(m)
});

pub fn load(path: &str) -> Result<Arc<Models>, String> {
    let mut slot = LOADED.lock().unwrap_or_else(|e| e.into_inner());
    if let Some((p, m)) = &*slot
        && p == path
    {
        return Ok(m.clone());
    }
    // the old one goes first: two do not need to be in memory together
    *slot = None;
    let asr = std::fs::read(path).map_err(|e| format!("model: {e}"))?;
    let mut m = Models::load(Files { asr: &asr, vad: VAD })?;
    m.set_threads(std::thread::available_parallelism().map_or(1, |n| (n.get() / 2).clamp(1, 4)));
    let m = Arc::new(m);
    *slot = Some((path.into(), m.clone()));
    Ok(m)
}

pub fn unload() {
    *LOADED.lock().unwrap_or_else(|e| e.into_inner()) = None;
}

/// None: more audio is needed.
fn detect(audio: &[f32], last: bool, among: &[Language]) -> Option<usize> {
    if among.len() < 2 {
        return Some(0);
    }
    let Ok(d) = &*DETECTOR else { return Some(0) };
    if !last && (d.speech(audio).map_or(0, |s| s.len()) as f32) < ENOUGH * SAMPLE_RATE as f32 {
        return None;
    }
    let codes: Vec<&str> = among.iter().map(|l| l.lang.as_str()).collect();
    let heard = d.detect(audio, &codes).map(|(lang, _)| lang);
    Some(heard.and_then(|h| codes.iter().position(|c| *c == h)).unwrap_or(0))
}

/// Returns what was said, or None if cancelled. `among`: the language to listen for, or several to detect one of.
pub fn dictate<I: Io>(io: &mut I, among: &[Language], names: &Names) -> Result<Option<String>, I::Error> {
    if among.is_empty() {
        return Err("No language".to_string().into());
    }
    let mut waiting = Vec::new();
    let mut last = false;
    let mut asked = 0;
    let picked = loop {
        if last || waiting.len() >= asked + SAMPLE_RATE as usize / 2 || among.len() < 2 {
            asked = waiting.len();
            if let Some(i) = detect(&waiting, last, among) {
                break &among[i];
            }
        }
        match io.read(&mut waiting)? {
            Heard::Audio => {}
            Heard::End => last = true,
            Heard::Cancel => return Ok(None),
        }
    };
    let models = load(&picked.model)?;
    let mut session = Session::new(&models, &picked.lang, Options::default())?;
    let mut said = Said::default();
    let mut hints: Vec<&str> = Vec::new();
    loop {
        for e in session.push(&std::mem::take(&mut waiting)) {
            said.take(e, io)?;
        }
        // the open words are decoded again as more is heard, and once more at the end: by then the names that sound
        // like them are known to the model
        let near = names.near(&said.open);
        if near != hints {
            session.set_context_phrases(&near, LEAN);
            hints = near;
        }
        if last {
            break;
        }
        match io.read(&mut waiting)? {
            Heard::Audio => {}
            Heard::End => last = true,
            Heard::Cancel => return Ok(None),
        }
    }
    for e in session.finish() {
        said.take(e, io)?;
    }
    Ok(Some(said.done))
}

#[derive(Default)]
struct Said {
    done: String,
    open: String,
}

impl Said {
    fn take<I: Io>(&mut self, e: Event, io: &mut I) -> Result<(), I::Error> {
        match e {
            Event::Commit(w) => {
                append(&mut self.done, &text(&w));
                self.open.clear();
            }
            Event::Partial { open, tail } => self.open = text(&open.into_iter().chain(tail).collect::<Vec<_>>()),
            Event::Replace(_) | Event::Eou { .. } => return Ok(()),
        }
        io.text(&self.done, &self.open)
    }
}

fn text(words: &[Word]) -> String {
    let mut s = String::new();
    for w in words {
        if !w.join && !s.is_empty() {
            s.push(' ');
        }
        s.push_str(&w.text);
    }
    s
}

/// Chinese and Japanese take no space between sentences.
fn append(all: &mut String, more: &str) {
    if !all.is_empty() && !more.is_empty() && !all.ends_with(['。', '！', '？', '…', '，', '、']) {
        all.push(' ');
    }
    all.push_str(more);
}
