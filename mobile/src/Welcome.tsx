import { useEffect, useRef, useState } from "react";
import { AccessibilityInfo, Animated, BackHandler, Keyboard, KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, useWindowDimensions, View } from "react-native";
import { useSafeAreaInsets } from "react-native-safe-area-context";
import Speaknib from "../modules/speaknib";
import { LANGUAGES, Languages, likely, type Choice } from "./Languages";
import { IOS, type Setup } from "./setup";
import { Stage, type Scene } from "./Stage";
import { AMBER, Button, NIB, s, useColors, useStill } from "./ui";

const STEPS = ["hello", "language", "microphone", "button", "try"] as const;
type Step = (typeof STEPS)[number];
const SCENES: Record<Step, Scene> = { hello: "hello", language: "calm", microphone: "voice", button: "button", try: "calm" };

/** First run: the languages, the microphone, the voice button, and one real sentence. */
export function Welcome(p: Setup) {
  const c = useColors();
  const still = useStill();
  const inset = useSafeAreaInsets();
  const window = useWindowDimensions();
  // Android may close the app while the person is in its settings: go on with the first step not done yet
  const [step, setStep] = useState<Step>(() => (p.language ? (p.button ? "try" : "microphone") : "hello"));
  const [chosen, setChosen] = useState<Choice[]>(() => {
    const mine = [...p.languages].sort((a, b) => Number(b.lang === p.lang) - Number(a.lang === p.lang)).flatMap((l) => LANGUAGES.find((x) => x.lang === l.lang) ?? []);
    return mine.length ? mine : [likely()[0]];
  });
  const [written, setWritten] = useState(false);
  const [typing, setTyping] = useState(false);
  const level = useRef(0);
  const at = STEPS.indexOf(step);
  const go = (to: number) => setStep(STEPS[Math.max(0, Math.min(STEPS.length - 1, to))]);

  const enter = useRef(new Animated.Value(1)).current;
  useEffect(() => {
    if (still) return;
    enter.setValue(0);
    Animated.spring(enter, { toValue: 1, speed: 14, bounciness: 3, useNativeDriver: true }).start();
  }, [step, written, still, enter]);

  useEffect(() => {
    const back = BackHandler.addEventListener("hardwareBackPress", () => {
      if (at > 0) go(at - 1);
      return at > 0;
    });
    const up = Keyboard.addListener("keyboardDidShow", () => setTyping(true));
    const down = Keyboard.addListener("keyboardDidHide", () => setTyping(false));
    return () => {
      back.remove();
      up.remove();
      down.remove();
    };
  }, [at]);

  // coming back from Android's settings with the button on: nothing left to do here
  const wasOn = useRef(p.button);
  useEffect(() => {
    if (p.button && !wasOn.current) setStep((now) => (now === "button" ? "try" : now));
    wasOn.current = p.button;
  }, [p.button]);

  const finish = () => {
    setWritten(true);
    Keyboard.dismiss();
    AccessibilityInfo.announceForAccessibility("Your first sentence is typed.");
  };

  const full = Math.max(window.height * 0.42, inset.top + 210);
  return (
    <KeyboardAvoidingView behavior="padding" style={[s.fill, { backgroundColor: c.page }]}>
      <Stage scene={written && step === "try" ? "tick" : SCENES[step]} level={level} height={typing ? inset.top + 110 : full} top={inset.top} />
      <Animated.View style={[s.fill, { opacity: enter, transform: [{ translateX: enter.interpolate({ inputRange: [0, 1], outputRange: [36, 0] }) }] }]}>
        <ScrollView contentContainerStyle={w.page} keyboardShouldPersistTaps="handled">
          {step === "hello" && <Hello next={() => go(1)} />}
          {step === "language" && (
            <Language
              chosen={chosen}
              downloaded={p.downloaded}
              busy={p.progress !== null}
              onPick={(l) => setChosen((all) => (all.includes(l) ? all.filter((x) => x !== l) : [...all, l]))}
              next={() => {
                p.speak(chosen);
                go(2);
              }}
            />
          )}
          {step === "microphone" && <Microphone allowed={p.allowed} allow={p.allow} level={level} next={() => go(3)} />}
          {step === "button" && (IOS ? <KeyboardStep on={p.button} next={() => go(4)} /> : <VoiceButton on={p.button} next={() => go(4)} />)}
          {step === "try" && <Try setup={p} written={written} onWritten={finish} />}
        </ScrollView>
      </Animated.View>
      {!typing && (
        <View style={[w.foot, { paddingBottom: inset.bottom + 14 }]}>
          {p.error !== "" && step !== "language" ? (
            <View style={w.wrong}>
              <Text style={[s.small, s.fill, { color: c.alert }]}>{p.error}</Text>
              <Button label="Try again" onPress={() => p.speak(chosen)} />
            </View>
          ) : (
            p.progress !== null && (
              <View accessibilityRole="progressbar" accessibilityValue={{ min: 0, max: 100, now: Math.round(p.progress.done * 100) }}>
                <Text style={[s.small, { color: c.soft }]}>{`Downloading ${p.progress.name}, ${Math.round(p.progress.done * 100)}%${p.progress.more ? `, then ${p.progress.more} more` : ""}. You can go on.`}</Text>
                <View style={[w.track, { backgroundColor: c.line }]}>
                  <View style={[w.bar, { width: `${p.progress.done * 100}%` }]} />
                </View>
              </View>
            )
          )}
          <View style={w.nav}>
            {at > 0 ? <Link label="Back" onPress={() => go(at - 1)} /> : <View style={w.side} />}
            <View style={w.dots} accessible accessibilityLabel={`Step ${at + 1} of ${STEPS.length}`}>
              {STEPS.map((x, i) => (
                <View key={x} style={[w.dot, { backgroundColor: i <= at ? c.ink : c.line }, i === at && w.here]} />
              ))}
            </View>
            {written ? <View style={w.side} /> : <Link label="Skip" right onPress={() => (at === 0 || at === STEPS.length - 1 ? p.setWelcomed(true) : go(at + 1))} />}
          </View>
        </View>
      )}
    </KeyboardAvoidingView>
  );
}

function Title({ children, text }: { children: string; text: string }) {
  const c = useColors();
  return (
    <>
      <Text accessibilityRole="header" style={[s.title, { color: c.ink }]}>{children}</Text>
      <Text style={[s.text, { color: c.soft }]}>{text}</Text>
    </>
  );
}

function Hello({ next }: { next: () => void }) {
  return (
    <>
      <Title text={IOS ? "Speaknib is a keyboard with a microphone that types what you say. It works offline, so your voice stays on this iPhone." : "Speaknib adds a voice button above the keyboard you already use. It works offline, so your voice stays on this phone."}>Talk instead of typing</Title>
      <Button primary label="Set it up" onPress={next} />
    </>
  );
}

function Language(p: { chosen: Choice[]; downloaded: string[]; busy: boolean; onPick: (l: Choice) => void; next: () => void }) {
  const c = useColors();
  const [all, setAll] = useState(false);
  const [first] = useState(likely);
  // stays in place while choosing, and keeps what came from the full list
  const [extra, setExtra] = useState(() => p.chosen.filter((l) => !first.includes(l)));
  const missing = p.chosen.filter((l) => !p.downloaded.includes(l.model.file));
  const size = [...new Set(missing.map((l) => l.model))].reduce((sum, m) => sum + m.size, 0);
  const count = (all: Choice[]) => (all.length === 1 ? all[0].name : `${all.length} languages`);
  return (
    <>
      <Title text="Choose every language you speak. They download once, then work without internet.">What do you speak?</Title>
      <View style={w.chips}>
        {[...extra, ...first].map((l) => {
          const on = p.chosen.includes(l);
          return (
            <Pressable
              key={l.lang}
              accessibilityRole="checkbox"
              accessibilityState={{ checked: on, disabled: p.busy }}
              disabled={p.busy}
              onPress={() => p.onPick(l)}
              style={[w.chip, on ? { backgroundColor: AMBER, borderColor: "#d98f00" } : { backgroundColor: c.field, borderColor: c.line }]}
            >
              <Text style={[w.chipText, { color: on ? NIB : c.ink }]}>{l.name}</Text>
            </Pressable>
          );
        })}
        <Pressable accessibilityRole="button" disabled={p.busy} onPress={() => setAll(true)} style={[w.chip, { borderColor: "transparent" }]}>
          <Text style={[w.chipText, w.link, { color: c.ink }]}>All languages</Text>
        </Pressable>
      </View>
      <Button primary label={p.busy ? "Downloading" : !p.chosen.length ? "Choose a language" : missing.length ? `Download ${count(missing)}, ${Math.round(size / 1e6)} MB` : `Continue with ${count(p.chosen)}`} disabled={p.busy || !p.chosen.length} onPress={p.next} />
      {all && (
        <Languages
          current={p.chosen.map((l) => l.lang)}
          downloaded={p.downloaded}
          onPick={(l) => {
            if (!first.includes(l) && !extra.includes(l)) setExtra([...extra, l]);
            if (!p.chosen.includes(l)) p.onPick(l);
            setAll(false);
          }}
          onClose={() => setAll(false)}
        />
      )}
    </>
  );
}

function Microphone(p: { allowed: boolean; allow: () => void; level: { current: number }; next: () => void }) {
  const { level, allowed } = p;
  const [heard, setHeard] = useState(false);
  useEffect(() => {
    if (!allowed) return;
    let loud = 0;
    const on = Speaknib.addListener("onLevel", (e) => {
      level.current = e.level;
      // about a third of a second of voice, so that a knock on the table does not count
      if (e.level > 0.06 && ++loud === 8) setHeard(true);
    });
    Speaknib.listen();
    return () => {
      Speaknib.stopListening();
      on.remove();
      level.current = 0;
    };
  }, [allowed, level]);

  if (!allowed)
    return (
      <>
        <Title text={IOS ? "Speaknib writes down only what you say after tapping its yellow button, until you tap again." : "Speaknib listens only after you tap the voice button, and stops when you tap again."}>Let it hear you</Title>
        <Button primary label={IOS ? "Continue" : "Allow microphone"} onPress={p.allow} />
      </>
    );
  return (
    <>
      <Title text={heard ? "That line is your voice, drawn live. Nothing is recorded here." : "Watch the pen: it draws your voice."}>{heard ? "It hears you" : "Say something"}</Title>
      <Button primary={heard} label={heard ? "Continue" : "Continue anyway"} onPress={p.next} />
    </>
  );
}

function KeyboardStep({ on, next }: { on: boolean; next: () => void }) {
  if (on)
    return (
      <>
        <Title text="In any app, hold the globe key and choose Speaknib.">The keyboard is on</Title>
        <Button primary label="Continue" onPress={next} />
      </>
    );
  return (
    <>
      <Title text="In the settings that open, tap Keyboards and switch on Speaknib. It doesn't need Full Access, so leave that off.">Add the keyboard</Title>
      <Button primary label="Open settings" onPress={() => Speaknib.openButtonSettings()} />
    </>
  );
}

function VoiceButton({ on, next }: { on: boolean; next: () => void }) {
  const c = useColors();
  const [help, setHelp] = useState(false);
  const newer = Number(Platform.Version) >= 33;
  if (on)
    return (
      <>
        <Title text="It shows up whenever you type, and stays away from password boxes.">The voice button is on</Title>
        <Button primary label="Continue" onPress={next} />
      </>
    );
  return (
    <>
      <Title text="Tap it, talk, tap again. To place the button and type for you, Speaknib uses Android's accessibility access.">Add the voice button</Title>
      <Text style={[s.text, { color: c.soft }]}>
        With it, Speaknib sees when a keyboard is open and reads the text next to your cursor, only to put your words there. It is not used in password boxes. Nothing it sees is saved or sent anywhere.
      </Text>
      <Button primary label="Agree and turn on" onPress={() => Speaknib.openButtonSettings()} />
      <Text style={[s.small, { color: c.soft }]}>In the settings, open Speaknib voice button and switch it on. Some phones keep it under Installed apps or Downloaded apps.</Text>
      {newer && !help && <Link label="Android says it's restricted" left onPress={() => setHelp(true)} />}
      {newer && help && (
        <>
          <Text style={[s.small, { color: c.soft }]}>Android does this with apps from outside the Play Store. Open App info, tap the three dots at the top, choose Allow restricted settings, then come back and try again.</Text>
          <Button label="Open App info" onPress={() => Speaknib.openAppInfo()} />
        </>
      )}
    </>
  );
}

function Try({ setup: p, written, onWritten }: { setup: Setup; written: boolean; onWritten: () => void }) {
  const c = useColors();
  const [text, setText] = useState("");
  const able = p.allowed && p.button && p.language;
  const { listening, setListening } = p;
  useEffect(() => {
    if (IOS && able && !listening) setListening(true);
    // once: the person may turn it off
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [able]);
  const missing = !p.allowed ? "the microphone" : !p.button ? (IOS ? "the keyboard" : "the voice button") : !p.language && p.progress === null ? "a language" : null;
  if (written)
    return (
      <>
        <Title text={IOS ? "It works the same in other apps. Before you dictate there, tap Start listening in Speaknib." : "It works the same in WhatsApp, Gmail, your browser, and anywhere else you type."}>You just wrote that by talking</Title>
        <Text style={[w.quote, { color: c.ink }]}>{text}</Text>
        <Button primary label="Start using Speaknib" onPress={() => p.setWelcomed(true)} />
      </>
    );
  if (missing)
    return (
      <>
        <Title text={`You skipped ${missing}. You can set it up on the next screen.`}>Almost there</Title>
        <Button primary label="Continue" onPress={() => p.setWelcomed(true)} />
      </>
    );
  return (
    <>
      <Title text={p.language ? (IOS ? "Tap the box, hold the globe key and choose Speaknib. Tap its yellow button, say anything, and tap again." : "Tap the box, then the voice button. Say anything, and tap again.") : "You can try it as soon as your language is here."}>Say your first sentence</Title>
      <TextInput
        multiline
        editable={p.language}
        value={text}
        placeholder="Tap here"
        placeholderTextColor={c.soft}
        onChangeText={(now) => {
          // several words at once: spoken, not typed
          const spoken = now.length > text.length && now.slice(text.length).trim().includes(" ");
          setText(now);
          if (spoken) onWritten();
        }}
        style={[s.input, { minHeight: 96, color: c.ink, backgroundColor: c.field, borderColor: c.line }]}
      />
    </>
  );
}

function Link(p: { label: string; left?: boolean; right?: boolean; onPress: () => void }) {
  const c = useColors();
  return (
    <Pressable accessibilityRole="button" onPress={p.onPress} style={[w.side, p.right && { alignItems: "flex-end" }, p.left && { width: "auto", alignSelf: "flex-start" }]}>
      <Text style={[w.chipText, p.left && w.link, { color: c.soft }]}>{p.label}</Text>
    </Pressable>
  );
}

const w = StyleSheet.create({
  page: { padding: 24, paddingTop: 28, gap: 12 },
  chips: { flexDirection: "row", flexWrap: "wrap", gap: 8, marginVertical: 4 },
  chip: { minHeight: 48, justifyContent: "center", paddingHorizontal: 16, borderRadius: 24, borderWidth: 1 },
  chipText: { fontSize: 16, fontWeight: "500" },
  link: { textDecorationLine: "underline" },
  quote: { fontSize: 20, lineHeight: 28, fontWeight: "500", borderLeftWidth: 4, borderLeftColor: AMBER, paddingLeft: 14, marginVertical: 6 },
  foot: { paddingHorizontal: 24, paddingTop: 8, gap: 10 },
  wrong: { flexDirection: "row", alignItems: "center", gap: 12 },
  track: { height: 6, borderRadius: 3, marginTop: 6, overflow: "hidden" },
  bar: { height: 6, borderRadius: 3, backgroundColor: AMBER },
  nav: { flexDirection: "row", alignItems: "center", justifyContent: "space-between" },
  side: { width: 72, minHeight: 48, justifyContent: "center" },
  dots: { flexDirection: "row", gap: 6 },
  dot: { width: 7, height: 7, borderRadius: 4 },
  here: { width: 22 },
});
