//! End to end with real speech. Needs a model and clips, so it only runs when told where they are:
//! TINYASR_MODEL_DIR (holding en-ru-uk.tzf) and TINYASR_CLIPS (hello.* files that say the text below).

use std::cell::RefCell;
use std::path::PathBuf;
use std::sync::Arc;
use std::sync::atomic::AtomicBool;
use std::sync::mpsc::channel;

use tinyasr_desktop::language::{Choice, Language, detect};
use tinyasr_desktop::{files, live, models::Store, speakers::{Listener, Voices}};

const SAID: &str = "Hello, this is a test of tiny speech recognition. It runs fully offline on my laptop.";

fn plain(s: &str) -> String {
    s.chars().filter(|c| c.is_alphanumeric() || *c == ' ').collect::<String>().to_lowercase()
}

fn english(store: &Store) -> impl live::Pick {
    let models = Arc::new(store.for_files("en-ru-uk.tzf").unwrap());
    move |_: &[f32], _| Ok(Some(Choice { models: models.clone(), lang: "en".into() }))
}

fn setup() -> Option<(Store, PathBuf)> {
    let dir = std::env::var_os("TINYASR_MODEL_DIR")?;
    Some((Store::new(dir.into()), std::env::var_os("TINYASR_CLIPS")?.into()))
}

#[test]
fn files_of_every_format() {
    let Some((store, clips)) = setup() else { return };
    let mut n = 0;
    for f in std::fs::read_dir(clips).unwrap().flatten() {
        let mut words = Vec::new();
        let done = files::transcribe(&f.path(), english(&store), &AtomicBool::new(false), |_| (), |w, _| words.extend(w));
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
    // the language is decided late here, from what was heard: nothing said before that may be lost
    let among = ["ru", "en"].map(|l| Language { model: "en-ru-uk.tzf".into(), lang: l.into() });
    let pick = |audio: &[f32], last: bool| {
        let Some(i) = detect(audio, last, &among) else { return Ok(None) };
        assert!(audio.len() > 16_000);
        Ok(Some(Choice { models: store.live(&among[i].model)?, lang: among[i].lang.clone() }))
    };
    let mut words = Vec::new();
    let peak = live::feed(&rx, 48_000, pick, &AtomicBool::new(false), |u| {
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

/// TINYASR_SPEAKERS: a folder with resnet34.onnx and recordings of several people, named after how many and in which
/// language ("4-zh.wav"; Chinese needs zh.tzf too). The language is detected, as in the app.
#[test]
fn tells_languages_and_speakers_apart() {
    let (Some((store, _)), Some(dir)) = (setup(), std::env::var_os("TINYASR_SPEAKERS")) else { return };
    let dir = PathBuf::from(dir);
    let voices = Arc::new(Voices::load(&std::fs::read(dir.join("resnet34.onnx")).unwrap()).unwrap());
    let among = [("en-ru-uk.tzf", "ru"), ("zh.tzf", "zh-Hans"), ("en-ru-uk.tzf", "en")].map(|(m, l)| Language { model: m.into(), lang: l.into() });
    let mut wrong = Vec::new();
    for f in std::fs::read_dir(&dir).unwrap().flatten().map(|f| f.path()).filter(|p| p.extension().is_some_and(|e| e == "wav")) {
        let listener = RefCell::new(Listener::new(voices.clone()));
        let (mut words, mut lang) = (Vec::new(), String::new());
        let pick = |audio: &[f32], last: bool| {
            let Some(i) = detect(audio, last, &among) else { return Ok(None) };
            lang = among[i].lang.clone();
            Ok(Some(Choice { models: Arc::new(store.for_files(&among[i].model)?), lang: lang.clone() }))
        };
        files::transcribe(&f, pick, &AtomicBool::new(false), |x| listener.borrow_mut().hear(x), |w, _| {
            listener.borrow_mut().said(&w);
            words.extend(w);
        })
        .unwrap();
        let n = listener.into_inner().mark(&mut words);
        for turn in words.chunk_by(|a, b| a.speaker == b.speaker) {
            println!("  {:.1} {:?} {}", turn[0].start, turn[0].speaker, live::text(turn));
        }
        let name = f.file_stem().unwrap().to_str().unwrap().to_string();
        println!("{name}: {n} speakers, {lang}");

        // the same while it is being recorded, as in a call: words come in small batches, by the live models
        let raw = std::fs::read(&f).unwrap();
        assert_eq!((raw[22], u32::from_le_bytes(raw[24..28].try_into().unwrap())), (1, 16_000), "mono, 16 kHz");
        let at = raw.windows(4).position(|w| w == b"data").unwrap() + 8;
        let (tx, rx) = channel();
        for c in raw[at..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect::<Vec<_>>().chunks(512) {
            tx.send(c.to_vec()).unwrap();
        }
        drop(tx);
        let pick = |audio: &[f32], last: bool| {
            let Some(i) = detect(audio, last, &among) else { return Ok(None) };
            Ok(Some(Choice { models: store.live(&among[i].model)?, lang: among[i].lang.clone() }))
        };
        let (mut listener, mut words) = (Listener::new(voices.clone()), Vec::new());
        live::feed(&rx, 16_000, pick, &AtomicBool::new(false), |u| match u {
            live::Update::Heard(x) => listener.hear(x),
            live::Update::Commit(w) => {
                listener.said(&w);
                words.extend(w);
            }
            _ => {}
        })
        .unwrap();
        let live = listener.mark(&mut words);
        for turn in words.chunk_by(|a, b| a.speaker == b.speaker) {
            println!("  live {:.1} {:?} {}", turn[0].start, turn[0].speaker, live::text(turn));
        }
        println!("{name}: {live} speakers live");
        let mut parts = name.split('-');
        // two people must be told apart; in a larger group one may be missed
        let people: usize = parts.next().unwrap().parse().unwrap();
        let fits = |n: usize| n <= people && n + (people > 2) as usize >= people;
        // the engine loses text of long live Mandarin: https://github.com/dkaraush/tinyasr/issues/96
        if !fits(n) || (!lang.starts_with("zh") && !fits(live)) || !lang.starts_with(parts.next().unwrap()) {
            wrong.push(name);
        }
    }
    assert!(wrong.is_empty(), "{wrong:?}");
}
