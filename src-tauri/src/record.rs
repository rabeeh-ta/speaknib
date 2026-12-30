//! Recording: the microphone, the computer's sound, or both side by side (a call: you and the others).

use std::collections::BTreeMap;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};

use serde::Serialize;
use tauri::{AppHandle, Emitter, Manager};

use crate::App;
use crate::audio::Source;
use crate::history::{Transcript, now};
use crate::live::{self, Update, Word};

#[derive(Default)]
pub struct Recorder(Mutex<Option<Arc<AtomicBool>>>);

#[derive(Clone, Serialize)]
#[serde(tag = "type", rename_all = "lowercase")]
enum Msg {
    Commit { source: Source, words: Vec<Word> },
    Partial { source: Source, words: Vec<Word> },
    Level { source: Source, value: f32 },
    Error { source: Source, message: String },
    Done { id: Option<String> },
}

pub fn start(app: &AppHandle, sources: Vec<Source>) -> Result<(), String> {
    let state = app.state::<App>();
    let mut slot = state.recorder.0.lock().unwrap();
    if slot.is_some() {
        return Err("Already recording.".into());
    }
    let s = state.settings.lock().unwrap().clone();
    let models = state.store.live(&s.model)?;
    let stop = Arc::new(AtomicBool::new(false));
    *slot = Some(stop.clone());
    drop(slot);

    let app = app.clone();
    std::thread::spawn(move || {
        let started = now();
        let tracks: Mutex<BTreeMap<u8, Vec<Word>>> = Mutex::default();
        std::thread::scope(|scope| {
            for &source in &sources {
                let (app, stop, tracks, models, lang) = (&app, &stop, &tracks, models.clone(), &s.lang);
                scope.spawn(move || {
                    let r = live::run(source, || Ok(models), lang, stop, |u| {
                        let msg = match u {
                            Update::Commit(words) => {
                                tracks.lock().unwrap().entry(source as u8).or_default().extend(words.clone());
                                Msg::Commit { source, words }
                            }
                            Update::Partial(words) => Msg::Partial { source, words },
                            Update::Level(value) => Msg::Level { source, value },
                        };
                        let _ = app.emit("record", msg);
                    });
                    if let Err(message) = r {
                        let _ = app.emit("record", Msg::Error { source, message });
                    }
                });
            }
        });
        let state = app.state::<App>();
        let mut tracks = tracks.into_inner().unwrap();
        let mut take = |s: Source| tracks.remove(&(s as u8)).unwrap_or_default();
        let (mic, system) = (take(Source::Mic), take(Source::System));
        let id = (!mic.is_empty() || !system.is_empty()).then(|| {
            let title = if sources.len() > 1 { "Call" } else { "Recording" };
            let t = Transcript::new(title.into(), started, s.lang.clone(), mic, system);
            let id = t.id.clone();
            state.history.save(&t).map(|()| id).map_err(|e| eprintln!("history: {e}")).ok()
        });
        *state.recorder.0.lock().unwrap() = None;
        let _ = app.emit("record", Msg::Done { id: id.flatten() });
    });
    Ok(())
}

pub fn stop(app: &AppHandle) {
    if let Some(s) = &*app.state::<App>().recorder.0.lock().unwrap() {
        s.store(true, Ordering::Relaxed);
    }
}
