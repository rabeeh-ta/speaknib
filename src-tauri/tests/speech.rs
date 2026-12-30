//! End to end with real speech. Needs a model and clips, so it only runs when told where they are:
//! TINYASR_MODEL_DIR (holding en-ru-uk.tzf) and TINYASR_CLIPS (hello.* files that say the text below).

use std::path::PathBuf;
use std::sync::atomic::AtomicBool;
use std::sync::mpsc::channel;

use tinyasr_desktop::{files, live, models::Store};

const SAID: &str = "Hello, this is a test of tiny speech recognition. It runs fully offline on my laptop.";

fn plain(s: &str) -> String {
    s.chars().filter(|c| c.is_alphanumeric() || *c == ' ').collect::<String>().to_lowercase()
}

fn setup() -> Option<(Store, PathBuf)> {
    let dir = std::env::var_os("TINYASR_MODEL_DIR")?;
    Some((Store::new(dir.into()), std::env::var_os("TINYASR_CLIPS")?.into()))
}

#[test]
fn files_of_every_format() {
    let Some((store, clips)) = setup() else { return };
    let m = store.for_files("en-ru-uk.tzf").unwrap();
    let mut n = 0;
    for f in std::fs::read_dir(clips).unwrap().flatten() {
        let mut words = Vec::new();
        let done = files::transcribe(&f.path(), &m, "en", &AtomicBool::new(false), |w, _| words.extend(w));
        assert_eq!(done, Ok(true), "{:?}", f.path());
        assert_eq!(plain(&live::text(&words)), plain(SAID), "{:?}", f.path());
        n += 1;
    }
    assert!(n > 0);
}

#[test]
fn live_matches_what_was_said() {
    let Some((store, clips)) = setup() else { return };
    let raw = std::fs::read(clips.join("hello.wav")).unwrap();
    let at = raw.windows(4).position(|w| w == b"data").unwrap() + 8;
    let pcm: Vec<f32> = raw[at..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect();
    let (tx, rx) = channel();
    for c in pcm.chunks(512) {
        tx.send(c.to_vec()).unwrap();
    }
    drop(tx);
    let m = store.live("en-ru-uk.tzf").unwrap();
    let mut words = Vec::new();
    let peak = live::feed(&rx, 48_000, &m, "en", &AtomicBool::new(false), |u| {
        if let live::Update::Commit(w) = u {
            words.extend(w)
        }
    });
    assert!(peak.unwrap() > 0.05);
    assert_eq!(plain(&live::text(&words)), plain(SAID));
}

/// Fetches 30 MB from Hugging Face: `cargo test -- --ignored`.
#[test]
#[ignore]
fn downloads_a_model_that_loads() {
    let dir = std::env::temp_dir().join(format!("tinyasr-download-{}", std::process::id()));
    let store = Store::new(dir.clone());
    let mut seen = 0;
    store.download("en-km.tzf", |done, total| {
        assert!(done > seen && done <= total);
        seen = done;
    }).unwrap();
    assert!(store.live("en-km.tzf").unwrap().langs().contains(&"km"));
    std::fs::remove_dir_all(dir).unwrap();
}
