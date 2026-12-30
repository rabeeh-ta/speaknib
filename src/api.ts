import { invoke } from "@tauri-apps/api/core";

export type Word = { text: string; start: number; end: number; join: boolean };
export type Source = "mic" | "system";
export type Model = { file: string; name: string; langs: string[]; size: number; ready: boolean };
export type Status = {
  settings: { model: string; lang: string; shortcut: string; onboarded: boolean };
  /** "macos", "windows" or "linux" */
  platform: string;
  can_type: boolean;
  shortcut_ok: boolean;
  models: Model[];
};
export type Transcript = { id: string; title: string; created: number; lang: string; words: Word[]; system: Word[] };
export type Summary = { id: string; title: string; created: number; preview: string };
export type RecordMsg =
  | { type: "commit" | "partial"; source: Source; words: Word[] }
  | { type: "level"; source: Source; value: number }
  | { type: "error"; source: Source; message: string }
  | { type: "done"; id: string | null };

export const api = {
  status: () => invoke<Status>("status"),
  setLanguage: (model: string, lang: string) => invoke("set_language", { model, lang }),
  setShortcut: (shortcut: string) => invoke("set_shortcut", { shortcut }),
  finishOnboarding: () => invoke("finish_onboarding"),
  startMicCheck: () => invoke("start_mic_check"),
  stopMicCheck: () => invoke("stop_mic_check"),
  openPrivacy: (pane: "microphone" | "accessibility") => invoke("open_privacy_settings", { pane }),
  askTyping: () => invoke("ask_typing_permission"),
  download: (file: string) => invoke("download_model", { file }),
  removeModel: (file: string) => invoke("remove_model", { file }),
  startRecording: (sources: Source[]) => invoke("start_recording", { sources }),
  stopRecording: () => invoke("stop_recording"),
  transcribeFile: (path: string) => invoke<string | null>("transcribe_file", { path }),
  cancelFile: () => invoke("cancel_file"),
  list: () => invoke<Summary[]>("list_transcripts"),
  get: (id: string) => invoke<Transcript>("get_transcript", { id }),
  remove: (id: string) => invoke("delete_transcript", { id }),
  copy: (text: string) => invoke("copy_text", { text }),
  export: (name: string, text: string) => invoke<boolean>("export", { name, text }),
};

const names = new Intl.DisplayNames(["en"], { type: "language" });
/** "en" -> "English". The models' own codes ("no-Bokmål", "sr_latn") are not all valid tags: those keep their suffix. */
export function langName(code: string): string {
  try {
    return names.of(code.replace("_", "-")) ?? code;
  } catch {
    const [base, ...rest] = code.split(/[-_]/);
    try {
      return `${names.of(base)} (${rest.join(" ")})`;
    } catch {
      return code;
    }
  }
}
