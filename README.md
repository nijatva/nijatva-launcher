# nijatva-launcher

**Nijatva Launcher** — `com.nijatva.launcher`.

No Google Play Services, no account, no ads, no analytics, no cloud sync. Everything stays on
the device. App class: **utility**. UI: **compose**.

Generated from [nijatva-templates](https://github.com/nijatva/nijatva-templates) — see
`docs/OWNERSHIP.md` for which files are the template's and which are yours.

## What it does

A home screen, and only that. It answers the `HOME` intent, so Android offers it as the
default home app; the same activity stays in the app drawer so it can be opened before it
holds the role.

| Part | Behaviour |
|---|---|
| Grid | every launchable activity, A–Z, 3–6 columns, set in Settings |
| Search | filters by label and package as you type, from the field at the top |
| Dock | up to any number of pinned apps, in the order you pinned them |
| Long press | Open · Pin to dock / Remove · Hide from grid · App info |
| Hidden apps | stay installed; they leave the grid and can be brought back in Settings |
| Appearance | the suite's shared Appearance screen: four surfaces, three accents |
| Developer | the suite's shared Developer screen |

What it deliberately does not have: no wallpaper picker, no widgets, no icon packs, no
gestures, no per-app shortcuts, no suggestions row, no "smart" folder. Every one of those
means reading more about other apps than a launcher needs to.

## Permissions

None. The app declares no `uses-permission` at all.

Seeing which apps exist is done with package visibility, not `QUERY_ALL_PACKAGES`: the
manifest asks for exactly two intents (`MAIN`/`LAUNCHER` and `MAIN`/`HOME`), so the app
learns which activities can be opened and which package currently holds the home role —
and nothing else about anything installed.

## Build

```bash
export GITHUB_ACTOR=<your-github-username>
export GITHUB_TOKEN=<token with read:packages>   # com.nijatva:signature lives in GitHub Packages
./gradlew :app:assembleDebug
```

A signed release needs the keystore, which is never in this repository:

```bash
base64 -d < keystore.b64 > nijatva-release.keystore
KEYSTORE_PASSWORD=… KEY_PASSWORD=… ./gradlew :app:assembleRelease
```

## Gates that run on every push

| Job | What it refuses |
|---|---|
| `policy` | a binary or keystore in git, a bad tag, a permission outside the `utility` allow-list, design drift, an unpinned action |
| `build` | an unminified release, a certificate that is not the pinned one, `targetSdk < 34`, a banned SDK |
| `qa` | the APK njqa rejects: banned dex, `targetSdk < 34`, debuggable, an unindexed strict check on a release |
| `release` | a tag that disagrees with `versionName` |

`docs/RELEASE-CHECKLIST.md` is the human half. Twelve lines, or it is not a release.

## Not done yet

- [ ] register the app in `nijatva-suite/docs/APP-REGISTRY.json` (reviewed PR, manual)
- [ ] index the release (`nijatva-suite`, regenerates `index-v1.json`)
- [ ] install from the index URL on a phone, then update over the previous version
- [ ] pin `signing_cert_sha256` — until it is set, `release` refuses to publish
