import { requireNativeModule, type NativeModule } from "expo";

export type Spoken = { model: string; lang: string };
export type State = { /** Every language the person speaks, downloaded or not. */ languages: Spoken[]; button: boolean; model: string | null; lang: string | null; downloaded: string[]; welcomed: boolean; /** iOS only. */ microphone?: boolean; /** iOS only: when the listening session ends by itself, in ms since 1970. */ session?: number | null };

declare class Speaknib extends NativeModule<{ onProgress(e: { file: string; done: number }): void; onLevel(e: { level: number }): void; onSession(): void }> {
  state(): State;
  download(file: string, url: string, size: number, sha256: string): Promise<void>;
  /** The language to listen for. Adds it to the languages if it is new. */
  choose(model: string, lang: string): void;
  setLanguages(all: Spoken[]): void;
  setWelcomed(done: boolean): void;
  /** Reports how loud it is, in onLevel, until stopListening. Does nothing without the microphone permission. */
  listen(): void;
  stopListening(): void;
  /** iOS only. */
  requestMicrophone(): Promise<boolean>;
  /** iOS only: the app keeps the microphone, so that the keyboard can ask it to listen. */
  startSession(): Promise<void>;
  endSession(): Promise<void>;
  openButtonSettings(): void;
  openAppInfo(): void;
}

export default requireNativeModule<Speaknib>("Speaknib");
