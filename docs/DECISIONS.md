# Decisions for this app

One entry per decision that a template update will not make for you. Newest first.

## {{ version_name }} — generated

- App class `{{ app_class }}`, UI `{{ ui_framework }}`, package `{{ package_prefix }}.{{ slug }}`.
- No permission added yet. Anything added must be inside the `{{ app_class }}` allow-list in
  `policy/app-class-permissions.json`, or `tools/check-permissions.py` fails the build.
- `isMinifyEnabled = true` with `proguard-rules.pro`. If R8 removes something at runtime, add a keep
  rule here rather than turning minify off — RELEASE-POLICY.md 3.3.
