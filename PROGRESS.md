# Hunter System: build progress

Android (Kotlin + Jetpack Compose) app plus a Windows desktop controller.
Resume rule: finish the first unchecked item below, tick it, then move on.

## Steps
- [x] **Step 1: Timetable + project + Hunter UI** (v0.1.0)
  - Weekday and weekend schedules in `data/Schedule.kt`
  - Level / rank formulas in `data/Leveling.kt`
  - Status screen and Quest screen, Solo Leveling style
  - Progress is **in memory only**
- [x] **Step 2: Persistence, XP, levels, rewards, punishments** (v0.2.0)
  - Progress saved in SharedPreferences JSON (`data/Store.kt`), rules in `data/Engine.kt`
  - Failed quest = XP loss + penalty quest; penalty expires next day 11:59 PM with double loss
  - Pomodoro (25/5) required to clear study quests; abandoning costs 5 XP
  - Gold, streak (80% of a day's XP), streak XP multiplier, perfect-day bonus
  - Reward shop: Penalty Pardon, Streak Shield, Social Pass, Cheat Meal, Movie Night
- [x] **Step 3: Reminders** (v0.3.0)
  - `reminders/Reminders.kt`: exact alarms for the next 3 days, 5 min before / at start / before deadline
  - `reminders/ReminderReceiver.kt`: posts the alert, skips it if the quest is already cleared
  - `reminders/BootReceiver.kt`: reschedules after reboot, app update, clock/timezone change
  - Loud alarm channel for the wake quest, notification permission prompt, ALERTS panel with test button
- [x] **Step 4: App blocking + spirits + UI makeover** (v0.4.0)
  - `block/GuardService.kt`: accessibility service, full-screen overlay + send-home, counts daily minutes
  - `block/BlockPolicy.kt`: allowed only in chores/leisure slots, within budget (20 min/day), never with a pending penalty or during focus
  - `block/BlockConfig.kt`: rules read-only on phone; `BlockStore.save` reserved for desktop sync (Step 6)
  - `block/AdminReceiver.kt`: device-admin uninstall shield; tamper lock flag exists but defaults OFF until Step 6
  - `data/Spirits.kt`: 6 spirit animals, bond/level, XP buffs, weaken on failed quests
  - New UI: animated background, XP ring, corner-bracket panels, SPIRITS and GATE tabs, level-up popup, System taunts
- [x] **Step 5: Website blocking + UI v2** (v0.5.0)
  - `block/WebShieldService.kt`: local VPN that only captures DNS (fake DNS 10.99.0.2). Blocked sites get NXDOMAIN when the Gate is closed; others are forwarded to 1.1.1.1 / 8.8.8.8. DoH provider hostnames are blocked so browsers fall back to it. Web time counts against the daily budget.
  - Enabled from the GATE tab (one VPN consent); restarts on boot / app open if consent exists
  - UI v2: particle background, awakening intro (typewriter), timeline quest log with live countdown ring, stat radar, portal on GATE tab, quest-cleared burst, red penalty takeover, sliding nav bar, staggered entrances (local VPN DNS filter so it works in every browser)
- [ ] **Step 6: Windows desktop controller + secure pairing** (the only place limits can be changed; phone settings locked behind a pairing token)
- [ ] **Step 7: Polish** (weekly review screen, ranks, animations, final checks)

## Getting an APK
No Android SDK in the build sandbox, so the APK is built by GitHub Actions (`.github/workflows/build-apk.yml`). See `BUILD_APK.md`.

## Known limits
- Steps 1 to 5 have not been compiled in this environment (no Android SDK available); open it in Android Studio and report any sync or build error.
- Quests can only be cleared while their time window is active.
- Web Shield limits: Chrome 'Secure DNS' or Android 'Private DNS' (strict) can hide lookups from the filter; apps/OS DNS caching lets an already-resolved site keep working for its TTL; VPN can still be switched off in Settings until Step 6 (tamper lock).


## Step 6 DONE: Windows Architect controller
- Electron app (desktop/), Architect theme with six spirit animals, signed link protocol to the phone (see DESKTOP.md).
- Phone GATE tab hidden via FeatureFlags.GATE_TAB=false; gate details live in the controller's Sanctum tab.
- Phone: setup card + link screen, tamper lock, 72h emergency unlock.
- Android code of this step is uncompiled locally; build via Actions and report any error.


## Step 7 DONE: weekly review
- WeeklyReview.kt (pure Kotlin, tested): Mon-Sun bars, grade S-F, best/weakest day, verdict.
- Phone: WEEKLY REVIEW card on Status. Desktop: same panel on The Hunter tab (status JSON `week`).
- Fixed: RAISE SHIELD (device-admin screen must be launched for result, not as new task).
- Version 0.7.0. All planned steps are complete; further work is polish from your testing.

## Step 8 (feedback round), done in sub-steps, one zip each
- 8.0 DONE desktop recovery when phone says "not paired" (Forget and bind again)
- 8.1 DONE quest popup (details + penalty) + START/COMPLETE timer + history log (GameState.history)  - 8.2 DONE early-finish bonus (fitness/wake/prep/recall only, 40%-90% of planned time) + LOG tab (read-only past days)   - 8.3 DONE running
- 8.4 special occasions + re-planning    - 8.5 progress report                - 8.6 Health Connect (Samsung Health syncs into it)

- 8.3 DONE morning run: weekdays wake 5:30-5:40, run 5:40-6:05, training 6:05-6:45, study 6:45-7:40, get ready 7:40-8:00. Sunday has an easy run + 30 min mobility. Saturday's long run is the training itself.

- 8.4a DONE (phone side of special occasions): data/Planner.kt (Plan, Planner.replan), data/PlanHost.kt (storage), every consumer reads Plan.forDate(). Occasions can only be created from the desktop; that UI/protocol is 8.4b (next).
- 8.4 DONE: desktop Occasions tab (add/cancel, preview of the rearranged day after Proclaim); phone validates (OccasionRules) and re-plans. Occasion windows count as free for the social gate (within budget).
- 8.5 DONE: progress report (data/Report.kt, tested). Phone: LOG tab > REPORT. Desktop: The Hunter tab. Built only from days that have history, so it fills in as you use START/COMPLETE.
- 8.6 NEXT: Health Connect (steps/workouts).

## Step 9: Architect discontinued, everything on the phone (DONE)
- Removed: desktop controller (moved to _archive/desktop-architect-discontinued, not built), PC link server, local VPN Web Shield, device-admin uninstall shield, tamper lock. No VPN, no device admin, no INTERNET permission.
- GATE tab is back and editable on the phone: daily budget, sealed apps (searchable list of installed apps), sealed websites, and SPECIAL OCCASIONS sheet (add/cancel, day re-plans).
- Websites are blocked by the Guard reading the address bar of Chrome, Samsung Internet, Firefox, Brave, Edge, Opera and DuckDuckGo. Other browsers are not covered.
- Guard is the only system feature left (accessibility). Some banks refuse to open while any accessibility service is on: switch the Guard off while banking.
- 8.6 DONE: Health Connect 1.1.0 (steps + workouts from Samsung Health) on the Status BODY card; FITNESS quest popups show recorded exercise minutes in the window.
- NOTE: the fixed signing key (app/hunter-debug.keystore) lets new builds install over old ones.
