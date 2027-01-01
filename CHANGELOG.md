# Changelog

## Unreleased

- Shorter full-inventory reply to `/help book`, now one chat line. Unit tests pass; the bot check for it was updated but not run, and nothing was seen in a real game client.

## 0.1.0 (2026-12-03)

First version: page files and built-in pages, one visibility check with the admin-page lock, a clickable `/help` menu and on-screen book, the Handbook item, live facts from GriefPrevention and LanternGraves, and `handbook why`, `who`, `check`, `reload` and `admin`.

- A homes page teaches beds and respawn anchors (D365). It needs no other plugin, so a server without GriefPrevention or LanternGraves now shows one topic. Tested: 9 new unit tests and bot checks, 136 in all, passing on Paper 26.1.2, 26.2 and 26.3. Not tested: the game's own bed and anchor behaviour; the wording was checked against the game's rules by reading only.

- The graves page now matches LanternGraves for worlds without graves: dropped things don't last, and things that fall into the void are gone (K949). Tested: 86 unit tests, and the whole bot suite (136 checks, including the Nether with graves off and the kept book) on Paper 26.1.2, 26.2 and 26.3. Not tested: a real void death in a world without graves; that is the game's own behaviour, read from LanternGraves' code and the game's rules.

- A More commands page lists the plugin commands every player may use, with each plugin's description, as buttons that fill the chat box (K944). Admin commands never show, even to admins. It's on screen only; the kept book points to it. Tested: 16 unit tests, and bot checks with a plain player, a kid, a blocked admin, an operator and an admin, a stand-in command only operators may use, the skip list and a rule that switches it off. Not tested: a real client clicking a command, and plugins whose commands check permissions inside the command, which Handbook can't see.
- The bot suite waits between bursts of commands, because Paper kicks a player who sends about ten at once, and a bot that was already kicked no longer stalls the run on the way out. Tested: the whole suite, 159 checks, on Paper 26.1.2, 26.2 and 26.3.

Tested:

- 77 unit tests.
- 129 bot checks, all passing on Paper 26.1.2, 26.2 and 26.3, with LuckPerms, GriefPrevention and LanternGraves. They cover the admin-page lock, the management commands, what `/help` shows and where its clicks go, the book item, a broken page file, and starting without GriefPrevention or LanternGraves.
- Two faults the bot checks found are fixed. A blocked manager could see the names of bad or refused page files. Leaving the server with the Handbook on the cursor or crafting grid dropped it on the ground.
- A fault found in review is fixed. A manager without `handbook.admin` could see admin page names, hide reasons and file errors in `why`, `who` and `check`. The page count after `reload` and the usage line gave away less, and are fixed too. They still see how many bad files and settings problems there are. Tab suggestions name no admin page. The server's own answer for `/handbook ` still lists the word `admin`, a console-only command.
- Fixes from a second review, each with a test that failed before the fix (7 unit tests and 11 bot checks failed on the old jar):
  - A deleted `config.yml` is no longer written again. Defaults are written only when `plugins/Handbook` doesn't exist yet. After that, a missing config hides every page and the log says how to get the default back.
  - The kept book leaves out anything that depends on the world, so it says the same everywhere, in chests and on lecterns too. It's also rebuilt on a world change.
  - Player wording was checked against LanternGraves and GriefPrevention, and lines that couldn't be proven were reworded. The circles page makes no privacy promise. Old and new wording are in `docs/wording-check.md`.
  - `handbook.never-admin` and the never-admin groups now also block `why`, `who`, `check` and `reload`.

Mocked or not tested:

- The circles plugin was a stand-in with its name and permission. The bots reach 26.2 and 26.3 through ViaVersion and ViaBackwards.
- A test-only plugin opened the chest, crafting table and anvil, threw items and made a permission check fail.
- Nobody has looked at the menu or book in a real game client or phone client, clicked them there, or tried the narrator.
- Lecterns and bookshelves weren't tried. The kept book in a chest or on a lectern is covered by unit tests only.
- The circles plugin's code wasn't available, so nothing about circles was checked against it. GriefPrevention's behaviour was taken from its docs and the bots, not its code.
- A live fact that fails to read is covered by unit tests only.
