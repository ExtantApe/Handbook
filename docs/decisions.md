# Decisions

Dated decisions for this repo, newest last.

- 2026-11-30: created from the ops starter kit, area `minecraft-plugins`.
- 2026-11-30: the plugin is named Handbook, builds its pages for each player, and server admins choose what shows (owner decision D364).
- 2026-11-30: one function decides who sees a page and stops at the first no. A check that throws or can't be read hides the page.
- 2026-11-30: an admin page needs `handbook.admin` (off by default, operators included) and is refused to anyone with `handbook.never-admin` or in a `never-admin.groups` group. Config and page files can't widen it or make it a player page.
- 2026-11-30: a `config.yml` that can't be read hides every page. This is stricter than the design, which hid ruled pages and admin pages, because an unreadable file can't say which pages it rules. A bad `never-admin` part hides every admin page. One bad rule hides the page it's for.
- 2026-11-30: `handbook.never-admin` is always checked. A `never-admin.permission` in config adds a second node and never replaces the first.
- 2026-11-30: page files also take `permission`, `when` and `unless`.
- 2026-11-30: `/help <topic>` opens a book holding that topic and an All topics button, because a client opens a book at page 1. `/help all` is the whole book.
- 2026-11-30: book text uses dark blue and dark red. The chat colors, aqua and gold, can't be read on parchment.
- 2026-11-30: the book item holds player pages only, and leaves out facts that change often (claim blocks left).
- 2026-11-30: first join is marked on the player, so players who already exist get a book the first time they join after Handbook is installed.
- 2026-11-30: only the player's inventory, cursor and the input slots of an open work screen count as theirs. A chest or other container is never read or changed.
- 2026-11-30: the More commands page waits for a later version.
- 2026-11-30: a manager who is under the never-admin block gets no page names from files that are bad or refused. Such a file can't say reliably whether it's an admin page. Reports still count them.
- 2026-11-30: a Handbook never becomes an item on the ground. Leaving the server with it on the cursor or in a crafting grid would otherwise throw it down as a second copy. A thrown or spilled Handbook disappears, and `/help book` gives another. Found by the bot tests.
- 2026-11-30: `handbook.manage` alone shows nothing about admin pages. In game, reports include them only for a player who passes the same locks as for reading them (`handbook.admin` and no never-admin block). This replaces the part of the entry above about blocked managers: it now covers every player who fails those locks. Reports still count bad files and config problems. Found by the trust and safety review.
- 2026-12-01: the default `config.yml` is written only when `plugins/Handbook` doesn't exist yet. A `config.yml` deleted later hides every page until it's back, and the log says how to copy the default out of the jar. Writing it again would quietly drop the never-admin groups and narrowing rules. Found by the Opus review.
- 2026-12-01: the kept book says the same in every world. A section or page whose `when` or `unless` names a world fact (`gp.claims.here`, `lg.graves.here`) stays out of the book, and a `book-only: true` section says what's true everywhere. Copies in chests or on lecterns can't be rebuilt, so this is the only way they can't promise graves where items drop. The book is also rebuilt on world change, so config rules by world follow its holder. Found by the Opus review.
- 2026-12-01: built-in pages claim only what the other plugins' code backs. LanternGraves was checked line by line. Posse's code isn't in this workspace, so the circles page promises nothing about chat. GriefPrevention's protection promise was taken out. Old and new wording are in `docs/wording-check.md`. Found by the Opus review.
- 2026-12-01: the never-admin block also shuts `handbook why`, `who`, `check` and `reload` in game, whatever `handbook.manage` says, because they name other players, worlds and groups. A config that can't be read counts as blocked, so in game those commands wait until it's fixed; the console still has them. Found by the Opus review.
- 2026-12-01: a built-in homes page teaches beds and respawn anchors as the way to set where you come back (owner decision D365). It describes the game's own rules, so it needs no other plugin and shows even on a server with none of the soft dependencies; the menu is no longer empty there. Its lines are the same in every world, so the kept book carries it unchanged. A server whose plugins change where players respawn turns it off with a config rule or replaces it with its own `homes.yml`.
- 2026-12-02: the graves page describes what LanternGraves does today (K949). Where graves are off, it says dropped things don't last and things lost to the void are gone. It doesn't describe D376 (one-block deaths make a grave, except void losses), because that change isn't in LanternGraves yet; the page changes when it is.
