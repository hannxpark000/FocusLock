# Repackage all obfuscated classes into a single short package to shrink DEX string tables
-repackageclasses 'o'

# Strip debug/info Logcat calls in Release builds (AppLogger remains active)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Only preserve constructors for Android-instantiated components (system overrides stay intact)
-keep class com.hann.autoultrasaver.MainActivity { <init>(); }
-keep class com.hann.autoultrasaver.CountdownActivity { <init>(); }
-keep class com.hann.autoultrasaver.CalendarReminderActivity { <init>(); }
-keep class com.hann.autoultrasaver.MindfulPauseActivity { <init>(); }
-keep class com.hann.autoultrasaver.UltraSaverAccessibilityService { <init>(); }
-keep class com.hann.autoultrasaver.AutoSaverTileService { <init>(); }
-keep class com.hann.autoultrasaver.VacationTileService { <init>(); }
-keep class com.hann.autoultrasaver.BootReceiver { <init>(); }
-keep class com.hann.autoultrasaver.MidnightResetReceiver { <init>(); }
-keep class com.hann.autoultrasaver.EveningSummaryReceiver { <init>(); }
-keep class com.hann.autoultrasaver.MonitorReceiver { <init>(); }
-keep class com.hann.autoultrasaver.DelayedTriggerReceiver { <init>(); }
-keep class com.hann.autoultrasaver.NightIdleReceiver { <init>(); }
-keep class com.hann.autoultrasaver.VacationExpireReceiver { <init>(); }
-keep class com.hann.autoultrasaver.PomodoroReceiver { <init>(); }
-keep class com.hann.autoultrasaver.AlertActionReceiver { <init>(); }
-keep class com.hann.autoultrasaver.CalendarReminderReceiver { <init>(); }
-keep class com.hann.autoultrasaver.CalendarFocusReceiver { <init>(); }
-keep class com.hann.autoultrasaver.MindfulGraceEndReceiver { <init>(); }
-keep class com.hann.autoultrasaver.EmergencyBreatherReceiver { <init>(); }
-keep class com.hann.autoultrasaver.UltraSaverWidgetProvider { <init>(); }
-keep class com.hann.autoultrasaver.MiniSaverWidgetProvider { <init>(); }
