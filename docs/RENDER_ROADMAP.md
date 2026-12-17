# Rendering roadmap

## Milestone 0.1 — Water Lab

- Android Filament bootstrap.
- Procedural 80 × 80 water grid.
- Multi-frequency vertex displacement and analytic wave normals.
- Fresnel response and screen-space reflection mode.
- Procedural sunset disc and shoreline silhouettes.
- Full-screen landscape test scene.

## Milestone 0.2 — Real environment lighting

- Add a proper HDR sky environment and prefiltered image-based lighting.
- Tune exposure and color management for a natural sunset / overcast / noon cycle.
- Add a material inspector for roughness, metallic, reflectance and clear coat.

## Milestone 0.3 — Water refinement

- View-dependent reflection quality and fallback probes.
- Screen-space refraction, depth-based color absorption and shoreline fade.
- Foam masks around geometry intersections.
- Normal detail at multiple scales and better wave spectra.
- Optional rain ripples and wind presets.

## Milestone 0.4 — World rendering

- glTF scene loading.
- Physically based terrain, buildings, glass, paint and wet asphalt.
- Directional shadow tuning, contact shadows and ambient occlusion.
- Atmospheric fog and a procedural sky.

## Milestone 0.5 — Mobile performance

- Device profiling before raising render quality.
- Balanced / High / Ultra presets.
- Render-scale control, adaptive resolution and frame-time budget.
- Thermal-aware quality reduction and memory limits.

## Visual principles

The visual target is a cinematic real-time image with convincing water and lighting. The implementation uses original materials and scene assets; it does not depend on importing proprietary shader code or assets from other shader packs.

Screen-space effects can only reflect information currently present in the camera image. Later milestones will add environment probes and other fallbacks to cover off-screen objects and improve stability.
