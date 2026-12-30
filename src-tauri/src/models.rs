//! The model catalog, downloads, and loading.

use std::fs;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::{Arc, LazyLock, Mutex};

use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use tinyasr::{Files, Models};

use crate::speakers::Voices;

pub const VAD: &[u8] = include_bytes!("../resources/silero_vad.onnx");
const PARA: &[u8] = include_bytes!("../resources/tinypar.tpar");

#[derive(Clone, Deserialize, Serialize)]
pub struct Entry {
    pub file: String,
    pub name: String,
    pub langs: Vec<String>,
    /// Of the gzipped download.
    pub size: u64,
    pub sha256: String,
}

/// WeSpeaker's ResNet34, trained on VoxCeleb (CC BY 4.0): turns a voice into numbers, to tell speakers apart.
pub const VOICES: &str = "voices.onnx";
const VOICES_URL: &str = "https://huggingface.co/Wespeaker/wespeaker-voxceleb-resnet34-LM/resolve/f0c48c298fd835726c27956a5d617bad7115627e/voxceleb_resnet34_LM.onnx";
const VOICES_SHA256: &str = "7bb2f06e9df17cdf1ef14ee8a15ab08ed28e8d0ef5054ee135741560df2ec068";
pub const VOICES_SIZE: u64 = 26_530_309;

#[derive(Deserialize)]
struct Catalog {
    revision: String,
    models: Vec<Entry>,
}

static CATALOG: LazyLock<Catalog> = LazyLock::new(|| serde_json::from_str(include_str!("../catalog.json")).expect("catalog.json"));

pub fn catalog() -> &'static [Entry] {
    &CATALOG.models
}

fn entry(file: &str) -> Result<&'static Entry, String> {
    catalog().iter().find(|e| e.file == file).ok_or_else(|| format!("Unknown model: {file}"))
}

pub struct Store {
    dir: PathBuf,
    /// The model of live sessions: read-only, so shared by all of them.
    live: Mutex<Option<(String, Arc<Models>)>>,
    voices: Mutex<Option<Arc<Voices>>>,
}

impl Store {
    pub fn new(dir: PathBuf) -> Store {
        Store { dir, live: Mutex::new(None), voices: Mutex::new(None) }
    }

    pub fn has(&self, file: &str) -> bool {
        (file == VOICES || entry(file).is_ok()) && self.dir.join(file).is_file()
    }

    fn load(&self, file: &str) -> Result<Models, String> {
        if !self.has(file) {
            return Err("Download a language first.".into());
        }
        let asr = fs::read(self.dir.join(file)).map_err(|e| e.to_string())?;
        let mut m = Models::load(Files { asr: &asr, vad: VAD })?;
        m.set_threads(threads());
        Ok(m)
    }

    pub fn live(&self, file: &str) -> Result<Arc<Models>, String> {
        let mut slot = self.live.lock().unwrap();
        if let Some((f, m)) = &*slot
            && f == file
        {
            return Ok(m.clone());
        }
        let m = Arc::new(self.load(file)?);
        *slot = Some((file.into(), m.clone()));
        Ok(m)
    }

    /// With paragraph breaks. Not for live typing: that model rewrites the whole text at the end.
    pub fn for_files(&self, file: &str) -> Result<Models, String> {
        let mut m = self.load(file)?;
        m.set_para(Some(PARA))?;
        Ok(m)
    }

    /// None: not downloaded.
    pub fn voices(&self) -> Result<Option<Arc<Voices>>, String> {
        let mut slot = self.voices.lock().unwrap();
        if slot.is_none() && self.has(VOICES) {
            let onnx = fs::read(self.dir.join(VOICES)).map_err(|e| e.to_string())?;
            *slot = Some(Arc::new(Voices::load(&onnx)?));
        }
        Ok(slot.clone())
    }

    pub fn remove(&self, file: &str) -> Result<(), String> {
        if file == VOICES {
            *self.voices.lock().unwrap() = None;
            return fs::remove_file(self.dir.join(VOICES)).map_err(|e| e.to_string());
        }
        entry(file)?;
        let mut slot = self.live.lock().unwrap();
        if slot.as_ref().is_some_and(|(f, _)| f == file) {
            *slot = None;
        }
        fs::remove_file(self.dir.join(file)).map_err(|e| e.to_string())
    }

    pub fn download(&self, file: &str, progress: impl FnMut(u64, u64)) -> Result<(), String> {
        let get = |url: &str| ureq::get(url).call().map(|r| r.into_body().into_reader()).map_err(|e| format!("Download failed: {e}"));
        if file == VOICES {
            let onnx = fetch(get(VOICES_URL)?, VOICES_SIZE, VOICES_SHA256, progress)?;
            return write_atomic(&self.dir.join(VOICES), &onnx);
        }
        let e = entry(file)?;
        let url = format!("https://huggingface.co/TelegramMessenger/TinyASR/resolve/{}/models/{}.gz", CATALOG.revision, e.file);
        self.install(e, get(&url)?, progress)
    }

    fn install(&self, e: &Entry, body: impl Read, progress: impl FnMut(u64, u64)) -> Result<(), String> {
        let gz = fetch(body, e.size, &e.sha256, progress)?;
        let mut raw = Vec::new();
        flate2::read::GzDecoder::new(&gz[..]).read_to_end(&mut raw).map_err(|e| e.to_string())?;
        write_atomic(&self.dir.join(&e.file), &raw)
    }
}

fn fetch(body: impl Read, size: u64, sha256: &str, mut progress: impl FnMut(u64, u64)) -> Result<Vec<u8>, String> {
    let mut data = Vec::with_capacity(size as usize);
    let mut body = body.take(size + 1);
    let mut chunk = vec![0; 256 << 10];
    loop {
        let n = body.read(&mut chunk).map_err(|e| format!("Download failed: {e}"))?;
        if n == 0 {
            break;
        }
        data.extend_from_slice(&chunk[..n]);
        progress(data.len() as u64, size);
    }
    let hash: String = Sha256::digest(&data).iter().map(|b| format!("{b:02x}")).collect();
    if hash != sha256 {
        return Err("The download is damaged. Try again.".into());
    }
    Ok(data)
}

/// Writes through a temporary file, so a crash never leaves half a file under the real name.
pub fn write_atomic(path: &Path, data: &[u8]) -> Result<(), String> {
    let tmp = path.with_extension("part");
    let write = || {
        if let Some(d) = path.parent() {
            fs::create_dir_all(d)?;
        }
        let mut f = fs::File::create(&tmp)?;
        f.write_all(data)?;
        f.sync_all()?;
        fs::rename(&tmp, path)
    };
    write().map_err(|e| format!("Could not write {}: {e}", path.display()))
}

/// The fast cores: steps wait for their slowest task, so slow cores hurt.
fn threads() -> usize {
    std::thread::available_parallelism().map_or(1, |n| (n.get() / 2).clamp(1, 4))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_damaged_downloads() {
        let dir = std::env::temp_dir().join(format!("tinyasr-test-{}", std::process::id()));
        let s = Store::new(dir);
        assert!(s.install(&catalog()[0], &b"not a model"[..], |_, _| ()).unwrap_err().contains("damaged"));
        assert!(!s.has(&catalog()[0].file));
        assert!(s.remove("../secret").is_err());
    }
}
