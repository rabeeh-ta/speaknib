//! Which language to listen for: the chosen one, or whichever of the user's languages is being spoken.

use std::sync::{Arc, LazyLock};

use serde::{Deserialize, Serialize};
use tinyasr::{Models, lid};

use crate::audio::RATE;
use crate::models::VAD;

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Language {
    pub model: String,
    pub lang: String,
}

/// The model to recognize with, and the language to tell it.
pub struct Choice {
    pub models: Arc<Models>,
    pub lang: String,
}

/// Speech needed to tell languages apart, in seconds.
const ENOUGH: f32 = 2.0;

static DETECTOR: LazyLock<Result<lid::Model, &'static str>> = LazyLock::new(|| {
    let mut m = lid::Model::from_bytes(include_bytes!("../resources/tinylid.bin"))?;
    m.set_vad(VAD)?;
    Ok(m)
});

/// Decides from the audio so far (16 kHz). None: more is needed. When `last`, no more will come.
pub fn detect(audio: &[f32], last: bool, among: &[Language]) -> Option<usize> {
    if among.len() < 2 {
        return Some(0);
    }
    let Ok(d) = &*DETECTOR else { return Some(0) };
    let speech = d.speech(audio).map_or(0, |s| s.len()) as f32 / RATE as f32;
    if speech < ENOUGH && !last {
        return None;
    }
    let codes: Vec<&str> = among.iter().map(|l| l.lang.as_str()).collect();
    let heard = d.detect(audio, &codes).map(|(lang, _)| lang);
    Some(heard.and_then(|h| codes.iter().position(|c| *c == h)).unwrap_or(0))
}

/// In English, as the window shows it (src/api.ts reads the same file).
pub fn name(code: &str) -> &str {
    static NAMES: LazyLock<std::collections::HashMap<&str, &str>> = LazyLock::new(|| serde_json::from_str(include_str!("../names.json")).expect("names.json"));
    NAMES.get(code).copied().unwrap_or(code)
}
