//! With real speech, so only when told where it is: TINYASR_MODEL_DIR (holding en-ru-uk.tzf) and SPEAKNIB_NAMES
//! (a 16 kHz mono 16-bit wav that says "Send a message to Zameel and Rabeeh about the meeting.").

use speaknib_engine::{Heard, Io, Language, dictate, names::Names};

struct Clip {
    pcm: Vec<f32>,
    at: usize,
    cancel: bool,
    shown: usize,
}

impl Io for Clip {
    type Error = String;
    fn read(&mut self, into: &mut Vec<f32>) -> Result<Heard, String> {
        if self.at >= self.pcm.len() {
            return Ok(if self.cancel { Heard::Cancel } else { Heard::End });
        }
        let end = (self.at + 1600).min(self.pcm.len());
        into.extend_from_slice(&self.pcm[self.at..end]);
        self.at = end;
        Ok(Heard::Audio)
    }
    fn text(&mut self, _: &str, _: &str) -> Result<(), String> {
        self.shown += 1;
        Ok(())
    }
}

#[test]
fn writes_names_from_the_contacts() {
    let (Some(dir), Some(clip)) = (std::env::var_os("TINYASR_MODEL_DIR"), std::env::var_os("SPEAKNIB_NAMES")) else { return };
    let raw = std::fs::read(clip).unwrap();
    let at = raw.windows(4).position(|w| w == b"data").unwrap() + 8;
    let pcm: Vec<f32> = raw[at..].chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect();
    let model = std::path::Path::new(&dir).join("en-ru-uk.tzf").to_str().unwrap().to_string();
    let say = |among: &[&str], names: &[&str], cancel| {
        let among: Vec<Language> = among.iter().map(|l| Language { model: model.clone(), lang: l.to_string() }).collect();
        let mut clip = Clip { pcm: pcm.clone(), at: 0, cancel, shown: 0 };
        let said = dictate(&mut clip, &among, &Names::new(names)).unwrap();
        assert!(clip.shown > 0);
        said
    };
    let contacts = ["Zameel Hassan", "Rabeeh T A", "Priya Nair", "Caroline Smith", "Mohammed", "Ann", "Maria Santos", "Abdul Rahman"];
    println!("without: {:?}", say(&["en"], &[], false));
    let with = say(&["ru", "en"], &contacts, false).unwrap();
    println!("with: {with:?}");
    assert!(with.contains("Zameel"), "{with}");
    assert!(with.contains("message") && with.contains("meeting"), "{with}");
    assert_eq!(say(&["en"], &contacts, true), None);
    // names that are nothing like what was said, or that are also words, change nothing
    let plain = say(&["en"], &[], false);
    assert_eq!(say(&["en"], &["Mark", "Will", "Rose", "Andy", "Sandy", "Tom", "Beth", "Abbott", "Masha", "Wendy"], false), plain);
}
