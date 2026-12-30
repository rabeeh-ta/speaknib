//! Transcripts on disk, one JSON file each.

use std::fs;
use std::path::PathBuf;
use std::sync::atomic::{AtomicU32, Ordering};
use std::time::{SystemTime, UNIX_EPOCH};

use serde::{Deserialize, Serialize};

use crate::live::{Word, text};
use crate::models::write_atomic;

#[derive(Clone, Serialize, Deserialize)]
pub struct Transcript {
    pub id: String,
    pub title: String,
    /// Milliseconds since 1970.
    pub created: u64,
    pub lang: String,
    /// The microphone, or a file's audio.
    pub words: Vec<Word>,
    /// The computer's sound.
    #[serde(default)]
    pub system: Vec<Word>,
}

#[derive(Serialize)]
pub struct Summary {
    id: String,
    title: String,
    created: u64,
    preview: String,
}

pub fn now() -> u64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map_or(0, |d| d.as_millis() as u64)
}

impl Transcript {
    pub fn new(title: String, created: u64, lang: String, words: Vec<Word>, system: Vec<Word>) -> Transcript {
        static N: AtomicU32 = AtomicU32::new(0);
        let id = format!("{}-{}", now(), N.fetch_add(1, Ordering::Relaxed));
        Transcript { id, title, created, lang, words, system }
    }
}

pub struct History(pub PathBuf);

impl History {
    /// Ids come back from the page: only ones this app makes are allowed near a path.
    fn path(&self, id: &str) -> Result<PathBuf, String> {
        if id.is_empty() || !id.bytes().all(|b| b.is_ascii_digit() || b == b'-') {
            return Err("Bad transcript id".into());
        }
        Ok(self.0.join(format!("{id}.json")))
    }

    pub fn save(&self, t: &Transcript) -> Result<(), String> {
        write_atomic(&self.path(&t.id)?, &serde_json::to_vec(t).map_err(|e| e.to_string())?)
    }

    pub fn get(&self, id: &str) -> Result<Transcript, String> {
        let data = fs::read(self.path(id)?).map_err(|e| e.to_string())?;
        serde_json::from_slice(&data).map_err(|e| e.to_string())
    }

    pub fn delete(&self, id: &str) -> Result<(), String> {
        fs::remove_file(self.path(id)?).map_err(|e| e.to_string())
    }

    /// Newest first.
    pub fn list(&self) -> Vec<Summary> {
        let mut all: Vec<Summary> = fs::read_dir(&self.0)
            .into_iter()
            .flatten()
            .flatten()
            .filter(|f| f.path().extension().is_some_and(|e| e == "json"))
            .filter_map(|f| serde_json::from_slice::<Transcript>(&fs::read(f.path()).ok()?).ok())
            .map(|t| {
                let words = if t.words.is_empty() { &t.system } else { &t.words };
                Summary { preview: text(&words[..words.len().min(24)]), id: t.id, title: t.title, created: t.created }
            })
            .collect();
        all.sort_by_key(|t| std::cmp::Reverse(t.created));
        all
    }
}
