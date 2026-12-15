# Handbook

An in-game guide for Paper servers: a /help menu and a book that show each player what they can do.

**Status:** version 0.1.0, released on 2026-12-03 and running on a live server since then. 102 unit tests pass. 159 bot checks pass on Paper 26.1.2, 26.2 and 26.3 with LuckPerms, GriefPrevention and LanternGraves installed, plus a made-up stand-in for the circles plugin. The bots reach 26.2 and 26.3 through ViaVersion and ViaBackwards. It hasn't been seen in a real game client or on a phone client.

## What it does

- **`/help` is a clickable menu** that lists only the topics this player can use. It replaces the server's own `/help` for players; the console keeps the original.
- **Each topic opens as a book on screen**, with Back, List and Next. `/help all` opens every topic in one book.
- **A book to keep**, called Handbook. New players get one, it comes back on respawn, it's brought up to date when they change world, and `/help book` gives it again. It can't be copied by crafting. If the inventory is full the player is told, and nothing is dropped. A Handbook that's thrown away or spilled disappears, and the player can ask for another.
- **Pages follow the server.** A page can need a plugin, a command, a permission, a group or a world. If something it needs is missing, it's hidden.
- **A homes page** teaches beds and respawn anchors, the game's own way to set where you come back. It needs no other plugin.
- **A More commands page** lists the other plugins' commands this player may use, each with that plugin's own description. Clicking one puts it in the chat box. A command is listed only if a player with no extra permissions could use it too, so admin commands never show there, even to admins. The game's and the server's own commands aren't listed. `more-commands.skip` in `config.yml` leaves out more. The list is made fresh each time and isn't in the kept book.
- **Live facts** from GriefPrevention (claim tools and block numbers) and LanternGraves (whether graves are on in this world). If a fact can't be read, that part is hidden.
- **Admin pages** are on screen only, never in the book item.
- **The kept book says the same in every world.** Anything that depends on the world (whether graves or claims are on) stays on screen. In the book, a page says what's true everywhere and points to `/help <topic>` for the world you're in.

When Handbook can't tell whether someone may see something, it hides it. A check that fails hides the page. A `config.yml` that can't be read hides every page until it's fixed.

### Admin pages

A player sees an admin page only with the permission `handbook.admin`. Being an operator isn't enough.

Anyone with `handbook.never-admin`, or in a group listed under `never-admin.groups`, never sees one, whatever else they've been granted. They also can't use `handbook why`, `who`, `check` or `reload`, even with `handbook.manage`, because those name other players, their worlds and groups. Use this for children's groups. Config rules can hide or narrow an admin page. A rule that would widen one hides that page, and `handbook check` says why.

A LuckPerms `*` wildcard also grants `handbook.never-admin`, so it hides the admin pages and the `handbook` commands from that person.

Groups are read from the `group.<name>` permission that LuckPerms gives each member.

### Limits

- A player can still put their Handbook in a chest, on a lectern or in a bookshelf and ask for another. The copy left behind holds player pages only, and keeps its old text. That text says nothing that depends on a world, so it can't promise graves where there are none. A config rule that hides a page in some worlds is applied to the book of the player holding it, not to copies left behind.
- The fast-changing claim block count shows on screen and is left out of the kept book.
- The homes page describes the game's own beds and respawn anchors. If a plugin on your server changes where players come back after dying, switch it off (`pages: homes: enabled: false` in `config.yml`) or put your own `homes.yml` in `plugins/Handbook/pages/`.
- The More commands page shows each plugin's description as its author wrote it, cut to about 70 characters. Handbook can't check those words. If a plugin decides who may use a command inside the command itself, Handbook can't see that: a plugin command with no permission is left out, and a Brigadier command with no requirement is listed.

## Works with

**Requires**

Requires nothing else.

**Works with**

None of these are needed for Handbook to work.

- **GriefPrevention**: gives live claim tool and block numbers.
- **LanternGraves**: tells whether graves are on in this world.

**Required by**

Nothing requires it.

## Install or build

Needs Paper 26.1 or newer and Java 25. GriefPrevention and LanternGraves are optional.

```
./gradlew build
```

The jar is `build/libs/Handbook-0.1.0.jar`. Put it in `plugins/` and start the server.

On its first start Handbook writes `plugins/Handbook/config.yml`. Then:

1. If children play on your server, list every group they're in under `never-admin.groups` in `config.yml`, and run `handbook reload`. Do this even if you also give them `handbook.never-admin`: a group in the list blocks the admin pages and the `handbook` commands whatever else that group is granted later.
2. Run `handbook check` from the console. It lists anything hidden and why.

Handbook writes the default `config.yml` only when `plugins/Handbook` doesn't exist yet. If `config.yml` is deleted later, every page stays hidden until it's back, so a lost file can't quietly drop your never-admin groups. To start from the default again, copy it out of the jar: `unzip -p plugins/Handbook.jar config.yml > plugins/Handbook/config.yml` (use your jar's name). If you make `plugins/Handbook/pages` before the first start, copy the default config in the same way.

Built-in pages are inside the jar. Your own go in `plugins/Handbook/pages/`, one file each, named after the page id. A file with the same id as a built-in page replaces it. A file can't turn a built-in admin page into a player page.

```yaml
id: example-travel
tier: player          # player or admin
title: "Getting around"
icon: COMPASS
order: 40
needs:
  plugins: [ExamplePlugin]
  commands: [examplecommand]
sections:
  - id: gates
    lines:
      - "Walk to a gate to go to another world."
      - "**[/examplecommand]** lists them."
```

A section can say `book-only: true`: it goes in the kept book and never on screen. Use it to say what's true in every world, next to sections that use `when` or `unless` with a world fact (`gp.claims.here`, `lg.graves.here`), which stay out of the book. `**bold**` makes words bold, `[/command <name>]` is a button that fills the chat box, and a line starting with `! ` is a warning. Quote the words yes, no, on and off, because YAML reads them as true or false. Rules for who sees what are described in `config.yml`. After a change, run `handbook reload` and then `handbook check`.

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/help` | everyone | The menu |
| `/help <topic>` | everyone | Opens one topic |
| `/help all` | everyone | Every topic in one book |
| `/help book` | everyone | Gives the Handbook, or updates yours |
| `handbook why <player> [page]` | console, or `handbook.manage` without the never-admin block | What a player sees, and why |
| `handbook who <page>` | console, or `handbook.manage` without the never-admin block | Which online players see a page |
| `handbook check` | console, or `handbook.manage` without the never-admin block | Bad, stale and refused pages |
| `handbook reload` | console, or `handbook.manage` without the never-admin block | Reads the files again |
| `handbook admin` | server console only | The admin pages as text |

All three permissions (`handbook.admin`, `handbook.never-admin`, `handbook.manage`) are off by default. `handbook.manage` doesn't open the admin pages, and does nothing for anyone under the never-admin block. In game, `why`, `who`, `check` and `reload` mention them only to someone who could read them: they need `handbook.admin` and no never-admin block. The console gets everything.

## Tests

`./gradlew build` runs the unit tests. The bot tests run on a throwaway local server: see the top of `test/suite.mjs` and `test/harness.mjs`.

## License

GPL 3.0 only (GPL-3.0-only). Copyright (C) 2026 EXTANT APE. See [LICENSE](LICENSE) and [NOTICE](NOTICE). Releases before this change were MIT and stay MIT.

### What this means for you

A plain summary, not the license itself. The LICENSE file is what counts.

- **Players and server owners:** use it for anything, free, including on a public or paid server. Running it for other people doesn't mean you have to share anything.
- **If you change it for yourself:** go ahead. Changes you keep to yourself stay yours.
- **If you share or sell a copy, changed or not:** give everyone who gets it the full source code under GPL 3.0, and keep the copyright and license notices.
- **If you build it into your own plugin and share that:** your whole plugin has to be GPL 3.0 too.
- **Businesses:** you can use it freely, but you can't ship a closed version.
