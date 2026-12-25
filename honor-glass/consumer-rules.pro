# Honor Glass component library consumer rules.
#
# The native glass engine loads Honor's transparency SDK + custom material repos from
# assets/*.dex through DexClassLoader and reaches them only via reflection, so R8 cannot see
# those references. Keep the reflection entry points and JVM names of the public runtime.

-keep class com.themekit.honorglass.HonorGlassEngine { *; }
-keep class com.themekit.honorglass.HonorGlassEngine$* { *; }
-keep class com.themekit.honorglass.HonorSpringDrag { *; }
-keep class com.themekit.honorglass.HonorSpringDrag$* { *; }

# Keep the public API surface referenced from other modules / LSPosed entry points.
# Runtime BlendMode helpers referenced from the embedded Honor SDK / material repo dex.
-keep class androidx.core.graphics.d0 { *; }
-keep class androidx.core.graphics.f0 { *; }
-keep class androidx.core.graphics.g { *; }
-keep class androidx.core.graphics.i { *; }
-keep class androidx.core.graphics.q { *; }
-keep class androidx.core.graphics.s { *; }

# The Honor transparency SDK dex (loaded dynamically via DexClassLoader) uses
# androidx.dynamicanimation.animation.FloatPropertyCompat and friends; R8 cannot see
# those references from asset dex, so keep the whole small animation package.
-keep class androidx.dynamicanimation.animation.** { *; }

-keep class com.themekit.honorglass.HonorGlassTokens { *; }
-keep class com.themekit.honorglass.HonorGlassTokens$* { *; }
-keep class com.themekit.honorglass.HonorGlassMenuItem { *; }
-keep class com.themekit.honorglass.HonorGlassTab { *; }

# Never shrink, obfuscate or relocate the embedded Honor transparency payloads.
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# Silence missing-class warnings from reflection-only Honor SDK types on non-Honor builds.
-dontwarn com.hihonor.**
-dontwarn com.hihonor.uikit.transparency.**
-dontwarn k5.**
-dontwarn u5.**
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
