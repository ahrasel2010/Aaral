# Aaral's own classes are reached from the manifest (MainActivity) and via
# the MethodChannel registered in it; keep them intact so R8 cannot break
# the channel or the crypto/vault core. The app is small, so the size cost
# is negligible.
-keep class app.aaral.vault.** { *; }
-keep class io.flutter.plugins.GeneratedPluginRegistrant { *; }
# TDLib JNI: native code looks these classes/methods up by name.
-keep class org.drinkless.tdlib.** { *; }
