# SEEME

**SEEME** is a minimalist Android workspace and video meeting app developed by **Kundan Sharma**.

It combines **video meetings**, **Team Chat**, **Docs**, **Whiteboards**, **Meeting Notes**, and **Calendar** in one cohesive app with adaptive phone and tablet layouts (bottom navigation bar on mobile, left navigation rail on wide screens) and flat light and dark themes.

## Key Features
- **Video Meetings:** Instant 10-digit rooms, join by ID or deep link, scheduled meetings with `.ics` calendar export, full-screen pre-join camera preview, microphone level meter, device selectors, screen sharing, edge-to-edge video grid and speaker view with draggable self-view, in-meeting chat, emoji reactions, raised hands, optional live captions, waiting room and host controls, security info dialog, and Picture-in-Picture.
- **Team Chat:** Direct and group conversations stored locally on the device, shortcut views (Starred, Folders, Drafts, Bookmarks, Files), image and file attachments via the Android Photo Picker and system document picker, emoji reactions, replies, editing, deletion, starring, and unread badges.
- **Docs:** Block-based rich-text notes with headings, bold, italic, bulleted and numbered lists, checklists, search, sorting (recent/name), starring, duplicate/rename/delete, and autosave.
- **Whiteboards:** Infinite pan/zoom canvas with pen, highlighter, eraser, shapes (rectangle, circle, line, arrow), sticky notes, text items, flat color picker, undo/redo, thumbnails, PNG export, History/Shared with me/Starred filters, and in-meeting modal whiteboard support.
- **Meeting Notes:** Start private local notes during any call with optional finalized live-caption transcript capture, auto-start toggle for future meetings, and `.txt` export.
- **Calendar:** Interactive week/month strip with selected-day agenda, quick scheduling, and full meeting detail sheet.
- **Starts Empty & Private by Default:** Zero fake users, chats, meetings, docs, or whiteboards. All workspace data stays **strictly on this device** (Room + DataStore). There are no accounts, no ads, no paid AI APIs, and no analytics.

## LiveKit Setup (Two-Device Video & Audio)

LiveKit uses a WebSocket URL (`LIVEKIT_URL`) and short-lived HS256 access tokens signed with **both** `LIVEKIT_API_KEY` and `LIVEKIT_API_SECRET`. SEEME supports two modes configured via the **Secrets** panel in AI Studio:

### Option A — Quick Prototype Testing (No Separate Server)
Open the **Secrets** panel in AI Studio and add:

```properties
LIVEKIT_URL=wss://<your-project>.livekit.cloud
LIVEKIT_API_KEY=<your-livekit-api-key>
LIVEKIT_API_SECRET=<your-livekit-api-secret>
```

Rebuild the app. SEEME signs tokens directly inside the prototype APK and supports joining, media, chat, reactions, and host controls against your LiveKit project.

> **Important:** Because Android APKs can be decompiled, **do not share an APK publicly** if it was built with `LIVEKIT_API_SECRET`. Before releasing publicly, switch to Option B and remove `LIVEKIT_API_KEY` / `LIVEKIT_API_SECRET` from client secrets.

### Option B — Recommended for Production (Token Server)
Run the included server in `server/` (or deploy it to Cloud Run, Render, Fly.io, etc.) so `LIVEKIT_API_KEY` and `LIVEKIT_API_SECRET` stay strictly off the Android device:

```bash
cd server
npm install
export LIVEKIT_URL="wss://<your-project>.livekit.cloud"
export LIVEKIT_API_KEY="<your-api-key>"
export LIVEKIT_API_SECRET="<your-api-secret>"
export HOST_TOKEN_SECRET="$(openssl rand -hex 32)"
npm start
```

Available routes:
- `GET /health` — Server status check
- `POST /api/token` — Issues a signed LiveKit JWT for `{ roomName, participantIdentity, participantName, isHost }`
- `POST /api/room/mute` — Host-only remote mute (single participant or mute all)
- `POST /api/room/remove` — Host-only remove participant
- `POST /api/room/end` — Host-only end room for everyone

Then set these two **public** endpoint values in the **Secrets** panel in AI Studio (when both are set, token-server mode automatically takes precedence):

```properties
LIVEKIT_URL=wss://<your-project>.livekit.cloud
LIVEKIT_TOKEN_ENDPOINT=https://<your-token-server>/api/token
```

Rebuild the app and check **More → Settings → Connection** to verify the detected configuration.

> Without LiveKit endpoints configured, SEEME lets you open a **Local only** room from the Pre-join screen to test camera, microphone, screen share, chat history, captions, meeting notes, whiteboard, and layout controls on a single device.

## Keyboard Shortcuts (External Keyboard / ChromeOS)
- `M` — Mute / unmute microphone
- `V` — Start / stop camera
- `S` — Start / stop screen share
- `H` — Raise / lower hand
- `C` — Toggle chat panel
- `P` — Toggle participants panel
- `Esc` — Close open panels

## Deep Links
- `https://seeme.app/join/<10-digit-id>`
- `seeme://join/<10-digit-id>`
- Legacy links (`https://ksmeet.app/join/<10-digit-id>`, `ksmeet://join/<10-digit-id>`) remain supported.

## Credits
Developed by **Kundan Sharma**.
