# Our own rules. The ones of Launcher3 are in proguard.flags.

# Optimization options.
-allowaccessmodification
-dontusemixedcaseclassnames
-allowaccessmodification
-keepattributes InnerClasses, EnclosingMethod, *Annotation*, Signature, SourceFile, LineNumberTable

# Remove some Kotlin overhead
-processkotlinnullchecks remove

# Common rules.
-keep class android.window.** { *; }
-keep class android.view.** { *; }

-keepclassmembers class * implements android.os.Parcelable {
  public static final ** CREATOR;
}

# Keep Android 17 (API 37) 2-arg IOnBackInvokedCallback.onBackStarted overload
-keepclassmembers class * extends android.window.IOnBackInvokedCallback$Stub {
    public void onBackStarted(android.window.BackMotionEvent, boolean);
}

# Keep Android 17 (API 37) IDisplayWindowListener.onDisplayAnimationsDisabledChanged callback
-keepclassmembers class * extends android.view.IDisplayWindowListener$Stub {
    public void onDisplayAnimationsDisabledChanged(int, boolean);
}

-keep,allowshrinking,allowoptimization class com.google.protobuf.Timestamp { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# We intentionally remove it to replace Smartspacer's widget popup with our own Launcher3 popup
-dontwarn com.skydoves.balloon.*

# This shouldn't concern us much
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**
