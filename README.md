# FW Launcher

A lightweight native Android home-screen replacement from Ford Walls.

## Current stable release

The first owner-approved stable edition is v1.0.0 (internal version code 35). Download the permanently signed APK and its SHA-256 checksum from [GitHub Releases](https://github.com/sargteapot/Fw-Launcher/releases/latest), or use FW Hub once it lists the release. A new release is available only after the signed workflow completes.

### Features

- Configurable home pages, grid and persistent dock; portrait and landscape support.
- Native Android widgets, folders with icon previews, icon shapes and configurable appearance.
- Searchable application drawer, custom groups and local frequent-app counts.
- Optional Smart Home with explicit refresh. The upcoming patch hides its refresh control in launcher settings instead of the workspace.
- Local Nova archive/JSON shortcut import, portable FW shortcut export/import and confirmed undo.
- Layout reset under **Launcher settings > Backup & migration > Reset & recovery** only.

### Backup and limitations

Export shortcuts before major changes. Portable layouts include pages, app positions, folders and dock, not widget bindings, wallpaper or appearance preferences. Nova subgrid positions are approximated; some special shortcuts, widget data and preferences cannot migrate. Existing widgets must be removed before replacing a layout. Reset removes widget bindings after saving the empty layout; shortcut undo does not restore widgets. Smart Home learns only from launches through FW Launcher.

Android 10 or later. The package and permanent signing identity remain unchanged across releases. The in-app update checker recognises stable releases only; FW Hub handles updates. No usage-access permission, account, external migration service or automatic APK installation is required.

Development status and known limitations: [live handover](docs/HANDOVER.md).
