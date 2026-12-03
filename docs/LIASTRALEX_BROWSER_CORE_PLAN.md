# LIASTRALEX Browser Core — Architecture Plan

## Scope

Build a reusable, local-first browser subsystem for the LIASTRALEX Android application.

This work reuses only general browser infrastructure from LUMINOR and the user's LoreMotion Bridge work. It does **not** migrate service-specific integrations or workflows.

### Explicit exclusions

Do not migrate or couple this module to:
- Bing
- LoreMotion
- Telegram or Telegram bots/bridges
- service-specific generation adapters, prompts, URLs, or workflows

Future site adapters, if any, must be separately designed and reviewed. The browser core itself must remain site-neutral.

## Verified LUMINOR baseline

Repository documentation and source currently establish:

- The existing Browser Worker is Node.js and uses `chrome-remote-interface`.
- Its default CDP endpoint is `127.0.0.1:9222`.
- The current integration README explicitly places Chromium/CDP in the Termux/Node environment.
- Android's `SiriusBrowserBridge` binds a local server to `127.0.0.1` and currently implements a minimal `PING` health protocol. Its source comments describe Chromium/CDP as potentially running in Termux.
- The Android app currently targets SDK 35, has minSdk 23, and uses Java 17.
- The reviewed Android manifest does not yet declare a WebView browser activity.

Therefore, the current LUMINOR Android bridge is **not yet** a full embedded browser implementation. The Android WebView runtime must be added deliberately.

## Web Tools extension

The product-level design for adding websites as in-app tools is documented in [`LIASTRALEX_WEB_TOOLS_ARCHITECTURE.md`](LIASTRALEX_WEB_TOOLS_ARCHITECTURE.md). Keep the browser core site-neutral; installable website tools must be descriptors plus narrowly scoped, reviewed adapters. Chat/task integration must use typed, permission-checked commands rather than arbitrary page JavaScript.

## Target architecture

```text
LIASTRALEX
├── Chat UI
├── Browser Core
│   ├── WebView Runtime       # Android WebView provider
│   ├── Browser Controller    # navigation, back/forward, reload
│   ├── Tab Manager           # isolated tab/page lifecycle
│   ├── Session Manager       # cookies and per-profile storage
│   ├── Download Manager     # user-visible downloads
│   ├── Permission Manager   # file chooser, camera, location, etc.
│   └── Browser Bridge       # narrow, typed app-to-browser commands
└── Task Engine
    └── later integration with chat actions
```

The first Android implementation should use the platform Android WebView API. WebView uses the device's installed WebView provider; it is not a separately bundled full Chrome browser. Keep any existing Node/CDP worker optional and separate. Do not make Termux a prerequisite for the basic embedded browser.

## Security and product requirements

- Bind any local HTTP listener to loopback only; prefer in-process interfaces over a local server where possible.
- Never expose a debugging/CDP endpoint to the network.
- Do not execute arbitrary JavaScript received from remote tasks.
- Keep user sessions and browser storage private and isolated by profile.
- Require explicit user action for downloads, file access, and sensitive permissions.
- Do not bypass CAPTCHA, Cloudflare Turnstile, paywalls, login controls, or site restrictions.
- Do not silently automate actions prohibited by a site's terms.
- Provide visible progress and a way to stop/cancel browser tasks.
- Treat websites and page content as untrusted input.

## Implementation phases

1. **Baseline and isolation:** preserve existing LUMINOR modules; develop on `feature/liastralex-browser-core`.
2. **Embedded WebView MVP:** add a dedicated browser screen, safe WebView configuration, navigation controls, lifecycle handling, and external-link policy.
3. **Tabs and sessions:** add tab lifecycle and explicit profile/session handling.
4. **Downloads and permissions:** implement user-mediated file selection, downloads, and permission prompts.
5. **Chat integration:** expose typed browser actions to the LIASTRALEX chat UI; keep browser implementation independent of any particular website.
6. **Hardening:** test Android lifecycle, process death, low-memory devices, navigation security, storage isolation, and dependency licenses.

## Non-goals for the first milestone

- No site-specific generation automation.
- No Bing, LoreMotion, or Telegram integration.
- No migration of the existing LoreMotion adapter.
- No dependency on headless Chrome or Termux for basic browsing.
- No claim of commercial/legal clearance until all shipped dependencies, notices, and relevant third-party terms have been reviewed.

## First milestone acceptance criteria

- Browser opens ordinary HTTPS pages inside the app.
- Back, forward, reload, and address entry work.
- External schemes are handled safely.
- WebView lifecycle is tied to the Android activity lifecycle.
- No CDP debugging port is exposed.
- Existing LUMINOR functionality remains unchanged.
