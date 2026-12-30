import { useState, type ReactNode } from "react";
import { Image, Platform, ScrollView, Text, TextInput, View } from "react-native";
import { SafeAreaView } from "react-native-safe-area-context";
import Speaknib from "../modules/speaknib";
import { LANGUAGES, Languages, nameOf } from "./Languages";
import { IOS, type Setup } from "./setup";
import { Button, s, useColors } from "./ui";

export function Home(p: Setup) {
  const c = useColors();
  const [picking, setPicking] = useState(false);
  const mine = LANGUAGES.filter((l) => p.downloaded.includes(l.model.file) && p.languages.some((x) => x.lang === l.lang));
  const ready = p.language && p.allowed && p.button;

  return (
    <SafeAreaView style={[s.fill, { backgroundColor: c.page }]}>
      <ScrollView contentContainerStyle={s.page} keyboardShouldPersistTaps="handled" automaticallyAdjustKeyboardInsets>
        <View style={s.brand}>
          <Image source={require("../assets/icon.png")} style={s.logo} />
          <Text style={[s.name, { color: c.ink }]}>Speaknib</Text>
        </View>
        <Text accessibilityRole="header" style={[s.title, { color: c.ink }]}>
          {!ready ? "Talk instead of typing" : !IOS ? "Ready to listen" : p.listening ? "Listening is on" : "Start before you dictate"}
        </Text>
        <Text style={[s.text, { color: c.soft }]}>
          {IOS
            ? !ready
              ? "A keyboard with a microphone that types what you say, without internet."
              : p.listening
                ? "Go to any app, hold the globe key and choose Speaknib, then tap its yellow button. Listening ends 10 minutes after the last time you dictate."
                : "iPhone gives keyboards no microphone, so this app listens for the Speaknib keyboard. Until you tap the keyboard's yellow button, what it hears is thrown away at once."
            : ready
            ? "Open any app and tap a text box. The voice button appears above your keyboard: tap it, talk, tap again."
            : "Keep the keyboard you have. Speaknib adds a voice button above it, and works without internet."}
        </Text>

        {IOS && ready && <Button primary={!p.listening} label={p.listening ? "Stop listening" : "Start listening"} onPress={() => p.setListening(!p.listening)} />}

        <Step
          title="Language"
          done={p.language}
          detail={
            p.progress !== null
              ? `Downloading ${p.progress.name}, ${Math.round(p.progress.done * 100)}%`
              : p.language
                ? nameOf(p.lang!)
                : "A download of 30 to 40 MB, once. Then it works offline."
          }
          action={p.language ? "Add a language" : "Choose"}
          disabled={p.progress !== null}
          onPress={() => setPicking(true)}
        >
          {mine.length > 1 && (
            <>
              <View style={s.chips}>
                {mine.map((l) => (
                  <Button key={l.lang} label={l.name} primary={l.lang === p.lang} onPress={() => p.choose(l)} />
                ))}
              </View>
              <Text style={[s.small, { color: c.soft }]}>{IOS ? "While listening is on, the letters next to the keyboard's yellow button switch language too." : "The letters on the voice button switch language too."}</Text>
            </>
          )}
        </Step>
        {p.error !== "" && <Text style={[s.text, { color: c.alert }]}>{p.error}</Text>}
        <Step title="Microphone" done={p.allowed} detail={p.allowed ? "Allowed" : IOS ? "Used only while you have listening turned on." : "Used only after you tap the voice button."} action={p.allowed ? undefined : IOS ? "Continue" : "Allow"} onPress={p.allow} />
        <Step
          title={IOS ? "Keyboard" : "Voice button"}
          done={p.button}
          detail={
            p.button
              ? "On"
              : IOS
                ? "In the settings that open, tap Keyboards and switch on Speaknib. It doesn't need Full Access."
                : "Speaknib uses Android's accessibility access to see when a keyboard is open, to read the text next to your cursor, and to type your words there. It is not used in password boxes. Nothing it sees is saved or sent anywhere."
          }
          action={IOS ? (p.button ? undefined : "Open settings") : p.button ? "Settings" : "Agree and turn on"}
          onPress={() => Speaknib.openButtonSettings()}
        />
        {!IOS && !p.button && (
          <View style={s.help}>
            <Text style={[s.small, { color: c.soft }]}>
              In the settings, open Speaknib voice button (on some phones under Installed apps or Downloaded apps) and switch it on.
              {Number(Platform.Version) >= 33 && " If Android says the setting is restricted: open App info, tap the three dots at the top, choose Allow restricted settings, then try again."}
            </Text>
            {Number(Platform.Version) >= 33 && <Button label="Open App info" onPress={() => Speaknib.openAppInfo()} />}
          </View>
        )}

        <Text style={[s.label, { color: c.ink }]}>Try it here</Text>
        <TextInput
          multiline
          placeholder={IOS ? "Tap here, then choose the Speaknib keyboard" : "Tap here, then tap the voice button"}
          placeholderTextColor={c.soft}
          style={[s.input, { color: c.ink, backgroundColor: c.field, borderColor: c.line }]}
        />
        <Button label="Show the welcome again" onPress={() => p.setWelcomed(false)} />
      </ScrollView>
      {picking && <Languages current={p.lang ? [p.lang] : []} downloaded={p.downloaded} onPick={(l) => { setPicking(false); p.choose(l); }} onClose={() => setPicking(false)} />}
    </SafeAreaView>
  );
}

function Step(p: { title: string; detail: string; done: boolean; action?: string; disabled?: boolean; children?: ReactNode; onPress: () => void }) {
  const c = useColors();
  return (
    <View style={[s.step, { backgroundColor: c.panel, borderColor: c.line }]}>
      <View style={s.head}>
        <Text style={[s.label, { color: c.ink }]}>{p.title}</Text>
        {p.done && <Text style={[s.done, { color: c.soft }]}>Done</Text>}
      </View>
      <Text style={[s.text, { color: c.soft }]}>{p.detail}</Text>
      {p.children}
      {p.action && <Button label={p.action} primary={!p.done} disabled={p.disabled} onPress={p.onPress} />}
    </View>
  );
}

