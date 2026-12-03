# Wording check, 2026-12-01

Every built-in page line that tells a player what another plugin does was checked against that plugin's code. Kids read these pages as promises, so a line stays only if the code backs it everywhere the page can show, the kept book included. `PageLibraryTest.builtInPagesMakeNoPromiseThePluginsDontKeep` stops the old promises coming back.

What was checked against:

- **LanternGraves** 0.4.0, `~/Code/ExtantApe/LanternGraves` on main: `Grave.mayOpen` (the owner, or a player the owner shared it with), `GraveService` (the death screen gives the grave's position, and a grave file is removed only once the grave is empty), `Placement` (what has nowhere to go stays in the grave), `Markers` (the gold outline is shown only to players who may open the grave), `GraveListener` (right-click collects) and `GraveCommand` (`/grave` with nothing after it lists your graves). With `keep_inventory` on, or in a world in `disabled-worlds`, no grave is made, so lines say "what you would drop", which is nothing when everything is kept.
- **Posse**: its code isn't in `~/Code/ExtantApe`, so nothing about it could be checked. The page promises nothing about who hears your chat.
- **GriefPrevention** is a third-party plugin, not in `~/Code/ExtantApe`. The protection promise was taken out. The how-to lines (which tool, right-click two corners) were already there and are unchanged in substance.

## Old and new

| Where | Old | New |
| --- | --- | --- |
| claims.yml, section `chest` (line 11) | Place a chest. The land around it is now yours. Nobody else can break or open things there. | Removed. A chest makes a claim only if GriefPrevention's settings allow it, trusted players and staff can still build there, and none of it could be checked in code. |
| claims.yml, new section `no-claims` | (the page was hidden where claims are off) | ! You can't claim land in this world. |
| claims.yml, new `book-only` section | (the book held what was true for the world it was made in) | Some worlds let you claim land. **[/help claims]** tells you about the world you're in. / There, hold a **{gp.tool.claim}** and right-click one corner, then the opposite corner. To see a claim, right-click with a **{gp.tool.inspect}**. |
| claims-more.yml, page `when: gp.claims.here` | The More land page showed only where claims are on, so the kept book left it out. | The page shows in every world. Its lines (starting blocks, blocks per hour, making a claim bigger) are the same everywhere. |
| graves.yml, section `grave` (line 13) | Your things stay safe in a grave, with a lantern on top. Only you can open it. | In this world, what you would drop when you die goes into a grave, with a lantern on top. Only you, and friends you share it with, can open it. |
| graves.yml, section `grave` (line 14) | The death screen tells you where. Up close, a gold outline shows it through walls. | The death screen tells you where it is. You see a gold outline around it, even through walls. |
| graves.yml, section `grave` (line 15) | Right-click the lantern to get everything back. Graves never go away. | Right-click the lantern to take your things back. Anything that doesn't fit stays in the grave. A grave stays until it's empty. |
| graves.yml, section `no-graves` | ! Here, your things drop on the ground. | ! This world has no graves. What you drop when you die lands where you died. It doesn't last, so pick it up soon. / ! If it falls into the void, it's gone. (Changed 2026-12-02, see below.) |
| graves.yml, new `book-only` section | (the book held what was true for the world it was made in) | Some worlds have graves and some don't. **[/help graves]** tells you about the world you're in. / Where there are graves, what you would drop when you die goes into a grave, with a lantern on top. Only you, and friends you share it with, can open it. / ! Where there are none, what you drop lands where you died. It doesn't last, and if it falls into the void, it's gone. (Changed 2026-12-02, see below.) |
| circles.yml, title | Who can hear you | Circles |
| circles.yml, section `circle` | Your chat goes to your **circle**: the people you play with. / **[/circles]** shows who can hear you. | This server has **circles**. Type **[/circles]** to find out about yours. |
| circles.yml, section `worlds` (line 17) | In some worlds, only your circle can hear you at all. | Removed. |
| contents.yml, section `footer` (line 10) | Lost this book? It comes back when you respawn, or click [Get your Handbook] in /help. | Lost this book? Type **[/help book]** to get another. |

Why each change:

- "Only you can open it" was false once a grave is shared with `/grave trust`.
- "Graves never go away" was true only until the grave is emptied, and "get everything back" wasn't true with a full inventory.
- "Up close" didn't match the code: the outline is shown to everyone who may open the grave, at a long view range.
- "Stay safe" and "Here, your things drop" were false with `keep_inventory` on, and the kept book carried whichever one matched the world it was made in.
- The circles lines promised chat privacy that couldn't be checked.
- The book only comes back on respawn while `book.give-on-respawn` is on, and "[Get your Handbook]" in a book was plain text, not a button. `/help book` always works when there's room.

## 2026-12-02: deaths in the void, and worlds without graves

Checked against LanternGraves 0.4.0 on main, `GraveService.onDeath` and `chooseSpot`, for the one-block world and for void losses (K949).

- Where graves are on, a death in the void or in lava still makes a grave. It goes on the last safe ground the player stood on, or on solid ground at the world spawn if there's none on record. The page already said "what you would drop when you die goes into a grave", which stays true, so that line is unchanged.
- In a world listed in `disabled-worlds`, LanternGraves does nothing and the game drops items as usual. Dropped items vanish after a while, and items that fall into the void are destroyed. The old line "stays on the ground" was false on both counts.
- The one-block world is in `disabled-worlds` today, so its deaths make no grave and void losses go to OneVoid's meter. The owner's decision D376 (one-block deaths make a grave, except void losses) needs a LanternGraves change that isn't built yet. These pages describe today's code. When D376 is built, the graves page needs a line for worlds where void losses make no grave, read from a new LanternGraves fact.

| Where | Old | New |
| --- | --- | --- |
| graves.yml, section `no-graves` | ! This world has no graves. What you drop when you die stays on the ground. | ! This world has no graves. What you drop when you die lands where you died. It doesn't last, so pick it up soon. / ! If it falls into the void, it's gone. |
| graves.yml, `book-only` section (line 3) | ! Where there are none, what you drop stays on the ground. | ! Where there are none, what you drop lands where you died. It doesn't last, and if it falls into the void, it's gone. |
