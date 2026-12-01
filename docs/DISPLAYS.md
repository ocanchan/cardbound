# Card displays

Decorative blocks that show cards. Purely cosmetic: they never affect a match, a grade or a card's data. They accept any card from any
`CardProvider` (Buddycards included) and graded slabs, so they work without Buddycards installed.

| Block | Cards | Look |
|---|---|---|
| `cardbound:card_stand` | 1 | a small dark oak easel, the card tilted back. Sits on any block with a solid top; the front faces you |
| `cardbound:playmat` | 4 | one player's half of a duel playmat, a flat 1x1 mat. Two slots for played cards (spades), one for the deck (heart) and half a slot for the location (diamond) on the far edge. Place two facing each other (each player places theirs looking at the other) to make the whole mat; the location card lies across the seam |
| `cardbound:fancy_playmat` | 4 | the playmat in navy and gold. Same slots as the standard mat, a fixed look, cannot be dyed |
| `cardbound:<set>_playmat` | 4 | overworld, nether and end: the mat in the set's look, same slots as the others, cannot be dyed |
| `cardbound:<wood>_card_display` | 6 (2 rows of 3) | a flat wall panel. Oak, birch, spruce, jungle, dark oak, acacia, warped, crimson, mangrove, cherry, bamboo |
| `cardbound:<stone>_card_stand` | 12 (4 steps of 3) | a stepped stand that rises away from you. Stone, deepslate, blackstone, andesite, diorite, granite, sandstone, red sandstone, prismarine, calcite, tuff, dripstone, basalt |

The wall displays and the stepped stands are copies of the Buddycards 4.3.2 card displays and card stands (models, textures, recipes and card
positions), made provider-agnostic. Both mods can be installed together: the blocks have different ids.

## Using them
- **Right-click with a card or a graded slab**: it goes in the slot nearest to where you click.
- **Right-click with an empty hand**: take that slot's card back.
- **Right-click a full slot with another card**: swap.
- Breaking the block drops every card. A comparator reads how many cards are on it. Hoppers and pipes cannot reach the cards (no item handler).
- The stands and wall displays face the way you were looking when you placed them (the high side of a stand is away from you; a wall panel sits on that side).
- Recipes: wall displays as in Buddycards (sticks and planks); stands from two slabs and a block (makes 2), or by stonecutter.

## Playmat
`PlaymatBlock` slots: 0 = left play slot, 1 = right play slot, 2 = deck (left of the player), 3 = location (centred on the far edge, lying sideways). Cards lie flat and face up with their top towards the far edge. Placement: FACING is where you were looking, so look at your opponent when you place it. If both mats of a pair hold a location card the two overlap on the seam, so one location card per pair is enough. The slot positions are measured off `textures/block/playmat.png` (white mat art, tinted in game): if you redraw the mat, update `PlaymatBlock.UV`. **Dyeable**: put the mat and ONE dye in a crafting grid (the colour becomes exactly that dye, it is never mixed with the colour already there), or right-click the placed mat with a dye (the cards stay on it); a water cauldron washes the item. The undyed mat is charcoal. The outlines pick themselves: dark lines on a bright mat, bright lines on a dark one (`PlaymatBlock.outlineFor`, the cut-off is a luminance of 140). The mat is tinted white art (`playmat.png`) and the outlines are a second layer (`playmat_lines.png`). The colour is kept when the block is broken or picked. Recipe: green carpet x3 and a gold nugget.

Art: `playmat.png` (grey-scale cloth, tint 0) and `playmat_lines.png` (outlines, tint 1) for the standard mat, `fancy_playmat.png` for the fancy one. All three come from `tools/make_playmat_art.py`. The fancy mat's slots sit where the standard mat's do, so `PlaymatBlock.UV` serves both.

### Set playmats
`overworld_playmat`, `nether_playmat` and `end_playmat`: the mat in a set's colours (grass and flowers, netherrack and embers, end violet and stars). Fixed art, not dyeable, same slots as the other mats. Textures `<set>_playmat.png` (64x64) come from `tools/make_set_playmats.py`. To add one: a block (`PlaymatBlock(props, false)`) in `DisplayItems`, a blockstate, a model like `fancy_playmat.json`, a texture, a loot table, a recipe and a lang line. The block entity type only accepts blocks in `DisplayItems.ALL_BLOCKS`, so an add-on cannot add one from outside yet.

## For addon authors
Nothing to do: whatever `CardProviders.isCard(stack)` accepts is accepted, and the whole stack is stored, so provider data, grade and foil
survive. Cards are drawn with the normal item renderer (`ItemDisplayContext.FIXED`, half size), so a card's own model and the framework foil look
the same here as in an item frame. To add your own display block, extend `CardDisplayBlock`, implement `positions(state)` (block-space centre of
each card), `front(state)` and `shapeFor(state)`, register it, and add its block to `DisplayItems` (the block entity type lists the blocks).

## Files
- Code: `com.cardbound.display` (`DisplayItems`, `CardDisplayBlock`, `CardStandBlock`, `StepStandBlock`, `PlaymatBlock`, `WallDisplayBlock`, `DisplayLayouts`, `CardDisplayBlockEntity`) and `display.client.CardDisplayRenderer`.
- Assets: `models/block|item/<name>.json`, `blockstates/<name>.json`, `textures/block/<name>.png` (Buddycards art for the 24 copied blocks; the easel uses vanilla dark oak and gold textures).
- Card positions: `DisplayLayouts` (same numbers as Buddycards). Easel placement: `CardStandBlock.positions` and `cardTilt`.
