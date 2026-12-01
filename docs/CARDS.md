# Cards, providers, foil, deck box and binder

The framework needs no other mod to know what a card is. A **card provider** tells it.

## Making your items cards

Easiest: put `FrameworkCard` on your item class (all methods have defaults).

```java
public class MyCard extends Item implements FrameworkCard {
    public int cost() { return 3; }
    public int power() { return 4; }
    public String setKey() { return "myset"; }   // card backs and set binders use this
}
```

Anything else (a mod whose items you can't change): register a `CardProvider` from your mod constructor with
`CardProviders.register(...)`. The Buddycards provider in `compat.buddycards` is the worked example. It is loaded only when
Buddycards is installed.

`supportsItem(Item)` must work without NBT or tags: the foil wrapper calls it at model bake time.

## Grade and foil

`CardMeta.grade(stack)` (0-4) and `CardMeta.foil(stack)` (0-3) read the framework's own value (`CardboundGrade`, `CardboundFoil`), then
fall back to the provider's. Set them with `CardMeta.setGrade` / `setFoil`. Ungraded cards are graded by the Grading Station.

### Foil

Cards are drawn normally; the framework adds one of three shared animated overlays on top (`assets/cardbound/models/item/foil/foil_1..3.json`,
textures `foil_1..3.png`). No per-card foil textures. To change the look, replace those three PNGs (32x32 frames, `.mcmeta` animation). Paint the glint only inside the card rectangle (x 8-23, y 4-27 of each 32x32 frame, the same area as the card art); the overlay is a full-slot layer, so anything outside it shines around the card.
A provider returns `frameworkDrawsFoil(item) = false` if its mod draws its own foil. The Buddycards provider does that for Buddycards' own
cards only; cards of Buddycards **add-ons** (any other namespace, e.g. `buddygfl:`) get the framework foil, so every add-on looks the same.
The foil level comes from `CardMeta.foil`: the framework's `CardboundFoil`, else the provider (for Buddycards cards, the foil Buddycards put on the stack).

## Pack opening animation

Opening a pack shows all its cards flying up face-down; click one to shake, flip and reveal (rarity rays, sparks, sounds, foil on top).
The cards are already in the inventory, the screen is only a show.

- Framework packs (`BoosterPackItem`) do it themselves.
- Packs of **other mods** (Buddycards and its add-ons, anything whose item name has `pack` or `booster` as a whole word, like `gfl_main_pack`)
  are detected by `PackWatcher`: it counts the player's cards when a pack is right-clicked and shows the ones that appeared at the end of the tick.
  Your addon does nothing.
- To show it yourself (a pack opened by a block, a loot crate...): give the cards, then `PackReveal.send(serverPlayer, cards)`.
- To keep the "at least one foil per pack" rule in your own pack item: roll the cards, then `Packs.ensureFoil(cards, rng)`.

## Deck Box and Binder

- `cardbound:deck_box`: 16 slots, 1 card each, copies limited by config. `DeckBoxItem.readDeck(stack)` returns the cards.
- `cardbound:binder`: 10 pages (90 sleeves, 9 a page, set in `cardbound-storage.toml` as `binderPages`), stacks of 64, any card.
- `cardbound:blank_binder`: the same 10-page book with no theme that holds ANY item (not only cards), each slot up to the item's own stack size. It refuses shulker boxes, bundles and other binders / deck boxes. From code: `new BinderItem(props, StorageRules.ANY_ITEM, color)`.
- **Set binders and their length.** A binder for one set has one page per 9 cards of the set. Cardbound's own set binders count their cards; an addon gives the length itself: `new BinderItem(props, "pokemon", color, BinderItem.pagesForCards(171))` is 19 pages (or pass the page count directly). Without a length a set binder is the standard 10 pages. A binder never has fewer pages than the cards inside it need, so changing a length never deletes cards. An odd page count leaves the last right page blank. Recipe: book + leather + chest. Dyeable.
- Set binder: `new BinderItem(new Item.Properties().stacksTo(1), "myset", 0x8B5A2B)`. Register it in your own mod and give it
  `StorageClient.TINT` in a `RegisterColorHandlersEvent.Item` handler, plus a model like `models/item/binder.json`.

Both are saved as an `Items` list in the item's NBT (the layout a chest uses).

## First-run checklist (this version was never compiled)

1. Build; fix any compile errors (the likeliest spots: `ItemOverrides` subclass in `FoilModel`, `MissingMappingsEvent` in `Remaps`).
   Check the build prints `cardbound-1.20.1-1.4.0.jar`; a `1.3.0` jar is an old build.
2. Log line `Wrapped N card models with the framework foil` appears at client start. If N is 0 or the overlay warning shows, the
   additional-model lookup in `FoilModels.find` needs the other key form.
3. `/cardbound foil 1` on a card in hand: shimmer in inventory, hand, on the ground, in the Grading Station, on displays and in the pack screen.
   (If the log says `Wrapped N card models` with N > 0 but there is still no shimmer, the overlay quads are not reaching the renderer: see `FoilModel.Layered`.)
3b. Open a framework booster: the pack screen appears, and at least one card of the five is foil. Do the same with a Buddycards add-on pack.
4. Right-click an ungraded card on the Grading Station: it takes the fee and a Slab Case, then rolls a tier.
5. Deck Box: fill 16 slots; the item switches to the closed model; the screen can't move the box you hold.
6. Load a world that has `cardboundshowdown:universal_deckbox`: it becomes a Deck Box with its cards.
