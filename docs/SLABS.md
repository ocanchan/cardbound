# Graded slabs

A clear slab holding one graded card. The label has no text: the card's **booster pack** on the left, the tier's **vanilla item** in the
grade box (copper ingot, gold ingot, diamond, netherite ingot) and four rank pips lit up to the grade.

The grade is the framework's own (`CardMeta.grade`, 0 = none), or the one the card's provider reports (the Buddycards provider reads Buddycards' own grade). Any graded card from any addon works, no setup.
If a provider numbers the tiers differently, change `SlabGrade` and `Slabs.gradeOfCard`.

**Players:** craft a **Grading Station** (5 iron, glass, 2 diamonds, a Slab Case) and Slab Cases (8 glass panes around a paper = 2).
There is no screen. The machine is a **wooden table two blocks wide**. On the left block (seen from the front) is a raised slab with a recessed **centering well**; the right block is the output pad. Right-click it
**holding any card**: it takes the card, plus a Slab Case and the fee from your inventory, and starts. **The grade is rolled at random when grading finishes**, replacing any grade the card had. The card is lowered into
the well and lies there face up. The left block carries an **overhead scanner gantry** (a single side post and a small head with a lens over the well); the lens lights up while it works. A **green hologram** then sweeps back and forth along the card: a thin curtain of light stands on it and travels
from one end to the other, with a bright line on the card, the part already passed tinted green and four brackets locked onto its corners. The light now comes from the lens above: a fan of green light runs from the lens down to the curtain and follows it as it sweeps. The card is inspected in four
stages, a quarter of the time each, like a grading service's subgrades. The curtain flashes at each stage boundary with a rising chime and a
line on your action bar:

| Stage | Message |
|---|---|
| 1 | Corners checked |
| 2 | Edges checked |
| 3 | Surface checked |
| 4 | Centering: the fee items spiral in and the slab's frame closes around the card, then the slab and its grade are revealed |

The front of the table has a readout strip with four notched segments, and the frame around the well lights up while it works. When it is done the slab rises out of the well and is
carried to the output pad on the right, where it **lies still**. Finished slabs **stack** (up to 8), and you can keep grading while they wait.
**Look at the output pad and right-click** to take the top slab. Right-clicking the machine side never takes a slab. The action bar shows the tier and cert number if you are nearby.

Cost: 1 Slab Case plus `submitFeeCount` of `submitFeeItem` (default 1 gold ingot). Time: `gradingSeconds` (default 40). Both are the same for every card.
Chances: `gradeWeights` (default copper 50, gold 30, diamond 15, netherite 5).

One card per station at a time, no hoppers (it has no inventory), and every slab gets a unique cert number from the world (shown in its tooltip).
Slabs are permanent unless `allowCrack = true` in `cardbound-slabs.toml` (then sneak + right-click cracks one open).
`sealTimeMultiplier` scales the time. Breaking either block drops the table and the card or slab inside. It needs room for both blocks (the second goes on the player's right) to be placed.

**Addons (Java):**
```java
Slabs.canSlab(stack);  Slabs.create(serverLevel, card);  // cert + slab; Slabs.create(card) = preview, no cert
  Slabs.isSlab(s);  Slabs.card(slab);  Slabs.grade(slab);
SlabGfx.draw(guiGraphics, slab, x, y, 96);     // flat slab in your own screen
```
`SlabCreatedEvent` (Forge bus, server) fires when the station finishes a slab (player = who started it, if online).

**Pack icon:** `Slabs.packFor(card)` picks a Buddycards pack from the card's own mod, preferring one whose name contains the card's set, then any
Buddycards pack, then the card itself.

**Notes:** slabs are not playable (crack first). Data is in the slab NBT `CardboundSlab` (`Card`, `Grade`, `Cert`). Resource packs can restyle
`textures/item/slab_front.png` and `slab_back.png`.

**Machine texture:** see `docs/MACHINE_TEXTURE.md` (`tools/make_machine_texture.py`). The old small `grading_station_side/base/front/pad/cap/lens*.png` are no longer used by the models.

**Table texture:** the wooden table uses one 64x64 sheet, `textures/block/grading_station_table.png` (top slab, bottom, sides and one leg). `docs/grading_station_table_map.png` shows where every face sits; `tools/make_table_texture.py` repaints it and re-points the models. Model uv = pixels / 4.
