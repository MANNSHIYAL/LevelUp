# Hunter System

A Solo Leveling style life system: hourly quests, XP, ranks and (in later steps) strict app and website blocking that can only be changed from your PC.

## Run it
1. Install Android Studio (Koala or newer) and open the `SoloFocus` folder.
2. Let Gradle sync. Android Studio creates the Gradle wrapper for you.
3. Plug in your phone with USB debugging on (or start an emulator) and press Run.

## Daily timetable

### Weekdays (Mon-Fri)
| Time | Quest | XP |
|---|---|---|
| 5:30 - 5:40 | Wake Up Ritual | 15 |
| 5:40 - 6:05 | Morning Run (easy / intervals / tempo / strides) | 30 |
| 6:05 - 6:45 | Training (Push / Pull / Legs / Core / Circuit) | 50 |
| 6:45 - 7:40 | Dawn Study, 2 Pomodoros | 50 |
| 7:40 - 8:00 | Shower & Get Ready | 10 |
| 8:00 - 8:30 | Breakfast + Day Intent | 10 |
| 8:30 - 19:30 | Office (locked) | - |
| 19:30 - 20:30 | Fresh up & chores (locked) | - |
| 20:30 - 21:00 | Dinner | 10 |
| 21:00 - 22:00 | Deep Study Session | 60 |
| 22:00 - 22:20 | Active Recall | 25 |
| 22:20 - 22:30 | Plan Tomorrow & Journal | 15 |
| 22:30 - 5:30 | Lights out, 7 hours of sleep | 20 |

### Weekends (Sat-Sun)
| Time | Quest | XP |
|---|---|---|
| 6:00 - 6:15 | Wake Up Ritual | 15 |
| 6:15 - 7:15 | Training (Sat long run, Sun mobility + core) | 60 |
| 7:15 - 8:00 | Shower + Breakfast | 10 |
| 8:00 - 10:00 | Deep Study I | 80 |
| 10:00 - 10:15 | Reset Walk | 5 |
| 10:15 - 12:15 | Deep Study II | 80 |
| 12:15 - 13:00 | Lunch | 10 |
| 13:00 - 14:00 | Chores & errands (locked) | - |
| 14:00 - 16:00 | Mock Test / Past Papers | 80 |
| 16:00 - 17:00 | Outdoor Activity / Hobby | 20 |
| 17:00 - 18:00 | Family & Friends | 15 |
| 18:00 - 19:00 | Read / Skill Project | 25 |
| 19:00 - 20:00 | Sat: Creative Hour, Sun: Weekly Review | 15 / 40 |
| 20:00 - 20:30 | Dinner | 10 |
| 20:30 - 21:30 | Revision Session | 40 |
| 21:30 - 22:30 | Wind Down | 15 |
| 22:30 - 6:00 | Lights out | 20 |

Edit `app/src/main/java/com/hunter/system/data/Schedule.kt` to change any time or XP value.

See `PROGRESS.md` for the build roadmap and `BUILD_APK.md` to get an installable APK.


## Current design (after Step 9)
All settings are on the phone (GATE tab). There is no desktop app and no VPN. See PROGRESS.md.
