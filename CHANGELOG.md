# Changelog

## 0.1.0-alpha (development)
Initial native launcher foundation, fixed-grid pages, search, dock, simple folders, widget hosting prototype, layout persistence, update metadata check and CI. No production release.

## 0.2.0-alpha (development)
Focused launcher scope; no dedicated Hub UI. Swipe home pages and open drawer; local frequent and new/updated tabs, optional toggles; basic icon size and drag-to-swap/folder flow, widget vertical sizing and touch protection; AndroidX back navigation. Pending CI and device testing.

## 0.3.0-alpha
Approved FW neon icon, Falcon Blue drawer and controls, swipe-only page navigation, direct drawer-to-home and dock icon placement with persistent blank slots, direct swapping and folder drop. Device testing pending.

## 0.4.0-alpha
Transparent workspace and dock, fixed slot measurements, no persistent home buttons, long-press FW home menu, wallpaper picker, selectable default home, widget management menu, validated layout migration and independent recovery copy. Device upgrade verification pending.

## 0.5.0-alpha
FW-branded personalisation bottom sheet with quick action tiles and labelled home controls, searchable app and widget pickers, cleaner drawer and tab styling, drag cancellation cleanup. No layout schema or signer changes.

## 0.6.0-alpha
Performance pass: asynchronous app discovery and icon decoding, recycled drawer tiles, bounded icon cache, widget host reuse, pointer-owned drag and tolerant slot targeting. Existing layout and signer retained. Device testing pending.

Sixth-alpha retry: fix remaining Boolean return, increase bounded icon cache, fixed drawer tile height and fewer repeated icon/label/layout updates.

## 0.7.0-alpha
Drawer sort selector, custom app groups and order editor, most-used sorting and session-stable random order. Existing extra tabs remain unchanged. Tests for grouping and shuffle stability.

## 0.8.0-alpha
Redesigned FW Launcher settings with grouped cards, switches and local icons. Move drawer sort and custom group management into settings; keep custom group navigation in drawer. Preserve all existing preferences.

## 0.9.0-alpha
Fix clipped multi-line app names, consistent icon alignment and font-scale-aware sizing across home, dock and drawer. Shared tile geometry tests.

## 0.10.0-alpha
Swipe down from the top of the app drawer to return home. Preserve ordinary app scrolling and drag gestures. Gesture regression tests.

## 0.11.0-alpha
FW-styled app shortcut menus, edge-hold page navigation and provisional new pages saved only on successful drop, bounded drag overlay. Edge navigation tests.

## 0.12.0-alpha
Use measured home workspace for app rows, distribute spare height, preserve existing slot indices; improve widget management with supported width/height sliders, preview and saved widths. Existing app icon size setting clarified.

## 0.13.0-alpha
Free home-screen widget positioning, long-press direct movement and blue resize handles, optional persisted positions, existing widget ID/size retention, native interaction outside edit mode. Placement and migration tests.

## 0.14.0-alpha
Hold one app over another to create a folder, add to existing folders, quick swap preserved, styled folder menu and rename. Correct widget layout parameter compilation failure.

## 0.15.0-alpha
Improve native widget binding, Android 12+ size reporting and listening lifecycle; widget status and non-destructive refresh. Blank clock widget root cause unconfirmed until device test.

## 0.16.0-alpha
Drag existing widgets or shortcuts to temporary trash target, hold and release to remove; safe cancellation and widget host cleanup after verified save.

## 0.17.0-alpha
Pinned widget search by application name, widget label or package, clear control, result count and recycled picker rows.

## 0.18.0-alpha
Recognise published alpha releases, compare numeric version codes, FW-themed update result and secure FW Hub handoff. No independent installer.

## 0.19.0-alpha
Owner-selected stable-only in-app update checks. Ignore alpha releases; retain themed status and FW Hub installation handoff. Tests reject experimental/draft releases.

## 0.20.0-alpha (candidate)
Bounded private layout revision history, safe empty-page deletion and reordering, moving folder members to current page, widget size reporting retry and exact dp, housekeeping regression tests. Portable backup/restore and device clock scaling not yet verified or complete.

## 0.21.0-alpha (candidate)
Native widget resize refresh: exact measured-size cache, deferred post-layout reporting, one guarded options retry, and optional rounded host clipping with matching editing outline. No custom widgets, provider hacks or additional permissions. Device testing pending.

## 0.22.0-alpha (candidate)
Snap widget placement, moves and resizing to measured home-grid cells; preserve provider limits and native widget bindings. Apply committed size to the attached host and clip the entire native widget with optional rounded corners. Grid regression tests; device refresh and visual QA pending.

## 0.23.0-alpha (candidate)
One bounded native host reconnect after committed widget resize; rounded clipping of the visible provider surface and thin Falcon Blue accent frame. Optional styling, existing grid and widget IDs retained. Device validation pending.

## 0.24.0-alpha (candidate)
Per-widget Falcon Blue border switches, independent of rounded clipping, persisted with the layout. Existing global styling switch retained. No widget refresh or binding changes.

## 0.25.0-alpha (candidate)
Closed folders preview first four member icons, compact anchored expanding folder grid, direct member drag to home/dock, and folder settings on long press. Safe member-drop regression tests. Device QA pending.

## 0.26.0-alpha (candidate)
Selectable launcher-wide icon shapes with squircle default, custom corners and optional legacy size normalisation; cached native adaptive/legacy icon rendering. Existing layout and widget behaviour unchanged. Device QA pending.

## 0.27.0-alpha (candidate)
Responsive wide-screen home and drawer columns, compact tablet dock, measured widget grid, compact drag preview with hidden source artwork, preserve visible page across rotation. Optional wide-screen adaptation; stored layout unchanged. Device QA pending.

## 0.28.0-alpha (candidate)
Read-only local Nova structured JSON layout and preferences preview, validated candidate mapping, explicit conversion warnings and synthetic regression tests. No destructive import, raw backup upload, additional permissions or dependencies.

## 0.29.0-alpha (candidate)
Read-only native Nova ZIP/SQLite backup preview with bounded private parsing, sparse-page mapping, explicit omissions and synthetic regression tests. No destructive import or preference changes.

## 0.30.0-alpha (candidate)
Confirmed Nova shortcut import, portable FW shortcut layout export/import, private verified pre-import undo, replacement guard for existing/pending widgets, strict component validation and unique package activity fallback. Appearance/widget migration remains unsupported.

## 0.31.0-alpha (candidate)
Preserve home columns and imported fixed rows across rotation; adaptive drawer only. Decode encoded Nova components. Larger configurable icons, optional dock labels, single-line labels and full-width tablet dock. Existing backup/undo retained.

## 0.32.0-alpha (candidate)
Independent persistent dock capacity (five by default, one to seven configurable), safe resizing, preserved imported docks and portable layout roundtrip.

## 0.33.0-alpha (candidate)
Opt-in Smart Home with installed essentials and locally recorded frequent apps, manual preview/refresh, dedicated page and protective guards. No additional permissions.

## 0.34.0-alpha (candidate)
Confirmed placement reset with separate shortcut-only undo, preserved preferences and safe post-save widget ID cleanup.

## 1.0.0 — first owner-approved stable edition

- Consolidates the tested alpha feature set, with reset and reset undo nested exclusively in settings.
- Preserves the permanent signing identity, package and upgrade-compatible version code.
- Adds a combined placement/migration/reset regression test and explicit stable release gate.
- Known limitations: shortcut-only portable backup; widget rebinding and full Nova preference/half-cell migration are not implemented. Device testing of latest features remains necessary.

## 1.0.1-alpha (candidate)

- Remove Smart Home's visible header and refresh button from the workspace. Setup and refresh are settings-only; existing layout and Smart Home behavior preserved.

## 1.0.2-alpha (candidate)

Android pinned shortcut confirmation and launch support; manual HTTP(S) website links, safe placement and backup compatibility. Smart Home protects saved links. Actual browser compatibility pending device QA.

## 1.0.3-alpha (candidate)

- Dismiss drawer search keyboard consistently when returning home; clear focus before removing the drawer, use modern and legacy IME hide APIs, retry safely after window focus. Search Done also dismisses keyboard. Device QA pending.

## 1.0.4-alpha (candidate)

Recover missing Android-pinned shortcuts, accept shared web links with confirmation, and report last native pin request stage locally. Reddit native failure still requires device diagnosis.

## 1.0.5-alpha (candidate)

App-published shortcut picker, preserve existing pins, clipboard quick-add, better local website icon/title and clearer share action. Native Reddit request suppression remains unconfirmed.
