# Who owns which file

This is the contract `copier update` honours. `copier.yml`'s `_skip_if_exists` is the same list in
machine-readable form: anything under **App** is never touched again.

| Owner | Paths | On `copier update` |
|---|---|---|
| **Template** | `.github/workflows/`, `tools/`, `policy/`, `docs/NIJATVA-SOURCES.lock.yml`, `docs/WORDING.md`, `docs/RELEASE-CHECKLIST.md`, `app/src/main/res/values/{colors,dimens,nj_strings}.xml`, `values-night/colors.xml`, `values-hi/nj_strings.xml`, the launcher drawables and `mipmap-anydpi-v26`, `gradle/wrapper/*`, `gradlew`, `settings.gradle.kts`, `gradle.properties`, `proguard-rules.pro` | overwritten or merged — **never hand-edit** |
| **Shared** | `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, `.github/workflows/build.yml` | merged; a conflict here is expected |
| **App** | `app/src/main/{java,kotlin}/**`, `res/layout/**`, `res/values/strings.xml`, `docs/DECISIONS.md`, `README.md` | **never touched** |

## Taking an update

```bash
git status                       # must be clean
copier update --vcs-ref v1.1.0
git diff                         # read it before committing
./gradlew :app:check
bash tools/check-policy.sh
python3 tools/check-permissions.py --manifest app/src/main/AndroidManifest.xml --class {{ app_class }}
python3 tools/check-design-sync.py --design-dir .design
git commit -am "chore: nijatva-templates v1.1.0"
```

Per-app settings live in `.copier-answers.yml`, not in the build files. Change one with
`copier update --data signing_cert_sha256=<hex>`.

If you must change a **Template** file, record why in `docs/DECISIONS.md` — the next update will
conflict there, and that note is what makes the conflict resolvable.

## Design files are compared, not merged

`colors.xml`, `dimens.xml`, `nj_strings.xml` and the icon files are copies of `nijatva-design` at the
commit in `docs/NIJATVA-SOURCES.lock.yml`. `tools/check-design-sync.py` compares all 11 of them and
fails the build on any difference. Repair with:

```bash
bash tools/fetch-design.sh
python3 tools/check-design-sync.py --design-dir .design --write
```

## Two known gaps, deliberately

- **The Developer card** lists the suite from `SignatureDevInfo`, generated inside `nijatva-core` from
  `nijatva-suite/docs/APP-REGISTRY.json`. A brand-new app appears there only after a `nijatva-core`
  release. That is a human step, not a template one.
- **`SECURITY-POLICY.md` 2.4** says the utility class gets "storage via SAF only", while njqa's
  `ALLOWED["utility"]` also permits `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`. This app
  follows njqa, because njqa is what runs. Settle it in the policy, not here.
