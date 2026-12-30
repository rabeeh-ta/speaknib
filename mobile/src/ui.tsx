import { useEffect, useState } from "react";
import { AccessibilityInfo, Pressable, StyleSheet, Text, useColorScheme } from "react-native";

export const AMBER = "#ffb627";
export const NIB = "#1d2433";
const light = { ink: "#161616", soft: "#5a5a5a", page: "#ffffff", panel: "#f6f6f6", line: "#e2e2e2", field: "#ffffff", alert: "#b52a18" };
const dark: typeof light = { ink: "#f2f2f2", soft: "#a8a8a8", page: "#121212", panel: "#1c1c1c", line: "#2e2e2e", field: "#262626", alert: "#ff8f7d" };
export const useColors = () => (useColorScheme() === "dark" ? dark : light);

/** Whether the phone is set to remove animations. */
export function useStill() {
  const [still, setStill] = useState(false);
  useEffect(() => {
    AccessibilityInfo.isReduceMotionEnabled().then(setStill);
    const on = AccessibilityInfo.addEventListener("reduceMotionChanged", setStill);
    return () => on.remove();
  }, []);
  return still;
}

export function Button(p: { label: string; primary?: boolean; disabled?: boolean; onPress: () => void }) {
  const c = useColors();
  return (
    <Pressable
      accessibilityRole="button"
      disabled={p.disabled}
      onPress={p.onPress}
      style={({ pressed }) => [
        s.button,
        p.primary ? { backgroundColor: AMBER, borderColor: "#d98f00" } : { backgroundColor: c.field, borderColor: c.line },
        (pressed || p.disabled) && s.dim,
      ]}
    >
      <Text style={[s.buttonText, { color: p.primary ? NIB : c.ink }]}>{p.label}</Text>
    </Pressable>
  );
}

export const s = StyleSheet.create({
  chips: { flexDirection: "row", flexWrap: "wrap", gap: 8 },
  fill: { flex: 1 },
  page: { padding: 20, gap: 14, paddingBottom: 60 },
  brand: { flexDirection: "row", alignItems: "center", gap: 10, marginBottom: 10 },
  logo: { width: 32, height: 32, borderRadius: 8 },
  name: { fontSize: 18, fontWeight: "700" },
  title: { fontSize: 32, lineHeight: 37, fontWeight: "800", letterSpacing: -0.5 },
  text: { fontSize: 16, lineHeight: 23 },
  small: { fontSize: 14, lineHeight: 20 },
  label: { fontSize: 17, fontWeight: "700" },
  step: { padding: 16, gap: 8, borderWidth: 1, borderRadius: 16 },
  head: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  done: { fontSize: 14, fontWeight: "600" },
  help: { gap: 10, paddingHorizontal: 4 },
  button: { alignSelf: "flex-start", minHeight: 48, justifyContent: "center", paddingHorizontal: 20, borderWidth: 1, borderRadius: 13, marginTop: 4 },
  buttonText: { fontSize: 16, fontWeight: "600" },
  dim: { opacity: 0.55 },
  input: { minHeight: 120, padding: 14, borderWidth: 1, borderRadius: 13, fontSize: 17, lineHeight: 24, textAlignVertical: "top" },
  top: { flexDirection: "row", alignItems: "center", gap: 10, padding: 16 },
  search: { flex: 1, minHeight: 48, paddingHorizontal: 14, borderWidth: 1, borderRadius: 13, fontSize: 16, marginTop: 4 },
  row: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", gap: 12, minHeight: 54, paddingHorizontal: 20, borderBottomWidth: StyleSheet.hairlineWidth },
  rowText: { fontSize: 17, flexShrink: 1 },
});
