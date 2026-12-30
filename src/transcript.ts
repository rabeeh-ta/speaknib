import type { Transcript, Word } from "./api";

/** `speaker`: whose voice it was, when voices were told apart. */
export type Line = { who: string | null; speaker?: number; start: number; end: number; text: string };

export function join(words: Word[]): string {
  let s = "";
  for (const w of words) s += (w.join || !s || s.endsWith("\n") ? "" : " ") + w.text;
  return s;
}

/** Words into lines: a line ends when someone else speaks, at a paragraph break, after a pause, or at a sentence end once it is long enough. */
export function lines(words: Word[], who: Line["who"], maxSeconds: number, speakers: string[] = [], pause = 1.2): Line[] {
  const out: Line[] = [];
  let run: Word[] = [];
  const flush = () => {
    const text = join(run).trim();
    const speaker = run[0]?.speaker;
    if (text) out.push({ who: speaker === undefined ? who : (speakers[speaker] ?? who), speaker, start: run[0].start, end: run[run.length - 1].end, text });
    run = [];
  };
  for (const w of words) {
    if (!w.text.trim()) {
      flush();
      continue;
    }
    const last = run[run.length - 1];
    if (last) {
      const length = last.end - run[0].start;
      const sentence = /[.?!。？！।؟]["'”’)]*$/.test(last.text);
      if (w.speaker !== last.speaker || w.start - last.end > pause || w.end - run[0].start > maxSeconds || (sentence && length > maxSeconds / 2)) flush();
    }
    run.push(w);
  }
  flush();
  return out;
}

export function transcriptLines(t: Transcript, maxSeconds = 30): Line[] {
  const both = t.words.length > 0 && t.system.length > 0;
  return [...lines(t.words, both ? "You" : null, maxSeconds, t.speakers), ...lines(t.system, both ? "Others" : null, maxSeconds, t.speakers)].sort(
    (a, b) => a.start - b.start,
  );
}

export function clock(s: number): string {
  const t = Math.floor(s);
  const mmss = `${String(Math.floor(t / 60) % 60).padStart(2, "0")}:${String(t % 60).padStart(2, "0")}`;
  return t >= 3600 ? `${Math.floor(t / 3600)}:${mmss}` : mmss;
}

function stamp(s: number, dot: string): string {
  const ms = Math.round(s * 1000);
  const p = (n: number, w = 2) => String(n).padStart(w, "0");
  return `${p(Math.floor(ms / 3600000))}:${p(Math.floor(ms / 60000) % 60)}:${p(Math.floor(ms / 1000) % 60)}${dot}${p(ms % 1000, 3)}`;
}

export function toText(t: Transcript): string {
  return transcriptLines(t).map((l) => (l.who ? `${l.who}: ${l.text}` : l.text)).join("\n\n") + "\n";
}

export function toSrt(t: Transcript): string {
  return transcriptLines(t, 6)
    .map((l, i) => `${i + 1}\n${stamp(l.start, ",")} --> ${stamp(l.end, ",")}\n${l.who ? `${l.who}: ` : ""}${l.text}\n`)
    .join("\n");
}

export function toVtt(t: Transcript): string {
  const cue = (l: Line) => `${stamp(l.start, ".")} --> ${stamp(l.end, ".")}\n${l.who ? `<v ${l.who}>` : ""}${l.text}\n`;
  return "WEBVTT\n\n" + transcriptLines(t, 6).map(cue).join("\n");
}
