//! Audio in: microphone or system output, as 16 kHz mono f32 chunks on a channel.

use std::sync::mpsc::{Receiver, Sender, channel};

use cpal::traits::{DeviceTrait, HostTrait, StreamTrait};
use cpal::{FromSample, SampleFormat, SizedSample, StreamConfig};
use serde::{Deserialize, Serialize};

pub const RATE: u32 = 16_000;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Source {
    Mic,
    System,
}

/// A running capture. Dropping it stops the device. Not `Send` on every platform: keep it on the thread that made it.
pub struct Capture {
    _stream: cpal::Stream,
    pub rate: u32,
    pub rx: Receiver<Vec<f32>>,
}

/// Starts capturing. Chunks are mono at the device's own `rate`: resample them off the audio thread.
pub fn capture(source: Source) -> Result<Capture, String> {
    let host = cpal::default_host();
    let (device, config) = match source {
        Source::Mic => {
            let d = host.default_input_device().ok_or("No microphone found")?;
            let c = d.default_input_config().map_err(|e| format!("Microphone: {e}"))?;
            (d, c)
        }
        Source::System => system_device(&host)?,
    };
    let (format, rate) = (config.sample_format(), config.sample_rate());
    let config: StreamConfig = config.into();
    let (tx, rx) = channel();
    let stream = match format {
        SampleFormat::F32 => build::<f32>(&device, config, tx),
        SampleFormat::I16 => build::<i16>(&device, config, tx),
        SampleFormat::I32 => build::<i32>(&device, config, tx),
        SampleFormat::U16 => build::<u16>(&device, config, tx),
        SampleFormat::U8 => build::<u8>(&device, config, tx),
        f => return Err(format!("Unsupported audio format: {f}")),
    }?;
    stream.play().map_err(|e| format!("Could not start audio: {e}"))?;
    Ok(Capture { _stream: stream, rate, rx })
}

/// macOS (14.6+) and Windows record an output device by opening it for input.
#[cfg(not(target_os = "linux"))]
fn system_device(host: &cpal::Host) -> Result<(cpal::Device, cpal::SupportedStreamConfig), String> {
    let d = host.default_output_device().ok_or("No sound output found")?;
    let c = d.default_output_config().map_err(|e| format!("System audio: {e}"))?;
    Ok((d, c))
}

/// Linux: PulseAudio and PipeWire publish each output as a "monitor" input.
#[cfg(target_os = "linux")]
fn system_device(host: &cpal::Host) -> Result<(cpal::Device, cpal::SupportedStreamConfig), String> {
    let mut inputs = host.input_devices().map_err(|e| e.to_string())?;
    let d = inputs
        .find(|d| d.id().is_ok_and(|id| id.to_string().to_lowercase().contains("monitor")))
        .ok_or("No monitor device found. In your sound settings, expose the output's monitor as an input.")?;
    let c = d.default_input_config().map_err(|e| format!("System audio: {e}"))?;
    Ok((d, c))
}

fn build<T: SizedSample>(device: &cpal::Device, config: StreamConfig, tx: Sender<Vec<f32>>) -> Result<cpal::Stream, String>
where
    f32: FromSample<T>,
{
    let channels = config.channels as usize;
    device
        .build_input_stream(
            config,
            move |data: &[T], _: &_| {
                let _ = tx.send(downmix(data.iter().map(|&s| f32::from_sample_(s)), channels));
            },
            |e| eprintln!("audio: {e}"),
            None,
        )
        .map_err(|e| format!("Could not open audio: {e}"))
}

/// Interleaved samples to mono.
pub fn downmix(samples: impl Iterator<Item = f32>, channels: usize) -> Vec<f32> {
    let (mut out, mut sum, mut n) = (Vec::new(), 0.0, 0);
    for s in samples {
        sum += s;
        n += 1;
        if n == channels {
            out.push(sum / channels as f32);
            (sum, n) = (0.0, 0);
        }
    }
    out
}

/// Streaming polyphase windowed-sinc resampler to 16 kHz.
pub struct Resampler {
    up: usize,
    down: usize,
    taps: usize,
    table: Vec<f32>, // up phases x taps
    buf: Vec<f32>,
    phase: usize,
}

impl Resampler {
    pub fn new(from: u32) -> Resampler {
        let gcd = |mut a: u32, mut b: u32| {
            while b != 0 {
                (a, b) = (b, a % b);
            }
            a
        };
        let g = gcd(from, RATE);
        let (up, down) = ((RATE / g) as usize, (from / g) as usize);
        if up == down {
            return Resampler { up, down, taps: 1, table: vec![1.0], buf: Vec::new(), phase: 0 };
        }
        let ratio = (from as f64 / RATE as f64).max(1.0);
        let half = (16.0 * ratio).ceil() as usize;
        let taps = 2 * half;
        let cutoff = 0.94 / ratio;
        let mut table = Vec::with_capacity(up * taps);
        for p in 0..up {
            let frac = p as f64 / up as f64;
            let row: Vec<f64> = (0..taps)
                .map(|i| {
                    let x = i as f64 - (half as f64 - 1.0) - frac;
                    let t = std::f64::consts::PI * x * cutoff;
                    let sinc = if t.abs() < 1e-9 { 1.0 } else { t.sin() / t };
                    let w = (std::f64::consts::PI * x / (2.0 * half as f64)).cos().powi(2);
                    sinc * w
                })
                .collect();
            let sum: f64 = row.iter().sum();
            table.extend(row.iter().map(|v| (v / sum) as f32));
        }
        // the kernel's left half before the first sample is silence
        Resampler { up, down, taps, table, buf: vec![0.0; half - 1], phase: 0 }
    }

    pub fn push(&mut self, input: &[f32]) -> Vec<f32> {
        self.buf.extend_from_slice(input);
        let mut out = Vec::with_capacity(input.len() * self.up / self.down + 1);
        let mut at = 0;
        while at + self.taps <= self.buf.len() {
            let row = &self.table[self.phase * self.taps..][..self.taps];
            out.push(row.iter().zip(&self.buf[at..]).map(|(a, b)| a * b).sum());
            self.phase += self.down;
            at += self.phase / self.up;
            self.phase %= self.up;
        }
        // a step is shorter than the kernel, so `at` never passes the end
        self.buf.drain(..at);
        out
    }

    /// The samples still inside the kernel.
    pub fn finish(&mut self) -> Vec<f32> {
        self.push(&vec![0.0; self.taps / 2])
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn tone(rate: u32, hz: f32) -> Vec<f32> {
        (0..rate).map(|i| (i as f32 * hz * std::f32::consts::TAU / rate as f32).sin()).collect()
    }
    fn rms(x: &[f32]) -> f32 {
        (x.iter().map(|v| v * v).sum::<f32>() / x.len() as f32).sqrt()
    }

    #[test]
    fn resamples_common_rates_in_any_chunking() {
        for rate in [8_000, 16_000, 22_050, 44_100, 48_000, 96_000] {
            let x = tone(rate, 440.0);
            let mut whole = Resampler::new(rate);
            let mut a = whole.push(&x);
            a.extend(whole.finish());
            let mut parts = Resampler::new(rate);
            let mut b: Vec<f32> = x.chunks(137).flat_map(|c| parts.push(c)).collect();
            b.extend(parts.finish());
            assert_eq!(a, b, "{rate}");
            assert!((a.len() as i64 - 16_000).abs() <= 2, "{rate}: {}", a.len());
            let want = tone(16_000, 440.0);
            let err: Vec<f32> = a[200..15_800].iter().zip(&want[200..]).map(|(p, q)| p - q).collect();
            assert!(rms(&err) < 0.01, "{rate}: {}", rms(&err));
        }
    }

    #[test]
    fn removes_what_16k_cannot_hold() {
        let mut r = Resampler::new(48_000);
        let y = r.push(&tone(48_000, 11_000.0));
        assert!(rms(&y[200..]) < 0.01, "{}", rms(&y[200..]));
    }
}
