import { StatusBar } from "expo-status-bar";
import { SafeAreaProvider } from "react-native-safe-area-context";
import { Home } from "./src/Home";
import { Welcome } from "./src/Welcome";
import { useSetup } from "./src/setup";

export default function App() {
  const setup = useSetup();
  return (
    <SafeAreaProvider>
      {/* the welcome has an amber top, which needs dark icons whatever the theme */}
      <StatusBar style={setup.welcomed ? "auto" : "dark"} />
      {setup.welcomed ? <Home {...setup} /> : <Welcome {...setup} />}
    </SafeAreaProvider>
  );
}
