# WebView IP Debug App

A tiny Android app that demonstrates — and explains — a classic Jetpack Compose + legacy `WebView` gotcha:

> The native Compose UI updates automatically when async data arrives. The embedded `WebView` does not. Why?

The app is deliberately minimal so the behavior is easy to observe and reproduce.

---

## What it does

- Shows a **Login screen** with a switch labeled **Auto-sync WebView**.
- After login, shows a **Debug screen** that renders the same network info **twice**: once as a native Compose `Card`, once as HTML inside a `WebView`.
- Fetches the device's public IP asynchronously from [ipify](https://api.ipify.org) and detects any system HTTP proxy.
- Lets you log out and log back in to compare first-render vs. cached-state behavior.

## The point

| | Auto-sync OFF | Auto-sync ON |
|---|---|---|
| First login | Native ✅ · WebView ❌ stale | Native ✅ · WebView ✅ |
| Second login | Native ✅ · WebView ✅ | Native ✅ · WebView ✅ |

The single line that changes behavior:

```kotlin
val webViewKey =
    if (autoSyncEnabled) "${deviceIp}_${proxyInfo}"   // changes with state → forces recreation
    else                 "static-webview"             // constant → WebView never recreated

key(webViewKey) {
    AndroidView(
        factory   = { WebView(it).apply { loadDataWithBaseURL(null, generateHtml(), "text/html", "UTF-8", null) } },
        onRelease = { it.destroy() }
    )
}
```

Compose tracks `State` reads and recomposes native views automatically. `AndroidView` does not — its `factory` runs once and the wrapped legacy `View` is opaque to Compose afterwards. Wrapping it in `key(...)` with a state-dependent key is what makes Compose dispose and recreate it when the underlying data changes.

## Run it

Requirements:

- Android Studio (Hedgehog or later)
- Android SDK 24+
- A device or emulator with internet access (the IP fetch hits a public endpoint)

```bash
git clone <this-repo>
cd <this-repo>
./gradlew installDebug
```

Demo credentials: `admin` / `admin123`

## Try the scenarios

1. **Launch with toggle OFF, log in.** WebView shows "Unavailable during initial render". Native card updates to the real IP. ← stale WebView.
2. **Log out, log in again** (still toggle OFF). Both views now show the IP immediately, because state survived in `AppRoot`.
3. **Force-kill the app, relaunch, toggle ON, log in.** WebView briefly shows "Unavailable", then recreates itself with the real IP.

Watch Logcat with tag `IP_DEBUG` to see the lifecycle:

```
📌 WebView block composing | key='null_null'
🔵 WebView factory invoked        ← first render
⚡ DebugScreen mounted → running network checks
   ↳ HTTP 200
🗑 WebView released               ← key changed (toggle ON only)
🔵 WebView factory invoked        ← rebuilt with fresh data
```

## Project layout

```
app/
└── src/main/java/com/example/webviewipdebugapp/
    └── MainActivity.kt    ← entire demo lives here
```

