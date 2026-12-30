import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { AccessibilityInfo, ActivityIndicator, Image, ImageBackground, KeyboardAvoidingView, Modal, Pressable, ScrollView, Text as Letters, TextInput, useColorScheme, useWindowDimensions, View, type ImageSourcePropType, type TextStyle, type ViewStyle } from "react-native";
import Svg, { Defs, LinearGradient, Path, Rect, Stop } from "react-native-svg";
import { icons } from "../icons";
import type { Kit, Picture, Props } from "../kit";
import { dark, font, light, night, onPicture, radius, space, touch, type, weight, type Color, type Size } from "../tokens";
import { ease, LAYERS, rise } from "../wave";
import { NIB } from "./nib";

const useColors = () => (useColorScheme() === "dark" ? dark : light);
/** How much larger everything is on a tablet, by its shorter side. */
function useZoom() {
  const { width, height } = useWindowDimensions();
  const short = Math.min(width, height);
  return short >= 1000 ? 1.5 : short >= 700 ? 1.3 : 1;
}
const source = (p: Picture): ImageSourcePropType => (typeof p === "string" ? { uri: p } : p);
const fill: ViewStyle = { flex: 1 };
const row: ViewStyle = { flexDirection: "row", alignItems: "center" };
const flat = { left: 0, right: 0, top: 0, bottom: 0, position: "absolute" } as const;
const pressed = ({ pressed: on }: { pressed: boolean }) => ({ opacity: on ? 0.6 : 1 });

export const Stack = ({ gap = "m", across, wrap, between, fill: all, children }: Props["Stack"]) => {
  const z = useZoom();
  return <View style={[{ gap: space[gap] * z }, across && row, wrap && { flexWrap: "wrap" }, between && { justifyContent: "space-between" }, all && fill]}>{children}</View>;
};

/** What a quiet button or a chip lies on: it takes a color that shows there. */
const Under = createContext<"page" | "sand" | "key" | "picture">("page");
const quietOn = (under: "page" | "sand" | "key" | "picture", c: Record<Color, string>) => (under === "picture" ? "rgba(255,252,240,0.2)" : c[under === "page" ? "sand" : under === "key" ? "card" : "press"]);

const HEADS: Size[] = ["display", "title", "heading", "label"];
export function Text({ size = "body", color, strong, lines, select, children }: Props["Text"]) {
  const c = useColors(), z = useZoom();
  const [letter, line] = type[size].phone;
  const serif = size === "display" || size === "heading";
  const look: TextStyle = {
    fontFamily: serif ? font.serif : font.sans,
    fontWeight: String(strong || size === "title" || size === "label" ? weight.strong : weight.normal) as TextStyle["fontWeight"],
    fontSize: letter * z, lineHeight: line * z, color: c[color ?? (size === "label" ? "soft" : "ink")],
    letterSpacing: (serif ? -0.02 : size === "label" ? 0.08 : 0) * letter * z,
    ...(size === "label" && { textTransform: "uppercase" }),
  };
  return <Letters accessibilityRole={HEADS.includes(size) ? "header" : undefined} numberOfLines={lines} selectable={select} style={look}>{children}</Letters>;
}

export function Icon({ name, size = 22, color = "ink" }: Props["Icon"]) {
  const c = useColors(), z = useZoom();
  return (
    <Svg width={size * z} height={size * z} viewBox="0 0 24 24">
      {icons[name].map((s) => <Path key={s.d} d={s.d} {...(s.f ? { fill: c[color] } : { fill: "none", stroke: c[color], strokeWidth: 1.8, strokeLinecap: "round", strokeLinejoin: "round" })} />)}
    </Svg>
  );
}

export function Logo({ size = 32, mark }: Props["Logo"]) {
  const c = useColors(), z = useZoom();
  return (
    <View accessible accessibilityRole="image" accessibilityLabel="Speaknib" style={[row, { gap: 8 * z }]}>
      <Svg width={size * z} height={size * z} viewBox="0 0 128 128">{NIB.map(([color, d]) => <Path key={d} d={d} fill={color} />)}</Svg>
      {!mark && <Letters style={{ fontFamily: font.serif, fontWeight: "600", fontSize: size * 0.87 * z, letterSpacing: size * -0.026 * z, color: c.ink }}>Speaknib</Letters>}
    </View>
  );
}

export function Button({ label, kind = "quiet", big, icon, hint, disabled, onPress }: Props["Button"]) {
  const c = useColors(), z = useZoom(), under = useContext(Under);
  const back = kind === "main" ? c.ink : kind === "danger" ? c.alert : quietOn(under, c);
  const front: Color = kind === "main" ? "onInk" : kind === "danger" ? "onAlert" : "ink";
  const picture = kind === "quiet" && under === "picture";
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={hint} accessibilityState={{ disabled: !!disabled }} disabled={disabled} onPress={onPress}
      style={(p) => [row, { justifyContent: "center", gap: 8 * z, minHeight: (big ? 56 : touch.phone) * z, paddingHorizontal: (big ? 24 : 18) * z, paddingVertical: 8 * z, borderRadius: (big ? 16 : 13) * z, backgroundColor: back }, pressed(p), disabled && { opacity: 0.45 }]}>
      {icon && <Icon name={icon} size={19} color={front} />}
      {picture ? <Letters style={{ fontFamily: font.sans, fontWeight: "600", fontSize: type.body.phone[0] * z, lineHeight: type.body.phone[1] * z, color: onPicture }}>{label}</Letters> : <Text strong color={front}>{label}</Text>}
    </Pressable>
  );
}
export function IconButton({ label, icon, disabled, onPress }: Props["IconButton"]) {
  const z = useZoom();
  return <Pressable accessibilityRole="button" accessibilityLabel={label} disabled={disabled} onPress={onPress} style={(p) => [{ width: touch.phone * z, height: touch.phone * z, alignItems: "center", justifyContent: "center" }, pressed(p), disabled && { opacity: 0.45 }]}><Icon name={icon} /></Pressable>;
}
export function Link({ label, icon, hint, disabled, onPress }: Props["Link"]) {
  const z = useZoom();
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={hint} disabled={disabled} onPress={onPress} style={(p) => [row, { gap: 4 * z, minHeight: touch.phone * z, alignSelf: "flex-start" }, pressed(p), disabled && { opacity: 0.45 }]}>
      {icon && <Icon name={icon} size={19} color="soft" />}
      <Text size="small" color="soft">{label}</Text>
    </Pressable>
  );
}
export function Chip({ label, on, disabled, onPress }: Props["Chip"]) {
  const c = useColors(), z = useZoom(), under = useContext(Under);
  return (
    <Pressable accessibilityRole="button" accessibilityState={{ selected: on, disabled: !!disabled }} disabled={disabled} onPress={onPress}
      style={(p) => [row, { gap: 6 * z, minHeight: touch.phone * z, paddingHorizontal: 17 * z, borderRadius: radius.round, backgroundColor: on ? c.key : quietOn(under, c) }, pressed(p), disabled && { opacity: 0.45 }]}>
      {on && <Icon name="check" size={16} color="onKey" />}
      <Text size="small" color={on ? "onKey" : "ink"}>{label}</Text>
    </Pressable>
  );
}
export function Tag({ label, onRemove, removeLabel }: Props["Tag"]) {
  const c = useColors(), z = useZoom();
  // the row around it keeps it as wide as its words in a column too
  return (
    <View style={row}><View style={[row, { minHeight: 36 * z, paddingLeft: 14 * z, paddingRight: (onRemove ? 0 : 14) * z, borderRadius: radius.round, backgroundColor: c.key }]}>
      <Text size="small" color="onKey">{label}</Text>
      {onRemove && <Pressable accessibilityRole="button" accessibilityLabel={removeLabel ?? `Remove ${label}`} hitSlop={6 * z} onPress={onRemove} style={(p) => [{ padding: 10 * z }, pressed(p)]}><Icon name="close" size={16} color="onKey" /></Pressable>}
    </View></View>
  );
}
export function Switch({ label, on, onChange }: Props["Switch"]) {
  const c = useColors(), z = useZoom();
  return (
    <Pressable accessibilityRole="switch" accessibilityLabel={label} accessibilityState={{ checked: on }} hitSlop={10 * z} onPress={() => onChange(!on)}
      style={{ width: 52 * z, height: 31 * z, padding: 4 * z, borderRadius: radius.round, backgroundColor: on ? c.accent : `${c.soft}80`, justifyContent: "center", alignItems: on ? "flex-end" : "flex-start" }}>
      <View style={{ width: 23 * z, height: 23 * z, borderRadius: radius.round, backgroundColor: "#ffffff" }} />
    </Pressable>
  );
}
export function Field({ label, quiet, value, onChange, placeholder, rows, icon, focus, onSubmit }: Props["Field"]) {
  const c = useColors(), z = useZoom();
  const [here, setHere] = useState(false);
  return (
    <View style={{ gap: 6 * z }}>
      {!quiet && <Text size="small" strong>{label}</Text>}
      <View style={[row, { gap: 10 * z, paddingHorizontal: 15 * z, borderWidth: 1.5, borderRadius: 14 * z, borderColor: here ? c.accent : c.line, backgroundColor: c.card }]}>
        {icon && <Icon name={icon} size={20} color="soft" />}
        <TextInput accessibilityLabel={label} value={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor={c.soft} selectionColor={c.accent} cursorColor={c.accent} autoFocus={focus} multiline={!!rows} onSubmitEditing={onSubmit} onFocus={() => setHere(true)} onBlur={() => setHere(false)}
          style={[fill, { minHeight: (rows ? rows * type.body.phone[1] + 26 : 52) * z, paddingVertical: 12 * z, fontFamily: font.sans, fontSize: type.body.phone[0] * z, color: c.ink, textAlignVertical: rows ? "top" : "center" }]} />
      </View>
    </View>
  );
}

export function Card({ tone = "sand", gap = "m", children }: Props["Card"]) {
  const c = useColors(), z = useZoom();
  return <View style={{ gap: space[gap] * z, padding: 18 * z, borderWidth: 1, borderRadius: radius.card * z, borderColor: tone === "key" ? c.key : c.line, backgroundColor: c[tone] }}><Under value={tone === "card" ? "page" : tone}>{children}</Under></View>;
}
function Lines({ title, back, children }: { title?: string; back: Color; children?: ReactNode }) {
  const c = useColors(), z = useZoom();
  // each line draws its own top border: the first one's is outside
  return (
    <View style={{ gap: 10 * z }}>
      {title && <Text size="label">{title}</Text>}
      <View style={{ overflow: "hidden", borderWidth: 1, borderColor: c.line, borderRadius: radius.card * z, backgroundColor: c[back] }}><View style={{ marginTop: -1 }}><Under value={back === "sand" ? "sand" : "page"}>{children}</Under></View></View>
    </View>
  );
}
export const Group = ({ title, children }: Props["Group"]) => <Lines title={title} back="sand">{children}</Lines>;
export const List = ({ title, children }: Props["List"]) => <Lines title={title} back="card">{children}</Lines>;
export function Row({ title, about, below, warn, icon, children }: Props["Row"]) {
  const c = useColors(), z = useZoom();
  return (
    <View style={[row, { flexWrap: "wrap", alignContent: "center", gap: 14 * z, minHeight: 72 * z, paddingHorizontal: 18 * z, paddingVertical: 14 * z, borderTopWidth: 1, borderColor: c.line }]}>
      {icon && <View style={{ width: 44 * z, height: 44 * z, borderRadius: 13 * z, alignItems: "center", justifyContent: "center", backgroundColor: c.key }}><Icon name={icon} color="onKey" /></View>}
      <View style={{ flexGrow: 1, flexShrink: 1, flexBasis: 130 * z }}>
        <Text strong>{title}</Text>
        {about !== undefined && about !== "" && <Text size="small" color="soft">{about}</Text>}
        {warn && <Text size="small" color="alert">{warn}</Text>}
        {below && <View style={[row, { flexWrap: "wrap", gap: 8 * z, marginTop: 8 * z }]}>{below}</View>}
      </View>
      {children && <View style={[row, { flexWrap: "wrap", gap: 10 * z }]}>{children}</View>}
    </View>
  );
}
export function Item({ title, about, lead, onPress, hint }: Props["Item"]) {
  const c = useColors(), z = useZoom();
  return (
    <Pressable accessibilityRole="button" accessibilityHint={hint} onPress={onPress} style={(p) => [{ minHeight: 60 * z, justifyContent: "center", paddingHorizontal: 18 * z, paddingVertical: 12 * z, borderTopWidth: 1, borderColor: c.line }, p.pressed && { backgroundColor: c.sand }]}>
      <View style={[row, { gap: 10 * z, justifyContent: "space-between" }]}><View style={{ flexShrink: 1 }}><Text strong lines={1}>{title}</Text></View>{lead && <Text size="small" color="soft">{lead}</Text>}</View>
      {about && <Text size="small" color="soft" lines={2}>{about}</Text>}
    </Pressable>
  );
}
export function Note({ tone = "key", action, children }: Props["Note"]) {
  const c = useColors(), z = useZoom();
  return (
    <View accessibilityRole={tone === "alert" ? "alert" : undefined} style={{ gap: 12 * z, padding: 17 * z, borderWidth: 1, borderRadius: 16 * z, borderColor: c[tone], backgroundColor: tone === "key" ? c.key : "transparent" }}>
      {typeof children === "string" ? <Text size="small" color={tone === "key" ? "onKey" : "alert"}>{children}</Text> : children}
      {action && <View style={{ alignSelf: "flex-start" }}><Under value={tone === "key" ? "key" : "page"}>{action}</Under></View>}
    </View>
  );
}
export function Banner({ title, italic, about, picture, children }: Props["Banner"]) {
  const z = useZoom();
  const says = (size: Size, words: ReactNode) => <Letters accessibilityRole={size === "heading" ? "header" : undefined} style={{ color: onPicture, fontFamily: size === "heading" ? font.serif : font.sans, fontSize: type[size].phone[0] * z, lineHeight: type[size].phone[1] * z }}>{words}</Letters>;
  return (
    <ImageBackground source={source(picture)} style={{ minHeight: 190 * z, padding: 22 * z, gap: 8 * z, overflow: "hidden", borderRadius: radius.sheet * z, backgroundColor: night }}>
      <Svg style={flat} width="100%" height="100%" preserveAspectRatio="none">
        <Defs><LinearGradient id="shade" x1="0" y1="0" x2="1" y2="0"><Stop offset="0" stopColor={night} stopOpacity="0.88" /><Stop offset="1" stopColor={night} stopOpacity="0.3" /></LinearGradient></Defs>
        <Rect width="100%" height="100%" fill="url(#shade)" />
      </Svg>
      {says("heading", <>{title}{italic && <Letters style={{ fontStyle: "italic" }}> {italic}</Letters>}</>)}
      {about && says("body", about)}
      {children && <View style={[row, { flexWrap: "wrap", gap: 10 * z, marginTop: "auto", paddingTop: 10 * z }]}><Under value="picture">{children}</Under></View>}
    </ImageBackground>
  );
}
export function Empty({ title, about, picture, children }: Props["Empty"]) {
  const z = useZoom(), scheme = useColorScheme();
  return (
    <View style={{ alignItems: "center", gap: 6 * z, padding: 26 * z }}>
      {picture && <Image source={source(scheme === "dark" ? picture.dark : picture.light)} accessible={false} resizeMode="contain" style={{ width: 250 * z, height: 176 * z, marginBottom: 14 * z }} />}
      <Letters style={{ textAlign: "center" }}><Text strong>{title}</Text></Letters>
      {about && <Letters style={{ textAlign: "center" }}><Text size="small" color="soft">{about}</Text></Letters>}
      {children}
    </View>
  );
}
export function Progress({ label, done }: Props["Progress"]) {
  const c = useColors(), z = useZoom();
  // no bar when the end isn't known: a still one would look like a share that is done
  if (done === undefined) return <ActivityIndicator accessibilityLabel={label} color={c.accent} />;
  const now = Math.round(Math.max(0, Math.min(1, done)) * 100);
  return (
    <View accessible accessibilityRole="progressbar" accessibilityLabel={label} accessibilityValue={{ min: 0, max: 100, now }} style={{ width: 130 * z, height: 7 * z, borderRadius: 4 * z, overflow: "hidden", backgroundColor: c.press }}>
      <View style={{ height: "100%", width: `${now}%`, borderRadius: 4 * z, backgroundColor: c.accent }} />
    </View>
  );
}
export function Wave({ bars, height = 54, alive }: Props["Wave"]) {
  const c = useColors(), z = useZoom();
  const heard = useRef(bars);
  useEffect(() => void (heard.current = bars), [bars]);
  const [now, setNow] = useState<{ shown: number[]; t: number }>();
  useEffect(() => {
    if (!alive) return setNow(undefined);
    let shown = heard.current, last = 0, frame = 0, off = false;
    const draw = (ms: number) => {
      // every other frame is smooth enough, and kinder to the battery
      if (ms - last > 30) {
        shown = heard.current.map((v, i) => ease(shown[i] ?? 0, v, Math.min(0.1, (ms - last) / 1000)));
        last = ms;
        setNow({ shown, t: ms / 1000 });
      }
      frame = requestAnimationFrame(draw);
    };
    AccessibilityInfo.isReduceMotionEnabled().then((less) => less || off || (frame = requestAnimationFrame(draw)));
    return () => { off = true; cancelAnimationFrame(frame); };
  }, [alive]);
  return (
    <View accessibilityElementsHidden importantForAccessibility="no-hide-descendants"><Svg width="100%" height={height * z} viewBox={`0 0 ${bars.length * 13} ${height}`} preserveAspectRatio="xMinYMid meet">
      {bars.flatMap((v, i) => LAYERS.map((color, n) => {
        const h = 7 + rise(now?.shown[i] ?? v, i, n, now?.t) * (height - 7);
        return <Rect key={`${i}${color}`} x={i * 13 + 3} y={(height - h) / 2} width={7} height={h} rx={3.5} fill={c[color]} />;
      }))}
    </Svg></View>
  );
}
export function Steps({ all, at }: Props["Steps"]) {
  const c = useColors(), z = useZoom();
  return (
    <View accessible accessibilityLabel={`Step ${at + 1} of ${all.length}: ${all[at]}`} style={{ gap: 8 * z }}>
      <View style={{ flexDirection: "row", gap: 6 * z }}>{all.map((s, i) => <View key={s} style={{ flex: 1, height: 4 * z, borderRadius: 2 * z, backgroundColor: i < at ? c.accent : i === at ? c.ink : c.line }} />)}</View>
      <Text size="small" color="soft">{all[at]}</Text>
    </View>
  );
}
export function Dialog({ title, onClose, children }: Props["Dialog"]) {
  const c = useColors(), z = useZoom();
  return (
    <Modal transparent animationType="slide" statusBarTranslucent navigationBarTranslucent onRequestClose={onClose}>
      <KeyboardAvoidingView behavior="padding" style={[fill, { justifyContent: "flex-end" }]}>
        <Pressable accessibilityLabel="Close" onPress={onClose} style={[flat, { backgroundColor: "#00000066" }]} />
        <View style={{ flexShrink: 1, width: "100%", maxWidth: 560 * z, alignSelf: "center", borderTopLeftRadius: 28 * z, borderTopRightRadius: 28 * z, backgroundColor: c.paper }}>
          <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={{ gap: 16 * z, padding: 22 * z, paddingBottom: 38 * z }}><Text size="heading">{title}</Text>{children}</ScrollView>
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

export const kit = { Stack, Text, Icon, Logo, Button, IconButton, Link, Chip, Tag, Switch, Field, Card, Group, Row, List, Item, Note, Banner, Empty, Progress, Wave, Steps, Dialog } satisfies Kit;
