//! Who spoke: each sentence gets a voiceprint while it is heard, and at the end similar voiceprints become one speaker.
//! Only voiceprints are kept, never the audio, and they go when the recording ends.

use std::sync::Arc;

use rustfft::{Fft, FftPlanner, num_complex::Complex};
use tract_onnx::prelude::*;

use crate::audio::RATE;
use crate::live::Word;

/// The model hears this much at a time.
const WINDOW: usize = RATE as usize * 3 / 2;
const LEN: usize = 400;
const SHIFT: usize = 160;
const FFT: usize = 512;
const BINS: usize = 80;
const FRAMES: usize = (WINDOW - LEN) / SHIFT + 1;

/// Voices less alike than this are different people.
const SAME: f32 = 0.54;
/// A piece shorter than this says too little about the voice to make a new speaker.
const CLEAR: f32 = 1.2;
/// Someone who said less than this in all is taken for a misheard one of the others.
const LEAST: f32 = 2.5;

type Print = Vec<f32>;

pub struct Voices {
    model: Arc<TypedRunnableModel>,
    fft: Arc<dyn Fft<f32>>,
    window: Vec<f32>,
    /// Per bin: its first FFT bin and the weights from there.
    mel: Vec<(usize, Vec<f32>)>,
}

impl Voices {
    pub fn load(onnx: &[u8]) -> Result<Voices, String> {
        let model = (|| {
            tract_onnx::onnx()
                .model_for_read(&mut &onnx[..])?
                .with_input_fact(0, f32::fact([1, FRAMES, BINS]).into())?
                .into_optimized()?
                .into_runnable()
        })()
        .map_err(|e: TractError| format!("speaker model: {e}"))?;
        let mel_of = |hz: f32| 1127.0 * (1.0 + hz / 700.0).ln();
        let (lo, hi) = (mel_of(20.0), mel_of(RATE as f32 / 2.0));
        let step = (hi - lo) / (BINS + 1) as f32;
        let mel = (0..BINS)
            .map(|b| {
                let left = lo + b as f32 * step;
                let w = |k: usize| {
                    let x = (mel_of(k as f32 * RATE as f32 / FFT as f32) - left) / step;
                    x.min(2.0 - x).max(0.0)
                };
                let first = (0..FFT / 2).find(|&k| w(k) > 0.0).unwrap_or(0);
                (first, (first..FFT / 2).map(w).take_while(|&w| w > 0.0).collect())
            })
            .collect();
        Ok(Voices {
            model,
            fft: FftPlanner::new().plan_fft_forward(FFT),
            window: (0..LEN).map(|i| 0.54 - 0.46 * (std::f32::consts::TAU * i as f32 / (LEN - 1) as f32).cos()).collect(),
            mel,
        })
    }

    /// Kaldi's log-mel filterbank as WeSpeaker trains with: Hamming window, 16-bit scale, mean removed.
    fn features(&self, pcm: &[f32]) -> Vec<f32> {
        let mut out = Vec::with_capacity(FRAMES * BINS);
        let mut buf = vec![Complex::default(); FFT];
        for f in 0..FRAMES {
            let x = &pcm[f * SHIFT..f * SHIFT + LEN];
            let mean = x.iter().sum::<f32>() / LEN as f32;
            buf.fill(Complex::default());
            for i in 0..LEN {
                let (now, before) = (x[i] - mean, x[i.max(1) - 1] - mean);
                buf[i].re = (now - 0.97 * before) * self.window[i] * 32768.0;
            }
            self.fft.process(&mut buf);
            for (first, w) in &self.mel {
                let e: f32 = w.iter().zip(&buf[*first..]).map(|(w, c)| w * c.norm_sqr()).sum();
                out.push(e.max(f32::EPSILON).ln());
            }
        }
        for b in 0..BINS {
            let mean = (0..FRAMES).map(|f| out[f * BINS + b]).sum::<f32>() / FRAMES as f32;
            (0..FRAMES).for_each(|f| out[f * BINS + b] -= mean);
        }
        out
    }

    fn print(&self, pcm: &[f32]) -> Option<Print> {
        if pcm.len() < RATE as usize / 5 {
            return None;
        }
        // a short piece is repeated to fill the window; a long one is heard in overlapping windows
        let last = pcm.len().saturating_sub(WINDOW);
        let n = last.div_ceil(WINDOW / 2) + 1;
        let mut sum: Print = Vec::new();
        for i in 0..n {
            let at = if n == 1 { 0 } else { last * i / (n - 1) };
            let x: Vec<f32> = pcm[at..].iter().cycle().take(WINDOW).copied().collect();
            let t = tract_ndarray::Array3::from_shape_vec((1, FRAMES, BINS), self.features(&x)).ok()?;
            let out = self.model.run(tvec!(t.into_tensor().into())).ok()?;
            let e = unit(out[0].to_plain_array_view::<f32>().ok()?.iter().copied().collect());
            if sum.is_empty() { sum = e } else { sum.iter_mut().zip(e).for_each(|(a, b)| *a += b) }
        }
        Some(unit(sum))
    }
}

fn unit(mut v: Print) -> Print {
    let n = v.iter().map(|x| x * x).sum::<f32>().sqrt().max(1e-9);
    v.iter_mut().for_each(|x| *x /= n);
    v
}

fn alike(a: &[f32], b: &[f32]) -> f32 {
    a.iter().zip(b).map(|(a, b)| a * b).sum()
}

struct Piece {
    words: usize,
    seconds: f32,
    print: Option<Print>,
}

/// One track being heard.
pub struct Listener {
    voices: Arc<Voices>,
    /// Audio not yet matched with words, and where it starts.
    pcm: Vec<f32>,
    from: usize,
    pieces: Vec<Piece>,
}

impl Listener {
    pub fn new(voices: Arc<Voices>) -> Listener {
        Listener { voices, pcm: Vec::new(), from: 0, pieces: Vec::new() }
    }

    pub fn hear(&mut self, pcm: &[f32]) {
        self.pcm.extend_from_slice(pcm);
    }

    /// Final words, in order, whose audio has been heard.
    pub fn said(&mut self, words: &[Word]) {
        let mut start = 0;
        for i in 0..words.len() {
            let w = &words[i];
            let ends = match words.get(i + 1) {
                None => true,
                Some(next) => {
                    let sentence = w.text.trim_end().ends_with(['.', '?', '!', '。', '？', '！', '।', '؟']);
                    sentence || next.start - w.end > 0.35 || next.end - words[start].start > 4.0
                }
            };
            if ends {
                self.piece(&words[start..=i]);
                start = i + 1;
            }
        }
        // sentences arrive in order: audio before the last word is done with
        if let Some(w) = words.last() {
            let done = (sample(w.end).saturating_sub(self.from)).min(self.pcm.len());
            self.pcm.drain(..done);
            self.from += done;
        }
    }

    fn piece(&mut self, words: &[Word]) {
        let (a, b) = (words[0].start, words[words.len() - 1].end);
        let at = |s: f32| sample(s).saturating_sub(self.from).min(self.pcm.len());
        let print = self.pcm.get(at(a)..at(b)).and_then(|x| self.voices.print(x));
        self.pieces.push(Piece { words: words.len(), seconds: (b - a).max(0.0), print });
    }

    /// The speaker of every word, numbered from 0 as they first speak.
    pub fn finish(self) -> Vec<u16> {
        let ids = group(&self.pieces);
        self.pieces.iter().zip(ids).flat_map(|(p, id)| std::iter::repeat_n(id, p.words)).collect()
    }

    /// Marks the words with their speakers, if there are several. Returns how many.
    pub fn mark(self, words: &mut [Word]) -> usize {
        let ids = self.finish();
        let n = ids.iter().max().map_or(0, |&m| m as usize + 1);
        if n > 1 {
            words.iter_mut().zip(ids).for_each(|(w, id)| w.speaker = Some(id));
        }
        n
    }
}

fn sample(seconds: f32) -> usize {
    (seconds.max(0.0) * RATE as f32) as usize
}

struct Group {
    sum: Print,
    seconds: f32,
    pieces: Vec<usize>,
}

fn group(pieces: &[Piece]) -> Vec<u16> {
    let mut groups: Vec<Group> = pieces
        .iter()
        .enumerate()
        .filter(|(_, p)| p.seconds >= CLEAR)
        .filter_map(|(i, p)| Some(Group { sum: p.print.as_ref()?.iter().map(|x| x * p.seconds).collect(), seconds: p.seconds, pieces: vec![i] }))
        .collect();
    // the two most alike become one, until none are alike enough
    let score = |a: &Group, b: &Group| alike(&a.sum, &b.sum) / (alike(&a.sum, &a.sum) * alike(&b.sum, &b.sum)).sqrt().max(1e-9);
    let near = |groups: &mut Vec<Group>, least: f32, small: f32| loop {
        let mut best = (least, 0, 0);
        for i in 0..groups.len() {
            for j in i + 1..groups.len() {
                if groups[i].seconds.min(groups[j].seconds) < small {
                    let s = score(&groups[i], &groups[j]);
                    if s > best.0 {
                        best = (s, i, j);
                    }
                }
            }
        }
        if best.2 == 0 {
            break;
        }
        let b = groups.remove(best.2);
        let a = &mut groups[best.1];
        a.sum.iter_mut().zip(&b.sum).for_each(|(x, y)| *x += y);
        a.seconds += b.seconds;
        a.pieces.extend(b.pieces);
    };
    near(&mut groups, SAME, f32::INFINITY);
    near(&mut groups, -1.0, LEAST);
    if groups.len() < 2 {
        return vec![0; pieces.len()];
    }

    let mut ids: Vec<Option<usize>> = vec![None; pieces.len()];
    for (g, group) in groups.iter().enumerate() {
        group.pieces.iter().for_each(|&i| ids[i] = Some(g));
    }
    let centres: Vec<Print> = groups.into_iter().map(|g| unit(g.sum)).collect();
    for i in 0..pieces.len() {
        if ids[i].is_none() {
            // too short to be sure of: the neighbours count as well as the voice
            let by = |k: Option<usize>| k.and_then(|k| ids.get(k).copied().flatten());
            let (before, after) = (by(i.checked_sub(1)), by(Some(i + 1)));
            let fit = |g: usize| {
                let voice = pieces[i].print.as_ref().map_or(0.0, |p| alike(p, &centres[g]));
                voice + 0.1 * ((before == Some(g)) as u8 + (after == Some(g)) as u8) as f32
            };
            ids[i] = (0..centres.len()).max_by(|&a, &b| fit(a).total_cmp(&fit(b)));
        }
    }
    let mut order: Vec<usize> = Vec::new();
    ids.into_iter()
        .map(|g| {
            let g = g.unwrap_or(0);
            let n = order.iter().position(|&o| o == g).unwrap_or_else(|| {
                order.push(g);
                order.len() - 1
            });
            n as u16
        })
        .collect()
}
