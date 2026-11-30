# Minify is on (RELEASE-POLICY.md 3.3), so this file is load-bearing.
# Everything below is something R8 would otherwise remove and break at runtime.

# The signature kit is plain framework Java reached by reflection-free intent calls,
# but keep its activities: they are started by name from the app and from the library manifest.
-keep class com.nijatva.signature.** { *; }

# Compose keeps its own rules; these are the ones it does not ship for app code.
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
{% if ui_framework != 'compose' %}
# ViewBinding generated classes are referenced from inflated layouts.
-keep class *Binding { *; }
{% endif %}

# Keep line numbers so a stack trace from a user is readable. Costs ~2% size.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
