# Generate RTech material textures from templates in datagen

RTech needs a dust, ingot, nugget, storage block and often an ore for every metal across five tiers (ADR 0010, ADR 0018), and the repo is public under MIT, so no Mojang texture pixels can be committed. RTech's maintainer hand-draws a small set of grayscale Texture templates (ingot, nugget, dust, storage block, ore overlay, cable, raw ore, raw block, casing, placeholder front) and a front face template for each machine, and a Kotlin `DataProvider` composites each template with each material's Palette into PNGs under `src/generated/resources` (ADR 0005). A new material then needs a Palette, not new drawings.

## Considered Options

- Hand-drawing every texture: rejected; each new material costs 4 to 5 drawings, and the material set spans five tiers.
- A friend drawing the art: rejected; it ties RTech's progress to someone else's time.
- AI-generated art: rejected; its provenance and licence are unclear in a public MIT repo.
- An adapted CC-BY or CC0 texture pack: rejected; it adds attribution upkeep, and its style and palettes would not match RTech's tiers.
- Runtime tinting through item model `tints` and a `RegisterColorHandlersEvent.Block` handler: rejected; it adds client colour code, the textures cannot be reviewed as diffs, and resource packs cannot override a single material's texture.
- Mapping template luminance to shades in 5 bands: rejected; any gray value would pass, so off-Palette shading would go unnoticed.
- Waiting for every hand-drawn template before the pipeline and content land: rejected; it blocks all RTech textures on the maintainer's drawing time. Placeholder templates drawn by code stand in instead.

## Consequences

- Every texture is 16×16 with vanilla-style shading lit from the top left, and uses only its material's Palette.
- Templates use exactly 5 fixed gray values, one per Palette shade, and alpha 0 or 255. Datagen fails on any other value.
- Casings, machine fronts and the placeholder front are templates coloured with each tier's signature Palette, so one drawing covers every tier a machine reaches.
- The raw ore and raw block templates also cover Coke and Block of Coke.
- Each machine casing uses the Palette of its tier's signature material, so a machine's tier reads at a glance.
- Content ships with pipeline output from its first build. A machine whose front face is not drawn yet ships its tier casing with a plain placeholder front, and no block or item resolves to the missing texture.
- Ore blocks overlay vanilla stone or deepslate through a two-element model that references the vanilla texture by resource location, as vanilla `grass_block` does, so no Mojang pixels are copied.
- Models are cube or multipart models from datagen, with no custom geometry in the first playable version.
- Fluids such as Creosote and Sulfuric Acid tint the vanilla water textures through their fluid type, so they need no art.
- Until the maintainer draws a template, a placeholder built from plain geometric shapes in code under `src/art/kotlin` stands in at its path under `src/art/templates`. It copies no image, so its provenance is the code's, and a hand-drawn PNG replaces it at the same path with no pipeline change.
