# GDScript calls these methods by name. The annotation marks each one, so a new
# method needs no new line here.
-keepclassmembers class * extends org.godotengine.godot.plugin.GodotPlugin {
    public java.lang.String getPluginName();
    @org.godotengine.godot.plugin.UsedByGodot <methods>;
}

# libgodot_android.so calls Java by name, so R8 sees no use of these members.
# A missing one stops the engine at its start, and only in a release build.
# scripts/check-release-prizes.sh starts every Godot prize of that build.

# The engine, its fragment, and the interface that it starts from.
-keep class org.godotengine.godot.Godot { *; }
-keep class org.godotengine.godot.GodotFragment { *; }
-keep class org.godotengine.godot.GodotHost { *; }
-keep class org.godotengine.godot.GodotLib { *; }
# GodotLib.initialize and setup hand these to the engine, which calls their methods.
-keep class org.godotengine.godot.nativeapi.GodotNativeBridge { *; }
-keep class org.godotengine.godot.GodotIO { *; }
-keep class org.godotengine.godot.utils.GodotNetUtils { *; }
-keep class org.godotengine.godot.io.directory.DirectoryAccessHandler { *; }
-keep class org.godotengine.godot.io.file.FileAccessHandler { *; }
-keep class org.godotengine.godot.tts.GodotTTS { *; }
# The engine asks for these by class name: the view, script values, and dialogs.
-keep class org.godotengine.godot.GodotRenderView { *; }
-keep class org.godotengine.godot.Dictionary { *; }
-keep class org.godotengine.godot.variant.Callable { *; }
-keep class org.godotengine.godot.utils.DialogUtils { *; }
-keep class org.godotengine.godot.utils.ProcessPhoenix { *; }
# The plugin base and the annotation and signal types that it reads.
-keep class org.godotengine.godot.plugin.AndroidRuntimePlugin { *; }
-keep class org.godotengine.godot.plugin.GodotPlugin { *; }
-keep class org.godotengine.godot.plugin.UsedByGodot { *; }
-keep class org.godotengine.godot.plugin.SignalInfo { *; }
