# 0.9.8-beta.6: home and app management

Home now prioritizes module status/controls and app management, followed by account/access, settings, Beta tools and version information. Repeated explanatory text and Beta maintenance actions no longer precede the primary controls. Registration, minimum-version gating, existing backups and module state remain intact.

App management has a toolbar, fixed search field with clear action, All/Scoped filters, result counts and a scrollable card list. Each card displays the actual installed application's icon, label, package, scope state and selected method. Configure and scope/restart actions share a row. Root/restart settings moved to a separate themed dialog accessible from the bottom button.

Icons are loaded from PackageManager on the existing background listing worker and rendered into bounded 48-dp bitmaps; an unavailable icon uses the package manager's default app icon. No extra package visibility or media permissions were added. Search/filter state survives activity recreation.

Verification: release build and full lintRelease passed. Emulator visual checks covered home and app management in light/dark themes, real icon display, case-insensitive search, clearing search, scoped filtering and the root settings dialog. Existing policyOnly UI regression passed for minimum-version gating and restored access. The emulator night mode was restored. Beta.6 was installed in place over Beta on test device e3b20843; Stable 0.9.7 remains installed separately. No target app was force-stopped for this UI change.
