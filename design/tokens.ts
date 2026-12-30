/** Every color, letter and measure of Speaknib, once. Paper, lavender and ink. */
export const light = {
  /** Behind everything. */
  ground: "#f5f0e2",
  /** The page. */
  paper: "#fffdf6",
  /** Fields, and cards that stand out. */
  card: "#ffffff",
  /** Quiet cards and buttons, and their pressed state. */
  sand: "#f4efe2",
  press: "#e9e2d1",
  line: "#e6dfcf",
  ink: "#1d1b18",
  soft: "#6d685e",
  onInk: "#fffcf0",
  /** What is chosen. */
  key: "#d9d9f2",
  onKey: "#2c2a62",
  /** The same purple over a large area. */
  stage: "#c6c4ea",
  accent: "#7d7ac4",
  alert: "#b03320",
  onAlert: "#ffffff",
  /** The three layers of the wave, from the outside in. */
  wave1: "#dddbf3",
  wave2: "#bdbae4",
  wave3: "#7d7ac4",
};
export type Color = keyof typeof light;
export const dark: Record<Color, string> = {
  ground: "#100f0c", paper: "#1a1814", card: "#221f1a", sand: "#26241e", press: "#35322a", line: "#35322a",
  ink: "#f6f1e2", soft: "#a8a293", onInk: "#1d1b18", key: "#3b3963", onKey: "#ebeaf8", stage: "#211e40", accent: "#a5a3d6",
  alert: "#ff9a87", onAlert: "#2a0f07", wave1: "#3b3963", wave2: "#6b68ae", wave3: "#cfceeb",
};
/** On a picture, in both modes. */
export const onPicture = "#fffcf0";
export const night = "#171430";

/** A color for each of six speakers: light, dark. */
export const speakers = [["#5a56ad", "#b9b6f0"], ["#925800", "#ffc45a"], ["#1c6e4c", "#7ad3a8"], ["#a3305f", "#ff9fc3"], ["#13677a", "#7fd0de"], ["#a2401f", "#ffac8c"]] as const;

export const font = { serif: "EB Garamond", sans: "Figtree" };
export const weight = { normal: 400, medium: 500, strong: 600 } as const;
/** Size and line height: on a computer, and on a phone, which is read at arm's length and touched. */
export const type = {
  display: { desk: [44, 47], phone: [38, 42] },
  title: { desk: [25, 31], phone: [30, 35] },
  heading: { desk: [29, 33], phone: [27, 31] },
  body: { desk: [15, 22], phone: [17, 24] },
  small: { desk: [14, 20], phone: [16, 22] },
  label: { desk: [12, 18], phone: [13, 18] },
} as const;
export type Size = keyof typeof type;

export const space = { xs: 4, s: 8, m: 14, l: 22, xl: 36 } as const;
export type Space = keyof typeof space;
export const radius = { control: 9, field: 11, card: 18, sheet: 22, round: 999 } as const;
/** The least height of what is pressed. */
export const touch = { desk: 36, phone: 48 } as const;
