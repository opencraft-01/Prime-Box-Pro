# R8 / ProGuard keep rules for CloudStream (.cs3) dynamic extensions.
# Compiled .cs3 archives link against these exact package/class/method names at runtime.
# Derived from SYMBOL_MATRIX.md (recloudstream/cloudstream @ f2ffe6a21b62d1e79ae0db31db7fe5cfa4eef57c).

-keep class com.lagradost.api.** { *; }
-keep interface com.lagradost.api.** { *; }

-keep class com.lagradost.cloudstream3.** { *; }
-keep interface com.lagradost.cloudstream3.** { *; }
-keep enum com.lagradost.cloudstream3.** { *; }

# Keep Kotlin stdlib, coroutines, and serialization classes that compiled .cs3 plugins
# reference directly (otherwise R8 -repackageclasses / shrinking triggers NoClassDefFoundError
# for CollectionsKt, SetsKt, Pair, Function0, Function1, etc. at plugin load time).
-keep class kotlin.** { *; }
-keep interface kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep interface kotlinx.coroutines.** { *; }
-keep class kotlinx.serialization.** { *; }
-keep interface kotlinx.serialization.** { *; }

# Keep core runtime libraries that .cs3 scrapers call directly at runtime
# (HTTP requests, HTML parsing, JSON deserialization) so R8 does not strip or repackage them.
-keep class com.lagradost.nicehttp.** { *; }
-keep interface com.lagradost.nicehttp.** { *; }
-keep class org.jsoup.** { *; }
-keep interface org.jsoup.** { *; }
-keep class com.fleeksoft.ksoup.** { *; }
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class com.fasterxml.jackson.** { *; }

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
