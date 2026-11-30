# nijatva-launcher

**Nijatva Launcher** — `com.nijatva.launcher`.

No Google Play Services, no account, no ads, no analytics, no cloud sync. Everything stays on
the device. App class: **utility**. UI: **compose**.

Generated from [nijatva-templates](https://github.com/nijatva/nijatva-templates) — see
`docs/OWNERSHIP.md` for which files are the template's and which are yours.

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
