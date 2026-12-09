# FBX Item Models Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans to implement this plan task-by-task after user approval. Steps use checkbox syntax for tracking. This is a staged design plan; Task 1 must resolve the rendering integration before later implementation interfaces can be finalized.

**Goal:** Replace the appearance of one existing SkyBlock item with a free-form mesh authored or supplied as FBX, without changing the server-side item.

**Architecture:** Convert FBX to a constrained GLB asset offline in Blender. ReEnchant identifies the received item, selects a replacement asset, and supplies its geometry through Minecraft's item rendering pipeline. Unknown items and failed assets keep their original appearance.

**Tech Stack:** Minecraft 26.2, Fabric, Java 25, Blender for offline conversion, GLB 2.0 for packaged assets, Blaze3D for rendering. No GLB renderer or library has yet been verified for this project.

**Spec:** The user's request in this chat: plan FBX-based item replacements; do not implement yet. Assumed first scope is one static weapon, opaque or alpha-cutout base-colour texture, standard Minecraft lighting, optional original inventory icon, no bones, animation, PBR shading, or particles.

## Global Constraints

- Keep the existing client-only Fabric 26.2 project.
- Treat FBX as a source asset, not a runtime format.
- No Blender installation is required for players.
- Do not register replacement server items or change outgoing item data.
- Use Blaze3D abstractions, not raw OpenGL, for backend compatibility.
- Load and prepare assets on resource reload, not during every rendered frame.
- Do not promise FBX materials or animation will survive conversion automatically.

## Review Focus

- Multiple SkyBlock items may share a vanilla base item: matching must not replace all of them.
- Reforges, renaming, and lore changes must not break stable item matching.
- Missing/corrupt assets and failed reloads must retain the original appearance without crashing.
- Left/right hands, inventory, ground, and frames need independent transform verification.
- Full inventories and multiple visible players must reuse prepared assets and avoid per-frame parsing.

## Proposed File Responsibilities

- `art/models/<name>/source.fbx`: original artist asset; outside packaged resources.
- `art/models/<name>/README.md`: scale, pivot, texture and export notes.
- `src/main/resources/assets/reenchant/meshes/<name>.glb`: converted static mesh.
- `src/main/resources/assets/reenchant/item_replacements.json`: mapping from observed SkyBlock IDs to mesh identifiers, display transforms, and GUI policy.
- `src/client/java/dev/reenchant/client/item/SkyBlockItemIdentity.java`: extract an optional stable identity from the actual received stack.
- `src/client/java/dev/reenchant/client/item/ItemReplacementRegistry.java`: resolve identity to immutable replacement settings.
- `src/client/java/dev/reenchant/client/model/ModelResources.java`: validate/load/cache assets and release stale resources on reload.
- `src/client/java/dev/reenchant/client/render/ReplacementItemRenderer.java`: submit prepared replacement geometry with context, lighting, tint and glint behavior.
- `src/client/java/dev/reenchant/client/ReEnchantClient.java`: wire resource and rendering integration.
- Any version-specific mixin and its configuration: choose exact target only after inspecting 26.2 sources in Task 1.

## Task 1: Verify the 26.2 Integration

- [ ] Inspect the generated 26.2 game sources and Fabric APIs to identify the model-selection and item-render-state extension points. Prefer an API; document a minimal mixin only if required.
- [ ] Evaluate a maintained GLB loader/renderer against 26.2 and both graphics backends. If none qualifies, evaluate a Java GLB parser plus a narrow static-mesh adapter to Blaze3D; do not assume a parser provides rendering.
- [ ] After implementation approval, render a tiny textured triangle/mesh as a development-only item replacement to verify geometry, UVs, depth, lighting and hand transforms.
- [ ] Record the selected dependency/version, exact integration targets, supported GLB subset, and build/runtime evidence. Finalize later Java interfaces from that evidence before implementing the asset system.

**Pass condition:** a minimal static textured mesh renders in the 26.2 client through the intended item path. Verify OpenGL and Vulkan when available; label an untested backend explicitly.

## Task 2: Prepare One Asset

- [ ] Obtain one FBX, its textures and the intended SkyBlock item name. Confirm which views should be replaced.
- [ ] Import in Blender, correct orientation and scale, place the grip at the origin, apply transforms and triangulate the mesh.
- [ ] Prepare UVs and base-colour image textures; bake procedural appearance where necessary. Start with opaque or alpha-cutout materials; defer blended transparency.
- [ ] Export GLB without cameras/lights, bones, animation or unsupported material extensions. Reimport it to verify shape, normals, UVs, texture and dimensions.
- [ ] Put the source outside packaged resources and the converted asset in the planned resource directory.

**Pass condition:** a reimported GLB visually matches the intended static asset; establish measured triangle/texture budgets from this asset and the first render timings.

## Task 3: Identify and Select the Item

- [ ] Inspect the actual stack received while connected to SkyBlock. Determine the stable item identifier and its component/data location; do not guess an NBT path from old versions.
- [ ] Test identity extraction and selection using sanitized captured data: matching item, another SkyBlock item sharing its vanilla type, renamed/reforged target, ordinary vanilla item, and absent/malformed identity.
- [ ] Implement identity extraction and the replacement mapping. Keep unknown items on the original rendering path and provide a replacement-disable option.

**Pass condition:** only the intended SkyBlock item selects the replacement, including after display-name changes; unknown or malformed input selects no replacement.

## Task 4: Load and Render the Replacement

- [ ] Test valid, missing, corrupt and unsupported model resources, plus replacement-map errors. Each failure must preserve the original item appearance and issue a useful, non-repeating diagnostic.
- [ ] Implement resource loading and prepared-geometry caching. Publish a coherent resource generation on reload, and release obsolete buffers/textures safely.
- [ ] Connect item selection to the verified rendering integration, replacing the original mesh once. Preserve item count, durability overlays, GUI interaction and server behavior.
- [ ] Configure scale/rotation/translation for both hands in first and third person, dropped items, item frames and GUI. Default to the original GUI icon for the first milestone.
- [ ] Check lighting, normal direction, depth, cutout edges, and enchanted glint. Fix or explicitly document unsupported behavior before adding more assets.

**Pass condition:** the target shows the intended geometry in all selected contexts, without a duplicate vanilla model or missing GUI overlays. Missing/corrupt assets and resource reloads do not crash the client.

## Task 5: Verify and Document

- [ ] Run `gradlew.bat build` with JDK 25 and inspect the built JAR for the assets and metadata.
- [ ] In a local test world, verify both hands, third-person views, dropped items, frames, GUI, enchantments, disabled replacements and resource reload.
- [ ] In SkyBlock, verify real identity matching, unrelated items and transitions away from SkyBlock. Do not infer server compatibility from the local test alone.
- [ ] Compare baseline and replacement frame timings in a full inventory and a scene with multiple visible item holders. Confirm models are not parsed or buffers uploaded per frame.
- [ ] Document how to convert another FBX, add its mapping, adjust transforms and diagnose fallback behavior. Record tested graphics backends and known limitations.

**First milestone complete:** one FBX-derived static weapon replaces precisely one SkyBlock item, with correct selected views, original-item fallback and a reproducible build. Animation, advanced materials, trails and particles are follow-up work.

## References

- Fabric rendering concepts for 26.2: https://docs.fabricmc.net/develop/rendering/basic-concepts
- Blender format support: https://www.blender.org/features/pipeline/
- glTF specification: https://registry.khronos.org/glTF/
