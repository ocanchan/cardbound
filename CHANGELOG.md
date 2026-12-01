# Changelog

Newest first. The version lives in `build.gradle`. To release: bump it, move the "Unreleased" notes into a new
`## <version> (<date>)` section, and bump `PROTOCOL` in `FrameworkNetwork` (and in `showdown/net/ModNetwork` for Showdown packets) if a packet changed shape.
`/cardbound changelog` shows the newest released entry in game.

## Unreleased (next: 2.0.0)

- **EMI / JEI no longer take clicks meant for the binder.** The binder screen now reports its real area (book and tray, full height) as the container bounds instead of the default 176 x 166 box, so recipe viewers lay their panels and search box out beside it, and `storage/BinderInputGuard` gives the binder the mouse press, release and drag first (highest priority) when the pointer is in that column. A click on a hotbar slot no longer goes to the EMI search field. **Not compiled against Forge and not run in game, and not tried with EMI.**
- **Binder button, foil message, held binder, booster box recipe.** The tab under the open binder now says just "Open" / "Close" in a smaller font (`BinderScreen`). The "A foil card!" action bar message is gone: every pack holds a foil, so it showed on every opening and before the cards were turned; the pack opening now writes a rainbow "FOIL!" under a card only when that card is foil and face up (`PackRevealScreen`). The binder is held like a book being read: `BinderItem.initializeClient` gives the two handed crossbow arm pose (both arms raised), and the thirdperson display of the binder models is `rotation [0,180,0] translation [0,3.5,0] scale 0.8` (also in `tools/make_binder_3d.py`). Tune those numbers if it sits wrong; F3+T reloads them. New recipe `cardbound:booster_box` (`sets/BoosterBoxRecipe`, serializer in `CardDyes`): nine packs of the same kind in a full 3 x 3 grid craft that pack's booster box (built-in sets, Mystery, and any data-defined set pack). **Not compiled against Forge and not run in game.**
- **Deck stand, card tooltips, playmat icons, smaller reveal card.** New blocks `cardbound:<wood>_deck_stand` (11 woods like the card displays, crafted from 7 planks of that wood) (`furniture/DeckStandBlock`, `DeckStandBlockEntity`, `client/DeckStandRenderer`): a two-tier stand showing 4 deck boxes drawn with the deck box item's own model (dye and set designs show); right-click with a deck box to put it on the clicked spot, empty hand to take it back with its cards. Each wood uses its planks, with a stripped log trim. Deck boxes are drawn at 62% size, centred on their tier (the item renderer already centres a model on the origin). Every card item now shows `rarity code \u2022 strength` and its set under the name in any tooltip (`client/CardTooltips`, shares `CardInfo.headerLines`). The five playmat items had no display transforms and showed edge-on as a thin stripe in the inventory; they now have the standard block ones. The card in the pack opening is about 25% smaller (`bigSize`). **Not compiled against Forge and not run in game.**
- **Mystery booster rolls set first.** Each card (and the location card) now picks one set with equal chance among all sets, then runs the normal rarity roll inside that set, so a huge add-on (1000 cards) no longer fills the pack. New hooks `BoosterPackItem.rollPool` / `narrowLocations` (default: whole pool, so normal packs are unchanged); `MysteryBoosterItem` overrides them. Sets are read from the pack's set, the card definition's set, or the card provider's set key (else the mod id). **Not compiled against Forge and not run in game.**
- **New pack opening.** The pack animation is unchanged; after the flash the cards come out one at a time in the middle, sorted by rarity (common, uncommon, rare, epic; full art after the plain ones of the same rarity; foil does not change the order). Click the face-down card to reveal it (shake, flip, rarity effects as before), click again and it flies away and the next one comes out. After the last card all of them fly back and line up face up (two rows above 10 cards); hover one for name, rarity \u2022 strength and set. ESC / "Reveal all" jumps to the line-up; the button then reads "Close". Only `client/PackRevealScreen` changed. **Not compiled against Forge and not run in game.**
- **Binder tweaks.** The big hover card in the open binder no longer has a black plate behind it. The inventory tray under the binder is now vanilla-styled (grey raised panel, standard slot wells, vanilla-style tab button). Hovering a card shows its name, `rarity code \u2022 strength` (C common, U uncommon, R rare, E epic, FR full rare, FE full-art epic; strength Fragile / Weak / Standard / Strong / Super), the set, then the card's own tooltip lines (new `card/CardInfo`; `CardProvider.fullArt` lets a mod flag its full-art cards, a `FullArt` stack tag or `fullart` in the item id also counts). **This shows the strength tier to players, which was hidden before.** **Binder lectern:** the open book is no longer baked into the block model; `BinderLecternRenderer` draws the binder's own 3D models (boards, page leaf, same as the binder screen, so dye shows) with the real cards in the sleeves, and a page now turns when you click the left or right half (client animation in `BinderLecternBlockEntity`, 0.55 s). `has_binder=true` now uses the plain lectern model (`binder_lectern_open` is unused). **Not compiled against Forge and not run in game.**
- **Grading Station: slimmer, cleaner.** The pole is 2 x 2 px (was 2.5 x 3) with a 3 x 3 base, and the gantry head is smaller (10.5 x 2.5 x 5 px, was 10.5 x 3 x 6); the lens stays where it was. Removed the tier items (gold bars) circling the card, and the standing green rectangle (the curtain, also on the output pad): the fan of light from the lens and the scan line on the card remain. **Not compiled against Forge and not run in game.**
- **Binder shelf and binder lectern are now real blocks** (`cardbound:binder_shelf`, `cardbound:binder_lectern`, new package `furniture`). The shelf holds 4 binders standing spine-out (drawn with the binder item's own model, so dye and set covers show); put one in by right-clicking the front, take it out with an empty hand. The lectern holds one open binder with its real cards in the sleeves; click the right/left half of the book to turn the spread, sneak + empty hand to take the binder. Block entities keep the whole binder stack (cards, dye, set); both drop their binders when broken. Recipes, loot tables, lang, axe tag and creative tab entries added. **Not compiled against Forge and not run in game:** the binder angle on the shelf and the card placement on the lectern panel are worked out from the models and need a look in game.
- **Showdown Power is now a hidden strength tier rolled per pull.** The number 1-10 per card is gone. Every copy of a card gets one tier when it comes out of a Cardbound booster pack: **fragile (1) < weak (2) < standard (3) > strong (4) > super (5)**, rolled by weight 10 / 22 / 36 / 22 / 10 percent (`CardStrength`), so two copies of the same card can differ. It is stored on the stack as `CardboundStrength` (`CardMeta.strength / setStrength`; `Packs.rollStrength` for add-on packs) and the combat rules use the number as Power (matchup x2 / x1 / x0.5, then the location change, as before). **Players never see it:** the card badge, hand fan, tooltips, reveal screen and table animation show type, matchup, location change and the verdict only; `CardView` no longer carries Power and `ShowdownRoundResultPacket` sends the clash result instead of the scores (Showdown protocol 0.5.0). `/duel card` shows the tier to operators only. A copy with no rolled tier (old cards, `/give`, other mods' packs) counts as standard. Location type modifiers are now +1 / -1 (were +2 / -2) to fit the 1-5 scale. `power` in the Showdown data files and `ShowdownCardProvider.power` are ignored now. Cards with different tiers no longer stack. The core rules tests were rescaled to Power 1-5 and pass. **Not compiled against Forge and not run in game.**
- **Grading Station:** every card can be graded and the grade is rolled at random when grading finishes (same fee and time for all; new `gradingSeconds` config). Finished slabs lie still and stack on the output pad (up to 8) while more cards are graded; right-click the pad to take the top one. Saved block data key `Out` becomes `Outs` (old saves are read). **Fixed:** the card preview in the open binder was partly cut off. **Not compiled against Forge and not run in game.**
- **New Overworld, Nether and End binder art** (`tools/make_set_binder_art.py`). These three are now full colour: dye no longer changes the closed book or the front cover (the open boards still use the binder colour). **Not compiled against Forge and not run in game.**
- **New basic binder art and basic card back** (`tools/make_basic_art.py`). The card back replaces both `base.png` and the shared Cardbound back `cardbound.png` (the old one is kept as `cardbound_classic.png`). **Not compiled against Forge and not run in game.**
- **The Grading Station is now a wooden table, two blocks wide.** The left block (seen from the front) carries the machine: a raised slab with a recessed centering well and a raised console plate with the four-segment progress readout. The right block is the output pad. The card is lowered into the well and lies flat, face up, scaled to fit; a green hologram curtain sweeps back and forth along it (scan line, tint on the part passed, corner brackets, flash at each of the four stages), the tier items spiral in and a frame closes around it. The finished slab rises out of the well, is carried over to the pad and turns gently there, with a frame on the pad pulsing in the tier colour. Placing needs room for both blocks (the second goes on the player's right) and breaking either breaks both. New block state `part` (`main` / `extension`) replaces `half`; the block entity lives in the main part and the loot table drops only from it. Made of vanilla oak planks (no new textures) plus the old iron, deepslate and pad textures; mined with an axe (was a pickaxe), wood sound. Models `grading_station` (main) and `grading_station_extension` replace `_lower`, `_upper`, `_upper_lit`; the item model shows both blocks. `CARD_SCALE`, `SLOT_Y`, `PAD`, `CEIL`, `LENS_Y` are gone from `GradingStationRenderer`, replaced by `WELL_FLOOR`, `RIM_TOP`, `WELL_HX/HZ`, `FIT`, `PAD_X`, `PAD_TOP`. **Existing worlds:** an old two-block (tall) station is not converted: break it. `glass`, `cap`, `lens`, `lens_lit` textures are now unused. **Not compiled against Forge and not run in game.**
- **Binder shelf and lectern textures.** Original oak pixel art in the style of modern furniture mods (framed panels, shaded interior). Still models only: the blocks do not exist yet. **Tested:** previewed with a script. **Not run in game.**
- **New Deck Box look and set deck boxes.** The basic box is a tall flip-lid plastic box with a curved flap, blue by default and dyeable (its print is pretend text, no letters, and turns white on dark dyes). Deck Box + a set's booster pack (not the Mystery pack) crafts that set's deck box (Overworld, Nether, End have their own art; data and add-on sets use `textures/item/deck_box_sheet/<set>.png`, else a set colour). Cards inside are kept; set boxes cannot be dyed and still take any card. The box is open only while partly filled: the cap tips back on its hinge, the rim is notched and a deck stands inside (showing the basic card back, not the real card). Art and models: `tools/make_deck_box_art.py`. **Tested:** the generator runs and the models were previewed with a script. **Not compiled against Forge and not run in game.**
- **New 3D deck box model** (four options to choose from, each with a notch; option 1 is live for now; replaces the flat sprites) and **models for a binder shelf and a binder lectern**: `docs/BINDER_FURNITURE.md`. The shelf and lectern are models only for now (no blocks or code yet). Placeholder textures. **Not run in game**: the deck box's inventory/hand/frame transforms and its tint are unchecked.

- **New pack back.** The back of every booster pack now looks like the back of a real foil pack, so front and back can no longer be mixed up while the pack turns in the opening animation: flat set colour, a **silver seal down the middle**, small text lines (lines only, no letters), a logo plate, two tiny marks and a barcode. It is painted by code, not by hand: new `tools/pack_back.py` (`paint_back(draw, 32, 40, field, rim, ink, trim)`), called by `tools/make_pack_art.py` (Overworld, Nether, End), `tools/make_mystery_art.py` and the add-on art kit's `cardbound_art.py`, so regenerating keeps it. Only the `BACK` region (x 48..79, y 0..39) of `overworld.png`, `nether.png`, `end.png` and `mystery.png` changed; nothing else on any sheet. `python3 tools/pack_back.py <sheet>.png` repaints the back of an existing 256x256 sheet from its own colours (used for the Girls' Frontline, Gundam and Magic add-ons). The art kit (`tools/addon_art_kit/`, `ART_GUIDE_FOR_AI.md`) and the docs (`ART_STYLE.md`, `BINDER_AND_PACK_TEXTURES.md`, section "Pack back") describe it. The generic 64x64 pack is unchanged. **Tested:** the generators run, a pixel diff shows only the four BACK regions changed, and the kit makes a complete pack from `theme_example.json`. **Not compiled against Forge and not run in game.**
- **Pack opening uses the real pack art.** The pack on screen is now the pack's own texture sheet (`textures/item/pack_sheet/<set>.png`, so an add-on's or resource pack's art shows too), not a code-drawn pack. It pops up in the middle like the Totem of Undying (scales in with an overshoot), turns once on its vertical axis (front, side, back), bobs, shakes and glows, then faces front and its top crimp strip is ripped off (tilts open from the right, flies away, ragged edge left on the pouch), flash, cards come out as before. Same timeline and sounds, so nothing else in the screen changed. The set is taken from the cards (one set: its sheet; several sets: the Mystery sheet; no sheet: the generic one). If the sheet cannot be read the old code-drawn pack is used. New `client/PackSheetArt`, `SetSheets.packTexture`. **Not compiled against Forge and not run in game.**
- **Mystery booster** (`cardbound:mystery_booster`, `cardbound:mystery_booster_box`): cards from every set, add-ons included. New art, and an add-on art kit with instructions for AI agents (`tools/addon_art_kit/`). **Not compiled against Forge and not run in game.**
- **New pixel art.** All 54 unit cards and 15 location cards have new frames (now 64x64 textures; `tools/make_card_frames.py`, pictures unchanged in `tools/card_art/`). New Overworld, Nether and End booster box and booster pack art. Style guide: `docs/ART_STYLE.md`. The startup art check expects the new card size. **Not compiled against Forge and not run in game.**
- **Booster boxes for data-defined sets** (`cardbound:set_booster_box`, `{BoxSet:"set"}`, `/cardbound givebox <set>`), and per-set texture sheets for that box, `cardbound:booster` and `cardbound:set_binder` (`docs/SET_TEXTURES.md`). Binders and packs now use texture sheets (`docs/BINDER_AND_PACK_TEXTURES.md`). **Not compiled against Forge and not run in game.**
- **Booster boxes are now real display boxes with a lid.** (Replaces the stackable slab-style box.) A box is placed **closed** (the banner folds flat over the top). Right-click opens the lid; after that every right-click takes **one pack**, from the top of 3 stacks of 3 lying flat (like cake: the spot empties and the pack beneath shows). A box holds 9 packs; taking the last one removes it. Breaking a sealed box drops the box; breaking an opened box drops the packs still inside.
  - Block state is now `facing`, `open`, `packs` (1..9); the old `layers` property is gone, so a box placed by an earlier build comes back as a new, closed, full box. The item, block and pack ids are unchanged.
  - Each set's box uses one 64x64 texture sheet (`textures/block/booster_box/<set>.png`) with fixed regions, so a re-skin is just a resource pack. Layout, rules and a paintable template: `docs/BOOSTER_BOX_TEXTURES.md`, `docs/booster_box_template_64.png`, `docs/booster_box_map.png`. Models are generated by `tools/make_booster_box_models.py` (it checks that every face matches its texture region). The three built-in sets ship **placeholder** sheets (flat set colour); real box art is still to come.
  - Booster boxes for data-defined (addon) sets are still not provided.
  - **Tested:** the JSON files parse and every element is inside the 3D bounds; I drew previews of the shapes with a script. **Not compiled against Forge and not run in game**: the Java (`BoosterBoxBlock`), the multipart blockstate and the models are all untested. Watch for z-fighting on thin faces, the lid lining up with the walls, and the hitbox.

- **This is version 2.0: a major release.** Two big changes land together (Showdown merged into Cardbound; cards from data), and they break compatibility on purpose: client and server must run the same version (network protocol 4), Player Animator is now a required mod, the `cardboundshowdown` mod id and its config file are gone, and the data sync format changed. Saved worlds are not affected (no item or block ids changed).

- **Cards can now be data files instead of items (definition-based cards).** `cardbound:card` and `cardbound:location_card` are two registered items that carry every card; the stack's `CardId` tag names the card and a JSON definition (`data/<ns>/cardbound/card_defs/`) says what it is (name, set, rarity, stats, abilities). Art comes from a resource pack the server can send (`assets/<ns>/models/card/<path>.json` + a texture), so **an addon can be a data pack plus a resource pack, with no Java and no second mod**. The original per-card items are untouched and still work; both kinds mix in decks, binders and duels. Details: `docs/CARD_DEFINITIONS.md`; example: `examples/data-only-addon/`; where the work stands and what is next: `HANDOFF.md`.
  - New: `cardbound:booster` (`{PackSet:"set"}`, opens a pack from any set's definitions), `cardbound:set_binder` (`{BinderSet:"set"}`, a binder for any set that has definitions: set cards only, dyeable, cover colour from the set key; its length is the `BinderPages` tag or else a page per 9 cards of the set, up to `maxBinderPages`, default 60, max 150), `/cardbound give <id>`, `/cardbound givepack <set>`, `/cardbound givebinder <set> [pages]`, `/cardbound defs`, `validate` also checks definitions, `config/cardbound-carriers.toml` (`packsUseCarriers`, default off), `tools/make_card_models.py`.
  - Changed: **`FrameworkNetwork.PROTOCOL` is now 4** and the data sync is sent in chunks (a 1000-card set no longer risks the packet limit), so client and server must run the same version. Anything that meant "which card is this stack" now uses `CardIdentity` (copy limits, location slots, card backs, Showdown) instead of the item id.
  - Added to the Arena/Showdown/Deck Box: location slots and copy limits understand carrier cards.
  - **Tested:** the definition rules and the sync chunking in plain Java (`gradlew defTests`, 9505 checks, run); every built-in definition has its model and texture. **Not compiled against Forge and not run in game**, so rendering, sync and the commands are untested.
- **Cardbound Showdown is now part of Cardbound (one mod, one jar, one version).** The separate mod `cardboundshowdown` no longer exists; its code is `com.cardbound.showdown.*` and `Cardbound`'s constructor calls `Showdown.init()`. What changes for people:
  - **Player Animator (`playeranimator`) is now a required mod** for Cardbound (the Showdown table poses used it already). To compile, `libs/` needs `player-animation-lib-forge-*.jar` (`libs/PUT_JARS_HERE.txt`).
  - **Everyone who joins needs the mod.** Showdown used to let players without it join (`IGNORESERVERONLY`); Cardbound never did, so that is gone.
  - **Config file renamed:** `config/cardboundshowdown-common.toml` is now `config/cardbound-showdown.toml`. Old values are not copied over.
  - **Network channels:** `cardboundshowdown:main` is now `cardbound:showdown`, `cardboundshowdown:table` is now `cardbound:table` (the framework's `cardbound:main` is unchanged).
  - **Assets** moved to `assets/cardbound/` (type icons, table textures, player animations, lang). Key bindings keep their old translation keys (`key.cardboundshowdown.*`), so players' saved key settings still work.
  - **Data:** the two built-in profile files stay in `data/cardboundshowdown/cardbound/showdown/`, so a data pack that overrides them by path still does. Any `data/<namespace>/cardbound/showdown/*.json` keeps working (the loader reads every namespace). The Showdown locations now ship under `data/cardbound/cardbound/showdown_locations/`. The Death Pit id is still `cardboundshowdown:death_pit`.
  - `/duel version` and `/duel changelog` now show Cardbound's version and this file. Old worlds with `cardboundshowdown:universal_deckbox` still become Deck Boxes (`Remaps`).
  - Docs: `docs/SHOWDOWN_OVERVIEW.md` (was the Showdown README) and `docs/SHOWDOWN.md` (rules). The Showdown history is at the bottom of this file.
  - **Tested:** the Showdown rules core was compiled in its new package and `coreTests` passed (18323 checks); all 158 Java files parse; all 249 `com.cardbound` imports resolve to files. **Not compiled against Forge, not run in game.** Build it, then check: the mod loads with only Cardbound + Player Animator, `/duel bot` works, a two-player playmat duel works, and the table poses play.

- **New card back for the base sets.** `cardbound/card_backs/base.json` now uses a whole-card picture, `textures/gui/card_back/base.png` (128x192 pixel art: navy back, gold studs, gem, three set-colour pips; made by `tools/make_base_card_back.py`), instead of the plain colours. The colours stay in the file as the fallback. The Cardbound game back (`cardbound.png`) and the other set backs are unchanged. **Compiled and tested: no.**
- **Buddycards cleanup (docs and example only, no framework code changed).** README, `docs/` and `examples/example_addon` no longer describe Cardbound as a Buddycards add-on or call `BuddycardItem`; the example now uses `CardMeta.foil`. Buddycards support stays in `compat.buddycards` (optional, loaded only when the mod is present).
- **Compiled and tested: no.**
**Compiled and tested: no.** Written without a Forge toolchain; build it, place both playmats facing each other, dye the standard one, and check that the fancy one ignores dye and that cards land inside the slots of both.

### Changed
- **The standard playmat is now woven cloth.** New art (`playmat.png`, `playmat_lines.png`, 512x512, made by `tools/make_playmat_art.py`): a faint weave in the dye colour, the slots slightly darker, no border, and the slot outlines at 50% so they stay quiet. Same slots, same dye and wash rules, same tint layers; `PlaymatBlock.UV` is unchanged because the outline geometry is the old art.

### Added
- **Fancy Playmat** (`cardbound:fancy_playmat`): the same half-mat in the card-back navy with gold studs and gold slot outlines. A fixed look: it cannot be dyed (`PlaymatBlock(props, false)`, dye on the block does nothing, no `CardDyeable` item). Same slots, cards and placement as the standard mat. Recipe: gold ingot above three blue carpets. Art is `fancy_playmat.png` (64x64, untinted).
- **Set playmats** (`cardbound:overworld_playmat`, `nether_playmat`, `end_playmat`): the same half-mat in each set's look: grass green with flowers, netherrack red with embers, end violet with stars. Fixed art, not dyeable, same slots and cards as the other mats; 64x64 textures from `tools/make_set_playmats.py`. Recipe: the set's block (grass block, netherrack, end stone) above three carpets (lime, red, purple). Add-ons cannot add a set playmat from outside yet: the block entity type only accepts blocks listed in `DisplayItems`.

## 1.6.1 (2026-11-16)
**Compiled and tested: no.** Written without a Forge toolchain; build it and open an add-on binder that registered its cover (the front cover should be the add-on's, not the plain one).

### Added
- **New card and location frames for the base set.** All 54 cards use the new rarity frames (`<set>_<rarity>`: green Overworld, orange Nether, purple End; common to epic, with the gem in the corner showing the rarity) and all 15 locations the new `<set>_rare` landscape frame. The 54 cards have newly drawn placeholder art (a 10x12 sprite on a set backdrop); the locations keep their old landscapes resampled into the new frame, so they are the first thing to redo. Same file names and sizes as before, so no model or code change.
- **Pack opening animation.** Before the cards appear, the pack itself plays about 2.5 seconds: it drops into the middle of the screen, shakes and glows (light leaks out of the top), the top is torn off along a jagged edge, and a flash of sparks and a screen shake send the cards flying out of it. The pack is drawn in code in the colours of the set's card back (`CardBacks.Theme`), so it works for every set and add-on with no new textures. Click during the animation to skip to the cards. **ESC or the inventory key skip step by step**: first the pack animation, then every card still face-down or turning is shown at once, and when all are shown it closes the screen. Opening packs of other mods through `PackReveal.send` gets it too. **Compiled and tested: no.**
- **Location cards can be foil.** `FoilModels` now also wraps the inventory model of every `LocationCardItem` with the framework foil overlay (the same three looks as unit cards; a location card fills the same 8x12 area of the item, so it lines up). Foil is the usual `CardboundFoil` tag, so `/cardbound foil 1-3` works on a held location card, and displays, the playmat and the pack reveal draw it. **Compiled and tested: no.**
- **Booster packs can hold a location card.** Each pack has a 1 in 3 chance (`BoosterPackItem.LOCATION_ONE_IN`) to hold one extra card, a random `LocationCardItem` of the pack's set, so those packs show 5 cards instead of 4. The location card can be foil with the same 5% chance as any other card, but is never the guaranteed foil. Add-ons get it automatically: any registered `LocationCardItem` whose `def().set()` matches the pack's set is in the pool, no new API call; add-on sets with no location cards open as before. **Compiled and tested: no.**
- **The Deck Box has 5 location slots.** Under the 16 card slots there is a row of five slots (gold rim, label "Locations") that take location cards only, one of each. A deck game with a location deck reads them with `DeckBoxItem.readLocations(box)`; `DeckBoxItem.readDeck(box)` still returns only the 16 cards, so duels that read the box keep working. Location cards are saved in the same `Items` list as slots 16 to 20; an existing Deck Box is unchanged. The "full" mark still means "the 16 card slots are filled". The tooltip shows both counts. Shift-click sends a location card to a location slot and a card to the grid. `StorageRules` has a new `locationSlots` field (the old 6-argument constructor still works, with 0); `ItemBackedContainer` takes how many slots count towards "full". **Compiled and tested: no.**
- **Add-on binders can have their own open-book cover.** `StorageClient.addCover(itemId)` (client setup) + a model `<namespace>:item/binder3d/cover_<path>` registered by the add-on's own `ModelEvent.RegisterAdditional` handler. `BinderScreen` looks the cover up by item id instead of only for Cardbound's own binders. The Magic, Gundam and GFL binders use it.

## 1.6.0 (2026-11-13)
**Compiled and tested: no.** Written without a Forge toolchain; build it, open a binder from before this version (its cards must still be there), a set binder and the blank binder.

### Changed
- **The standard binder has 10 pages** (90 sleeves, was 6 pages / 54). The length is `binderPages` in `cardbound-storage.toml` (default 10, 1 to 60) and covers the plain binder and the blank binder.
- **Set binders are as long as their set.** One page per 9 cards: Cardbound's own sets have 18 cards each, so their binders are 2 pages. An addon gives its binder a length with `new BinderItem(props, setKey, color, pages)`, for example `BinderItem.pagesForCards(171)` = 19 pages for a 171-card set (docs/CARDS.md). Without a length a set binder is the standard 10 pages.
- **A binder never loses cards when its length changes.** It keeps as many pages as the cards inside need (`BinderItem.pages(stack)`), so a set binder that held cards in its old slots 18 to 53 stays 6 pages long.
- The screen handles an odd number of pages: the last spread shows one page (the missing right page is dimmed, the header says "Page 19").
- Slot numbers above 255 are saved (an extra `SlotHi` tag next to `Slot`), so a binder can be longer than a chest. Existing saves read exactly as before.

## 1.5.2 (2026-11-13)
**Compiled and tested: no.** Written without a Forge toolchain; build it, hover a card in the binder and look at a graded slab from close up.

### Fixed
- **Graded slab flickered.** The grade box and its four rank pips were flat quads at exactly the same depth (`ZF + 0.002`), so the lit pip z-fought with the box and shimmered with diagonal streaks from frame to frame (seen in the video). Every flat layer now sits a step above the last (`LAYER = 0.003`), the tier icon and text above all of them.
- **Hovering a card in the binder hid it under a grey box.** The hover highlight was drawn before the cards and in front of them, and its depth made the card behind it fail the depth test. It is drawn after the cards now and lighter.
- **Card preview slid off its plate.** The big hover card is tilted, and `renderItem` lifts an item 150 units toward the viewer, which in a tilted frame moves it sideways (and the shine band 210 units). The lift is cancelled, the plate sits just behind the card and the shine just in front. The preview also shrinks to fit the free space beside the book instead of covering the right page.

## 1.5.1 (2026-11-13)
**Compiled and tested: no.** Written without a Forge toolchain; build it, join a world and read the chat line.

### Added
- **Resource check (`ResourceCheck`).** The card art and foil in this build are 16x24 cards and 32px masked foil sheets, but a game still showing the old 10x14 cards and the square foil is not loading them. When a world is joined, one chat line (and the log) now says which build is running and which pack supplied the card and foil textures: `[Cardbound 1.5.1] card art 16x24 of 32 OK (from ...), foil 32px OK (from ...)`. It turns red and says OLD when a resource pack or an older Cardbound jar overrides the art, and names it. Remove `client/ResourceCheck.java` once the art is confirmed.

## 1.5.0 (2026-11-13)
**Compiled and tested: no.** Written without a Forge toolchain; build it, then check the held binder in both hands, the blank binder with a few different items, and that Cardbound cards are 8 pixels wide in the hotbar like the Buddycards cards (see the note under Fixed).

### Fixed
- **The held binder floated at eye height.** The first-person transform lifted the book 9.5 units up (vanilla held items sit about 3), so it hung in the air at the top right of the screen. It now rests low in the right hand: rotation `[-10, 28, 0]`, translation `[-1.5, 3.5, -1.5]`, scale `0.5` (`HAND_FP` in `tools/make_binder_3d.py` and `models/item/binder3d/closed.json`). Checked against a software copy of Minecraft's first-person item transform that reproduces the old screenshot; the third-person transform is unchanged and unchecked.
- **Foil and card size are in this version** (they were in 1.4.1, and are untouched here): the 54 card textures are 16x24 pixels of 32x32 and `foil_1..3.png` are 32x32 frames that only paint that rectangle. If a Cardbound card in the hotbar is still about 10x14 pixels (wider than a Buddycards card next to it) or the foil glows outside the card, the game is not loading this build's resources: a stale build (`gradlew clean build`) or an older Cardbound jar still in the mods folder.

### Added
- **Blank Binder** (`cardbound:blank_binder`): the plain book with no theme and no emblem that holds ANY item, not only cards. Same 54 slots, same open-book screen; a non-card item is drawn to fit the sleeve and the header counts "items". It takes the item's own stack limit per slot and refuses shulker boxes, bundles and other binders/deck boxes (so it can never hold itself). Dyeable and washable like the others; recipe book + leather + chest. Implemented as `StorageRules.ANY_ITEM` (`"*"` as the set key), so nothing about the saved data or the menu packets changed.

### Changed
- **The binder is the UI.** Right-click used to switch to a separate screen with a hand-drawn book (flat quads) and a dimmed background. Now `BinderScreen` draws the item's OWN models in 3D: the held first-person binder is hidden (`BinderHandHider`) and the same book lifts up from where the hand was, the front cover swings open, and the pages are real model geometry (new `binder3d/board_left|board_right|leaf|cover_<name>` models, `page.png`/`leaf.png` art with 3x3 sleeves). The cards in the sleeves are the real card items, rendered in 3D on the pages (foil and all), tilting with the book; hit testing is done on the tilted page plane. Page turns are real rigid leaves that carry the cards on both faces. The background is only a faint veil, so the world stays visible. The inventory tray (Tab) stays, and hovering a sleeve and pressing 1-9 swaps with that hotbar slot. Saved data, menu and packets are unchanged. Sleeve layout constants (`SK_*`) live in `BinderScreen` and `tools/make_binder_3d.py`: change both together. Page turns no longer curl (the old projected leaf bent). **Compiled and tested: no** (type-checked by eye only): (fixed after a first in-game test: the tilted book was depth-clipped by the veil, it now sits at `BOOK_Z`) check the open animation, the sleeve hit boxes against the art, dye tint on the covers, a page flip with cards on both faces, and that the held binder disappears while the screen is open.
- Add-on set binders open with the plain cover unless `StorageClient.BINDER_ITEMS` and a `cover_<name>` model exist for them (docs/ADDON_GUIDE.md).

### Added
- **3D binder item.** Carried in the hand (first and third person, also on other players), on the ground, in an item frame and on the head, the binder is a small closed 3D leather ring binder with gold spine bands, corner guards and the set emblem. Right-click still opens the immersive binder screen, where the pages hold the real cards. In the inventory and hotbar it keeps the flat icon. Plain vanilla block models (`forge:separate_transforms`, the same approach as the Iron's Spells 'n Spellbooks spellbook): no GeckoLib, no code. Dye colour and set emblems still apply. Model and textures come from `tools/make_binder_3d.py`. **Compiled and tested: no.** Check in game that it sits right in both hands and in third person (the `HAND_*` constants in the script).

### Changed
- **Art in the Buddycards style:** the Overworld/Nether/End booster packs and boxes are redrawn on the Buddycards 16x16 shapes (slim pack with crimped silver ends; box with silver strips, label and two lights, a tray of pack tops). **Binders are books** now: a 32x32 grey leather cover (dyed with the binder colour) plus a detail layer (outline, page edges, gold spine bands, corner guards, emblem plate). All made by `tools/make_set_art.py`.

### Added
- **Standalone add-ons, no Buddycards needed.** Three public building blocks: `BoosterPackItem(set, pool, props)` (a pack of your own cards: same rolls, one guaranteed foil, opening animation), `BoosterBoxBlock(packSupplier, props)` (the stackable box, now with `facing` so existing Buddycards-style blockstates keep working). With `FrameworkCard` cards and `BinderItem` set binders (the 3D binder), an add-on needs only Cardbound. See docs/ADDON_GUIDE.md "Standalone add-on". The next release should be **1.5.0**: the add-ons require `[1.5,)`.
- **Booster boxes and set binders for Overworld, Nether and End.** The box is a placeable block (`BoosterBoxBlock`) that stacks 4 high, 6 packs per layer; the binder only takes cards of its set. Both are in the creative tab after the packs. Art from `tools/make_set_art.py`.

## 1.4.2 (2026-11-12)
**Compiled and tested: no.** Written without a Forge toolchain; build it and flip a card in the pack screen and the arena.

### Changed
- **One card back for the whole Cardbound game.** Overworld, Nether, End and the location cards used to have a different coloured back each. They now share one picture (`textures/gui/card_back/cardbound.png`, 128x192): the grass block, stone, netherrack, end stone and jack o'lantern arranged evenly round a ring like the Magic colour wheel (grass at the top, then clockwise), the Cardbound logo under it and the Minecraft TCG logo below that. It is one card back file, `cardbound/card_backs/cardbound.json`, matched by the item prefix `cardbound:`. Buddycards sets keep their own backs. Any other game with several sets can do the same with one file (docs/DATA_GUIDE.md).

## 1.4.1 (2026-11-12)
**Compiled and tested: no.** Written without a Forge toolchain; build it and look at a foil card in the inventory, on a display and in the binder.

### Changed
- **Foil is an enchantment-style glint that covers only the card.** The three overlay textures (`foil_1..3.png`) used to fill the whole 16x16 item slot, so the shimmer showed as a square around the card. They are now 32x32 animated frames that only paint the card's own rectangle, like the Buddycards foil: look 1 is a purple enchant glint, look 2 a rainbow glint, look 3 gold with twinkling sparkles. Nothing in the code changed; replace the PNGs to restyle it (docs/CARDS.md).
- **Cards are Buddycards size.** The 54 card textures and the 15 location textures were drawn about 11x15 pixels of a 16x16 slot (8x12 is the Buddycards size), so they overflowed card stands, wall displays, slabs and the arena frames. The art is scaled to 16x24 of 32x32 (locations 32x48 of 64x64) and sits where a Buddycards card does. Card stands and wall displays now line up exactly like they do with Buddycards cards.
- **Booster packs hold 4 cards** (was 5). The last card is still at least uncommon and every pack still holds at least one foil card. The pack screen lays out any card count, so nothing else changed.
- The binder's sleeves and the hover preview scale the card art to the smaller size, so a card still fills its sleeve.

## 1.4.0 (2026-11-12)
**Compiled and tested: no.** Written without a Forge toolchain; build it, then check the display blocks in game (placement, tilt, card size), the pack screen and the foil.

### Fixed
- **Foil was never drawn.** The foil overlay model was a `BakedModelWrapper`, and the item renderer calls the wrapper's three-argument `getQuads` and its `getRenderPasses`, which both forward to the plain card, so the overlay quads were dropped. `FoilModel.Layered` now answers both. Cards with foil (`/cardbound foil 1`) shimmer in the inventory, hand, on displays, in the Grading Station and in the pack screen.
- **Foil on Buddycards add-on cards.** `frameworkDrawsFoil` is now true for every Buddycards card that is not in the `buddycards` namespace (for example `buddygfl:`), so add-ons share the framework foil. Buddycards' own cards keep Buddycards' foil.

### Added
- **Pack opening animation in the framework** (it used to live in Cardbound Showdown, so Cardbound alone had none). Framework boosters show it; packs of other mods are detected by `PackWatcher` (item name with `pack` or `booster` as a whole word); `PackReveal.send(player, cards)` is the API for anything else. New packet, so the network protocol is now `3`. Cardbound Showdown 0.4.1+ no longer ships its own and needs this version.
- **Every booster pack holds at least one foil card.** One random card of the five is made foil, and each of the others still has a 5% chance. Foil look 1/2/3 is rolled 70/22/8%. `Packs.ensureFoil` and `Packs.rollFoil` are public for addon packs.

### Changed
- **Dyeing no longer mixes colours.** The deck box, binders and playmat used the vanilla leather-armour recipe, which blends a new dye into the existing colour. They now use `CardDyeable` + `CardDyeRecipe`: one item plus one dye gives exactly that dye's colour. Washing in a water cauldron is `CardDyes.WASH`. Addon binders extend `BinderItem`, so they are covered; items that implemented `DyeableLeatherItem` themselves should implement `CardDyeable` instead.

### Added
- **Location cards**: 5 per set (15), each also a battle location with the same id and its own rules. Landscape art, drawn turned so the item is portrait. The playmat accepts them in the location slot only.
- **Own card sets**: Overworld, Nether and End, 18 cards each (54 in total), with a booster pack per set (5 cards, rarity-weighted, small foil chance). See docs/SETS.md.
- **Playmat** (`cardbound:playmat`): one player's half of a duel playmat, a flat mat for a table. Slots for two played cards, the deck and half of the location; two placed facing each other make the full mat. Cards lie flat (new `cardFlat()` / `cardSpin()` hooks on `CardDisplayBlock`). Dyeable: dye it in a crafting grid or right-click the placed mat; the outlines go dark on bright mats and bright on dark mats.
- **Card displays** (`com.cardbound.display`), all showing any card from any provider and graded slabs. Right-click with a card to put it on (the slot nearest your click), with an empty hand to take it back, with another card to swap. The whole stack is stored, so provider data, grade and foil are kept. Cosmetic only. Docs: docs/DISPLAYS.md.
  - **Card Stand** (`cardbound:card_stand`): the framework's own small easel for one card, tilted back.
  - **Wall displays** (11 woods) and **stepped card stands** (13 stones): copies of the Buddycards 4.3.2 card displays (6 cards) and card stands (12 cards), with the same models, textures, recipes and card positions, no longer tied to Buddycards cards. Comparators read the card count.

## 1.3.0 (2026-11-11)
Independence from Buddycards. **Compiled and tested: no.** This release was written without a Forge toolchain; build it, then run through the checklist in docs/CARDS.md.

### Added
- **Card providers** (`com.cardbound.card`): `CardProvider`, `CardProviders`, `FrameworkCard` (put it on your own card item) and `CardMeta` (the framework's own grade and foil on a stack, `CardboundGrade` / `CardboundFoil`). The framework no longer needs any other mod to know what a card is. Docs: docs/CARDS.md.
- **Buddycards is optional.** Its code now lives only in `compat.buddycards` and loads only when the mod is present; `mods.toml` lists it as non-mandatory. Nothing else imports Buddycards classes.
- **Framework foil without per-card textures.** Every provider card's inventory model is wrapped at bake time (`client.foil`) and one of three shared overlay models (`item/foil/foil_1..3`, animated) is drawn on top, chosen per stack. Buddycards cards keep their own foil (`frameworkDrawsFoil` = false there). New textures `foil_1..3`.
- **Deck Box** (`cardbound:deck_box`), moved here from Cardbound Showdown's Universal Deckbox: 16 slots, any card, dyeable, own screen (no Buddycards menu or texture). `DeckBoxItem.readDeck` reads it. Copy limit: `deckCopyLimit` in `cardbound-storage.toml` (default 3).
- **Binder** (`cardbound:binder`): 54 slots, any card, dyeable. `BinderItem(props, setKey, color)` makes a set binder that only takes that set's cards; addons register their own.
- `cardboundshowdown:universal_deckbox` is remapped to `cardbound:deck_box` in existing worlds.
- `/cardbound foil <0-3>` and `/cardbound grade <0-4>` (ops) set the foil or grade of the card in your hand.

### Changed
- **The Grading Station now grades cards that have no grade.** Pay a flat fee (`submitFeeItem` / `submitFeeCount`, default 1 gold ingot), the station rolls the tier by `gradeWeights` (50/30/15/5) and stores it as the card's `CardboundGrade`. Cards that already carry a grade (for example from Buddycards) still cost their tier's items as before.
- Slab labels get the pack from the card's provider; card backs get the set from it.

### Removed
- The Buddycards-only "this card has no grade" station message.

### Changed (Grading Station redesign, previously unreleased)
- **Grading station redesign (assets only).** New vanilla-friendly look: deepslate base with vents, iron corner posts with collars, an iron-and-copper front plate, a stepped copper cap with a bezelled lens, and a calmer glass pane. The lens is dim when the station is idle and glows when `lit=true` (new model `grading_station_upper_lit`, new textures `base` and `lens_lit`). All painted-overlay positions (slit, readout, swatches, pad ring) are unchanged; `METAL` in `GradingStationRenderer` is now `0x46464C` to match the new pad fill.
- Added `docs/GRADING_STATION_ASSETS.md`: model, blockstate, texture and renderer-constant reference for the Grading Station.
- Grading station pad texture: card slot redrawn smaller (6x8 px well) to fit the half-size card.
- Grading station: the card in the chamber is now drawn at 0.5x (same as the Buddycards card display and stand); hologram sheet shrunk to fit. Tune `CARD_SCALE` in `GradingStationRenderer`.
- **The Grading Station is now two blocks tall (like a door).** The lower block is the base: it has the card slit, the progress readout and the tier
  swatches, and holds the block entity. The upper block is the glass scanning chamber. Right-click either half. The card now appears at the slit, slides in
  edge-first, tips upright inside the base and rides up the glass shaft into the chamber. Placing it needs two free blocks; breaking either half breaks
  both (the base drops the machine and whatever is inside). New block states: `half` (lower / upper). New models `grading_station_lower` / `_upper`, a new
  front plate and floor texture; the item shows the whole machine. Existing one-block stations from the unreleased build must be replaced.
- **Fixed: the card was invisible while the hologram ran.** The hologram quads wrote depth before the card was drawn, so they hid it. The card is now drawn
  and flushed first and the hologram is drawn as light (no depth write); its sheet, cone and tint are also much fainter.
- **Fixed: the glitchy progress bar and swatch.** They were translucent quads laid on the machine's face, which hid the face and showed the world through
  it. They are now opaque, non-overlapping and unlit, so they cannot flicker or go see-through; fades are colour mixes. Same for the floor rings.
- **The card is shown at its real size, and the scan fits it.** The renderer measures the card's actual model (its FIXED transform and quads) and sizes the
  scan line, tint, brackets and seal frame to it. `CARD_SCALE` (1.0 = real item size) and `CARD_YAW` are constants in `GradingStationRenderer`.
  The card and slab now face the player (items rendered with FIXED face -Z, so they are turned 180 degrees).
- **The Grading Station is now a transparent glass machine and grading is a ritual.** Same rules, costs, times, config and API; only the look and
  feel change. New block model (glass chamber, metal plinth and cap, projector lens, card slit in the top; new textures, translucent render type).
  Right-click and the card drops through the glowing slit into the chamber; a green hologram sheet then scans it slowly up and down with a scan line,
  tint on the scanned part, lock-on brackets and a cone up to the lens. Four named stages (Corners, Edges, Surface, Centering) flash the sheet, chime
  and show an action-bar line. In the last stretch the tier items spiral in and the slab's frame closes around the card. The slab is revealed with a
  green verify sweep, a ring in the tier colour and a tier-specific fanfare, then sways over a pulsing halo. The plinth readout is segmented and the
  active tier's swatch glows.
- The station remembers when it finished (`DoneAt` in its NBT) so the reveal animates once; old saves just show the idle slab.

## 1.2.0 (2026-11-10)
### Added
- **Graded slabs** (`com.cardbound.slab`): a PSA-style slab that holds a graded Buddycards card. The label has no text: the card's booster pack, the tier's vanilla item (copper ingot, gold ingot, diamond, netherite ingot) and rank pips. Made by the **Grading Station** block (`cardbound:grading_station`): no screen: right-click with a graded card, it takes a Slab Case and the tier's items from your inventory and grades for 20 s to 3 min while the machine glows and shows the card, the tier item and a progress bar; the finished slab floats above it until taken. One at a time, no hopper access, unique cert numbers. Items `cardbound:slab` and `cardbound:slab_case` (a supply, craftable). Drawn in 3D (inventory, hand, ground, item frames). Cracking a slab open is off by default (`allowCrack`).
- Public API: `Slabs`, `SlabGrade`, `SlabCreatedEvent`, and `SlabGfx.draw` for flat slabs in addon screens. Docs: docs/SLABS.md.
- A "Cardbound" creative tab.

### Changed
- The framework now registers items, so it must be installed on the server and every client (it already had to be). `PROTOCOL` stays `2`.

## 1.1.0 (2026-10-19)
The Arena moves into the framework, so any game mode can run matches on it.

### Added
- **The Arena** (`com.cardbound.arena`): the 3-location card battle with the full rules engine, the match service (`ArenaService.start`, `ArenaListener`,
  turn timer, forfeits, logout handling, validated actions) and the arena screen with its animations. Docs: docs/ARENA.md.
  - Energy (turn + 2) and card costs; several cards per turn; the turn runs Deploy, Reveal, Battle, Defeat, Aftermath; Mount, Contain, Snipe, Taunt and the other
    keywords; custom actions, targets and conditions from addons are called by the engine.
  - Each player brings the whole deck, starts with 7 cards and draws 1 after every turn (up to 7 in hand). Defeated cards go to a graveyard pile.
  - UI: energy in the hint line, cost badges on hand cards, ability tags on board cards, ability text in tooltips, dropping a card onto a Mount, BLOCKED on hits that
    do nothing, deck and graveyard piles, smooth hand animations, cards that fly from the hand to their slot and to the graveyard, wind-up and knock-back in battle.
- **Battle locations** (`com.cardbound.arena.location`): a registry of locations with one ability each. Six built in (Overworld: Fertile Fields, Cave: Cramped,
  Nether: Scorching, The End: Void, Ancient City: Mourning, Ocean: Tides). Addons add theirs with JSON (rules from ready-made effects + a scene file for the looks)
  or Java (`LocationAbility`, `LocationScene`). Docs: docs/LOCATIONS.md.
- **Card backs from Java**: `CardBacks.register(id, priority, provider)` with `CardBackProvider` / `CardBackStyle`; and `"texture"` in a card back JSON for a
  whole-card picture. A shipped Pokemon back (blue, gold rim, Poke Ball).
- `/cardbound version` and `/cardbound changelog` (everyone). `validate` and `abilities` stay operator-only.
- Docs: docs/ADDON_GUIDE.md, docs/ARENA.md, docs/LOCATIONS.md; the example addon now has a location and Java parts.

### Changed
- Network protocol is now `2` (the arena packets travel on the framework's channel). Server and clients must run the same framework version.
- `CardGfx` (the card effect helpers) moved here from the duels addon.

## Cardbound Showdown history (before the merge, newest first)

These entries are from the separate `cardboundshowdown` mod (versions 0.x-beta); they are kept here for reference.

### Unreleased

- **Table fixes (screenshots): alignment, type icons, cycle ring, location card.** Compiled and tested: no.
  - **Cards and decks on their outlines.** Positions from the Cardbound playmat are where the card *item* is drawn (middle of its 32x32 sprite); the card inside the sprite sits toward the sprite's top, so our flat card quads/decks were off their outlines (toward each player's own edge). `TableGeometry.play/deck` now return the middle of the outline (`SPRITE_SHIFT = 3/32` of the sprite, toward the far end of each half) and face-up sprites are moved back by the same amount, so face-up and face-down cards sit in the same place. Hit-tests, hover marker and the floating numbers use the same centres. **The 3/32 is an estimate from screenshots: if it is still off, change `TableGeometry.SPRITE_SHIFT`.**
  - **Type icons instead of colours.** New orb icons per type (`textures/gui/type/<id>.png`, 32x32, generated): Machine gear, Beast paw, Mythic crown, Warrior sword, Phantom ghost, Arcana crescent, Neutral ring. Used above each card of the hand fan (Power in a small tag on the icon), next to the card's name in the side panel, next to the type name over the cards while a round resolves, and on the old select/reveal screens' card badge.
  - **Cycle ring.** The coloured text chain is replaced by a ring of the six icons with an arrow (`textures/gui/arrow.png`) from each type to the one it beats, Machine at the top, clockwise, like an element wheel; bottom left of the table HUD, with "Arrow = advantage" and the Neutral note. The old screens get a row of icons with arrows.
  - **Location card.** The shared location is now drawn as the real location card item (looked up by its item id, e.g. `cardbound:quiet_village`) lying sideways across the seam on a glow, instead of only a glowing rectangle. Death Pit has no item, so it gets a plain dark-red card with its name.
- **Compiled and tested: no.**

- **Buddycards cleanup.** The Buddycards playmat is no longer a duel table (only Cardbound playmats are). Kept as compatibility: a Buddycards Deckbox still works (found by registry name), and the optional `buddycards_starter.json` profiles. Removed leftover `buddyduels` names (animation path comment, `author` in the two pose files).
- **Arena removed.** Showdown no longer starts the Cardbound Arena: `duelMode` is gone from the config (an old value in your toml is ignored), as are `ArenaService` calls in `DuelManager`. Deleted `original_sets.json` (Arena stats of the Buddycards cards) and `tools/gen_buddycards_profiles.py`, which needed it; `buddycards_starter.json` stays and can be edited by hand.
- **Compiled and tested: no.**

#### Added
- Table mode: a Showdown played between two Cardbound playmat halves is now played on the table in the world instead of in the lineup and reveal screens. Each player right-clicks their own half with a Deck Box; the two halves must face each other (directly adjacent, face to face). Your hand is a fan of cards on screen with a small Power circle above each card (the circle takes the type colour); scroll to pick a card, right-click Slot 1 or Slot 2 to lay it face down, left-click to take it back, R to lock in. Opponent cards appear face down when they lock in.
- The round plays out on the mats the way the rules read: all four cards flip together, then clash 1 and clash 2 are worked out one after the other (type matchup, location modifier, final Power, who wins, VP), then the cards go to the bottom of their decks. The shared location is a hologram over the seam between the mats (name, VP per clash, text), red for the Death Pit; the match result is announced above it.
- Player poses with Player Animator while holding and placing cards; the other player and bystanders see them.
- `/duel bot` plays on a playmat half within 4 blocks of you if there is one (the bot sits on the half across from it, even if there is no second block).
- `/duel <player>` duels and servers with `duelMode = "arena"` are unchanged and keep the screens.
- Needs Player Animator (`playeranimator`) 1.0+.
- Table mode card backs come from the Cardbound framework, per set. A card you have placed, the cards in your hand fan and your deck pile show the back the framework picks for that card (`CardBacks.themeOf`: the `cardbound/card_backs` designs, a design's own picture, or the generated colour of a set nobody designed). Each design is painted once into a texture (`TableBacks`) and rebuilt when resources reload, so a resource pack's backs show too. The base back, used when nothing else applies, is Cardbound's own (`cardbound:textures/gui/card_back/cardbound.png`); Showdown's own `card_back.png` is gone. A back that an add-on draws in Java (`CardBackStyle`) cannot be turned into a still image and shows the base back.
- The opponent's face-down cards, their fan and their deck show the base back (Cardbound's) on purpose: the set of a card says something about its type, and the client must not learn it before the round is resolved.
- **Your five locations come from the Deck Box.** The Cardbound Deck Box (1.6.1) has a row of 5 location slots; a Showdown now uses exactly those five location cards, and **does not start until all 5 are in** (the message says how many you have). The five must all be different. The random dealing from the pool is gone. The Arena (`duelMode = "arena"`) ignores location cards.
- Showdown rules for the 15 Cardbound location cards (`data/cardbound/cardbound/showdown_locations/`, the file name is the location card's item id): per set, one location with the classification cycle disabled, one or two with a Power penalty (-2) for one type and the rest with +2 for one type. **These are a first draft, tune them.**
- The practice bot plays the same five locations as you.
- A Buddycards Deckbox has no location slots, so a match with one gets five random Cardbound locations.
- Needs **Cardbound 1.6.1** (`mods.toml`: `[1.6.1,)`).

#### Removed
- The 9 built-in `cardboundshowdown:*` locations (a player's locations are the Deck Box's location cards, looked up by item id, so these were never used), `LocationDecks.random` and `ShowdownLocations.pool()` (the random dealing), and the duplicate `TableRenderer.BODY` constant.
- Stale text fixed: `mods.toml` and README described 3 rounds / pick 3 and Cardbound 1.4; the pack-opening migration notes are gone from the README.


### Beta 0.4.1 (2026-11-12)
Needs **Cardbound 1.4.0** (not 1.3.x). **Compiled and tested: only the rules core (`./gradlew coreTests`); the Minecraft code has not been compiled or run.**

#### Added
- **`/duel bot`: a practice Showdown for ONE player.** Hold a full Deck Box and run it. The bot plays a shuffled copy of your own deck and picks random cards; everything else (locations, rounds, screens, Death Pit) is the real thing. Nothing is given or taken. Before this a duel needed two players on a playmat or `/duel challenge`.
- Clear messages when starting a duel fails: the table now tells you when Cardbound Showdown is missing on your client instead of doing nothing.
- The build prints `BUILT cardboundshowdown version ... -> <jar>`, and stops with a clear message if there is no Cardbound jar in `libs/`.

#### Changed
- **The pack opening animation moved to the Cardbound framework (1.4.0)** so it works without this addon, and for packs of every mod. `PackWatcher`, `PackRevealScreen` and `PackRevealPacket` are removed from here; having both would have opened two screens. The seat/challenge timer that `PackWatcher` used to drive now runs from `DuelManager`.
- `mods.toml`: Cardbound `[1.4,)`. Network protocol is now `0.4.1`.

#### Also in this release (was "Unreleased" before)
- **Independent of Buddycards.** No Buddycards class is used any more and the dependency is optional (`mods.toml`: `mandatory=false`); the build needs only the Cardbound jar. Buddycards decks, packs and the Buddycards playmat are still recognised by registry name when Buddycards is installed.
- **Cardbound's own sets work**: the Cardbound booster packs open with the animated pack opening (now provided by the framework), `cardbound:playmat` is a duel table (hold a Deck Box and right-click it; with anything else in hand it behaves like a normal playmat).
- Showdown profiles (type and Power) for the 54 cards of the Overworld, Nether and End sets: `data/cardboundshowdown/cardbound/showdown/cardbound_sets.json`.

### Beta 0.4 (2026-11-12)
Implements **Universal Battle Rules v0.5** (`CARDBOUND_SHOWDOWN_RULES_v0_5.md`). Needs Cardbound 1.3.0. **Compiled and tested: only the rules core (`./gradlew coreTests`); the Minecraft code has not been compiled or run.**

#### Changed
- **New match structure**: 16-card deck, 5-card hand, up to 5 rounds. Each round has a revealed location, then both players secretly pick 2 cards (Slot 1, Slot 2) from their hand: two independent clashes, 1 VP per clash won (a tie awards nothing). Rounds 2-5 start with a 2-card draw; played cards go to the bottom of the deck. First to 5 VP after a fully resolved round wins, otherwise most VP after round 5 (equal = draw).
- **Locations**: each player has 5 different locations; round 1 and 3 use one of A's (random, unused), rounds 2 and 4 one of B's, round 5 is **Death Pit** (2 VP per clash won). Effects: Power bonus/penalty for one classification, or the type cycle disabled. Applied after the matchup multiplier, exact (no rounding).
- The duel is played one round at a time: select screen (location banner, VP, deck count, 2 slots) -> clash animation per round (two clashes, location Power change shown, VP gained) -> next round. Final screen shows Victory / Defeat / Draw with VP.
- Server only: it deals, resolves and scores; clients send hand positions only and never see the opponent's hand or choice before the round resolves.
- Config: new `resultSeconds` (pause for the round animation, default 18). `lineupSeconds` is now the time to pick 2 cards each round.
- Network protocol is now `0.4` (old Lineup/Reveal packets replaced by RoundOpen / Select / RoundResult).

#### Added
- Location pool from data packs: `data/<mod>/cardbound/showdown_locations/<name>.json` (9 built in). Death Pit is built in.
- Rules core: `Location`, `LocationEffect`, `LocationDecks`, `ClashResult`, `RoundResult`; tests cover locations, the round schedule, draws, card return, VP, Death Pit, victory/draw, timeouts, forfeits and 300 simulated matches.

#### Provisional (rules section 12 is still open; these are not final rules)
- Where a player's 5 locations come from: dealt at random from the pool for now (no location items exist yet).
- Timeout: the first 2 cards of the hand are played. Leaving or logging out forfeits and the other player wins (VP kept).
- Final Power can go below 0 with a penalty (not clamped).
- Order cards return to the deck bottom: Slot 1 then Slot 2.

### Beta 0.3 (2026-11-11)
Needs Cardbound 1.3.0. **Compiled and tested: only the rules core (`./gradlew coreTests`); the Minecraft code has not been compiled or run.**

#### Added
- **Cardbound Showdown** is now the default duel: Power 1-10, seven types (Machine, Arcana, Beast, Warrior, Mythic, Phantom, Neutral) in one counter cycle, x2 / x1 / x0.5 matchups with exact half-point scoring. 16-card deck, 5-card hand, pick 3 in secret (one per round), 3 rounds, most round wins takes the match. See `docs/SHOWDOWN.md`.
- Lineup screen (type and Power badges, type cycle legend, per-card matchup tooltip, round slots, timer, "opponent locked in") and reveal screen (clash, flip, type, Power, multiplier and exact score per round, winner shine).
- Showdown card providers: `ShowdownCardProvider` + `ShowdownProviders` for addons, and data files `data/<mod>/cardbound/showdown/*.json` for no-code classification. Built-in provider makes every framework card playable (unclassified cards are Neutral).
- Provisional profiles for the 117 Buddycards base/nether/end/cave cards (Power from Arena stats; **types are placeholders**, edit them).
- Config `config/cardboundshowdown-common.toml`: `duelMode` (`showdown` or `arena`) and `lineupSeconds`.
- `/duel rules` and `/duel card` (a card's Showdown profile, or why it can't be used).
- `./gradlew coreTests`: plain-Java tests of the rules (all 49 type pairings, half-power, match flow, hidden lineups, fallbacks, forfeits).

#### Changed
- Duels use Showdown unless `duelMode = "arena"`. The Arena is unchanged and still available.
- Time limit: when time runs out the first 3 dealt cards are played in order. Closing the lineup screen with Forfeit, or logging out, forfeits (the other player wins). Leaving the playmat cancels the duel.
- Slabs can't be played (crack them first); a Deck Box with a slab is refused with a hint.
- Network protocol is now `0.3`.

#### Removed
- The old pick-3 + d6 duel (`DuelPickScreen`, `DuelResultScreen`, the d6, `OpenDuelPickPacket`, `DuelPickPacket`, `DuelResultPacket`) and the old "strength" formula (power + rarity + foil + grade), which Showdown forbids.

#### Known issues
- Buddycards types are placeholders (see above).
- Pack reveal, the playmat table and reading a Buddycards Deckbox still need Buddycards.

### Beta 0.2 (2026-11-11)
Needs Cardbound 1.3.0. **Compiled and tested: no.**

#### Changed
- The Universal Deckbox moved into the framework and is now the **Deck Box** (`cardbound:deck_box`). It has its own screen and no longer needs Buddycards. Existing `cardboundshowdown:universal_deckbox` items are remapped by the framework.
- Duels accept a framework Deck Box or a Buddycards Deckbox. `/duel universalbox` is now `/duel deckbox`.
- Card checks (`CardStats`) go through the framework's card providers instead of Buddycards classes.

#### Still needs Buddycards
- Pack reveal (`PackWatcher`, `PackRevealScreen`), the playmat table (`PlaymatHandler`) and reading a Buddycards Deckbox. These go when the playmat becomes a framework block.

### Beta 0.1 (2026-10-19)
First versioned beta.

#### Added
- Pack opening animation: pulled cards fly up face-down, click to shake and flip, rarity effects (rays, sparks, sounds, screen shake, particles), set-coloured card backs.
- Duels on playmats with a full Deckbox or Universal Deckbox (also `/duel challenge`). The server reads the deck itself; no cards are ever lost, gained or moved.
- Universal Deckbox (dyeable, accepts cards without abilities).
- Card data: costs, stats and abilities for the 117 base, nether, end and cave cards (`data/cardboundshowdown/cardbound/cards/original_sets.json`).
- Version label, `/duel version` and `/duel changelog`.

#### Changed
- **The Arena now lives in the Cardbound (1.1+), which this addon requires.** The battle (energy and costs, Deploy, Reveal, Battle, Defeat, Aftermath, abilities,
  hands that draw, the graveyard, 3 locations with abilities, the arena screen and animations) is the framework's; this addon starts a match with the decks it read from the
  Deckbox and reacts to the result (fireworks at the playmat, a chat message). See the framework's changelog for the rules.
- The arena packets and screen moved to the framework; the network protocol of this addon is now `0.2`.
- Card backs come from the framework's card back designs (an addon ships its own with a JSON file); `CardBack.java` is gone.
- The duel match is no longer limited by `DuelManager`'s own timers: the Arena owns the turn timer. `DuelManager` keeps the invitations, the seats and the table distance check.
- `build.gradle` now compiles against every jar in `libs/` (Buddycards AND the framework).

#### Known issues
- The old pick-3 duel screens (`DuelPickScreen`, `DuelResultScreen`, the d6) are kept but nothing starts them.
- Written without being able to compile or run it against Minecraft: expect small build errors.
