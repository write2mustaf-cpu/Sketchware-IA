# Conservative R8 configuration: shrink unused classes without renaming.
# The app compiles user projects at runtime and loads several compiler
# components through reflection/service loaders, so obfuscation is disabled.
-dontobfuscate
-dontwarn **

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Keep the app and its dynamically referenced packages intact.
-keep class pro.sketchware.** { *; }
-keep class com.besome.** { *; }
-keep class dev.aldi.** { *; }
-keep class mod.** { *; }
-keep class a.a.a.** { *; }
-keep class kellinwood.** { *; }

# Allow R8 to remove unused library classes, but keep surviving members
# and names so reflection keeps working.
-keep,allowshrinking class ** { *; }

# Runtime-discovered compiler and processor implementations.
-keep class * implements java.util.ServiceLoader { *; }
-keep class * implements org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar { *; }
-keep class * implements org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor { *; }
-keep class * implements javax.annotation.processing.Processor { *; }
# R8/D8 load their threading implementation reflectively by hard-coded class
# name. Without these keep rules the providers are shrunk away and runtime
# dexing fails with "Failure to find a provider for the threading module".
-keep class com.android.tools.r8.threading.** { *; }
