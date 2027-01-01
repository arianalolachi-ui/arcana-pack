# Game check

Plays a scripted scenario in a **real client**, with nobody at the keyboard, and saves screenshots. It works while the
screen is off, and several worktrees can start it: only one plays at a time, the others wait their turn.

```
./gradlew :gamecheck:runClientCheck -Pscenario=pack        # one scenario, or several: -Pscenario=pack,perks
./gradlew :gamecheck:runClientCheck                        # all of them
```

About 25 seconds for one scenario. The pictures are in `gamecheck/build/shots/<scenario>/`; **look at them**: a run
that passes only means that no step failed and the player never died. The game's log is in the task's output; its own lines start with
`[gamecheck]`.

## Writing a scenario

One file per topic in `gamecheck/scenarios/<name>.txt`, one step per line, `#` for comments. Every scenario starts in a
fresh flat world, in first person, with no key held, the staff in the right hand and an automatic GUI scale, in Creative (`cmd gamemode survival` for the health bar and damage).

| Step | What it does |
|---|---|
| `cmd <command>` | runs a command for the player, at the player, with full rights (no `/`). If the player is in a crater, heights (`~`) count from the flat ground, and after `cmd tp @s` they always stand on ground and never inside blocks |
| `check <command>` | the scenario fails unless this command succeeds with a result above 0, such as `check execute if entity @a[name=Ben,gamemode=survival]` |
| `chat <command>` | the same, but as if the player typed it, so its answer shows in the chat |
| `wait <ticks>` | 20 ticks are a second |
| `key <name> [ticks]` | presses a key, or holds it for that long: `jump`, `use`, `attack`, `forward`, `sneak`, or a mod's own such as `kick`, `open_staff` |
| `hold <name>` / `release <name>` | holds a key while other steps run |
| `look <yaw> <pitch>` | turns the player; pitch 90 is straight down |
| `view first\|third\|front` | camera |
| `hand left\|right` | the player's main hand |
| `for X in a b c` ... `end` | plays the steps between once for each word, with `{X}` replaced by it |
| `cursor <x> <y>`, `click [right]` | mouse in a screen |
| `scroll <notches>`, `type <text>` | mouse wheel (below 0 is down), typing into a screen |
| `gui <scale>` | GUI scale, 0 for automatic |
| `window <width> <height>` | size of the game window. Last step only: on this PC the graphics driver connection is lost when the window grows again (2026-12-28) |
| `drag <x> <y>` | drags from where the mouse is |
| `button <text>`, `escape` | presses a button of a screen, closes the screen |
| `camera` | from here on the log says whenever Minecraft moves the view by itself: the tilt of being hurt, the sway of walking, turns and jumps, and how far a shaking picture is from where you look |
| `distortion 0.5` | sets the option "Distortion Effects", 0 to 1: how much the picture shakes |
| `quit <text>` | presses a button that leaves the world, and fails unless Minecraft goes for the title screen and the world is saved and closed. Last step only |
| `friend <name>` | a second player joins, beside the first. Nobody plays them: `cmd execute as <name> at @s run ...` |
| `dying allowed` | from here on the scenario goes on when the player dies |
| `shot <name>` | saves a screenshot. Fails if the player's head is inside a block |

New mods go into `gamecheck/build.gradle` as another `runtimeOnly project(...)`. Nothing here is ever part of a mod jar.

## The build to play with, and two games

- `./gradlew :gamecheck:pack` puts our five mods, Fabric API and `pack/INSTALL.txt` into one zip in `build/pack/`.
- `./gradlew :gamecheck:runPackCheck -Pscenario=whole_run` plays a scenario with those very jars, started as a normal
  install starts them. Pictures: `build/packshots/`. Add `-Parcana.autostart` for `autostart` and `two_host`.
- **Two games:** `./gradlew :gamecheck:runPackCheck :gamecheck:runPackGuest --parallel -Pscenario=two_host -Parcana.autostart`.
  The second game joins the first over a real connection, which only this PC can reach. `host <port>` opens the world,
  `await <name>` waits for someone, and a scenario that begins with `guest <port>` has no world of its own: it can only
  press keys and take pictures, and the host's commands move its player.
  `-Pguest=<scenario>` picks another one than `two_guest`: `-Pscenario=perks_two_host -Pguest=perks_two_guest` or `flock_two_host` with `flock_two_guest` (no autostart).
