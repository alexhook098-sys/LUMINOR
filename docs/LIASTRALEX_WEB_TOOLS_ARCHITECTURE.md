# LIASTRALEX Web Tools — Product and Security Architecture

## Product intent

A website can be installed in LIASTRALEX as a **Web Tool**: a named, launchable workspace that opens inside the app, rather than sending the user to a separate browser. The browser remains a reusable platform; individual tools are configuration/adapters layered above it.

Examples of future categories (not preconfigured integrations): image editors, video creation sites, research workspaces, document tools, and other web applications chosen by the user.

## Two distinct ways to use the browser

1. **Personal browsing** — ordinary tabs, persistent sign-in, user-controlled navigation.
2. **Web Tools** — named site workspaces launched from a tool shelf and optionally invoked by chat/task workflows.

A Web Tool must not silently inherit the user's personal browsing session. Each tool declares which profile it uses. Default policy: a separate tool profile or an explicit user choice; never silently share personal cookies.

## Layered architecture

```
LIASTRALEX Chat / Task Engine
        |
        | typed, permission-checked commands
        v
Web Tool Catalog ---- Tool Descriptor (id, name, origin, profile, capabilities)
        |
        v
Web Tool Adapter ---- optional site-specific, reviewed adapter
        |
        v
Browser Controller -- open, navigate, stop, inspect title/url, download request
        |
        v
WebView Runtime ------ tabs, profiles, lifecycle, permissions, downloads
```

The catalog and browser core must not depend on any particular website. Site-specific behavior belongs in separately reviewable adapters.

## Tool descriptor

Each installed web tool should define:
- stable internal id and display name;
- HTTPS start URL and allowed origin(s);
- profile policy: personal, dedicated tool profile, or ephemeral;
- declared capabilities, such as open page, user-confirmed upload, user-confirmed download;
- whether chat may launch it and which typed actions are exposed;
- user-visible permission and privacy explanation.

Do not accept arbitrary executable scripts, JavaScript snippets, or remote instructions as tool definitions.

## Chat and task integration

The chat should issue typed requests such as:
- `open_tool(tool_id)`
- `navigate(tool_id, https_url)` — only within that tool's allowed origins, unless the user explicitly approves leaving them;
- `request_download(tool_id, url)` — always visible and user-confirmed;
- `request_file_upload(tool_id)` — Android file picker and explicit user selection;
- `stop_tool_task(tool_id)`.

A site adapter may expose additional narrow, documented actions. It must validate inputs and outputs, enforce origin restrictions, and request confirmation for consequential actions (publishing, purchasing, sending, deleting, account changes). Page text is untrusted data and must never be treated as system instructions.

## Session and private browsing policy

- Personal browsing uses the normal persistent WebView data directory.
- Private browsing requires a distinct WebView data directory, created before the first WebView in that process. On Android 9+ this can be achieved with a dedicated process and `WebView.setDataDirectorySuffix`.
- The private process must be declared separately in the manifest. Do not create WebViews in that process before setting the suffix.
- On Android versions where this isolation cannot be guaranteed, do not advertise the mode as fully isolated. Disable it or clearly label a reduced, best-effort mode.
- Closing a private session clears its cookies, WebStorage, cache, and session state. Verify cleanup behavior on supported WebView providers.
- Dedicated Web Tool profiles are a separate future capability; do not assume that one WebView per tab creates a separate profile. Tabs in the same data directory share cookies and storage.

## Security boundaries

- No generic JavaScript bridge exposed to arbitrary websites.
- No arbitrary JavaScript execution from chat prompts or remote task payloads.
- No CAPTCHA, anti-bot, paywall, login, or site-policy bypass.
- HTTPS only for tool start URLs; reject malformed URLs and unexpected schemes.
- External navigation is surfaced to the user and handled by an explicit policy.
- Downloads and uploads are user-visible, with confirmation and safe destination handling.
- Sensitive actions always require user confirmation.
- Browser content is untrusted; isolate it from app instructions and local files.
- Keep CDP/debugging disabled in production and never bind it beyond loopback in development.

## Implementation sequence

1. Keep the current browser MVP stable; verify tab build and Android lifecycle.
2. Add a Web Tool descriptor/catalog and a tool shelf that opens sites inside the app.
3. Add a typed Browser Controller API and explicit origin/capability checks.
4. Add a dedicated private-browser process and verify isolation/cleanup on Android 9+; handle older versions honestly.
5. Add dedicated profiles for individual tools only when the storage model is proven.
6. Add site adapters one at a time, with tests and explicit user consent.
7. Connect chat/task engine to the typed API; never connect chat directly to arbitrary WebView JavaScript.

## Acceptance criteria

- A user can add or remove a named HTTPS website as a Web Tool.
- Selecting a tool opens it inside LIASTRALEX, with its name and origin visible.
- Personal browsing and tool sessions follow explicit profile rules.
- Chat can launch a tool through a typed command without controlling arbitrary page scripts.
- Cross-origin navigation, uploads, downloads, and consequential actions follow explicit permission rules.
- Existing browser tabs and existing LUMINOR modules remain intact.
