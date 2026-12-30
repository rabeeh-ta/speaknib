import { useEffect, useRef, useState, type RefObject } from "react";
import { StyleSheet, Text, View } from "react-native";
import Svg, { Circle, G, Path } from "react-native-svg";
import { IOS } from "./setup";
import { AMBER, NIB, useStill } from "./ui";

export type Scene = "hello" | "calm" | "voice" | "button" | "tick";
type Point = { x: number; y: number };

/** Pixels per second that the paper moves under the pen. */
const PAPER = 150;
const NIB_SCALE = 0.21;

/** The amber top of the welcome: the nib of the logo, writing one line that goes on through all the steps. */
export function Stage({ scene, level, height, top }: { scene: Scene; level: RefObject<number>; height: number; top: number }) {
  const [width, setWidth] = useState(0);
  return (
    <View style={[st.stage, { height }]} onLayout={(e) => setWidth(e.nativeEvent.layout.width)} accessibilityElementsHidden importantForAccessibility="no-hide-descendants">
      {width > 0 && (scene === "button" ? <Demo top={top} /> : <Pen key={scene === "tick" ? "tick" : "line"} scene={scene} level={level} width={width} height={height} top={top} />)}
    </View>
  );
}

function Pen({ scene, level, width, height, top }: { scene: Scene; level: RefObject<number>; width: number; height: number; top: number }) {
  const still = useStill();
  const [, draw] = useState(0);
  const now = useRef({ scene, width, height });
  now.current = { scene, width, height };
  const pen = useRef({ line: [] as Point[], time: 0, phase: 0, loud: 0 });

  useEffect(() => {
    if (still) return;
    let last = 0;
    let id = requestAnimationFrame(function frame(t) {
      const dt = last ? Math.min(0.05, (t - last) / 1000) : 0;
      last = t;
      const p = pen.current;
      p.time += dt;
      if (now.current.scene !== "tick") {
        const loud = loudness(now.current.scene, p.time, level.current ?? 0);
        // rises with a voice at once, and sinks slowly
        p.loud += (loud - p.loud) * Math.min(1, dt * (loud > p.loud ? 22 : 6));
        p.phase += dt * (10 + 9 * p.loud);
        for (const q of p.line) q.x -= PAPER * dt;
        while (p.line.length > 1 && p.line[1].x < 0) p.line.shift();
        p.line.push({ x: 0.6 * now.current.width, y: wave(p.phase, p.loud) });
      }
      draw((n) => n + 1);
      if (now.current.scene !== "tick" || p.time < 1.2) id = requestAnimationFrame(frame);
    });
    return () => cancelAnimationFrame(id);
  }, [still, level]);

  const middle = top + (height - top) * 0.62;
  const reach = (height - top) * 0.3;
  let line: Point[];
  if (scene === "tick") {
    const room = height - top;
    const corners = [[0.3, 0.62], [0.42, 0.84], [0.62, 0.52]].map(([x, y]) => ({ x: x * width, y: top + y * room }));
    line = along(corners, still ? 1 : ease(Math.min(1, pen.current.time / 0.8)));
  } else if (still) {
    line = Array.from({ length: 60 }, (_, i) => ({ x: (i / 59) * 0.6 * width, y: middle + reach * wave(i / 3, 0.5 * Math.sin((i / 59) * Math.PI)) }));
  } else line = pen.current.line.map((q) => ({ x: q.x, y: middle + reach * q.y }));

  const tip = line.at(-1) ?? { x: 0.6 * width, y: middle };
  const before = line.at(-4) ?? tip;
  const lean = Math.max(-9, Math.min(9, (tip.y - before.y) * 0.9));
  return (
    <Svg width={width} height={height}>
      <Path d={line.map((q, i) => `${i ? "L" : "M"}${q.x.toFixed(1)} ${q.y.toFixed(1)}`).join("")} stroke={NIB} strokeWidth={scene === "tick" ? 13 : 5} strokeLinecap="round" strokeLinejoin="round" fill="none" />
      <G transform={`translate(${tip.x} ${tip.y}) rotate(${lean}) scale(${NIB_SCALE}) translate(-232 -792)`}>
        <Path d="M247 777L557.4 742.5A250 250 0 1 0 281.5 466.6Z" fill={NIB} stroke={NIB} strokeWidth={24} strokeLinejoin="round" />
        <Path d="M226 798L530 494" stroke={AMBER} strokeWidth={30} />
        <Circle cx={530} cy={494} r={66} fill={AMBER} />
      </G>
    </Svg>
  );
}

/** 0 to 1. On the first screen someone seems to be talking: words, with pauses between them. */
function loudness(scene: Scene, t: number, level: number) {
  if (scene === "voice") return Math.min(1, 0.03 + level * 3.5);
  if (scene === "calm") return 0.12;
  return Math.sin(t * 0.9) > -0.55 ? 0.25 + 0.65 * Math.abs(Math.sin(t * 3.1) * Math.sin(t * 1.3 + 1)) : 0.03;
}

const wave = (phase: number, loud: number) => loud * (0.72 * Math.sin(phase) + 0.28 * Math.sin(phase * 2.3 + 1));
const ease = (t: number) => 1 - (1 - t) ** 3;

/** The first part of the way along the corners. */
function along(corners: Point[], part: number): Point[] {
  const lengths = corners.slice(1).map((b, i) => Math.hypot(b.x - corners[i].x, b.y - corners[i].y));
  let left = part * lengths.reduce((a, b) => a + b, 0);
  const out = [corners[0]];
  for (const [i, length] of lengths.entries()) {
    const f = Math.min(1, left / length);
    out.push({ x: corners[i].x + f * (corners[i + 1].x - corners[i].x), y: corners[i].y + f * (corners[i + 1].y - corners[i].y) });
    left -= length;
    if (left <= 0) break;
  }
  return out;
}

const SAY = ["On", "my", "way,", "save", "me", "a", "seat"];

/** Dictating in a small copy of a chat: tap, talk, tap, typed. The microphone floats on Android and is part of the keyboard on iPhone. */
function Demo({ top }: { top: number }) {
  const still = useStill();
  const [tick, setTick] = useState(0);
  useEffect(() => {
    if (still) return;
    const id = setInterval(() => setTick((n) => (n + 1) % 26), 280);
    return () => clearInterval(id);
  }, [still]);
  const at = still ? 9 : tick;
  const listening = at >= 4 && at < 14;
  const pressed = at === 3 || at === 13;
  const typed = at >= 15;
  const button = (
    <View style={[st.bubble, !listening && !IOS && st.amber, listening && st.open, IOS && st.strip, pressed && !IOS && st.pressed]}>
      {listening && <Text style={[st.words, IOS && { color: NIB }]} numberOfLines={1} ellipsizeMode="head">{at < 6 ? "Listening…" : SAY.slice(0, at - 5).join(" ")}</Text>}
      <View style={[st.dot, { backgroundColor: AMBER }, pressed && IOS && st.pressed]}>
        {!listening && (
          <Svg width={26} height={26} viewBox="235 232 557 557">
            <Path d="M247 777L557.4 742.5A250 250 0 1 0 281.5 466.6Z" fill={NIB} stroke={NIB} strokeWidth={24} strokeLinejoin="round" />
            <Path d="M226 798L530 494" stroke={AMBER} strokeWidth={34} />
            <Circle cx={530} cy={494} r={66} fill={AMBER} />
          </Svg>
        )}
        {listening && <Svg width={20} height={20} viewBox="0 0 24 24">
          <Path d="M5.5 12.5l4.3 4.3 8.7-9.3" stroke={NIB} strokeWidth={2} strokeLinecap="round" strokeLinejoin="round" fill="none" />
        </Svg>}
      </View>
    </View>
  );
  return (
    <View style={[st.demo, { paddingTop: top + 14 }]}>
      <View style={st.box}>
        <Text style={[st.boxText, !typed && st.faint]} numberOfLines={1}>{typed ? SAY.join(" ") : "Message"}</Text>
      </View>
      {!IOS && button}
      <View style={st.keys}>
        {IOS && button}
        {[10, 9, 7].map((n) => (
          <View key={n} style={st.keyRow}>{Array.from({ length: n }, (_, i) => <View key={i} style={st.key} />)}</View>
        ))}
      </View>
    </View>
  );
}

const st = StyleSheet.create({
  stage: { backgroundColor: AMBER, borderBottomLeftRadius: 36, borderBottomRightRadius: 36, overflow: "hidden" },
  demo: { flex: 1, paddingHorizontal: 34, justifyContent: "flex-end", gap: 10 },
  box: { backgroundColor: "#ffffff", borderRadius: 22, height: 44, justifyContent: "center", paddingHorizontal: 18 },
  boxText: { color: "#161616", fontSize: 16 },
  faint: { color: "#767676" },
  bubble: { alignSelf: "flex-end", flexDirection: "row", alignItems: "center", backgroundColor: "#121212", borderRadius: 23, height: 46, minWidth: 46, justifyContent: "flex-end" },
  open: { width: 220 },
  // on an amber page the button needs an edge
  amber: { backgroundColor: AMBER, borderWidth: 2, borderColor: NIB },
  strip: { width: "100%", height: 40, backgroundColor: "transparent" },
  pressed: { transform: [{ scale: 0.88 }] },
  words: { flex: 1, color: "#ffffff", fontSize: 14, paddingLeft: 18 },
  dot: { width: 34, height: 34, marginHorizontal: 6, borderRadius: 17, alignItems: "center", justifyContent: "center" },
  keys: { backgroundColor: "#d98f00", marginHorizontal: -34, paddingHorizontal: 10, paddingTop: 12, paddingBottom: 14, gap: 8 },
  keyRow: { flexDirection: "row", justifyContent: "center", gap: 6 },
  key: { width: 27, height: 26, borderRadius: 6, backgroundColor: "#ffd98a" },
});
