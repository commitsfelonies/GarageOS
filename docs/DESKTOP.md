# GarageOS Windows Desktop Application (Tauri 2)

GarageOS ships a native **Windows desktop application** built with **Tauri 2** (`frontend/src-tauri/`) wrapping the shared React + TypeScript UI and connecting to your GarageOS Spring Boot backend and PostgreSQL database.

> **Architecture Note:** The Windows `.exe` is a desktop frontend client—PostgreSQL, S3/RustFS, and the Java 21 Spring Boot API are **not** bundled inside the installer. Start your backend via Docker Compose or locally before signing in, or configure a remote backend URL inside the app's Server URL bar.

---

## Key Desktop Capabilities

- **Native HTTP + Cookie Transport (`desktop_http_request`):** API calls, `HttpOnly` refresh token cookies (`reqwest` cookie jar), and S3 presigned uploads/previews route natively through Rust, preventing Chromium WebView2 `loopback`/Private Network Access CORS blocks and cross-port `SameSite` cookie drops.
- **Configurable Backend URL:** Defaults to `http://localhost:8080` (matching Docker Compose Nginx `/api` proxy) and can be changed or tested at runtime via the **Server URL** bar on both the sign-in screen and workspace header without editing code or rebuilding.
- **Offline / Unreachable Backend Handling:** Displays clear offline status, the target URL, Docker startup guidance (`docker compose -f infra/docker-compose.yml up -d`), and a **Retry** button instead of falling back to mock data.
- **Least-Privilege Permissions (`frontend/src-tauri/capabilities/default.json`):** Only grants main window controls, desktop notifications (`tauri-plugin-notification`), and external URL opening strictly restricted to `http://*` and `https://*` (`tauri-plugin-opener`). Arbitrary filesystem access and shell execution are disabled.
- **Keyboard Shortcuts:** `Ctrl+K` focuses Global Search, `Alt+1` through `Alt+7` jump across primary workspace sections, and `Escape` closes active popovers/search bars.

---

## Prerequisites for Building From Source (Windows)

1. **Node.js 22+** and `npm`
2. **Rust toolchain** (`rustc` + `cargo` via `rustup`)
3. **Visual Studio Build Tools / C++ MSVC** (Desktop development with C++ + Windows SDK)
4. **Microsoft Edge WebView2 Runtime** (pre-installed on Windows 11 and most Windows 10 systems; installer uses Tauri's `downloadBootstrapper` if missing)

---

## Running in Desktop Development Mode

1. Start the backend services:
   ```bash
   cp infra/.env.example infra/.env
   docker compose -f infra/docker-compose.yml up -d
   ```
2. Launch Tauri dev window:
   ```bash
   cd frontend
   npm install
   npm run desktop:dev
   ```

---

## Building the Windows `.exe` & Installer

```bash
cd frontend
npm install
npm run desktop:build
```

Build outputs:
- **Standalone Executable:** `frontend/src-tauri/target/release/garageos.exe`
- **Windows NSIS Installer:** `frontend/src-tauri/target/release/bundle/nsis/GarageOS_0.1.0_x64-setup.exe`

---

## Installing & Running

1. Ensure the GarageOS backend is running (for example `docker compose -f infra/docker-compose.yml up -d`).
2. Double-click `GarageOS_0.1.0_x64-setup.exe` (installed per-user without requiring admin elevation; **note: builds without a code-signing certificate are unsigned and may show a Windows SmartScreen prompt**).
3. Launch **GarageOS** from the Start Menu or Desktop shortcut, or run `garageos.exe` directly.
4. Use the **Server URL** toggle if your backend runs on a non-default port or host (such as `http://localhost:8081` or an HTTPS deployment).
