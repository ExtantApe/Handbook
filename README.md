# Handbook

An in-game guide for Paper servers: a /help menu and a book that show each player what they can do.

**Status:** version 0.1, not released and not on a live server yet. 68 unit tests pass. 119 bot checks pass on Paper 26.1.2, 26.2 and 26.3 with LuckPerms, GriefPrevention and LanternGraves installed, plus a made-up stand-in for the circles plugin. The bots reach 26.2 and 26.3 through ViaVersion and ViaBackwards. It hasn't been seen in a real game client or on a phone client.

## What it does

- **`/help` is a clickable menu** that lists only the topics this player can use. It replaces the server's own `/help` for players; the console keeps the original.
- **Each topic opens as a book on screen**, with Back, List and Next. `/help all` opens every topic in one book.
- **A book to keep**, called Handbook. New players get one, it comes back on respawn, and `/help book` gives it again. It can't be copied by crafting. If the inventory is full the player is told, and nothing is dropped. A Handbook that's thrown away or spilled disappears, and the player can ask for another.
- **Pages follow the server.** A page can need a plugin, a command, a permission, a group or a world. If something it needs is missing, it's hidden.
- **Live facts** from GriefPrevention (claim tools and block numbers) and LanternGraves (whether graves are on in this world). If a fact can't be read, that part is hidden.
- **Admin pages** are on screen only, never in the book item.

When Handbook can't tell whether someone may see something, it hides it. A check that fails hides the page. A `config.yml` that can't be read hides every page until it's fixed.

### Admin pages

A player sees an admin page only with the permission `handbook.admin`. Being an operator isn't enough.

Anyone with `handbook.never-admin`, or in a group listed under `never-admin.groups`, never sees one, whatever else they've been granted. Use this for children's groups. Config rules can hide or narrow an admin page. A rule that would widen one hides that page, and `handbook check` says why.

A LuckPerms `*` wildcard also grants `handbook.never-admin`, so it hides the admin pages from that person.

Groups are read from the `group.<name>` permission that LuckPerms gives each member.

### Limits

- A player can still put their Handbook in a chest, on a lectern or in a bookshelf and ask for another. The copy left behind holds player pages only, and keeps its old text.
- The fast-changing claim block count shows on screen and is left out of the kept book.
- The More commands page isn't built yet.

## Install or build

Needs Paper 26.1 or newer and Java 25. GriefPrevention and LanternGraves are optional.

```
./gradlew build
```

The jar is `build/libs/Handbook-0.1.0.jar`. Put it in `plugins/` and start the server.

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

`**bold**` makes words bold, `[/command <name>]` is a button that fills the chat box, and a line starting with `! ` is a warning. Quote the words yes, no, on and off, because YAML reads them as true or false. Rules for who sees what are described in `config.yml`. After a change, run `handbook reload` and then `handbook check`.

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/help` | everyone | The menu |
| `/help <topic>` | everyone | Opens one topic |
| `/help all` | everyone | Every topic in one book |
| `/help book` | everyone | Gives the Handbook, or updates yours |
| `handbook why <player> [page]` | console, or `handbook.manage` | What a player sees, and why |
| `handbook who <page>` | console, or `handbook.manage` | Which online players see a page |
| `handbook check` | console, or `handbook.manage` | Bad, stale and refused pages |
| `handbook reload` | console, or `handbook.manage` | Reads the files again |
| `handbook admin` | server console only | The admin pages as text |

All three permissions (`handbook.admin`, `handbook.never-admin`, `handbook.manage`) are off by default. `handbook.manage` doesn't open the admin pages. In game, `why`, `who`, `check` and `reload` mention them only to someone who could read them: they need `handbook.admin` and no never-admin block. The console gets everything.

## Tests

`./gradlew build` runs the unit tests. The bot tests run on a throwaway local server: see the top of `test/suite.mjs` and `test/harness.mjs`.

## License

MIT. Copyright (c) 2026 EXTANT APE.
