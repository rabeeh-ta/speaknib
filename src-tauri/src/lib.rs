pub mod audio;
mod dictation;
pub mod files;
mod history;
mod inject;
pub mod live;
pub mod models;
mod record;

use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Arc, Mutex};

use serde::{Deserialize, Serialize};
use tauri::menu::{Menu, MenuItem};
use tauri::tray::TrayIconBuilder;
use tauri::{AppHandle, Emitter, Manager, State, WindowEvent};
use tauri_plugin_dialog::DialogExt;
use tauri_plugin_global_shortcut::{GlobalShortcutExt, ShortcutState};

use audio::Source;
use history::{History, Summary, Transcript};
use models::Store;

#[derive(Clone, Serialize, Deserialize)]
#[serde(default)]
struct Settings {
    model: String,
    lang: String,
    shortcut: String,
    /// The welcome steps are done.
    onboarded: bool,
}

impl Default for Settings {
    fn default() -> Settings {
        Settings { model: "en-ru-uk.tzf".into(), lang: "en".into(), shortcut: "Ctrl+Shift+Space".into(), onboarded: false }
    }
}

struct App {
    dir: PathBuf,
    settings: Mutex<Settings>,
    store: Store,
    history: History,
    dictation: dictation::Dictation,
    recorder: record::Recorder,
    /// The running file transcription.
    file_job: Mutex<Option<Arc<AtomicBool>>>,
    /// The running microphone check.
    mic_check: Mutex<Option<Arc<AtomicBool>>>,
    ids: AtomicU64,
}

impl App {
    fn next_id(&self) -> u64 {
        self.ids.fetch_add(1, Ordering::Relaxed)
    }
    fn save_settings(&self, s: &Settings) -> Result<(), String> {
        models::write_atomic(&self.dir.join("settings.json"), &serde_json::to_vec_pretty(s).map_err(|e| e.to_string())?)
    }
}

#[derive(Serialize)]
struct Language {
    #[serde(flatten)]
    entry: models::Entry,
    ready: bool,
}

#[derive(Serialize)]
struct Status {
    settings: Settings,
    platform: &'static str,
    can_type: bool,
    shortcut_ok: bool,
    models: Vec<Language>,
}

#[tauri::command]
fn status(app: AppHandle, state: State<App>) -> Status {
    let settings = state.settings.lock().unwrap().clone();
    Status {
        platform: std::env::consts::OS,
        can_type: inject::allowed(),
        shortcut_ok: app.global_shortcut().is_registered(settings.shortcut.as_str()),
        settings,
        models: models::catalog().iter().map(|e| Language { entry: e.clone(), ready: state.store.has(&e.file) }).collect(),
    }
}

#[tauri::command]
fn set_language(state: State<App>, model: String, lang: String) -> Result<(), String> {
    if !models::catalog().iter().any(|e| e.file == model && e.langs.contains(&lang)) {
        return Err("Unknown language".into());
    }
    let mut s = state.settings.lock().unwrap();
    (s.model, s.lang) = (model, lang);
    state.save_settings(&s)
}

#[tauri::command(async)]
fn set_shortcut(app: AppHandle, state: State<App>, shortcut: String) -> Result<(), String> {
    let old = state.settings.lock().unwrap().shortcut.clone();
    let keys = app.global_shortcut();
    let had = keys.is_registered(old.as_str());
    if had {
        keys.unregister(old.as_str()).map_err(|e| e.to_string())?;
    }
    if let Err(e) = keys.register(shortcut.as_str()) {
        if had {
            let _ = keys.register(old.as_str());
        }
        return Err(format!("Can't use that shortcut: {e}"));
    }
    let mut s = state.settings.lock().unwrap();
    s.shortcut = shortcut;
    state.save_settings(&s)
}

#[tauri::command]
fn finish_onboarding(state: State<App>) -> Result<(), String> {
    let mut s = state.settings.lock().unwrap();
    s.onboarded = true;
    state.save_settings(&s)
}

/// Sends the microphone's loudness to the page until stopped. The first time, this is what makes the system ask.
#[tauri::command(async)]
fn start_mic_check(app: AppHandle, state: State<App>) {
    let stop = Arc::new(AtomicBool::new(false));
    if let Some(old) = state.mic_check.lock().unwrap().replace(stop.clone()) {
        old.store(true, Ordering::Relaxed);
    }
    std::thread::spawn(move || {
        let cap = match audio::capture(Source::Mic) {
            Ok(c) => c,
            Err(e) => {
                let _ = app.emit("mic-error", e);
                return;
            }
        };
        while !stop.load(Ordering::Relaxed) {
            if let Ok(chunk) = cap.rx.recv_timeout(std::time::Duration::from_millis(100)) {
                let _ = app.emit("mic", chunk.iter().fold(0f32, |a, b| a.max(b.abs())));
            }
        }
    });
}

#[tauri::command]
fn stop_mic_check(state: State<App>) {
    if let Some(s) = state.mic_check.lock().unwrap().take() {
        s.store(true, Ordering::Relaxed);
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "lowercase")]
enum Pane {
    Microphone,
    Accessibility,
}

/// macOS only: other systems have no such switches to show.
#[tauri::command]
fn open_privacy_settings(pane: Pane) {
    let name = match pane {
        Pane::Microphone => "Privacy_Microphone",
        Pane::Accessibility => "Privacy_Accessibility",
    };
    if cfg!(target_os = "macos") {
        let _ = std::process::Command::new("/usr/bin/open").arg(format!("x-apple.systempreferences:com.apple.preference.security?{name}")).spawn();
    }
}

#[tauri::command]
fn ask_typing_permission() {
    inject::ask();
}

#[derive(Clone, Serialize)]
struct Download {
    file: String,
    done: u64,
    total: u64,
}

#[tauri::command(async)]
fn download_model(app: AppHandle, state: State<App>, file: String) -> Result<(), String> {
    let mut last = 0;
    state.store.download(&file, |done, total| {
        if done == total || done - last > total / 100 {
            last = done;
            let _ = app.emit("download", Download { file: file.clone(), done, total });
        }
    })
}

#[tauri::command(async)]
fn remove_model(state: State<App>, file: String) -> Result<(), String> {
    state.store.remove(&file)
}

#[tauri::command(async)]
fn start_recording(app: AppHandle, sources: Vec<Source>) -> Result<(), String> {
    record::start(&app, sources)
}

#[tauri::command]
fn stop_recording(app: AppHandle) {
    record::stop(&app);
}

#[derive(Clone, Serialize)]
struct Piece {
    words: Vec<live::Word>,
    position: f32,
}

/// Returns the transcript's id, or nothing if cancelled.
#[tauri::command(async)]
fn transcribe_file(app: AppHandle, state: State<App>, path: PathBuf) -> Result<Option<String>, String> {
    let cancel = Arc::new(AtomicBool::new(false));
    {
        let mut job = state.file_job.lock().unwrap();
        if job.is_some() {
            return Err("Already transcribing a file.".into());
        }
        *job = Some(cancel.clone());
    }
    let run = || {
        let s = state.settings.lock().unwrap().clone();
        let models = state.store.for_files(&s.model)?;
        let mut all = Vec::new();
        let done = files::transcribe(&path, &models, &s.lang, &cancel, |words, position| {
            all.extend(words.iter().cloned());
            let _ = app.emit("file", Piece { words, position });
        })?;
        if !done {
            return Ok(None);
        }
        if all.is_empty() {
            return Err("No speech found in this file.".into());
        }
        let title = path.file_name().map_or("File".into(), |n| n.to_string_lossy().into_owned());
        let t = Transcript::new(title, history::now(), s.lang, all, Vec::new());
        state.history.save(&t)?;
        Ok(Some(t.id))
    };
    let result = run();
    *state.file_job.lock().unwrap() = None;
    result
}

#[tauri::command]
fn cancel_file(state: State<App>) {
    if let Some(c) = &*state.file_job.lock().unwrap() {
        c.store(true, Ordering::Relaxed);
    }
}

#[tauri::command(async)]
fn list_transcripts(state: State<App>) -> Vec<Summary> {
    state.history.list()
}

#[tauri::command(async)]
fn get_transcript(state: State<App>, id: String) -> Result<Transcript, String> {
    state.history.get(&id)
}

#[tauri::command(async)]
fn delete_transcript(state: State<App>, id: String) -> Result<(), String> {
    state.history.delete(&id)
}

#[tauri::command]
fn copy_text(text: String) -> Result<(), String> {
    inject::copy(&text)
}

/// Asks where to save, then writes. The page never names a path itself.
#[tauri::command(async)]
fn export(app: AppHandle, name: String, text: String) -> Result<bool, String> {
    let Some(path) = app.dialog().file().set_file_name(name).blocking_save_file() else { return Ok(false) };
    let path = path.into_path().map_err(|e| e.to_string())?;
    std::fs::write(path, text).map_err(|e| e.to_string())?;
    Ok(true)
}

fn show_main(app: &AppHandle) {
    if let Some(w) = app.get_webview_window("main") {
        let _ = w.show();
        let _ = w.unminimize();
        let _ = w.set_focus();
    }
}

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
        .plugin(
            tauri_plugin_global_shortcut::Builder::new()
                .with_handler(|app, _, e| match e.state {
                    ShortcutState::Pressed => dictation::pressed(app),
                    ShortcutState::Released => dictation::released(app),
                })
                .build(),
        )
        .setup(|app| {
            let dir = app.path().app_data_dir()?;
            let settings: Settings = std::fs::read(dir.join("settings.json")).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
            // taken by another app: the window says so and offers to change it
            if let Err(e) = app.global_shortcut().register(settings.shortcut.as_str()) {
                eprintln!("shortcut: {e}");
            }
            app.manage(App {
                store: Store::new(dir.join("models")),
                history: History(dir.join("transcripts")),
                dir,
                settings: Mutex::new(settings),
                dictation: Default::default(),
                recorder: Default::default(),
                file_job: Mutex::default(),
                mic_check: Mutex::default(),
                ids: AtomicU64::new(0),
            });

            if let Some(w) = app.get_webview_window("hud") {
                // it only shows things: clicks go to the app behind it
                let _ = w.set_ignore_cursor_events(true);
            }

            let menu = Menu::with_items(
                app,
                &[
                    &MenuItem::with_id(app, "dictate", "Start or Stop Dictation", true, None::<&str>)?,
                    &MenuItem::with_id(app, "open", "Open Talkpen", true, None::<&str>)?,
                    &MenuItem::with_id(app, "quit", "Quit", true, None::<&str>)?,
                ],
            )?;
            TrayIconBuilder::new()
                .icon_templated(tauri::include_image!("icons/tray.png"))
                .tooltip("Talkpen")
                .menu(&menu)
                .on_menu_event(|app, e| match e.id().as_ref() {
                    "dictate" => dictation::toggle(app),
                    "open" => show_main(app),
                    "quit" => app.exit(0),
                    _ => {}
                })
                .build(app)?;
            Ok(())
        })
        // closing the window keeps the hotkey working; Quit is in the menus
        .on_window_event(|w, e| {
            if let WindowEvent::CloseRequested { api, .. } = e
                && w.label() == "main"
            {
                api.prevent_close();
                let _ = w.hide();
            }
        })
        .invoke_handler(tauri::generate_handler![
            status, set_language, set_shortcut, ask_typing_permission, download_model, remove_model,
            start_recording, stop_recording, transcribe_file, cancel_file, list_transcripts, get_transcript,
            delete_transcript, copy_text, export, finish_onboarding, start_mic_check, stop_mic_check, open_privacy_settings
        ])
        .build(tauri::generate_context!())
        .expect("could not start")
        .run(|_app, _e| {
            #[cfg(target_os = "macos")]
            if let tauri::RunEvent::Reopen { .. } = _e {
                show_main(_app);
            }
        });
}
