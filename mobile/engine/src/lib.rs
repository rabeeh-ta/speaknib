//! Speech recognition for the phone apps: 16 kHz audio in, the text so far out.

use std::sync::Arc;

use tinyasr::{Event, Files, Models, Options, Session, Word};

#[cfg(target_os = "android")]
mod android;
#[cfg(target_os = "ios")]
mod ios;

const VAD: &[u8] = include_bytes!("../../../src-tauri/resources/silero_vad.onnx");

pub fn load(model: &[u8]) -> Result<Models, String> {
    let mut m = Models::load(Files { asr: model, vad: VAD })?;
    // the fast cores: steps wait for their slowest task, so slow cores hurt
    m.set_threads(std::thread::available_parallelism().map_or(1, |n| (n.get() / 2).clamp(1, 4)));
    Ok(m)
}

pub struct Dictation {
    // borrows from `_models`: declared first, so dropped first
    session: Session<'static>,
    _models: Arc<Models>,
    done: String,
    partial: Vec<Word>,
}

impl Dictation {
    pub fn new(models: Arc<Models>, lang: &str) -> Result<Dictation, String> {
        // SAFETY: the Arc keeps the models at this address for as long as the session lives, and nothing changes them
        let m: &'static Models = unsafe { &*Arc::as_ptr(&models) };
        // greedy: the wider search can return nothing for long stretches of quick speech
        // (https://github.com/dkaraush/tinyasr/issues/91); low_cpu: a phone has less to spare than a computer
        let options = Options { beam: 1, low_cpu: true, ..Options::default() };
        Ok(Dictation { session: Session::new(m, lang, options)?, _models: models, done: String::new(), partial: Vec::new() })
    }

    pub fn push(&mut self, pcm: &[f32]) {
        let e = self.session.push(pcm);
        self.take(e);
    }

    pub fn finish(&mut self) {
        let e = self.session.finish();
        self.take(e);
        self.partial.clear();
    }

    /// Everything said so far, with the words that may still change at the end.
    pub fn text(&self) -> String {
        let mut s = self.done.clone();
        self.partial.iter().for_each(|w| add(&mut s, w));
        s
    }

    fn take(&mut self, events: Vec<Event>) {
        for e in events {
            match e {
                Event::Commit(words) => {
                    words.iter().for_each(|w| add(&mut self.done, w));
                    self.partial.clear();
                }
                Event::Partial { open, tail } => self.partial = open.into_iter().chain(tail).collect(),
                // Replace needs the paragraph model, which is not loaded
                Event::Replace(_) | Event::Eou { .. } => {}
            }
        }
    }
}

fn add(s: &mut String, w: &Word) {
    if !w.join && !s.is_empty() && !s.ends_with('\n') {
        s.push(' ');
    }
    s.push_str(&w.text);
}
