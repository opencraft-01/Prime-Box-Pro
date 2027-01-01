# R8 / ProGuard keep rules for CloudStream (.cs3) dynamic extensions.
# Compiled .cs3 archives link against these exact package/class/method names at runtime.
# Derived from SYMBOL_MATRIX.md (recloudstream/cloudstream @ f2ffe6a21b62d1e79ae0db31db7fe5cfa4eef57c).

-keep class com.lagradost.api.** { *; }
-keep interface com.lagradost.api.** { *; }

-keep class com.lagradost.cloudstream3.** { *; }
-keep interface com.lagradost.cloudstream3.** { *; }
-keep enum com.lagradost.cloudstream3.** { *; }

# Keep plugin manifest & lifecycle entry points
-keep class * extends com.lagradost.cloudstream3.plugins.BasePlugin { *; }
-keepclassmembers class * extends com.lagradost.cloudstream3.plugins.BasePlugin {
    public <init>();
    public void load();
    public void load(android.content.Context);
    public void beforeUnload();
    public java.lang.String getFilename();
    public void setFilename(java.lang.String);
    public android.content.res.Resources getResources();
    public void setResources(android.content.res.Resources);
}

# Keep Jackson / kotlinx.serialization annotations used by SitePlugin & Manifest
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.JsonProperty <fields>;
    @com.fasterxml.jackson.annotation.JsonProperty <methods>;
}
