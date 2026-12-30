//! Live recognition: one capture through one session, on the calling thread.

use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{Receiver, RecvTimeoutError};
use std::time::{Duration, Instant};

use serde::{Deserialize, Serialize};
use tinyasr::{Event, Models, Options, Session};

use crate::audio::{Resampler, Source, capture};

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Word {
    pub text: String,
    pub start: f32,
    pub end: f32,
    /// Written without a space before it.
    pub join: bool,
}

impl From<tinyasr::Word> for Word {
    fn from(w: tinyasr::Word) -> Word {
        Word { text: w.text, start: w.start, end: w.end, join: w.join }
    }
}

pub fn text(words: &[Word]) -> String {
    let mut s = String::new();
    for w in words {
        if !w.join && !s.is_empty() && !s.ends_with('\n') {
            s.push(' ');
        }
        s.push_str(&w.text);
    }
    s
}

pub enum Update {
    /// Final words, after all earlier ones.
    Commit(Vec<Word>),
    /// The words not final yet; replaces the previous partial.
    Partial(Vec<Word>),
    /// Loudness, 0..1.
    Level(f32),
}

/// Audio kept after the stop request: people let go of the key on their last syllable.
const TAIL: Duration = Duration::from_millis(250);

/// Captures `source` until `stop`. The device opens before the model loads, so the first words are not lost.
pub fn run(source: Source, model: impl FnOnce() -> Result<Arc<Models>, String>, lang: &str, stop: &AtomicBool, on: impl FnMut(Update)) -> Result<(), String> {
    let cap = capture(source)?;
    let models = model()?;
    let peak = feed(&cap.rx, cap.rate, &models, lang, stop, on)?;
    // a mic always has some noise; exact zeros mean the system withheld it
    if peak == 0.0 && source == Source::Mic {
        return Err("The microphone gave only silence. Allow Talkpen in Privacy & Security > Microphone.".into());
    }
    Ok(())
}

/// Recognizes chunks from `rx` until `stop` or the sender goes. Returns the loudest sample.
pub fn feed(rx: &Receiver<Vec<f32>>, rate: u32, models: &Models, lang: &str, stop: &AtomicBool, mut on: impl FnMut(Update)) -> Result<f32, String> {
    let mut session = Session::new(models, lang, Options::default())?;
    let mut resampler = Resampler::new(rate);
    let (mut peak, mut deadline) = (0f32, None);
    loop {
        if deadline.is_none() && stop.load(Ordering::Relaxed) {
            deadline = Some(Instant::now() + TAIL);
        }
        let mut chunk = match rx.recv_timeout(Duration::from_millis(50)) {
            Ok(c) => c,
            Err(RecvTimeoutError::Timeout) => Vec::new(),
            Err(RecvTimeoutError::Disconnected) => break,
        };
        // when recognition is behind, take everything that has piled up
        while let Ok(c) = rx.try_recv() {
            chunk.extend(c);
        }
        if !chunk.is_empty() {
            let loud = chunk.iter().fold(0f32, |a, b| a.max(b.abs()));
            peak = peak.max(loud);
            on(Update::Level(loud.min(1.0)));
            session.push(&resampler.push(&chunk)).into_iter().for_each(|e| send(e, &mut on));
        }
        if deadline.is_some_and(|d| Instant::now() >= d) {
            break;
        }
    }
    session.push(&resampler.finish()).into_iter().for_each(|e| send(e, &mut on));
    session.finish().into_iter().for_each(|e| send(e, &mut on));
    Ok(peak)
}

fn send(e: Event, on: &mut impl FnMut(Update)) {
    match e {
        Event::Commit(w) => on(Update::Commit(w.into_iter().map(Word::from).collect())),
        Event::Partial { open, tail } => on(Update::Partial(open.into_iter().chain(tail).map(Word::from).collect())),
        // Replace needs the paragraph model, which live models are loaded without
        Event::Replace(_) | Event::Eou { .. } => {}
    }
}
