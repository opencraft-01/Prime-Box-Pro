# Consumer proguard rules for :core module
-keep class kotlin.coroutines.jvm.internal.SpillingKt { *; }
-keep class com.dokar.quickjs.** { *; }
-keep class com.primebox.app.pro.core.sync.supabase.** { *; }
-keepclassmembers class com.primebox.app.pro.core.sync.supabase.** { *; }
-keep class com.primebox.app.pro.core.gifts.** { *; }
-keepclassmembers class com.primebox.app.pro.core.gifts.** { *; }
