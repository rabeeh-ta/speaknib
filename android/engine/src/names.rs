//! The user's names (contacts and own words), and which of them may have just been said.
//!
//! The engine can lean towards a few dozen phrases, and people have hundreds of contacts: only the names that sound like
//! the words heard are passed on. Leaning towards all of them would also turn ordinary words into names.

/// The engine takes 64 at most.
const MOST: usize = 24;
/// Less alike than this is another word.
const ALIKE: f32 = 0.7;

pub struct Names(Vec<(String, Vec<char>)>);

impl Names {
    /// Full names are cut into their parts: people say either.
    pub fn new<S: AsRef<str>>(names: impl IntoIterator<Item = S>) -> Names {
        let mut all: Vec<(String, Vec<char>)> = Vec::new();
        for name in names {
            for part in name.as_ref().split(|c: char| !c.is_alphabetic() && !matches!(c, '\'' | '’' | '-')) {
                let part = part.trim_matches(|c: char| !c.is_alphabetic());
                if part.chars().count() >= 3 {
                    all.push((part.into(), sound(part)));
                }
            }
        }
        all.sort();
        all.dedup_by(|a, b| a.0 == b.0);
        Names(all)
    }

    /// Those that sound like something in `text`, the most alike first.
    pub fn near(&self, text: &str) -> Vec<&str> {
        if self.0.is_empty() {
            return Vec::new();
        }
        let words: Vec<Vec<char>> = text.split_whitespace().map(sound).filter(|w| !w.is_empty()).collect();
        // an unknown name is often written as two or three short words
        let heard: Vec<Vec<char>> = (1..=3).flat_map(|n| words.windows(n).map(|w| w.concat())).collect();
        let mut near: Vec<(f32, &str)> = self
            .0
            .iter()
            .filter_map(|(name, s)| {
                let best = heard.iter().map(|h| alike(h, s)).fold(0.0, f32::max);
                (best >= ALIKE).then_some((best, name.as_str()))
            })
            .collect();
        near.sort_by(|a, b| b.0.total_cmp(&a.0).then(a.1.cmp(b.1)));
        near.into_iter().take(MOST).map(|(_, n)| n).collect()
    }
}

/// Letters that sound alike in Latin spelling become one, and doubled ones single. Other scripts stay as they are.
fn sound(word: &str) -> Vec<char> {
    let w = word.to_lowercase();
    let w = [("ph", "f"), ("ck", "k"), ("sh", "s"), ("th", "t"), ("ee", "i"), ("oo", "u"), ("kh", "k"), ("gh", "g"), ("dh", "d"), ("zh", "s"), ("ou", "u"), ("ea", "i")]
        .iter()
        .fold(w, |w, (a, b)| w.replace(a, b));
    let mut out: Vec<char> = Vec::new();
    for c in w.chars().filter(|c| c.is_alphabetic()) {
        let c = match c {
            'c' | 'q' => 'k',
            'z' => 's',
            'y' => 'i',
            'w' => 'v',
            'á' | 'à' | 'â' | 'ä' | 'ã' | 'å' => 'a',
            'é' | 'è' | 'ê' | 'ë' => 'e',
            'í' | 'ì' | 'î' | 'ï' => 'i',
            'ó' | 'ò' | 'ô' | 'ö' | 'õ' | 'ø' => 'o',
            'ú' | 'ù' | 'û' | 'ü' => 'u',
            c => c,
        };
        if out.last() != Some(&c) {
            out.push(c);
        }
    }
    out
}

/// 1 for the same, 0 for nothing in common: edits, where swapping a vowel for another costs half.
fn alike(a: &[char], b: &[char]) -> f32 {
    let most = a.len().max(b.len());
    if most == 0 || a.len().abs_diff(b.len()) * 2 > most {
        return 0.0;
    }
    let vowel = |c: char| matches!(c, 'a' | 'e' | 'i' | 'o' | 'u');
    let mut row: Vec<f32> = (0..=b.len()).map(|j| j as f32).collect();
    for (i, &x) in a.iter().enumerate() {
        let mut before = row[0];
        row[0] = i as f32 + 1.0;
        for (j, &y) in b.iter().enumerate() {
            let swap = if x == y { 0.0 } else if vowel(x) && vowel(y) { 0.5 } else { 1.0 };
            let best = (before + swap).min(row[j] + 1.0).min(row[j + 1] + 1.0);
            before = std::mem::replace(&mut row[j + 1], best);
        }
    }
    1.0 - row[b.len()] / most as f32
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn finds_names_by_sound() {
        let n = Names::new(["Zameel Hassan", "Rabeeh", "Priya Nair", "Caroline", "Bob 2 (work)"]);
        assert_eq!(n.near("message to Zamil")[0], "Zameel");
        assert_eq!(n.near("ask Rabbi about it").first(), Some(&"Rabeeh"));
        assert!(n.near("tell Pria").contains(&"Priya"));
        assert!(n.near("the weather is quite good today").is_empty());
        assert!(n.near("").is_empty());
    }

    #[test]
    fn takes_any_text() {
        let n = Names::new(["", "  ", "李雷", "محمد علي", "🙂🙂🙂", "O'Brien"]);
        n.near("محمد 🙂 o'brien");
        assert_eq!(n.near("obrien"), ["O'Brien"]);
    }
}
