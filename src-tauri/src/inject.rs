//! Text into whatever app has the focus.

use enigo::{Enigo, Keyboard, Settings};

#[cfg(target_os = "macos")]
#[link(name = "ApplicationServices", kind = "framework")]
unsafe extern "C" {
    fn AXIsProcessTrusted() -> bool;
}

/// Whether the system lets this app type into others.
pub fn allowed() -> bool {
    #[cfg(target_os = "macos")]
    // SAFETY: takes nothing, only reads this process's permission
    return unsafe { AXIsProcessTrusted() };
    #[cfg(not(target_os = "macos"))]
    true
}

/// Shows the system's permission prompt (macOS), if it is still needed.
pub fn ask() {
    let _ = Enigo::new(&Settings { open_prompt_to_get_permissions: true, ..Settings::default() });
}

pub struct Typist(Enigo);

impl Typist {
    pub fn new() -> Result<Typist, String> {
        let s = Settings { open_prompt_to_get_permissions: false, ..Settings::default() };
        Enigo::new(&s).map(Typist).map_err(|e| e.to_string())
    }

    pub fn type_text(&mut self, text: &str) -> Result<(), String> {
        self.0.text(text).map_err(|e| e.to_string())
    }
}

pub fn copy(text: &str) -> Result<(), String> {
    arboard::Clipboard::new().and_then(|mut c| c.set_text(text)).map_err(|e| e.to_string())
}
