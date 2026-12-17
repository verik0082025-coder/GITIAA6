# VERZU REALITY

Mobile-first real-time graphics engine experiment.

**Primary renderer:** Google Filament 1.82.0  
**Platform:** Android  
**Language:** Kotlin  
**Graphics target:** OpenGL ES 3.0+ / Vulkan through Filament  
**First scene:** animated procedural water, screen-space reflections, sunset sky and a low-poly shoreline.

This repository starts as a graphics laboratory, not as a finished game. The first milestone is a real Android application that opens a Filament rendering surface and draws a 3D water scene.

## Why Filament

Filament is a production-grade physically based renderer designed to be efficient on mobile. It already provides PBR lighting, HDR, image-based lighting, screen-space reflections and refraction, shadow maps, ambient occlusion, bloom and tone mapping. We will build our own scene systems and materials on top of it instead of attempting to rewrite a full GPU renderer before we have a visible result.

## Build on an Android phone

Use Termux with Java 17, Git, Gradle, curl and an installed Android SDK:

```sh
pkg update
pkg install git openjdk-17 gradle curl -y
git clone https://github.com/verik0082025-coder/GITIAA6.git
cd GITIAA6

# Download the matching 1.82.0 runtime material compiler from the official release.
mkdir -p app/libs
curl -L --fail --retry 3 \
  -o app/libs/filamat-v1.82.0-android.aar \
  https://github.com/google/filament/releases/download/v1.82.0/filamat-v1.82.0-android.aar

gradle wrapper --gradle-version 8.9
./gradlew assembleDebug
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Install it from Termux:

```sh
termux-open app/build/outputs/apk/debug/app-debug.apk
```

The Android SDK must include Android platform 35 and matching build-tools. Filament 1.82.0 and its Android utilities are resolved from Maven Central; the matching runtime material compiler is downloaded separately from the official v1.82.0 release above.

## Initial graphics goals

- Gerstner-inspired multi-frequency water displacement.
- Animated vertex normals and Fresnel response.
- Filament screen-space reflections on the water material.
- Physically based sun lighting and a cinematic exposure.
- Procedural horizon geometry so reflections have something to reflect.
- Mobile-first quality settings in later milestones.

## Current status

Milestone 0.1: renderer bootstrap and first water scene.  
The first build is a prototype; test it on the target phone before raising resolution or enabling additional effects.
