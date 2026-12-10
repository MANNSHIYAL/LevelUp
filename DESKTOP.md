# The Architect: Windows controller (Step 6)

The only place the blocked apps, blocked sites, daily budget and phone lock can be changed.

## Get the exe
1. Push this project to GitHub. 2. Actions tab, "Build Windows controller", Run workflow. 3. Download the `Architect-Windows` artifact, unzip, run the portable `.exe`.
Or from source on Windows: install Node 20, then `cd desktop && npm install && npm start`.

## First run
1. Forge your seal (password). It is stored only as a scrypt hash on this PC.
2. On the phone: finish setup steps 1-4 first (Guard, Web Shield, uninstall shield, alerts). Then step 5 shows the phone address and a 6-digit code valid 5 minutes.
3. Enter address and code on the PC. Both must be on the same Wi-Fi.
4. After linking, the phone turns its tamper lock on and has no editing screens. Edit on the PC, then press "Proclaim to phone".

## The GATE tab
The phone's GATE tab is hidden with `FeatureFlags.GATE_TAB = false` (app/src/main/java/com/hunter/system/FeatureFlags.kt). All its code remains; set it to `true` to bring it back. Its details (gate open/sealed and why, minutes used and left, defenses, windows) are in the controller's Sanctum tab.

## Honest limits
Guard/VPN permissions can only be granted on the phone. Before linking, or with the tamper lock off, the Hunter can disable them. Emergency unlock on the phone takes 72 hours and can be cancelled from the PC. The phone must be awake and on the same network to be edited; Chrome "Secure DNS" can bypass the site filter.

## Special occasions
Occasions tab: name, date, from/until. After Proclaim the phone moves that day's quests into the remaining time (shrinking them if needed, skipping the least important without penalty as a last resort). Quests already done or over never move. Cancel an occasion and, after Proclaim, the day returns to normal. Social apps follow the daily budget during an occasion.
