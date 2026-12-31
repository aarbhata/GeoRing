# Preserve annotations and Kotlin metadata needed by Compose & Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Android entry points (Activities, Services, BroadcastReceivers, Widgets, TileService)
-keep public class com.georinger.app.ui.MainActivity { *; }
-keep public class com.georinger.app.service.ZoneMonitorService { *; }
-keep public class com.georinger.app.service.GeoRingTileService { *; }
-keep public class com.georinger.app.receiver.BootReceiver { *; }
-keep public class com.georinger.app.receiver.GeofenceBroadcastReceiver { *; }
-keep public class com.georinger.app.widget.GeoRingWidgetProvider { *; }

# Keep data models and enum values (used in JSON backup/restore & SharedPreferences)
-keep class com.georinger.app.data.** { *; }
-keep class com.georinger.app.update.** { *; }
-keepclassmembers enum com.georinger.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep dynamic theme launcher icon drawables referenced via reflection / resource name if any
-keep class com.georinger.app.R$drawable { *; }
-keep class com.georinger.app.R$mipmap { *; }
