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
- [ ] **Step 3: Reminders** (exact alarms + notifications per quest, reschedule on boot)
- [ ] **Step 4: App blocking** (AccessibilityService + UsageStats, daily minute limits, block overlay, Device Admin uninstall protection)
- [ ] **Step 5: Website blocking** (local VPN DNS filter so it works in every browser)
- [ ] **Step 6: Windows desktop controller + secure pairing** (the only place limits can be changed; phone settings locked behind a pairing token)
- [ ] **Step 7: Polish** (weekly review screen, ranks, animations, final checks)

## Getting an APK
No Android SDK in the build sandbox, so the APK is built by GitHub Actions (`.github/workflows/build-apk.yml`). See `BUILD_APK.md`.

## Known limits
- Steps 1 and 2 have not been compiled in this environment (no Android SDK available); open it in Android Studio and report any sync or build error.
- Quests can only be cleared while their time window is active.
