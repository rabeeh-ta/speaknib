//! With real speech, so it only runs when told where the files are:
//! TINYASR_MODEL_DIR (holding en-ru-uk.tzf) and TINYASR_CLIPS (hello.wav, 16 kHz mono, saying the text below).

use std::path::PathBuf;
use std::sync::Arc;

#[test]
fn hears_what_was_said() {
    let (Some(dir), Some(clips)) = (std::env::var_os("TINYASR_MODEL_DIR"), std::env::var_os("TINYASR_CLIPS")) else { return };
    let raw = std::fs::read(PathBuf::from(clips).join("hello.wav")).unwrap();
    let at = raw.windows(4).position(|w| w == b"data").unwrap() + 8;
    let pcm: Vec<f32> = raw[at..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect();
    let models = Arc::new(speaknib::load(&std::fs::read(PathBuf::from(dir).join("en-ru-uk.tzf")).unwrap()).unwrap());
    // twice: a model serves one dictation after another
    for _ in 0..2 {
        let mut d = speaknib::Dictation::new(models.clone(), "en").unwrap();
        let mut early = false;
        for c in pcm.chunks(1600) {
            d.push(c);
            early |= !d.text().is_empty();
        }
        assert!(early, "text shows while speaking");
        d.finish();
        let heard: String = d.text().chars().filter(|c| c.is_alphanumeric() || *c == ' ').collect::<String>().to_lowercase();
        assert_eq!(heard, "hello this is a test of tiny speech recognition it runs fully offline on my laptop");
    }
}
