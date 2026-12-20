# Truth or Dare 21+ (native Android, built by GitHub)

## Build it
1. Create a PUBLIC GitHub repo and upload everything in this folder.
   The hidden .github folder is often skipped by the web uploader: if the Actions tab shows no
   "Build APK", use Add file > Create new file, type .github/workflows/build.yml as the name,
   and paste in the contents of build.yml.
2. Open the Actions tab. "Build APK" runs on each push (or press Run workflow).
3. Open the finished run, download the truth-or-dare-apk artifact, unzip, install app-release.apk.

## How the app works
- Menu: pick a level (Real Life, Nasty, Naughty, Suggestive, Explicit, Mix It Up, or Custom).
- Settings: number of players (2 to 12), names, sound effects, music, your own cards.
- With 2 players every card is written for the two of you; with 3 or more, for a group.
- The bottle spins on a round table in a lit room; players sit around it, one seat per player.
- Each level has its own colours and its own background music.

## Cards (cards.json)
Three sections, each with "truths" and "dares" split by level name:
- "both": works for any number of players
- "pair": exactly 2 players (me / you / your partner)
- "group": 3 or more players (the person on your left, the group, ...)
The build bundles cards.json into the app (works offline from the first launch); after that
the app refreshes itself from this file on GitHub. Add cards, commit, then tap
"Refresh cards now" in Settings. No rebuild needed.

## Fonts, sound, icon
Font: Inter (open source, closest match to SF Pro). All sound effects and music are generated
in code. The launcher icon is an adaptive vector icon (app/src/main/res/drawable).
