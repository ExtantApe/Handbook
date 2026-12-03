# Test audit

Kept by this repo's owning session, per `~/Code/CLAUDE.md`, "Test self-audits". Newest first.

## 2026-12-02: graves wording for the void (K949)

| Promise | Unit | Bot |
| --- | --- | --- |
| Where graves are off, the page says dropped things don't last and things lost to the void are gone | PlayerPageTest | yes (Nether, graves off) |
| The kept book says the same, without naming the world | KeptBookTest, PageLibraryTest | yes |

Gaps skipped: a bot falling into the void in a world without graves. What happens then is the game's own behaviour and LanternGraves doing nothing, read from its code; LanternGraves' own suite covers void deaths where graves are on.

## 2026-12-02: More commands page (K944)

| Promise | Unit | Bot |
| --- | --- | --- |
| Only commands this player and a player with only default permissions may use are listed | MoreCommandsTest | yes (stand-in admin command, GriefPrevention, LanternGraves, LuckPerms) |
| Admin commands never show on it, for admins and operators too; everyone gets the same list | MoreCommandsTest | yes (5 kinds of player) |
| The game's and server's own commands, and Handbook's own, aren't listed | MoreCommandsTest (Handbook's own) | yes |
| `more-commands.skip` leaves commands out by name or alias, with or without a slash | MoreCommandsTest | yes |
| A config rule switches it off | MoreCommandsTest | yes |
| The kept book holds no list, and points to the page | MoreCommandsTest | yes |
| A failing command read hides the page and is logged | MoreCommandsTest | |
| An alias Paper lists as its own command shows once | MoreCommandsTest | yes (`/graves`) |
| A description can't make a button, a warning or pull in a fact | MoreCommandsTest | |
| Its buttons only fill the chat box | | yes |
| `handbook why` gives a count and no names | MoreCommandsTest | yes |
| `command-list` can't be combined with `book-only` | MoreCommandsTest | |

Gaps skipped: a plugin that checks permission inside its command code can't be seen by any server API, so nothing tests it; the README says so. A real client's click is the same suggest event the bots read.

Reading the server's command map (`ServerCommands`) has bot tests only, because it needs a real Paper server. The first bot runs caught that the map hands out nothing through `forEach`, so this stays a bot test. Bot results: 159 of 159 on Paper 26.1.2, 26.2 and 26.3.

## 2026-12-01: homes page (D365)

| Promise | Unit | Bot |
| --- | --- | --- |
| The homes page is a player page that needs no plugin, permission or fact, and shows on a bare server | HomesPageTest | yes |
| Children under the never-admin block still see it | HomesPageTest | |
| It teaches beds and respawn anchors | HomesPageTest | yes |
| It says the same on screen, in the kept book and in every world | HomesPageTest, KeptBookTest | yes (Nether) |
| Every kind of config rule hides it; a section rule hides one section; a bad rule hides only it | HomesPageTest | yes (`enabled: false`) |
| No built-in page uses an em dash | PageLibraryTest | yes (homes page) |
| An empty menu says so and hands out no book. A bare server now has the homes page, so these run with it switched off and with config missing | | yes |

Gaps skipped: whether the game really sets a spawn point from a bed or anchor is the game's behaviour, not Handbook's. The wording was checked against the game's rules by reading, not by a bot sleeping in a bed (bots can't use blocks on 26.3).

## 2026-12-01: second review fixes

| Promise | Unit | Bot |
| --- | --- | --- |
| Defaults are written only on a true first start; a missing config later hides every page and the log says how to restore it | HandbookConfigTest | yes |
| The kept book holds nothing that depends on the world, and is the same in every world | KeptBookTest | yes |
| The kept book is rebuilt on a world change | | yes |
| `book-only` sections stay off the screen | KeptBookTest, PageLibraryTest | |
| Built-in pages make no promise the plugins don't keep (checked against a list of banned phrases) | PageLibraryTest | yes |
| The never-admin block also shuts `why`, `who`, `check` and `reload`, and offers no handbook commands | ReportsTest | yes |

Gaps skipped: lecterns and chests holding the book (bots can't use blocks on 26.3; the book's content is the same object, covered by KeptBookTest). The circles wording can't be checked against code that isn't here, so the page now promises nothing about circles.

## 2026-11-30: version 0.1

Unit tests are in `src/test`, bot tests in `test/suite.mjs`.

| Promise | Unit | Bot |
| --- | --- | --- |
| `handbook.admin` plus `handbook.never-admin`, a never-admin group or a nested one shows no admin page (menu, screen book, item, suggestions, `why`) | AdminLockTest | yes |
| Operators without `handbook.admin` see no admin page | AdminLockTest | yes |
| Config can't widen an admin page, and `check` says so | AdminLockTest, ReportsTest | yes |
| A page file can't turn a built-in admin page into a player page | PageLibraryTest | yes |
| A broken or missing config hides pages | HandbookConfigTest, AdminLockTest | yes |
| A throwing permission check hides the page | AdminLockTest, PlayerPageTest | yes |
| A widened player page with a missing plugin stays hidden | PlayerPageTest | yes |
| The book item holds no admin text | RenderTest | yes |
| `why`, `who`, `check`, `reload` need the console or `handbook.manage`; `admin` is console only | | yes |
| A manager without `handbook.admin`, or under the never-admin block, hears nothing about admin pages from `why`, `who`, `check`, `reload`, usage or suggestions, bad files included | ReportsTest | yes |
| `/help` lists only this player's pages and every click lands right | RenderTest | yes |
| One book: no duplicates, no copying, full inventory refused, nothing dropped | WorkScreensTest | yes |
| A stale book is swapped in its slot on join and respawn; lost pages leave it | | yes |
| Death with the book on the cursor, a grid or a table gives one book back and no grave takes it | | yes |
| A copy in an open chest is left alone | WorkScreensTest | yes |
| A Handbook never lies on the ground: thrown, or held on the cursor or grid when leaving | | yes |
| A bad page file hides only itself and is logged once | PageLibraryTest | yes |
| Facts that fail hide their section | FactsTest | read from real plugins only; failure is unit tested |
| Starts without GriefPrevention or LanternGraves | | yes |
| No private names in the repo | `scripts/leak-check.sh`, run in CI and before pushing | |

- Gaps skipped: how the menu and book look in a real client, a real click in a client, the narrator, phone clients (bots can't see them). Lecterns and bookshelves (bots can't use blocks on 26.3, and Handbook makes no promise about copies left there). First-join and respawn switches turned off are read by HandbookConfigTest and not tried with a bot. A fact failing on a live server is unit tested only.

## 2026-11-30: first audit (starter kit)

- Promises: none yet.
- Covered: none yet.
- Gaps added: none.
- Gaps skipped (and why): none.
