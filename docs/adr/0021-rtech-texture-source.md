# Generate RTech material textures from templates in datagen

RTech needs a dust, ingot, nugget, storage block and often an ore for every metal across five tiers (ADR 0010, ADR 0018), and the repo is public under MIT, so no Mojang texture pixels can be committed. RTech's maintainer hand-draws a small set of grayscale Texture templates (ingot, nugget, dust, storage block, ore overlay, cable) and each machine's front face, and a Kotlin `DataProvider` composites each template with each material's Palette into PNGs under `src/generated/resources` (ADR 0005). A new material then needs a Palette, not new drawings.

## Considered Options

- Hand-drawing every texture: rejected; each new material costs 4 to 5 drawings, and the material set spans five tiers.
- A friend drawing the art: rejected; it ties RTech's progress to someone else's time.
- AI-generated art: rejected; its provenance and licence are unclear in a public MIT repo.
- An adapted CC-BY or CC0 texture pack: rejected; it adds attribution upkeep, and its style and palettes would not match RTech's tiers.
- Runtime tinting through item model `tints` and a `RegisterColorHandlersEvent.Block` handler: rejected; it adds client colour code, the textures cannot be reviewed as diffs, and resource packs cannot override a single material's texture.

## Consequences

- Every texture is 16×16 with vanilla-style shading lit from the top left, and uses only its material's Palette.
- Each machine casing uses the Palette of its tier's signature material, so a machine's tier reads at a glance.
- Content ships with pipeline output from its first build. A machine whose front face is not drawn yet ships its tier casing with a plain placeholder front, and no block or item resolves to the missing texture.
- Ore blocks overlay vanilla stone or deepslate through a two-element model that references the vanilla texture by resource location, as vanilla `grass_block` does, so no Mojang pixels are copied.
- Models are cube or multipart models from datagen, with no custom geometry in the first playable version.
- Fluids such as Creosote and Sulfuric Acid tint the vanilla water textures through their fluid type, so they need no art.
