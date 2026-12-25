package com.themekit.honorglass

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.View
import android.view.ViewGroup
import dalvik.system.DexClassLoader
import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.Proxy
import java.util.WeakHashMap
import java.util.zip.ZipFile

/**
 * Loads the Honor transparency SDK (extracted from a MagicOS 11 app) from assets with a
 * DexClassLoader and applies HnGlassEffect to a runtime-created HnVisualEffectLayout.
 */
class HonorGlassEngine(private val context: Context) {
    companion object {
        private const val TAG = "HonorGlassEngine"
        const val MODE_LIQUID = 0
        const val MODE_FROSTED = 1
        const val MODE_OFF = 2

        @Volatile
        private var instance: HonorGlassEngine? = null

        /**
         * LSPosed/hooked processes cannot read the module's assets through the target app's
         * AssetManager. Set the module APK path (e.g. from ModernHookEntry.onModuleLoaded) and
         * the SDK dex payloads are read straight from `assets/` inside that APK instead.
         */
        @Volatile
        var moduleApkPath: String? = null
            private set

        fun initialize(apkPath: String?) {
            if (!apkPath.isNullOrBlank()) moduleApkPath = apkPath
        }

        /** Honor MagicOS devices only; other OEMs use the Compose fallback surface. */
        fun isHonorDevice(): Boolean {
            val manufacturer = Build.MANUFACTURER ?: ""
            val brand = Build.BRAND ?: ""
            return manufacturer.contains("HONOR", ignoreCase = true) ||
                brand.contains("HONOR", ignoreCase = true)
        }

        fun get(context: Context): HonorGlassEngine =
            instance ?: synchronized(this) {
                instance ?: HonorGlassEngine(context.applicationContext ?: context).also { instance = it }
            }
    }

    private var loader: DexClassLoader? = null
    private var layoutClass: Class<*>? = null
    private var effectClass: Class<*>? = null
    private var visualEffectClass: Class<*>? = null
    private var materialTypeClass: Class<*>? = null
    private var sceneTypeClass: Class<*>? = null
    private var widgetSizeClass: Class<*>? = null
    private var blurHelperClass: Class<*>? = null
    private var followRepoClass: Class<*>? = null
    private var selectedRepoClass: Class<*>? = null
    private var baseRepoClass: Class<*>? = null
    private var animatorRepoClass: Class<*>? = null
    private val appliedEffects = WeakHashMap<View, Any>()
    private val colorModeListeners = WeakHashMap<View, (Boolean) -> Unit>()
    private val colorModeReceivers = WeakHashMap<View, Any>()

    private data class AppliedState(
        val mode: Int,
        val radiusPx: Float,
        val interactive: Boolean,
        val followMaterial: Boolean,
        val selectedMaterial: Boolean = false,
        val skipRenderLayer: Boolean = true,
        val buttonAnimator: Boolean = false,
        val searchAnimator: Boolean = false,
        val useDefaultRepo: Boolean = false,
        val scene: String = "AUTO",
    )

    var lastError: String = ""
        private set
    private val appliedStates = WeakHashMap<View, AppliedState>()
    val isLoaded: Boolean get() = layoutClass != null

    init {
        if (!isHonorDevice()) {
            lastError = "Non-Honor device (${Build.MANUFACTURER}/${Build.BRAND}): using Compose fallback"
            Log.i(TAG, lastError)
        } else {
            try {
                val out = extractAsset("honor_transparency.dex", "honor_transparency_v2.dex")
                // Custom material repo for the follow indicator (ported from Honor Reader).
                val followOut = extractAsset("honor_follow_repo.dex", "honor_follow_repo_v16.dex")
                val selectedOut = extractAsset("honor_selected_repo.dex", "honor_selected_repo_v2.dex")
                val opt = File(context.codeCacheDir, "honor_transparency_opt").apply { mkdirs() }
                val dexPath = out.absolutePath + File.pathSeparator + followOut.absolutePath + File.pathSeparator + selectedOut.absolutePath
                // In LSPosed target processes the module class loader is the only one that has
                // the module classes; in a normal app it is the app's own PathClassLoader.
                val dl = DexClassLoader(dexPath, opt.absolutePath, null, HonorGlassEngine::class.java.classLoader)
                loader = dl
                layoutClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnVisualEffectLayout")
                effectClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnGlassEffect")
                visualEffectClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnVisualEffect")
                materialTypeClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnMaterialType")
                sceneTypeClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnSceneType")
                widgetSizeClass = dl.loadClass("com.hihonor.uikit.transparency.api.HnWidgetSize")
                blurHelperClass = dl.loadClass("u5.b")
                followRepoClass = dl.loadClass("com.themekit.honorglasstest.FollowGlassRepo")
                selectedRepoClass = dl.loadClass("com.themekit.honorglasstest.SelectedGlassRepo")
                baseRepoClass = dl.loadClass("com.themekit.honorglasstest.BaseBarGlassRepo")
                animatorRepoClass = dl.loadClass("com.hihonor.uikit.transparency.data.repo.highgrade.animator.BaseAnimatorParamsRepo")
                Log.i(TAG, "Honor transparency SDK loaded")
            } catch (t: Throwable) {
                lastError = "${t.javaClass.simpleName}: ${t.message}"
                Log.e(TAG, "load SDK failed", t)
            }
        }
    }

    private fun extractAsset(assetName: String, outName: String): File {
        val bytes = readAssetBytes(assetName)
        val out = File(context.codeCacheDir, outName)
        val upToDate = out.exists() && out.length() == bytes.size.toLong() &&
            runCatching { out.readBytes().contentEquals(bytes) }.getOrDefault(false)
        if (!upToDate) {
            if (out.exists()) {
                out.setWritable(true)
                out.delete()
            }
            FileOutputStream(out).use { it.write(bytes) }
        }
        // Android 14+ rejects DexClassLoader on writable dex files.
        if (out.canWrite()) out.setReadOnly()
        return out
    }

    private fun readAssetBytes(name: String): ByteArray {
        val apk = moduleApkPath ?: findModuleApkPath()
        if (apk != null) {
            try {
                ZipFile(apk).use { zip ->
                    val entry = zip.getEntry("assets/$name")
                    if (entry != null) return zip.getInputStream(entry).use { it.readBytes() }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "read $name from module apk failed: $t")
            }
        }
        // Normal app / manager process: assets packaged into the library AAR.
        return context.assets.open(name).use { it.readBytes() }
    }

    private fun findModuleApkPath(): String? {
        var cl: ClassLoader? = HonorGlassEngine::class.java.classLoader
        while (cl != null) {
            try {
                val pathListField = Class.forName("dalvik.system.BaseDexClassLoader")
                    .getDeclaredField("pathList").apply { isAccessible = true }
                val pathList = pathListField.get(cl) ?: continue
                val elementsField = pathList.javaClass.getDeclaredField("dexElements").apply { isAccessible = true }
                val elements = elementsField.get(pathList) as? Array<*> ?: continue
                for (element in elements) {
                    if (element == null) continue
                    for (field in element.javaClass.declaredFields) {
                        if (field.name != "path" && field.name != "file") continue
                        field.isAccessible = true
                        val value = field.get(element)
                        val path = when (value) {
                            is File -> value.absolutePath
                            is String -> value
                            else -> null
                        }
                        if (path != null && path.endsWith(".apk") && File(path).exists()) return path
                    }
                }
            } catch (_: Throwable) {
            }
            cl = cl.parent
        }
        return null
    }

    /** Creates an HnVisualEffectLayout, or null when the SDK is unavailable. */
    fun createLayout(cornerRadiusPx: Float): View? {
        val lc = layoutClass ?: return null
        return try {
            val v = lc.getConstructor(Context::class.java).newInstance(context) as View
            if (v is ViewGroup) {
                v.clipChildren = false
                v.clipToOutline = false
            }
            v.isFocusable = false
            v.isFocusableInTouchMode = false
            v.isClickable = false
            v.setPadding(0, 0, 0, 0)
            setCornerRadius(v, cornerRadiusPx, true)
            v
        } catch (t: Throwable) {
            lastError = "createLayout: ${rootCause(t).javaClass.simpleName}: ${rootCause(t).message}"
            Log.e(TAG, "create layout failed", t)
            null
        }
    }

    fun setCornerRadius(view: View, radiusPx: Float, clip: Boolean) {
        val lc = layoutClass ?: return
        try {
            lc.getMethod("setCornerRadiusWithClipChildren", Float::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                .invoke(view, radiusPx, clip)
            lc.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(view, radiusPx.toInt())
        } catch (t: Throwable) {
            Log.w(TAG, "setCornerRadius failed", t)
        }
    }

    /**
     * Applies the native glass effect. mode: 0 = LIQUID_GLASS, 1 = FROSTED_GLASS, 2 = off.
     * Must be called on the main thread after the view is attached.
     */
    fun apply(
        view: View,
        mode: Int,
        cornerRadiusPx: Float,
        interactive: Boolean = true,
        followMaterial: Boolean = false,
        selectedMaterial: Boolean = false,
        skipRenderLayer: Boolean = true,
        buttonAnimator: Boolean = false,
        searchAnimator: Boolean = false,
        useDefaultRepo: Boolean = false,
        scene: String = "AUTO",
    ): Boolean {
        val lc = layoutClass ?: return false.also { lastError = "SDK 未加载: $lastError" }
        val ec = effectClass ?: return false
        val vec = visualEffectClass ?: return false
        val cached = appliedStates[view]
        if (lastError.isEmpty() && cached != null && cached.mode == mode &&
            cached.interactive == interactive &&
            cached.followMaterial == followMaterial && cached.selectedMaterial == selectedMaterial &&
            cached.skipRenderLayer == skipRenderLayer && cached.buttonAnimator == buttonAnimator &&
            cached.searchAnimator == searchAnimator && cached.useDefaultRepo == useDefaultRepo &&
            cached.scene == scene
        ) {
            // Animated panels (menus) resize their native glass every frame. Rebuilding the
            // whole HnGlassEffect each frame causes flicker; only refresh the native radius.
            if (cached.radiusPx != cornerRadiusPx) {
                if (mode == MODE_OFF) {
                    (view.background as? GradientDrawable)?.cornerRadius = cornerRadiusPx
                } else {
                    setCornerRadius(view, cornerRadiusPx, true)
                    view.invalidate()
                }
                appliedStates[view] = cached.copy(radiusPx = cornerRadiusPx)
            }
            return true
        }
        try {
            if (mode == MODE_OFF) {
                lc.getMethod("setVisualEffect", vec).invoke(view, null)
                appliedEffects.remove(view)
                colorModeReceivers.remove(view)
                view.background = GradientDrawable().apply {
                    setColor(0x991B1F2A.toInt())
                    cornerRadius = cornerRadiusPx
                    setStroke((1 * context.resources.displayMetrics.density).toInt(), 0x55FFFFFF)
                }
                appliedStates[view] = AppliedState(
                    mode, cornerRadiusPx, interactive, followMaterial, selectedMaterial,
                    skipRenderLayer, buttonAnimator, searchAnimator, useDefaultRepo, scene,
                )
                lastError = ""
                return true
            }
            view.background = null
            setCornerRadius(view, cornerRadiusPx, true)
            val matName = if (mode == MODE_LIQUID) "LIQUID_GLASS" else "FROSTED_GLASS"
            val material = java.lang.Enum.valueOf(materialTypeClass as Class<out Enum<*>>, matName)
            // Base bar mirrors Honor Music's normal-page bottom bar: GENERAL + SMALL widget.
            // Follow / selected indicators keep the original IMMERSIVE + BIG setup.
            val sceneName = when {
                scene != "AUTO" -> scene
                followMaterial || selectedMaterial -> "IMMERSIVE"
                else -> "GENERAL"
            }
            val sceneEnum = java.lang.Enum.valueOf(sceneTypeClass as Class<out Enum<*>>, sceneName)
            val effect = ec.getConstructor(materialTypeClass, sceneTypeClass).newInstance(material, sceneEnum)
            ec.getMethod("setInteractive", Boolean::class.javaPrimitiveType).invoke(effect, interactive)
            ec.getMethod("setFollowSystemSettings", Boolean::class.javaPrimitiveType).invoke(effect, false)
            ec.getMethod("setSkipRenderLayer", Boolean::class.javaPrimitiveType).invoke(effect, skipRenderLayer)
            ec.getMethod("setTransparencyLevel", Float::class.javaPrimitiveType).invoke(effect, -1f)
            try {
                val widgetName = if (followMaterial || selectedMaterial) "BIG" else "SMALL"
                ec.getMethod("setWidgetSize", widgetSizeClass)
                    .invoke(effect, java.lang.Enum.valueOf(widgetSizeClass as Class<out Enum<*>>, widgetName))
            } catch (_: Throwable) {}
            if (followMaterial) {
                configureMaterial(effect, view, followRepoClass!!)
            } else if (selectedMaterial) {
                configureMaterial(effect, view, selectedRepoClass!!)
            } else if (!useDefaultRepo) {
                configureMaterial(
                    effect, view, baseRepoClass!!,
                    buttonAnimator = buttonAnimator, searchAnimator = searchAnimator,
                )
            }
            lc.getMethod("setVisualEffect", vec).invoke(view, effect)
            appliedEffects[view] = effect
            attachColorModeListener(view)
            if (followMaterial) {
                restrictEffects(vec, effect, listOf("FLOATING", "LIQUID", "HIGH_LIGHT", "OUTER_SHADOW"))
            } else if (selectedMaterial) {
                restrictToBlurFill(vec, effect)
            }
            lc.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(view, cornerRadiusPx.toInt())
            // HnVisualEffectLayout forwards touch events to the style engine only when clickable.
            view.isClickable = interactive
            try {
                blurHelperClass?.getMethod("c", Int::class.javaPrimitiveType, Array<View>::class.java)
                    ?.invoke(null, 0, arrayOf(view))
            } catch (t: Throwable) {
                Log.w(TAG, "blur mode helper failed", t)
            }
            appliedStates[view] = AppliedState(
                mode, cornerRadiusPx, interactive, followMaterial, selectedMaterial,
                skipRenderLayer, buttonAnimator, searchAnimator, useDefaultRepo, scene,
            )
            lastError = ""
            Log.i(TAG, "Applied Honor glass: $matName interactive=$interactive follow=$followMaterial selected=$selectedMaterial defaultRepo=$useDefaultRepo scene=$sceneName")
            return true
        } catch (t: Throwable) {
            val c = rootCause(t)
            lastError = "${c.javaClass.simpleName}: ${c.message}"
            Log.e(TAG, "apply glass failed", t)
            return false
        }
    }

    /**
     * Registers for Honor's own color-pick result on this native glass view.
     * The boolean is true when the glass samples a dark background and false for a light one.
     * No-op on non-Honor devices / before the SDK is loaded.
     */
    fun setColorModeListener(view: View, listener: ((Boolean) -> Unit)?) {
        if (listener == null) {
            colorModeListeners.remove(view)
            colorModeReceivers.remove(view)
            return
        }
        colorModeListeners[view] = listener
        attachColorModeListener(view)
    }

    private fun attachColorModeListener(view: View) {
        val effect = appliedEffects[view] ?: return
        val listener = colorModeListeners[view] ?: return
        val l = loader ?: return
        try {
            val iface = l.loadClass("com.hihonor.uikit.transparency.api.IColorChangedReceiver")
            val proxy = Proxy.newProxyInstance(
                iface.classLoader,
                arrayOf(iface),
            ) { _, method, args ->
                if (method.name == "colorChanged") {
                    val dark = args?.getOrNull(2) as? Boolean
                    if (dark != null) view.post { listener(dark) }
                }
                null
            }
            effect.javaClass.getMethod("addColorChangedReceiver", iface).invoke(effect, proxy)
            colorModeReceivers[view] = proxy
        } catch (t: Throwable) {
            Log.w(TAG, "attach native color listener failed", t)
        }
    }

    /**
     * Swaps the effect's style repo creator to FollowGlassRepo before the style is built.
     * The repo params match 我的荣耀's FollowIndicatorFrostedHighGradeParamsRepo
     * (neutral mask, minimal depth/refraction, thin rim highlight, soft shadow).
     */
    private fun configureMaterial(
        effect: Any,
        view: View,
        repoClass: Class<*>,
        buttonAnimator: Boolean = false,
        searchAnimator: Boolean = false,
    ) {
        val baseClass = effect.javaClass.superclass ?: return
        val layoutField = baseClass.getDeclaredField("e").apply { isAccessible = true }
        layoutField.set(effect, view)
        val initMediator = baseClass.getDeclaredMethod("o", Context::class.java).apply { isAccessible = true }
        initMediator.invoke(effect, context)
        val mediatorField = baseClass.getDeclaredField("f").apply { isAccessible = true }
        val mediator = mediatorField.get(effect) ?: return
        val styleConfig = mediator.javaClass.getMethod("a").invoke(mediator) ?: return
        val repoInterface = loader!!.loadClass(
            "com.hihonor.uikit.transparency.data.repo.creators.IRepoCreator"
        )
        val proxy = Proxy.newProxyInstance(
            repoInterface.classLoader,
            arrayOf(repoInterface),
        ) { _, method, args ->
            when (method.name) {
                "f" -> {
                    Log.i(TAG, "repo proxy f called")
                    val scenes = (args?.getOrNull(0) as? Int) ?: 0
                    repoClass.getConstructor(Int::class.javaPrimitiveType).newInstance(scenes)
                }
                "c" -> {
                    val scenes = (args?.getOrNull(0) as? Int) ?: 0
                    val repo = animatorRepoClass?.getConstructor(Int::class.javaPrimitiveType)
                        ?.newInstance(scenes)
                    // HnTransToolbar / ExpandButton use ExpandButtonAnimatorParamsRepo, which only
                    // differs from BaseAnimatorParamsRepo by setting ScaleType.BUTTON (16dp
                    // expansion instead of the default 3dp MICRO). Patch the default repo to match.
                    if (repo != null) {
                        if (buttonAnimator) patchScalingType(repo, "BUTTON")
                        if (searchAnimator) patchSearchAnimator(repo)
                    }
                    repo
                }
                else -> null
            }
        }
        val withRepo = styleConfig.javaClass.methods.first { it.name == "withRepoCreator" }
        withRepo.invoke(styleConfig, proxy)
        styleConfig.javaClass.getMethod("build").invoke(styleConfig)
    }

    /**
     * Messages' SearchViewAnimatorParamsRepo overrides BaseAnimatorParamsRepo:
     *  - scaling params -> ScaleType.MICRO (3dp)
     *  - both glow params (light / dark) -> HnGlowParams.h() (flag field e = true)
     * Deformation and micro-movement keep the base defaults, matching the official repo.
     */
    private fun patchSearchAnimator(repo: Any) {
        patchScalingType(repo, "MICRO")
        try {
            val glowClass = loader?.loadClass("j5.b") ?: return
            var c: Class<*>? = repo.javaClass
            while (c != null && c != Any::class.java) {
                for (field in c.declaredFields) {
                    if (glowClass.isAssignableFrom(field.type)) {
                        field.isAccessible = true
                        val glow = field.get(repo) ?: continue
                        // j5.b.e backs HnGlowParams.g(); the official h() only flips this flag.
                        val flag = glowClass.getDeclaredField("e").apply { isAccessible = true }
                        flag.setBoolean(glow, true)
                    }
                }
                c = c.superclass
            }
        } catch (t: Throwable) {
            Log.w(TAG, "patch search glow failed", t)
        }
    }

    private fun patchScalingType(repo: Any, typeName: String) {
        try {
            val scalingClass = loader?.loadClass(
                "com.hihonor.uikit.transparency.data.animator.HnScalingParams"
            ) ?: return
            var c: Class<*>? = repo.javaClass
            var params: Any? = null
            while (c != null && c != Any::class.java && params == null) {
                for (field in c.declaredFields) {
                    if (scalingClass.isAssignableFrom(field.type)) {
                        field.isAccessible = true
                        params = field.get(repo)
                        break
                    }
                }
                c = c.superclass
            }
            if (params == null) {
                Log.w(TAG, "animator repo has no HnScalingParams field")
                return
            }
            val scaleTypeClass = loader!!.loadClass(
                "com.hihonor.uikit.transparency.data.animator.HnScalingParams\$ScaleType"
            )
            val target = scaleTypeClass.enumConstants?.firstOrNull {
                (it as? Enum<*>)?.name == typeName
            } ?: return
            scalingClass.getMethod("d", scaleTypeClass).invoke(params, target)
        } catch (t: Throwable) {
            Log.w(TAG, "patch scaling type $typeName failed", t)
        }
    }

    /**
     * Restricts the selected indicator style to BLUR + FILL, matching Honor Reader's
     * HnSelectedIndicator.initMaterialEffects([BLUR, FILL]).
     */
    private fun restrictToBlurFill(visualEffectClass: Class<*>, effect: Any) {
        val style = visualEffectClass.getMethod("getViewStyle").invoke(effect) ?: return
        val effectTypeClass = loader!!.loadClass(
            "com.hihonor.uikit.transparency.effect.ViewEffectType"
        )
        val constants = effectTypeClass.enumConstants?.associateBy {
            (it as Enum<*>).name
        } ?: return
        val list = ArrayList<Any>()
        constants["BLUR"]?.let { list.add(it) }
        constants["FILL"]?.let { list.add(it) }
        style.javaClass.getMethod("initMaterialEffects", ArrayList::class.java).invoke(style, list)
    }

    private fun restrictEffects(visualEffectClass: Class<*>, effect: Any, names: List<String>) {
        val style = visualEffectClass.getMethod("getViewStyle").invoke(effect) ?: return
        val effectTypeClass = loader!!.loadClass(
            "com.hihonor.uikit.transparency.effect.ViewEffectType"
        )
        val constants = effectTypeClass.enumConstants?.associateBy {
            (it as Enum<*>).name
        } ?: return
        val list = ArrayList<Any>()
        for (n in names) constants[n]?.let { list.add(it) }
        style.javaClass.getMethod("initMaterialEffects", ArrayList::class.java).invoke(style, list)
    }

    private fun rootCause(t: Throwable): Throwable {
        var c = t
        while (c.cause != null && c.cause !== c) c = c.cause!!
        return c
    }
}
