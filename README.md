# Donut Pay FX (Fabric 1.21.4, client-side)

Effects + sounds when someone pays you:
- 1M   simple     - 10M  pretty cool    - 100M crazy
- 1B   insane     - 10B+ extremely crazy

## Build
1. Install JDK 21.
2. In this folder run:  `gradle wrapper` (once, needs Gradle installed), then `./gradlew build`
   (Windows: `gradlew build`)
3. Jar appears in `build/libs/donut-pay-fx-1.0.0.jar` (use the one without `-sources`).
4. Drop it in your `.minecraft/mods` folder with Fabric Loader + Fabric API for 1.21.4.

## Test it
- `/fake pay 1m`, `10m`, `100m`, `1b`, `10b`, `100b`, `1t` (optional name: `/fake pay 1b Steve`)
- `/fake lb demo` fills the leaderboard with 100 fake players, `/fake lb real` goes back
- `/fake bid 5m Steve` places a test bid in a live auction
- `/money donated add Steve 5m` adds to a player's leaderboard total
- `/reset leaderboard` wipes the leaderboard (asks you to confirm first)

## Keys
- `#` leaderboard (podium top 3 + places 4-100, scroll with wheel/arrows)
- `F5` auction (search every item, set time + min bid, start)
- `F10` on-screen sign (rename, text, optional timer, free width/height, drag it anywhere)
- Right Shift: change those keys

## If real payments don't trigger it
The mod matches text like "<name> paid you $1,500,000". Open `DonutPayFx.java`, find `PAY`,
and edit the regex to match what DonutSMP really shows in your chat.

## Notes
- Check DonutSMP's rules on client mods. This only plays sounds/particles/titles, but servers differ.
- Version numbers in gradle.properties may need bumping; get current ones at fabricmc.net/develop.

## Easiest way to get the jar (no installs)
1. Make a free GitHub account, create a new repo, and upload everything in this folder
   (keep the `.github` folder).
2. Go to the repo's **Actions** tab, open the latest "build" run (or click "Run workflow").
3. Download the **donut-pay-fx-jar** artifact and unzip it. That `.jar` is your mod.

## Uploading to Modrinth
Create a project, then upload the jar as a version with:
- Loader: Fabric    - Game version: 1.21.4    - Environment: Client-side only
- Dependency: Fabric API (required)
