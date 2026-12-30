//! The hotkey: speak, and the words are typed into the focused app.
//!
//! Hold it to talk until release, or tap it to start and tap again to stop.

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use serde::Serialize;
use tauri::{AppHandle, Emitter, Manager, PhysicalPosition};

use crate::App;
use crate::audio::Source;
use crate::inject::{self, Typist};
use crate::live::{self, Update, text};

/// A press shorter than this is a tap.
const TAP: Duration = Duration::from_millis(400);

struct Active {
    id: u64,
    since: Instant,
    held: Arc<AtomicBool>,
    stop: Arc<AtomicBool>,
}

#[derive(Default)]
pub struct Dictation {
    active: Mutex<Option<Active>>,
    /// Sessions type one after another: a new one waits for the last words of the one before.
    typing: Mutex<()>,
}

#[derive(Clone, Serialize)]
#[serde(tag = "type", rename_all = "lowercase")]
enum Hud {
    Listening,
    Level { value: f32 },
    Text { value: String },
    Finishing,
    Note { value: String },
}

fn hud(app: &AppHandle, h: Hud) {
    let _ = app.emit_to("hud", "hud", h);
}

pub fn pressed(app: &AppHandle) {
    let state = app.state::<App>();
    let mut active = state.dictation.active.lock().unwrap();
    match &*active {
        // key repeat
        Some(a) if a.held.load(Ordering::Relaxed) => {}
        Some(_) => finish(app, active.take()),
        None => {
            let a = Active { id: state.next_id(), since: Instant::now(), held: Arc::new(AtomicBool::new(true)), stop: Arc::default() };
            let (id, held, stop, app) = (a.id, a.held.clone(), a.stop.clone(), app.clone());
            *active = Some(a);
            std::thread::spawn(move || session(&app, id, &held, &stop));
        }
    }
}

pub fn released(app: &AppHandle) {
    let state = app.state::<App>();
    let mut active = state.dictation.active.lock().unwrap();
    let Some(a) = &*active else { return };
    if !a.held.load(Ordering::Relaxed) {
        return;
    }
    if a.since.elapsed() < TAP {
        a.held.store(false, Ordering::Relaxed);
    } else {
        finish(app, active.take());
    }
}

/// From the menu bar: a tap.
pub fn toggle(app: &AppHandle) {
    pressed(app);
    released(app);
}

fn finish(app: &AppHandle, a: Option<Active>) {
    if let Some(a) = a {
        a.stop.store(true, Ordering::Relaxed);
        a.held.store(false, Ordering::Relaxed);
        hud(app, Hud::Finishing);
    }
}

fn session(app: &AppHandle, id: u64, held: &AtomicBool, stop: &AtomicBool) {
    let state = app.state::<App>();
    show(app);
    hud(app, Hud::Listening);
    let s = state.settings.lock().unwrap().clone();

    let mut out = Output { typist: None, waiting: String::new(), all: String::new(), failed: None };
    if inject::allowed() {
        match Typist::new() {
            Ok(t) => out.typist = Some(t),
            Err(e) => out.failed = Some(e),
        }
    } else {
        let _ = app.run_on_main_thread(inject::ask);
        out.failed = Some("allow Talkpen in Privacy & Security > Accessibility to type".into());
    }

    let turn = state.dictation.typing.lock().unwrap();
    let result = live::run(Source::Mic, || state.store.live(&s.model), &s.lang, stop, |u| match u {
        Update::Level(value) => hud(app, Hud::Level { value }),
        Update::Partial(w) => hud(app, Hud::Text { value: text(&w) }),
        Update::Commit(w) => {
            out.add(&text(&w));
            // typing while the hotkey is down would mix its modifiers in
            if !held.load(Ordering::Relaxed) {
                out.flush();
            }
        }
    });
    out.flush();
    drop(turn);

    // the session can also end by itself, on an error
    {
        let mut active = state.dictation.active.lock().unwrap();
        if active.as_ref().is_some_and(|a| a.id == id) {
            *active = None;
        }
    }
    let note = match (result, out.failed) {
        (Err(e), _) => Some(e),
        (_, Some(why)) if !out.all.is_empty() => Some(match inject::copy(&out.all) {
            Ok(()) => format!("Copied. To type instead, {why}"),
            Err(e) => e,
        }),
        (_, Some(why)) => Some(format!("Can't type: {why}")),
        _ => None,
    };
    if let Some(value) = note {
        hud(app, Hud::Note { value });
        std::thread::sleep(Duration::from_secs(4));
    }
    // a newer session may be using the window
    if state.dictation.active.lock().unwrap().is_none()
        && let Some(w) = app.get_webview_window("hud")
    {
        let _ = w.hide();
    }
}

struct Output {
    typist: Option<Typist>,
    waiting: String,
    all: String,
    failed: Option<String>,
}

impl Output {
    fn add(&mut self, t: &str) {
        if t.is_empty() {
            return;
        }
        // sentences come one by one, without the space between them
        let gap = if self.all.is_empty() || !spaced(&self.all) { "" } else { " " };
        self.waiting += gap;
        self.waiting += t;
        self.all += gap;
        self.all += t;
    }

    fn flush(&mut self) {
        let t = std::mem::take(&mut self.waiting);
        if let Some(k) = &mut self.typist
            && !t.is_empty()
            && let Err(e) = k.type_text(&t)
        {
            self.typist = None;
            self.failed = Some(e);
        }
    }
}

/// Whether text ending like this takes a space before the next sentence (Chinese and Japanese don't).
fn spaced(s: &str) -> bool {
    !s.ends_with(['。', '！', '？', '…', '，', '、'])
}

/// Bottom centre of the screen the pointer is on. The window never takes the focus (see tauri.conf.json).
fn show(app: &AppHandle) {
    let Some(w) = app.get_webview_window("hud") else { return };
    let monitor = app
        .cursor_position()
        .ok()
        .and_then(|p| app.monitor_from_point(p.x, p.y).ok().flatten())
        .or_else(|| app.primary_monitor().ok().flatten());
    if let (Some(m), Ok(size)) = (monitor, w.outer_size()) {
        let area = m.work_area();
        let x = area.position.x + (area.size.width as i32 - size.width as i32) / 2;
        let y = area.position.y + area.size.height as i32 - size.height as i32 - (24.0 * m.scale_factor()) as i32;
        let _ = w.set_position(PhysicalPosition::new(x, y));
    }
    let _ = w.show();
}
