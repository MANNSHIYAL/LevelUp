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
- [ ] **Step 5: Website blocking** (budget/sites list already in BlockConfig) (local VPN DNS filter so it works in every browser)
- [ ] **Step 6: Windows desktop controller + secure pairing** (the only place limits can be changed; phone settings locked behind a pairing token)
- [ ] **Step 7: Polish** (weekly review screen, ranks, animations, final checks)

## Getting an APK
No Android SDK in the build sandbox, so the APK is built by GitHub Actions (`.github/workflows/build-apk.yml`). See `BUILD_APK.md`.

## Known limits
- Steps 1 to 4 have not been compiled in this environment (no Android SDK available); open it in Android Studio and report any sync or build error.
- Quests can only be cleared while their time window is active.
