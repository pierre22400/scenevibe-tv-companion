#!/usr/bin/env bash
# Exact v42 transport profile plus the opt-in resource qualification candidate.
export SCENEVIBE_CLOUD_ORIGIN=https://scenevibe-autonomous001d-qual-preview.vercel.app
export SCENEVIBE_PUBLIC_VIEWER_ORIGIN=https://scenevibe-public-viewer001-qual.vercel.app
for property in scenevibeRealTrack001 scenevibePublicAutonomous001b scenevibeAutonomousHosted001d \
    scenevibeCompanionMute002 scenevibePublicViewer001 scenevibeHistoricalViewer001c \
    scenevibeStudioPrivateQ2 scenevibeMediaUniversal scenevibeBrowserPairing024 scenevibeCloudResource001b; do
    export "ORG_GRADLE_PROJECT_$property=true"
done
