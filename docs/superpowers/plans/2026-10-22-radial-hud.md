# Radial SkyBlock HUD

Approved layout: liquid health circle at bottom left, concentric mana ring filling anticlockwise from twelve o'clock, and a nine-slot quarter-circle hotbar from twelve to three o'clock. The selected item leads; the remaining slots wrap cyclically and progressively fade.

Authoritative data: incoming SkyBlock action-bar resource values. Do not substitute vanilla health, XP, NEU catalogue values, or speculative mana regeneration. Support comma separators, section formatting, old glyphs and resource-pack glyphs. Keep partial updates independent, retain values during short interruptions, reset across worlds, and restore vanilla after prolonged stale data. Preserve unrelated action-bar messages.

- [x] Inspect 26.2 HUD APIs and existing action-bar parsers.
- [x] Add parser and layout regression cases before implementation.
- [x] Implement action-bar resources and radial layout math.
- [x] Register conditional vanilla-health/hotbar replacements.
- [x] Draw liquid, mana ring, quarter-sector and upright inventory icons.
- [x] Preserve inventory selection and implement deferred item alpha.
- [x] Add preview and session toggle commands.
- [x] Run build and all automated tests.
- [x] Smoke-test startup and mixin application on OpenGL.
- [x] Inspect preview screenshots and test number-key/scroll selection and vanilla fallback.
- [ ] Manually verify additional GUI scales and off-hand items.
- [ ] Verify live Hypixel messages, stale fallback, and graphics backends.

Known scope: GUI primitives through Blaze3D; offline preview has explicit example values; normal operation is SkyBlock-only. Oversized picture-in-picture item models need follow-up alpha support. See `docs/HUD.md` for usage.
