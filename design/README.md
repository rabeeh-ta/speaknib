# The design system

One look and one set of components for every Speaknib app. Mac, Windows and Linux are one React app and use `web/`. Android and iOS are React Native and use `native/`. Both have the same components with the same props.

| Path | What it is |
|---|---|
| `tokens.ts` | Every color (light and dark), letter size, space and radius |
| `icons.ts` | Every icon, as paths |
| `kit.ts` | The components and their props: the agreement between the two |
| `web/`, `native/` | The components drawn, once for computers and once for phones |
| `Gallery.tsx` | A page with every component, drawn with either |
| `fonts/`, `nib.svg` | EB Garamond, Figtree and the logo |

## Rules

- Screens are made from the kit only. If a screen needs something the kit can't do, change the kit.
- Change a color or a size in `tokens.ts`, and nowhere else.
- A new component goes into `kit.ts` first, then into `web/`, `native/` and the gallery. TypeScript fails until both have it.
- Words go into components as plain text. Tags such as `<em>` only work on computers.

See everything with `npm run design`.

## In the phone app

```tsx
import { Button, Stack, Text } from "../../design/native";
```

It needs `react-native-svg`, which the app has already, and three settings. When `design/` is next to `mobile/`:

**`mobile/metro.config.js`** lets the app use a folder outside its own, with its own React:

```js
const path = require("node:path");
const { getDefaultConfig } = require("expo/metro-config");

const config = getDefaultConfig(__dirname);
config.watchFolders = [...(config.watchFolders ?? []), path.resolve(__dirname, "../design")];
// what the kit imports comes from this app's packages: the desktop app's node_modules, one folder up, has another React
config.resolver.resolveRequest = (context, name, platform) => {
  const outside = !context.originModulePath.startsWith(__dirname + path.sep) && !/^[./]/.test(name);
  return context.resolveRequest(outside ? { ...context, originModulePath: path.join(__dirname, "index.ts") } : context, name, platform);
};

module.exports = config;
```

**`mobile/tsconfig.json`**, in `compilerOptions`, does the same for the types:

```json
"paths": {
  "react": ["./node_modules/@types/react"],
  "react/*": ["./node_modules/@types/react/*"],
  "react-native": ["./node_modules/react-native/types_generated/index.d.ts"],
  "react-native-svg": ["./node_modules/react-native-svg"]
}
```

**Fonts.** Phones need `.ttf` files. This makes them from `fonts/`, and gives Figtree the family name that iOS looks for:

```sh
cat > /tmp/fonts.py <<'PY'
from fontTools.ttLib import TTFont
for file, family in (("ebgaramond", "EB Garamond"), ("ebgaramond-italic", "EB Garamond"), ("figtree", "Figtree")):
    font = TTFont(f"design/fonts/{file}.woff2")
    font.flavor = None
    for name in font["name"].names:
        if name.nameID in (1, 16):
            name.string = family
    font.save(f"mobile/assets/fonts/{file}.ttf")
PY
uvx --with brotli --from fonttools python /tmp/fonts.py
```

In `app.json`, the `expo-font` plugin takes them like this:

```json
"android": {
  "fonts": [
    { "fontFamily": "EB Garamond", "fontDefinitions": [
      { "path": "./assets/fonts/ebgaramond.ttf", "weight": 400 },
      { "path": "./assets/fonts/ebgaramond.ttf", "weight": 600 },
      { "path": "./assets/fonts/ebgaramond-italic.ttf", "weight": 400, "style": "italic" }
    ] },
    { "fontFamily": "Figtree", "path": "./assets/fonts/figtree.ttf", "fontDefinitions": [{ "weight": 400 }, { "weight": 600 }] }
  ]
},
"ios": { "fonts": ["./assets/fonts/ebgaramond.ttf", "./assets/fonts/ebgaramond-italic.ttf", "./assets/fonts/figtree.ttf"] }
```

## What has been checked

`native/` type-checks against the phone app's packages (Expo 58, React Native 0.88), bundles for Android and iOS with the settings above, and was drawn in a browser with react-native-web at phone and tablet sizes, light and dark. It has not run on a phone yet, and the `app.json` font settings have not been built.
