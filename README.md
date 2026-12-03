# SceneVibe Companion TV

Le Companion Android TV 005-A-R utilise Java natif et des ressources XML. Le banc qualifié couvre Prime Video, les associations Studio et Viewer, la Bibliothèque, les envois explicites et la restitution TEXT/AUDIO depuis le cache. Le réveil du Companion reprend l’état local.

La [v46 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v46-m5) est la référence fonctionnelle recommandée après la recette Sony acceptée par Pierre. La [v44 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v44-m5) reste la référence physique antérieure et la [v47 M5](https://github.com/pierre22400/scenevibe-tv-companion/releases/tag/v47-m5-rollback) installe le profil de repli v44. Le registre réunit les liens de téléchargement, la signature M5, le protocole Sony et les limites métrologiques. [Versions et qualification](docs/RELEASES-AND-QUALIFICATION.md)

La compilation de qualification utilise les profils Gradle et les scripts de la branche 005-A. Le workflow M5 de cette branche signe les deux profils et conserve leurs preuves. Pour une installation en place, utiliser le binaire M5 correspondant et conserver les données de l’application. [Banc Android](qualification/prototype005a/README.md)

La future campagne GRAPHICAL POLISH 001 commencera après le polish PC. Le registre GitHub identifie les références de design et les ressources Android conservées. [Consolidation GitHub](docs/GITHUB-HYGIENE-002.md)

[Évolutions reportées](docs/SCENEVIBE-BACKLOG.md)

---

# Branche expérimentale — observation Netflix / Disney+

Voir [le mandat, les limites et les protocoles](docs/multiplatform-ad-observation001.md). La v26 Sony reste archivée et qualifiée ; la v27 observe seulement Netflix/Disney+, sans protection sur ces plateformes.

# SceneVibe TV Companion POC

> **AD-DETECTION 002 experimental branch — v26:** [SceneVibe-only automatic commentary protection](docs/ad-detection002.md), OFF by default. Physical v25 marker evidence is reused; automatic protection on Sony is not yet physically qualified. The v24 archive and PR #32 are preserved.

> **HISTORICAL BASELINE — Sony-tested v24 (TV-RUNTIME 004), 28 October 2026.** `main` includes [PR #31](https://github.com/pierre22400/scenevibe-tv-companion/pull/31), merged as `6aa1f9a1493964eb8d1c67efdeee7f0f3a071782`. This is a **private experimental Companion**, not a public production release. It retains the previous Cloud 0.8 baseline, the 19-event Columbo track, TEXT/AUDIO replay and phone developer controls. **Prime Video advertising is not automatically detected** and is now the highest-priority outstanding runtime issue.


**Purpose:** verify on a physical Android TV / Google TV that SceneVibe can keep
an independent, transparent commentary layer above an official streaming app
without controlling, modifying, capturing or replacing the video stream.

This repository is an installable technical POC, not the final SceneVibe TV
application.

## Current Sony qualification — v24 / TV-RUNTIME 004 (28 October 2026)

**Repository and preservation**

- [Merged PR #31](https://github.com/pierre22400/scenevibe-tv-companion/pull/31), implementation source commit `6cb4e759a982cdc496dfb36bfae43e3615428e8c`, merge commit `6aa1f9a1493964eb8d1c67efdeee7f0f3a071782`.
- Immutable-intent historical snapshot (ordinary Git branch, **not** a protected tag): [`archive/scenevibe-v24-sony-qualified-20261028`](https://github.com/pierre22400/scenevibe-tv-companion/tree/archive/scenevibe-v24-sony-qualified-20261028) at `6cb4e759a982cdc496dfb36bfae43e3615428e8c`. Do not rewrite/delete.
- Stable M5-signed physical test APK: `versionCode=24`, `versionName=0.8.2-tv-release-hardening-tv-runtime004`, SHA-256 `e9d5a2a033c352fd29d6eec0157c2cf91b50f40e31c1b49ba922864bdfac63a0`. APK + software evidence and Sony log were preserved separately in the owner's v24 qualification archive; they are not source files in this repo.
- Work reported 1,302 passing JVM tests (+1 skipped), 25 view tests, 31 Android TV tests + 2 restart tests, and 8 successful GitHub workflows. These are **software** checks, not blanket proof of physical behavior.

**Physically observed on Sony BRAVIA / Android TV 12 / Prime Video — Columbo, *Eaux troubles***

- Cloud-cached editorial track: **16 TEXT + 3 AUDIO (3-second synthetic MP3 tones), 19 shared timeline events**.
- TEXT overlays and AUDIO tones play above Prime Video, without replacing or controlling the Prime player.
- Backward seeks permit replay of already-heard AUDIO; TEXT replay works as well.
- Seeking directly into an event's valid time window can render the matching TEXT or AUDIO without starting 10 seconds beforehand. The first AUDIO at 01:30 replayed after a backward seek; other observations confirmed direct seek behavior. This is an observed scenario, **not** a general guarantee for every player or timestamp.
- With AD-SYNC toggled ON or OFF, the owner observed TEXT and AUDIO playback working; the v23 destructive toggle regression was not reproduced in those v24 trials.
- The TV developer monitor and TEXT/AUDIO controls work from a phone on the same private LAN while Prime remains in the foreground. The 120-minute control lifetime was software-qualified; 120-minute physical endurance was not established.
- Sony D-pad-only access to the passive panel remains unresolved.

**Critical open blocker — advertising time versus editorial content time**

In a physical Sony/Prime test, a seek triggered a Prime advertisement. SceneVibe's scheduled AUDIO at **15:00 editorial time** was **audibly emitted during the advertisement**, instead of being withheld. The Sony log `scenevibe-v24-publicite-20261028-163257.log` recorded `AUDIO_DUE` at approximately 16:33:02.619, `AUDIO_PREPARED` at 16:33:02.663, `AUDIO_RESOURCE_STARTED` at 16:33:02.677 and `AUDIO_STOPPED` at 16:33:05.520 (local log clock). **AD-SYNC was OFF at that time**, so the result does not establish what ON would have done. Prime ad-break start/end markers have **not** been demonstrated via public Android APIs. After the ad, an attempted replay of 15:00 initially failed, and later worked; a confirmed backward rearm was observed in logs. The issue is **not** that the MP3 decoder generally fails.

**Priority project: AD-DETECTION 001**

**Experiment on this branch — v25:** the [AD-DETECTION 001 investigation](docs/ad-detection001.md) adds an opt-in public-controller probe and a publisher-flag candidate classifier. The phone can timestamp owner observations separately. The module is OFF by default and has no commentary gating authority. **PARTIAL: automatic AD_START/AD_END on Prime/Sony remains unproven; a manual pause does not close this objective.** The v24 physical baseline and its archive remain the reference.

Development branch: [`work/scenevibe-ad-detection-001`](https://github.com/pierre22400/scenevibe-tv-companion/tree/work/scenevibe-ad-detection-001), initially identical to the v24 merge on `main`. Goal: investigate reliable **advertisement-start and advertisement-end** evidence available to an ordinary Android TV app, and prevent editorial TEXT/AUDIO playback during advertisements **only when the available signal is sufficiently trustworthy**. Inspect `MediaSession` transitions, identity/metadata, playback state, anchor/clock discontinuities, and permitted Android APIs; compare captured start/end timelines with explicit human observations. A MediaSession discontinuity alone does not prove an ad break. If there is no trustworthy public signal, report that limitation and qualify a non-intrusive, user-controlled pause/resume fallback using the existing phone interface. Do not infer ad status from protected playback, screen capture, accessibility scraping or unofficial Prime APIs; do not control/modify the streaming player.

**Regression requirements for all follow-up work:** preserve TEXT/AUDIO replay (including direct seeks), non-destructive AD-SYNC toggles, valid offline cache/admission, phone controls, and official player independence. No Sony installation, merge to `main`, Cloud mutation or Play Store release without separate approval.

**The sections below describe earlier milestones and historical protocols.** Their version-specific instructions (including the obsolete v0.6 LAN host/port and debug-APK reinstall guidance) are **not** instructions for updating an installed, signed v24: use an M5-stable-signed APK with `adb install -r` to preserve user data.

---

## Cycle 0.8 — autonomous consumer Cloud runtime (`0.8.0-tv-hardening`)

Cycle 0.8 hardens the TV Companion into an **autonomous, Cloud-first consumer
runtime**: install once, connect once with a six-digit code, then forget it. No
IP address, port or pairing screen is shown, and the PC can be powered off once an
assignment is cached. The developer LAN prototype is kept intact but hidden behind
the `SCENEVIBE_ENABLE_LAN_DEV` build flag. See
[**Cycle 0.8 documentation**](docs/tv-hardening-0.8.md) for the full write-up of
Consumer Cloud Mode, LAN DEV Mode, why no IP is required, the three identities
(`installationId` / `cloudDeviceId` / `deviceToken`), legacy migration, autostart
and reboot behavior, the offline cache, the Keystore/SecretStore boundary,
Diagnostics, Disconnect vs Reset Cloud, stable APK signing, and the build
variables. `0.8.0-tv-hardening` is physically qualified on Sony BRAVIA. See the observed
results and remaining limits in [the qualification record](docs/pr-0.8.0-tv-hardening.md).

## Historique de qualification — 0.8.0

On the Sony BRAVIA, overlay and media permissions were granted; six-digit Cloud
activation and claim, FinalTrack assignment revision 1, TV fetch and a real Vercel
ACK succeeded: **TV ACK acknowledged — safe to turn off the PC**. Commentary
continued from the cached FinalTrack after the PC was completely powered off and
SceneVibe TV was restarted. Prime Video / Columbo *Eaux troubles* rendered its
comments; switching to Netflix hid the visible comment immediately, Netflix
playback at matching timecodes rendered none, returning to *Eaux troubles*
resumed comments, and a different Columbo episode rendered none. Autostart on
rearmed cleanly after a hard reboot, and autostart off left the service disarmed.
Diagnostics showed no secrets or full track/comment text. Disconnect retained
the installation identity, Cloud device and cache/revision; Reset removed the
Cloud device and cache/revision while retaining the installation identity.

**Separate validations still open:** an in-place 0.7.1 → 0.8.0 update with the
same stable signing certificate, and Android 15 / API 35 boot and foreground
service behavior. An attempted debug APK `adb install -r` returned
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` because the debug certificates differed;
that does not reflect a runtime failure. The stable signing workflow requires
four human-configured GitHub Actions secrets:
`SCENEVIBE_ANDROID_KEYSTORE_BASE64`, `SCENEVIBE_ANDROID_KEYSTORE_PASSWORD`,
`SCENEVIBE_ANDROID_KEY_ALIAS`, and `SCENEVIBE_ANDROID_KEY_PASSWORD`.

## Historical v0.6 LAN POC

The following versioned details describe the earlier **v0.6.0** paired LAN
baseline; the consumer 0.8 build defaults to Cloud-only mode and has a boot
receiver. Its LAN DEV surface is opt-in via `SCENEVIBE_ENABLE_LAN_DEV`.

The v0.6 build provided:

- A TV-friendly activity checks the user-granted **Display over other apps**
  capability and starts/stops the overlay.
- A foreground service owns the overlay after the activity is left.
- A noninteractive TYPE_APPLICATION_OVERLAY window uses
  FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE, so the streaming app keeps remote
  focus.
- A bounded LAN HTTP server listens on TV port **8765** only while the overlay
  service runs.
- POST /commentary requires a paired Bearer token and renders bounded text/image.
- GET /health reports service readiness.
- A passive MediaSession probe can sample active session playback state/position once per second after the user explicitly grants Android notification-listener access.
- POST /track requires the same token and loads a bounded runtime track produced from FinalTrack 1.1; the TV schedules its comments from the selected streaming app's MediaSession clock.
- The user opens a 120-second six-digit pairing window on the TV; POST /pair exchanges that code for a revocable 256-bit random token. Reset pairing invalidates the token immediately.
- A runtime track can opt in to `pauseFreezesDisplay`: its currently visible commentary retains the remaining display time while the matching MediaSession reports pause.
- The newest commentary owns its expiry: when a new comment replaces an older
  one, the previous pending expiry is cancelled before the new duration starts.

The app has no capture, accessibility, microphone or privileged media-control
permission, no boot receiver, no Cast receiver and no streaming-account
integration. It does use android.permission.INTERNET solely for the current LAN
POC transport.

v0.4.0 also declares a NotificationListenerService solely because Android allows
an enabled notification listener to call MediaSessionManager.getActiveSessions()
for sessions published by other apps. The user must explicitly grant that
special access in Android settings. The SceneVibe listener does not implement
notification-content callbacks and the probe never sends playback controls.

## Security boundary

v0.6.0 authenticates mutating LAN requests with a paired Bearer token. Pairing
is initiated on the TV, limited to five incorrect codes and expires after 120
seconds. The token is persisted in private application storage; Reset pairing
revokes it. **Transport is still plain HTTP without TLS.** A local network
eavesdropper or active MITM can capture the code or token. Use a trusted LAN;
this POC does not solve hostile Wi-Fi, interception or client identity.
See [the versioned LAN protocol](docs/lan-pairing-protocol-v1.md).

The Companion does not contact, inspect, capture or modify the streaming
application or its video.

## Open-source review before implementation

Reviewed the default branches on 24 September 2026:

| Project | License and implementation | POC decision |
| --- | --- | --- |
| [TvOverlay](https://github.com/gugutab/TvOverlay) | No LICENSE file in the repository. Its README describes SYSTEM_ALERT_WINDOW, an ADB appops fallback, positioning and REST/MQTT control. | No code copied. Permission troubleshooting and corner positioning informed the test protocol. |
| [TVCompanion](https://github.com/avnishkirnalli/TVCompanion) | MIT; Android TV host/controller architecture with foreground service and network transport. | No code copied. Service/activity separation was a useful architectural reference. Screen capture and boot-start behavior were excluded. |
| [PipTV](https://github.com/juniorbarrigana/PipTV) | MIT; Android TV UI with accessibility-overlay behavior for an interactive player. | No code copied. SceneVibe deliberately uses a noninteractive application overlay and no accessibility service. |

No third-party source is included. The implementation uses Android framework
APIs directly.

## Build and automated checks

Requires JDK 17, Android SDK Platform 35, Build Tools 35.x and Gradle **8.9**.
The Android Gradle plugin is pinned to **8.7.3**.

~~~sh
python3 -m unittest discover -s tests
gradle :app:assembleDebug :app:lintDebug :app:testDebugUnitTest --stacktrace
~~~

The debug APK is:

~~~text
app/build/outputs/apk/debug/app-debug.apk
~~~

The **Android debug APK** GitHub Actions workflow runs the same contract tests,
Android build, unit tests and lint on pushes to the work branch / PR, then uploads
scenevibe-tv-companion-poc-debug.

A green build proves packaging and static checks only. Physical qualification
is recorded separately below.

Target: Android API **26–35**. No Sony-only API is used.

### Debug APK signing note

GitHub-hosted runners create an ephemeral debug keystore unless a stable signing
configuration is supplied. Therefore a debug APK from a later workflow run may
not update a previously installed debug APK with adb install -r.

For this disposable POC, if Android reports
INSTALL_FAILED_UPDATE_INCOMPATIBLE, uninstall the existing package and then
install the new APK:

~~~sh
adb uninstall com.scenevibe.tvcompanionpoc
adb install app-debug.apk
~~~

This also clears the **Display over other apps** grant, so grant it again after
reinstallation.

## Install and grant overlay permission

Connect ADB to the TV, then:

~~~sh
adb install app-debug.apk
adb shell am start -n com.scenevibe.tvcompanionpoc/.MainActivity
~~~

On the TV, select **Open overlay permission settings**, locate SceneVibe TV
Companion POC and allow **Display over other apps**. Return to the app and
confirm:

~~~text
Display over other apps: granted
~~~

If a development TV does not expose the permission screen, an ADB fallback is
available after explicitly deciding to grant it:

~~~sh
adb shell appops set com.scenevibe.tvcompanionpoc SYSTEM_ALERT_WINDOW allow
adb shell appops get com.scenevibe.tvcompanionpoc SYSTEM_ALERT_WINDOW
~~~

Do not use ADB as the intended consumer permission flow.

## Dynamic commentary protocol

While the user-started overlay service is running, the TV listens on TCP port
**8765**.

### Health

~~~http
GET /health
~~~

v0.6.0 returns a JSON object with:

- type: scenevibe.health.v1
- status: ready
- version: 0.6.0
- protocolVersion: "1", pairingRequired: true, paired: true/false
- media: inline-image
- synchronization: media-session-clock

### Commentary

~~~http
POST /commentary
Content-Type: application/json
Authorization: Bearer <token>
~~~

Body contract:

- type must be scenevibe.commentary.v1
- id: non-empty, maximum 128 characters
- text: non-empty, maximum 1000 characters
- durationMs: optional, default 10000, allowed range 1000–60000
- request body maximum: 3 MiB
- optional media.kind: image
- optional media.mimeType: image/jpeg or image/png
- optional media.dataBase64: inline image bytes, maximum 2 MiB after Base64 decoding
- decoded images are downsampled for rendering to a maximum working envelope of 1280×720

Example PowerShell request, replacing the IP and token:

~~~powershell
Invoke-RestMethod -Method Post -Uri "http://192.168.1.183:8765/commentary" `
  -ContentType "application/json" `
  -Headers @{ Authorization = "Bearer $token" } `
  -Body '{"type":"scenevibe.commentary.v1","id":"physical-001","text":"Dynamic SceneVibe commentary from the PC.","durationMs":10000}'
~~~

Expected acknowledgement:

~~~json
{"type":"scenevibe.commentary.ack.v1","id":"physical-001","status":"rendered","mediaRendered":false}
~~~

### Image commentary

v0.3.0 adds an optional inline image payload to the same commentary contract.
The TV never reads a Windows path and does not fetch an arbitrary remote image:
the sender reads the local asset, Base64-encodes it and sends the bounded bytes
with the commentary.

The repository includes a PowerShell sender:

~~~powershell
.\scripts\send-media-commentary.ps1 -TvIp "192.168.1.183" -Token $token -ImagePath "C:\images\example.jpg" -Text "SceneVibe — image overlay test" -DurationMs 10000
~~~

A successful media ACK contains mediaRendered: true.

This transport shape is deliberately separate from the canonical FinalTrack
schema. The physical media-rendering POC should be qualified first; a durable
FinalTrack media-reference contract can then be versioned without embedding
machine-specific paths such as C:\\... in canonical tracks.

Stopping the overlay service also closes port 8765. Starting the overlay again
restarts the commentary server.

## Physical qualification — Sony Bravia, 24 September 2026

### v0.1.0 overlay architecture

After the user granted **Display over other apps**, the overlay remained visible
over playing video in:

- Prime Video
- Netflix
- Disney+
- Canal+
- YouTube

Prime Video was exercised for at least five minutes with normal picture, sound
and remote control. Top-right and bottom-right placement, cross-app persistence,
explicit Stop, full Android reboot behavior, force-stop and recovery were also
tested successfully.

A full reboot stopped the running overlay, as expected because this POC has no
boot receiver, while the Android overlay permission remained granted.

### v0.2.0 dynamic transport

The LAN transport was then qualified physically on the same Sony Bravia.

Observed passes:

1. A PowerShell POST /commentary from the PC produced visible dynamic
   commentary above a playing Prime Video image and returned the correlated
   scenevibe.commentary.ack.v1 with status: rendered.
2. Three successive commentary messages were all received and rendered.
   Perceived timing during replacement was slightly imprecise; this observation
   led to the v0.2.1 exact-expiry correction.
3. With Prime Video remaining in the foreground and the Companion activity in
   the background, a new LAN commentary still rendered and returned its ACK.
4. After switching from Prime Video to Netflix, the overlay and LAN transport
   remained active and a new commentary rendered successfully above Netflix.
5. **Stop overlay** removed the badge and closed the HTTP server. A subsequent
   GET /health failed to connect, which is the expected stopped state.
6. Starting the overlay again restored normal overlay and server operation
   without rebooting the TV.

These results qualify the tested architecture on that physical Sony Bravia.
They do not establish identical behavior on every Android TV / Google TV model,
firmware or streaming application.

## v0.2.1 correction

Physical v0.2.0 testing showed that replacement comments all rendered correctly,
but their visible durations could feel imprecise.

v0.2.1 changes the renderer so each commentary owns one explicit expiry
callback. Before a newer commentary is displayed, the previous pending expiry
callback is removed. The new comment then receives its full requested
durationMs, and only its expiry restores the normal status badge.

A contract test pins this behavior by requiring cancellation of the previous
expiry and scheduling of the new one.

### Physical v0.2.1 timer validation

The correction was then verified on the same physical Sony Bravia.

A single commentary requested for 5000 ms was logged as displayed at
22:12:44.856 and expired at 22:12:49.859, for an observed renderer duration of
5003 ms.

A replacement sequence was then exercised with 12 s, 12 s and 10 s comments.
The renderer logged three commentary displays but only one final expiry. The
third commentary was displayed at 22:13:30.219 and expired at 22:13:40.221,
for an observed duration of 10002 ms. The earlier pending expiries did not
interrupt the replacement comment.

The same sequence was also observed visually on the TV and behaved normally.
This physically validates the v0.2.1 latest-commentary expiry correction on the
tested Sony Bravia.

## v0.3.0 rich overlay candidate

v0.3.0 preserves the qualified text/timer behavior and extends the overlay card
with an optional image region. The sender may provide a JPEG or PNG together
with a normal commentary. The image and text share the same duration and the
same latest-commentary expiry ownership.

The transport is bounded before bitmap allocation: the HTTP body is capped,
decoded image bytes are capped at 2 MiB, the declared MIME type must match the
decoded image, and large dimensions are downsampled before rendering. No new
Android permission is added.

### Physical v0.3.0 image validation

The rich overlay path was then tested physically on the same Sony Bravia with a
local JPEG supplied by the PC sender. The Companion returned
`mediaRendered: true`, and the image was visibly rendered in the SceneVibe
overlay together with its commentary text above the active TV application.

This validates the first end-to-end rich-media path:

`PC asset -> bounded LAN commentary payload -> Android TV Companion -> image + text overlay`.

The result qualifies JPEG image rendering for this POC on the tested Sony
Bravia. It does not yet define the durable canonical FinalTrack media-reference
contract.

## FinalTrack 1.1 mixed playback sender

The repository also includes a development sender for the separately validated
FinalTrack 1.1 media-reference candidate.

The canonical track contains only an `assetRef`. Machine-local paths remain in
an external asset map used by the sender.

Example asset map:

~~~json
{
  "asset-house-001": "C:\\Users\\DENIS\\Downloads\\maison.jpg"
}
~~~

The included mixed fixture contains a text-only comment, an image-backed
comment, then another text-only comment.

Run it from the repository root:

~~~powershell
.\scripts\play-finaltrack-media.ps1 `
  -TvIp "192.168.1.183" `
  -TrackPath ".\examples\finaltrack-media-tv-poc.json" `
  -AssetMapPath "$env:TEMP\scenevibe-asset-map.json" `
  -Token $token
~~~

The sender resolves the referenced asset locally, enforces the 2 MiB POC limit,
encodes the bytes only for the LAN transport payload, and never writes the local
path into FinalTrack.

### Physical FinalTrack 1.1 mixed playback validation

The sender was then exercised against the physical Sony Bravia with a three-event
FinalTrack 1.1 sequence:

1. text-only commentary;
2. an image-backed commentary referencing `asset-house-001`;
3. text-only commentary.

The TV visibly rendered the complete sequence. The correlated ACKs reported
`mediaRendered: false` for the two text-only events and
`mediaRendered: true` for the image-backed event, which is the expected
transport state. The sender resolved the local JPEG through the external asset
map; the canonical FinalTrack contained only the asset reference.

This physically validates the mixed FinalTrack 1.1 playback path on the tested
Sony Bravia:

`FinalTrack 1.1 -> assetRef resolution -> bounded LAN payload -> TV rich overlay`.

## v0.4.0 passive MediaSession synchronization probe

This cycle tests whether Android TV itself exposes a useful playback clock from
official streaming applications.

Android requires either privileged MEDIA_CONTENT_CONTROL permission or an
enabled NotificationListenerService before an ordinary app can query active
sessions from other packages. The POC uses the user-granted notification-listener
route and does not request privileged media-control permission.

In the TV activity:

1. choose **Open Apps settings for MediaSession access**;
2. navigate with the remote to **Special app access -> Notification access -> SceneVibe**;
3. explicitly grant access to SceneVibe;
4. return and confirm **MediaSession access: granted**;
5. start the overlay;
6. open a streaming application and play a title.

The indirect Apps-settings route is intentional. On the physically tested Sony
Bravia, launching the notification-access activity directly produced an initial
D-pad focus trap, while entering through the normal Apps settings hierarchy
preserved remote navigation.

The probe samples once per second and writes only to the `SceneVibeMedia`
logcat tag. It records package, playback state, published position, an estimated
current position, speed, age of the last position update, duration and basic
published title/subtitle metadata.

The estimated position is derived only while the published state is PLAYING,
FAST_FORWARDING or REWINDING:

`estimated = publishedPosition + updateAge × playbackSpeed`.

The probe is intentionally passive. It does not call transport controls, dispatch
media buttons, seek, pause, resume, inspect notifications, capture the screen or
read subtitle content.

Physical qualification should test at least:

- normal playback: estimated position advances near real time;
- pause: state becomes PAUSED and position stops advancing;
- resume: state returns to PLAYING;
- forward seek: published/estimated position jumps forward;
- backward seek: published/estimated position jumps backward;
- application switch: identify whether a new active session is exposed.

Prime Video is the first target. Netflix, Disney+ and YouTube should then be
checked because session publication is controlled by each streaming app.

Use:

~~~sh
adb logcat -c
adb logcat -v time -s SceneVibeMedia:I
~~~

This test is successful only if a streaming application's published MediaSession
provides a sufficiently accurate and responsive clock. A successful Android API
call by itself is not enough.

## Physical v0.4.0 MediaSession qualification — Sony Bravia, 25 September 2026

The passive MediaSession probe was exercised physically before introducing TV-side
track scheduling.

On the tested Sony Bravia, Prime Video exposed package
`com.amazon.amazonvideo.livingroom` with a usable playback clock. During normal
playback the published position advanced approximately one second per second
(for example 263480 ms, 264493 ms, 265498 ms, 266503 ms). Pause was then held
for more than ten seconds and the position remained fixed at 366667 ms while
the state remained PAUSED. Resume returned to PLAYING and normal progression.
A forward seek of roughly two minutes moved the published clock from about
376348 ms to about 501056 ms, after which normal progression resumed.

Netflix exposed package `com.netflix.ninja` with the same basic behavior.
Normal playback advanced from 14560 ms to 18683 ms over successive samples.
During pause, the position remained fixed at 41691 ms while updateAge continued
to increase.

These observations physically qualify the passive playback clock on Prime Video
for play, pause, resume and forward seek, and on Netflix for play and pause, on
this Sony Bravia.

Additional physical checks on the same TV showed:

- Canal+ (`com.canal.android.canal`) exposed a normal millisecond playback clock
  advancing approximately one second per second, with a published duration.
- YouTube TV (`com.google.android.youtube.tv`) exposed the same usable clock
  behavior and also published title/duration metadata.
- Disney+ (`com.disney.disneyplus`) exposed an active PLAYING MediaSession,
  title, episode subtitle and duration, but the published playback position in
  the observed sample was not a usable Android millisecond clock: values such as
  7, 14, 18, 10 and 24 were both far too small and non-monotonic. Disney+ is
  therefore session-visible but is NOT qualified as a synchronization clock by
  this test.

Current physical status is therefore: Prime qualified for play/pause/resume/seek;
Netflix qualified for play/pause; Canal+ and YouTube qualified for normal
playback clock progression; Disney+ MediaSession discovery/metadata works but its
published position is not yet usable for SceneVibe scheduling.

A follow-up physical investigation isolated the Sony notification-access issue.
The Android TV `NotificationAccessActivity` was correctly in the foreground and
showed SceneVibe, but the initial focus remained on the outer two-panel scroll
container instead of entering the enabled preference list. Remote D-pad, injected
D-pad and TAB input could not move that focus. A single development-only pointer
tap on the SceneVibe preference row moved interaction into the list; normal D-pad
navigation then worked for both the Interface and SceneVibe rows, and the user
could grant SceneVibe through the visible Android consent flow. SceneVibe then
reported `MediaSession access: granted`.

This is therefore recorded as a focus/navigation defect observed on the tested
Sony Bravia firmware, not as a failure of the Android notification-listener
permission mechanism. A follow-up test showed that entering Notification access
manually through **Settings -> Apps -> Special app access** preserves normal
D-pad navigation, while launching the notification-access activity directly
does not. The Companion now opens the top-level Apps settings and guides the user
through that working TV-native path. ADB remains development-only. Full evidence
and public platform references are recorded in
[docs/sony-notification-access-focus-2026-09-25.md](docs/sony-notification-access-focus-2026-09-25.md).

## v0.5.0 MediaSession-synced FinalTrack scheduler candidate

v0.5.0 connects the two previously separate POC paths:

`FinalTrack 1.1 -> sender-side assetRef resolution -> POST /track -> passive MediaSession clock -> TV scheduler -> rich overlay`.

The canonical FinalTrack remains unchanged. Machine-local paths are still held
only in the external asset map. The new PowerShell loader converts each
`schedule.idealStartSec` into a bounded runtime `startMs`, resolves optional
image assets, and sends a `scenevibe.track.v1` payload to the TV. No stopwatch
is used by the sender.

The runtime track requires an explicit Android package name so the scheduler
does not accidentally follow an unrelated active MediaSession. The Prime Video
default is `com.amazon.amazonvideo.livingroom`.

Load the existing FinalTrack 1.1 mixed fixture with:

~~~powershell
.\scripts\load-finaltrack-mediasession.ps1 `
  -TvIp "192.168.1.183" `
  -TrackPath ".\examples\finaltrack-media-tv-poc.json" `
  -AssetMapPath ".\examples\asset-map.json"
~~~

The TV returns `scenevibe.track.ack.v1` with status `loaded`. Scheduling then
depends only on the streaming application's published playback position.

The candidate scheduler uses an explicit deterministic seek policy:

- during PAUSED, BUFFERING or NONE states, it never renders a new comment;
- during normal PLAYING progression, a due comment is rendered from the TV clock;
- a forward jump greater than 5 seconds is treated as a seek and crossed
  comments are marked consumed instead of burst-rendered;
- a backward jump greater than 2 seconds re-arms comments at or after the new
  position so they may replay when the viewer watches that section again;
- a comment more than 2 seconds late is skipped rather than rendered out of
  context.

The scheduler remains passive: it reads snapshots only and contains no transport
control, media-button dispatch, screen capture, subtitle capture or streaming
application API integration.

### Physical v0.5.0 qualification — Sony Bravia + Prime Video, 25 September 2026

The complete MediaSession-synced FinalTrack path was then exercised physically
on the same Sony Bravia with Prime Video.

The TV health endpoint reported `version: 0.5.0` and
`synchronization: media-session-clock`. The mixed FinalTrack 1.1 fixture loaded
through `POST /track` with `status: loaded`, target package
`com.amazon.amazonvideo.livingroom`, and three runtime comments.

Observed passes:

1. During normal playback the three fixture events rendered at their expected
   media positions: text at approximately 0 s, image + text at approximately
   8 s, and text at approximately 18 s.
2. Pausing Prime froze scheduling: no new due comment was triggered while the
   MediaSession state remained paused, and scheduling resumed with playback.
3. A backward seek re-armed later comments, allowing them to be replayed
   repeatedly by revisiting their media positions.
4. A forward seek from before the 8 s event to beyond the 18 s event did not
   burst-render crossed comments. They were consumed according to the v0.5 seek
   policy.

This physically qualifies the complete path on the tested device:

`FinalTrack 1.1 -> assetRef resolution -> POST /track -> Prime MediaSession clock -> TV scheduler -> rich overlay`.

One limitation remains: if a commentary card is already visible when Prime is
paused, its renderer expiry timer continues and the card disappears after its
requested display duration. Scheduler triggering is pause-aware, but the current
renderer therefore does not yet implement the FinalTrack
`pauseFreezesDisplay: true` policy for an already-visible card.

The full test record is in
[docs/physical-qualification-v0.5-2026-09-25.md](docs/physical-qualification-v0.5-2026-09-25.md).

## v0.6.0 pairing and physical qualification

The TV activity now shows **Not paired / Pairing open / Paired**, current LAN
IPv4 when available, **Start pairing** and **Reset pairing**. First grant overlay
permission and start the overlay service. Start pairing displays a six-digit
code for 120 seconds; the fifth wrong code closes the window. The sender uses
the code once and keeps the returned token in memory. A later pairing replaces
the prior token, and Reset pairing revokes it immediately. Stopping the overlay
closes port 8765 but does not erase the token; uninstalling clears it.

~~~powershell
$tvIp = "192.168.1.183" # Replace with the address displayed on the TV
Copy-Item ".\examples\asset-map.example.json" "$env:TEMP\scenevibe-asset-map.json"
notepad "$env:TEMP\scenevibe-asset-map.json" # Set path to a real JPEG/PNG
$token = .\scripts\pair-tv.ps1 -TvIp $tvIp -Code "123456" # Replace with TV code
Invoke-RestMethod -Uri "http://${tvIp}:8765/health"
.\scripts\load-finaltrack-mediasession.ps1 -TvIp $tvIp -Token $token `
  -TrackPath ".\examples\finaltrack-media-tv-poc.json" `
  -AssetMapPath "$env:TEMP\scenevibe-asset-map.json"
~~~

The sample asset map is only a template: bind its image reference to a real
local JPEG/PNG before loading. Direct commentary sender:

~~~powershell
.\scripts\send-media-commentary.ps1 -TvIp $tvIp -Token $token `
  -ImagePath "C:\images\example.jpg"
~~~

### Physical v0.6.0 qualification — Sony Bravia + Prime Video, 25 September 2026

The v0.6 APK was exercised on the physical Sony Bravia after a clean reinstall.
The Sony-safe Settings -> Apps -> Special app access -> Notification access
route remained navigable with the remote and MediaSession access reported
granted.

Observed v0.6 passes:

1. Start pairing displayed a six-digit code. A LAN POST to `/pair` returned
   `scenevibe.pair.ack.v1`, status `paired`, a deviceId and a 43-character
   Base64URL token; the TV state changed to paired.
2. POST `/commentary` without a Bearer token returned HTTP 401 and rendered
   nothing on the TV.
3. A valid authenticated commentary returned
   `scenevibe.commentary.ack.v1`, status `rendered`, and was visibly rendered.
4. An authenticated two-comment `scenevibe.track.v1` fixture loaded with
   `status: loaded`, target package `com.amazon.amazonvideo.livingroom`.
5. With `pauseFreezesDisplay: true`, a card with a nominal 10-second lifetime
   was paused while visible. It remained visible for more than 15 seconds of
   paused wall time. After playback resumed, it remained for its unconsumed
   visible time and then disappeared normally.

This closes the v0.5 already-visible-card pause limitation on the tested Sony
Bravia with Prime Video.

The physical run did **not** exercise Reset pairing / old-token revocation,
five invalid pairing attempts, pairing-window expiry, token replacement, v0.6
image rendering, v0.6 forward/backward seek regression checks, or Netflix /
Disney+ v0.6 playback. Those paths must not be described as physically
qualified by this run.

The complete v0.6 physical record is in
[docs/physical-qualification-v0.6-2026-09-25.md](docs/physical-qualification-v0.6-2026-09-25.md).

Automated checks cover the broader token gate, protocol, build, lint and timer
arithmetic. The v0.5 physical record remains the evidence for its previously
qualified mixed-media and seek behavior.

The full endpoint and error contract for the future "Send to TV" client is
in [docs/lan-pairing-protocol-v1.md](docs/lan-pairing-protocol-v1.md).

## Diagnosis and cleanup

~~~sh
adb logcat -s SceneVibePoc:D AndroidRuntime:E
adb shell appops get com.scenevibe.tvcompanionpoc SYSTEM_ALERT_WINDOW
adb shell dumpsys window
adb uninstall com.scenevibe.tvcompanionpoc
~~~

Logs cover service creation/destruction, foreground start, permission loss,
WindowManager add/update/remove, attach/detach, commentary display/expiry,
errors and the 30-second heartbeat.

Android does not notify the app merely because another application or compositor
conceals a still-attached overlay, so physical observation remains part of the
qualification procedure.

## Historical outbound Cloud candidate (subsequently qualified in 0.8)

The earlier Cloud-client branch added a **separate** outbound HTTPS cloud route alongside the v0.6 LAN pairing/receiver. This architecture was subsequently hardened and merged in 0.8. Build the Android APK with `SCENEVIBE_CLOUD_ORIGIN=https://<your-domain>` (an exact HTTPS host on port 443); without it, the v0.6 LAN app builds and the UI reports **Cloud: Not configured**.

The canonical server is now `pierre22400/interface-scenevibe` on `main` at or after commit `2d3d34de64b23808c52220e3bf051c34dd281481`. The TV client speaks that server's canonical `/api/v1` contract. The earlier obsolete cloud contract, the previous Chrome "Connect TV" claim flow that depended on it, and the old monorepo control-plane document are no longer part of this candidate. The Neon + Vercel Cloud foundation is qualified. Account authentication is **not yet integrated**, so there is no signed-in web claim path in this candidate.

The canonical `/api/v1` flow is:

1. **Activation.** `POST /api/v1/device-activations` with `{"installationId":"<local stable id>"}` (reactivation adds the current `{"deviceToken":"..."}`). A `201` returns `{activationId, deviceId (=cloudDeviceId), userCode (six digits), deviceToken, activationSecret, expiresAt}` with no envelope `type`. The durable `deviceToken` and `cloudDeviceId` are persisted to app-private storage **immediately** on the `201`, before any claim; `userCode` is shown on the TV while `activationId`/`activationSecret` are temporary polling state.
2. **Activation status.** `GET /api/v1/device-activations/:activationId` with `Authorization: Bearer <activationSecret>` returns `{"status":"open|claimed|expired"}`. A `claimed` status confirms the connection without replacing the durable credential; `expired` clears only the temporary activation state and keeps `deviceToken`+`cloudDeviceId`.
3. **Assignment.** `GET /api/v1/devices/:cloudDeviceId/assignment?afterRevision=N` with `Bearer <deviceToken>` returns the `scenevibe.cloud.assignment.v1` envelope `{deviceId, revision, finalTrackId, trackId, runtimeTrack:{type scenevibe.track.v1, ...}}`. `204` (nothing newer) and `404` (authenticated, no current assignment) are both **normal** and never treated as offline; `401` means the credential was rejected.
4. **Acknowledgement.** `POST /api/v1/devices/:cloudDeviceId/ack` with `Bearer <deviceToken>` and body exactly `{"revision":<n>, "finalTrackId":"<from the envelope>"}` returns `{deviceId, revision, deliveryStatus:'acknowledged'}`.

The device credential remains in app-private Android storage and is distinct from the LAN bearer token. **Disconnect cloud** stops polling locally but retains the durable device proof for later TV-initiated reconnection; cached commentary survives. It does not revoke the server token.

Each cloud revision uses the same track parser as LAN; the TV commits the validated text-only runtime JSON and revision before loading its MediaSession scheduler and sending a correlated ACK with the envelope `finalTrackId`. At service restart, it restores the cached track before any network request, even with the desktop offline. The TV never controls Prime Video. That earlier candidate had no boot receiver; the merged 0.8 runtime has one. There is no phone or cloud playback timer.

The subsequent 0.8 Sony qualification passed real Cloud assignment and ACK, Prime playback, media identity fail-closed behavior, and PC-off cache restoration. See the [final 0.8 qualification record](docs/pr-0.8.0-tv-hardening.md) for the exact observed scope and remaining limits.

## Cloud → Android TV 002

La qualification physique Sony TEXT + AUDIO est **CLOSED — PASS** (26 octobre 2026).
Voir [les preuves, limites acceptées et contrôles CI actuels](docs/cloud-android-tv002.md).
