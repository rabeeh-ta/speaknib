import { useState } from "react";
import { FlatList, I18nManager, Modal, Pressable, Text, TextInput, View } from "react-native";
import { SafeAreaProvider, SafeAreaView } from "react-native-safe-area-context";
import catalog from "./generated/catalog.json";
import names from "./generated/names.json";
import { Button, s, useColors } from "./ui";

export type Model = (typeof catalog.models)[number];
export type Choice = { model: Model; lang: string; name: string };
export const nameOf = (code: string) => (names as Record<string, string>)[code] ?? code;
export const LANGUAGES: Choice[] = catalog.models
  .flatMap((model) => model.langs.map((lang) => ({ model, lang, name: nameOf(lang) })))
  // Bengali comes in a model of its own and in a shared one: the first is enough
  .filter((l, i, all) => all.findIndex((o) => o.lang === l.lang) === i)
  .sort((a, b) => a.name.localeCompare(b.name));

/** The phone's own language first, then widely spoken ones. */
export function likely(): Choice[] {
  const phone = (I18nManager.getConstants().localeIdentifier ?? "en").split(/[-_]/)[0];
  return [phone, "en", "ml", "hi", "ar", "es", "fr", "pt", "de"]
    .map((code) => LANGUAGES.find((l) => l.lang === code) ?? LANGUAGES.find((l) => l.lang.startsWith(`${code}-`)))
    .filter((l, i, all): l is Choice => l !== undefined && all.indexOf(l) === i)
    .slice(0, 7);
}

export function Languages(p: { current: string[]; downloaded: string[]; onPick: (choice: Choice) => void; onClose: () => void }) {
  const c = useColors();
  const [find, setFind] = useState("");
  const shown = LANGUAGES.filter((l) => l.name.toLowerCase().includes(find.trim().toLowerCase()));
  return (
    <Modal animationType="slide" onRequestClose={p.onClose}>
      <SafeAreaProvider>
        <SafeAreaView style={[s.fill, { backgroundColor: c.page }]}>
          <View style={s.top}>
            <TextInput
              accessibilityLabel="Find a language"
              autoCorrect={false}
              placeholder="Find a language"
              placeholderTextColor={c.soft}
              value={find}
              onChangeText={setFind}
              style={[s.search, { color: c.ink, backgroundColor: c.field, borderColor: c.line }]}
            />
            <Button label="Close" onPress={p.onClose} />
          </View>
          <FlatList
            data={shown}
            keyExtractor={(l) => l.lang}
            keyboardShouldPersistTaps="handled"
            ListEmptyComponent={<Text style={[s.text, s.row, { color: c.soft }]}>No language with that name.</Text>}
            renderItem={({ item: l }) => (
              <Pressable accessibilityRole="button" accessibilityState={{ selected: p.current.includes(l.lang) }} onPress={() => p.onPick(l)} style={({ pressed }) => [s.row, { borderColor: c.line }, pressed && { backgroundColor: c.panel }]}>
                <Text style={[s.rowText, { color: c.ink, fontWeight: p.current.includes(l.lang) ? "700" : "400" }]}>{l.name}</Text>
                <Text style={[s.small, { color: c.soft }]}>{p.downloaded.includes(l.model.file) ? "Downloaded" : `${Math.round(l.model.size / 1e6)} MB`}</Text>
              </Pressable>
            )}
          />
        </SafeAreaView>
      </SafeAreaProvider>
    </Modal>
  );
}

