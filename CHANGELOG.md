# Changelog

## 0.1.0 (not released)

First version: page files and built-in pages, one visibility check with the admin-page lock, a clickable `/help` menu and on-screen book, the Handbook item, live facts from GriefPrevention and LanternGraves, and `handbook why`, `who`, `check`, `reload` and `admin`.

Tested:

- 65 unit tests.
- 110 bot checks, all passing on Paper 26.1.2, 26.2 and 26.3, with LuckPerms, GriefPrevention and LanternGraves. They cover the admin-page lock, the management commands, what `/help` shows and where its clicks go, the book item, a broken page file, and starting without GriefPrevention or LanternGraves.
- Two faults the bot checks found are fixed. A blocked manager could see the names of bad or refused page files. Leaving the server with the Handbook on the cursor or crafting grid dropped it on the ground.

Mocked or not tested:

- The circles plugin was a stand-in with its name and permission. The bots reach 26.2 and 26.3 through ViaVersion and ViaBackwards.
- A test-only plugin opened the chest, crafting table and anvil, threw items and made a permission check fail.
- Nobody has looked at the menu or book in a real game client or phone client, clicked them there, or tried the narrator.
- Lecterns and bookshelves weren't tried.
- A live fact that fails to read is covered by unit tests only.
