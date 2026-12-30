import { useCallback, useEffect, useState } from "react";
import { AppState, PermissionsAndroid, Platform } from "react-native";
import Speaknib from "../modules/speaknib";
import catalog from "./generated/catalog.json";
import type { Choice } from "./Languages";

export const IOS = Platform.OS === "ios";
const microphone = PermissionsAndroid.PERMISSIONS?.RECORD_AUDIO;

/** What is set up, and the ways to set up the rest. */
export function useSetup() {
  const [state, setState] = useState(() => Speaknib.state());
  const [allowed, setAllowed] = useState(false);
  const [progress, setProgress] = useState<number | null>(null);
  const [error, setError] = useState("");

  const refresh = useCallback(() => {
    const now = Speaknib.state();
    setState(now);
    if (IOS) setAllowed(now.microphone === true);
    else PermissionsAndroid.check(microphone).then(setAllowed);
  }, []);

  useEffect(() => {
    refresh();
    // permissions change in Android's settings, while this app is behind them
    const app = AppState.addEventListener("change", (s) => s === "active" && refresh());
    const download = Speaknib.addListener("onProgress", (e) => setProgress(e.done));
    const session = IOS ? Speaknib.addListener("onSession", refresh) : null;
    return () => {
      session?.remove();
      app.remove();
      download.remove();
    };
  }, [refresh]);

  const choose = async ({ model, lang }: Choice) => {
    setError("");
    try {
      if (!Speaknib.state().downloaded.includes(model.file)) {
        setProgress(0);
        const url = `https://huggingface.co/TelegramMessenger/TinyASR/resolve/${catalog.revision}/models/${model.file}.gz`;
        await Speaknib.download(model.file, url, model.size, model.sha256);
      }
      Speaknib.choose(model.file, lang);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setProgress(null);
      refresh();
    }
  };

  const allow = async () => {
    if (IOS) {
      // iOS asks once: after a no, only its settings can change it
      if (!(await Speaknib.requestMicrophone())) Speaknib.openAppInfo();
      return refresh();
    }
    const answer = await PermissionsAndroid.request(microphone);
    if (answer === PermissionsAndroid.RESULTS.NEVER_ASK_AGAIN) Speaknib.openAppInfo();
    refresh();
  };

  /** iOS only. */
  const session = async (on: boolean) => {
    setError("");
    try {
      await (on ? Speaknib.startSession() : Speaknib.endSession());
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    }
    refresh();
  };

  const setWelcomed = (done: boolean) => {
    Speaknib.setWelcomed(done);
    refresh();
  };

  const language = state.lang !== null && state.model !== null && state.downloaded.includes(state.model);
  return { ...state, language, allowed, progress, error, choose, allow, setWelcomed, listening: typeof state.session === "number", setListening: session };
}

export type Setup = ReturnType<typeof useSetup>;
