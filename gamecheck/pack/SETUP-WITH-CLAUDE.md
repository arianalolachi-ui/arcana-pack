# Setting up the Arcana test build with Claude

**For the player:** unzip the whole zip first. Then open the Claude desktop app (the Code tab) or Claude Code in the
unzipped folder and say: *"Read SETUP-WITH-CLAUDE.md and set this up for me."* Claude on the website can't do this,
because it can't reach your PC. You sign in to Minecraft yourself; never give Claude your password.

Everything below is for Claude.

---

## What this is

Arcana is a set of five Fabric mods for **Minecraft: Java Edition 26.4** that turns it into a two-player, Noita-like
descent. The person you are helping wants to play it with a friend who has the same zip. Your job: get the game to
start with these exact files, change as little as possible on the PC, and say plainly what you did.

| Needed | Version |
|---|---|
| Minecraft: Java Edition | @MINECRAFT@ exactly |
| Fabric Loader | @LOADER@ or newer |
| Fabric API | @FABRIC_API@ (already in `mods`, don't download it) |
| Java | none to install: the Minecraft Launcher brings its own |

## Rules

- Look before you change anything, and tell the player what you found and what you are going to do.
- **Ask before every download and every install.** Name the program, where it comes from and why it is needed.
- Download only from the official sites: `minecraft.net` and `fabricmc.net`. No other launchers or mirrors.
- The player signs in, accepts licence terms and clicks through Windows' own permission questions. Don't ask for or
  type passwords or codes. The player needs to own Minecraft: Java Edition; if they don't, stop there and say so.
- Never delete worlds, mods or settings that were there before. Move other mods aside instead, and say where to.
- Don't change firewall, router or antivirus settings. Nothing here needs it.

## Steps

1. **Check what is there.** The game folder is `%APPDATA%\.minecraft` on Windows,
   `~/Library/Application Support/minecraft` on a Mac and `~/.minecraft` on Linux. Look for:
   - the Minecraft Launcher itself;
   - `versions/@MINECRAFT@` (Minecraft @MINECRAFT@ has been started once);
   - `versions/fabric-loader-*-@MINECRAFT@` (Fabric is installed for it);
   - what is in `mods`.
   Skip every step below that is already done.
2. **Check the files in this folder.** `CHECKSUMS.txt` lists the SHA-256 of the six `.jar` files in `mods`. Compare them
   (`Get-FileHash` in PowerShell, `shasum -a 256` elsewhere). If one differs, the zip is damaged: ask for it again.
3. **Launcher.** If it is missing, ask, then get it from `https://www.minecraft.net/download`. The player signs in and
   starts Minecraft @MINECRAFT@ once up to the title screen, then closes the game and the launcher.
4. **Fabric.** If it is missing, ask, then get the installer from `https://fabricmc.net/use/installer/`. Choose client,
   Minecraft @MINECRAFT@ and the newest loader, and keep "create profile" on. Afterwards check that
   `versions/fabric-loader-*-@MINECRAFT@` exists.
5. **Mods.** The game has to be closed. Make the `mods` folder if there is none. If it holds other mods, ask, then move
   them to a new folder beside it, such as `mods-before-arcana`. If it holds an older Arcana build, replace those files.
   Then copy the six files from this zip's `mods` in, and compare the checksums once more. Nothing else belongs in there.
6. **Start it.** The player opens the launcher, picks the `fabric-loader` installation for @MINECRAFT@ and clicks Play.
   It works if the title screen comes up and Singleplayer, Create New World leads into a green valley with a cave mouth
   and a staff in the hand.
7. **Explain how to play together** in a few words. `INSTALL.txt` has it: the Friends List, who hosts, the controls.

## If something goes wrong

Read `logs/latest.log` in the game folder, and the newest file in `crash-reports` if there is one.

| What you see | What it is |
|---|---|
| "Incompatible mods found", or a mod "requires" something | wrong Minecraft or Loader version, or a file missing from `mods` |
| "registry entries that are unknown to this client" when joining | the two players have different builds: both need the same zip |
| The game closes while loading, without a crash report | seen once by the makers, cause unknown: start it again. If it repeats, update the graphics driver from its maker's site (ask first) |
| No Fabric installation in the launcher | close the launcher fully, run the Fabric installer again with "create profile" on |
| The friend's world can't be joined | the host has to set World Options, Multiplayer to Online and invite; both must be friends in Minecraft's Friends List |

If you can't solve it, don't try other versions or change the mods. Give the player the last error from the log and what
they did just before it, in a form they can send to their friend. Leave out names, folders with the user's name and
anything about the account.

## Taking it out again

Delete the six files from `mods` and move the player's own mods back. Worlds stay where they are.
