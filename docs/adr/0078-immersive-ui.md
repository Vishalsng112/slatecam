# ADR 0078 — Immersive full-screen field UI

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability) / 9 (product shell)
- **Depends on:** ADR 0032 (portrait UI), ADR 0008 (console UI)

## Context

The status bar reserved a strip at the top of every screen, and the console
already spends that space on the exposure column and tool row. The app is a
field monitor and recorder, so system chrome competes with the viewfinder on
phones and tablets. The notification bar is not needed during a take, but the
operator still needs a way to reach notifications.

## Decision

1. **Immersive sticky mode while the app is open.** `MainActivity` calls
   `setDecorFitsSystemWindows(false)`, hides `WindowInsets.Type.systemBars()`
   and uses `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`.
2. **The bars are transient, not disabled.** A swipe from an edge reveals the
   status and navigation bars over the app; they hide again after the normal
   timeout. Notifications, quick settings and gesture navigation remain
   reachable.
3. **Reapply on resume and focus.** Entering the app, returning from the
   background or regaining window focus reapplies the immersive flags so the
   bars do not stay visible after a dialog or notification.
4. **Use the cutout area.** The window requests
   `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`, so the layout extends beside a
   notch or punch-hole instead of leaving a reserved band.
5. **No route exception.** The capture viewfinder, playback, settings and help
   all run immersive; the status bar is not restored per screen.

## Consequences

- The viewfinder and console gain the status-bar strip on every route.
- The clock, battery and notification icons are not permanently visible; a
  swipe reveals them. A field monitor prioritises the frame over system status.
- Layout does not shift when the transient bars appear; they draw over the app.
- Screenshots and device evidence no longer include the system bars.
- The navigation gesture area remains usable because the navigation bar is
  transient rather than suppressed at the input level.

## Alternatives considered

- **Hide only the status bar** — rejected: the navigation bar still reserves an
  edge, and mixed visibility looks inconsistent on gesture navigation.
- **Lean-back immersive** — rejected: the first touch would permanently restore
  the bars, which is disruptive on a touch-first camera UI.
- **Disable the notification shade** — rejected: the operator must still be able
  to reach notifications and settings; hiding is enough.
