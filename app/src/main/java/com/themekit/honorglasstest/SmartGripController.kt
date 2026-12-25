package com.themekit.honorglasstest

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import kotlin.math.roundToInt

/**
 * Talks to Honor's AI 随心握 through framework-magic.jar's HWExtDeviceManager
 * (TYPE_SMART_GRIP = 3300), purely by reflection so the app builds against stock SDK.
 */
class SmartGripController(private val context: Context) {
    companion object {
        private const val TAG = "SmartGripController"
        private const val TYPE_SMART_GRIP = 3300
    }

    var supportState by mutableIntStateOf(-1)      // 0 support, 1 unsupported, 2 setting off, 3 no permission, 4 other
    var registered by mutableStateOf(false)
    var rawValue by mutableFloatStateOf(Float.NaN)
    var gripCode by mutableIntStateOf(0)           // 0 none/unknown, 1 left, 2 right, 3 both
    var eventSubType by mutableIntStateOf(-1)
    var eventLength by mutableIntStateOf(0)
    var valuesPreview by mutableStateOf("")
    var error by mutableStateOf("")
    val events = mutableStateListOf<String>()

    private val handler = Handler(Looper.getMainLooper())
    private var manager: Any? = null
    private var listener: Any? = null
    private var motion: Any? = null
    private var managerClass: Class<*>? = null
    private var listenerClass: Class<*>? = null
    private var deviceClass: Class<*>? = null

    fun start() {
        if (registered) return
        try {
            val mc = Class.forName("com.hihonor.android.hwextdevice.HWExtDeviceManager")
            val lc = Class.forName("com.hihonor.android.hwextdevice.HWExtDeviceEventListener")
            val dc = Class.forName("com.hihonor.android.hwextdevice.devices.IHWExtDevice")
            val ec = Class.forName("com.hihonor.android.hwextdevice.HWExtDeviceEvent")
            val motionClass = Class.forName("com.hihonor.android.hwextdevice.devices.HWExtMotion")
            managerClass = mc
            listenerClass = lc
            deviceClass = dc

            manager = mc.getMethod("getInstance", Context::class.java).invoke(null, context)
            supportState = mc.getMethod("getSmartGripSupportState", Context::class.java)
                .invoke(null, context) as Int

            val proxy = Proxy.newProxyInstance(
                lc.classLoader ?: context.classLoader,
                arrayOf(lc)
            ) { p, method: Method, args: Array<out Any?>? ->
                // HashMap.get(listener) calls hashCode(); returning null for a primitive
                // return type makes the framework throw "Expected to unbox a 'int'...".
                when (method.name) {
                    "hashCode" -> return@newProxyInstance System.identityHashCode(p)
                    "equals" -> return@newProxyInstance p === args?.firstOrNull()
                    "toString" -> return@newProxyInstance "HonorSmartGripListener"
                }
                if (method.name == "onDeviceDataChanged" && args != null && args.isNotEmpty()) {
                    try {
                        val event = args[0]
                        val subType = ec.getMethod("getSubDeviceType").invoke(event) as Int
                        val values = ec.getMethod("getDeviceValues").invoke(event) as FloatArray?
                        // 荣耀 AI 随心握：v[0] 是检测标志位，v[1] 才是握持手（1=左手，2=右手，3=双手）
                        val raw = when {
                            values == null || values.isEmpty() -> Float.NaN
                            values.size > 1 -> values[1]
                            else -> values[0]
                        }
                        val realLen = try {
                            (ec.getMethod("getDeviceValuesLen").invoke(event) as Int)
                                .coerceAtMost(values?.size ?: 0)
                        } catch (_: Throwable) {
                            values?.size ?: 0
                        }
                        val preview = if (values != null && realLen > 0) {
                            (0 until minOf(realLen, 8)).joinToString(" ") { "v[$it]=${"%.2f".format(values[it])}" }
                        } else ""
                        Log.i(TAG, "event subType=$subType len=$realLen $preview")
                        handler.post { handleEvent(subType, realLen, raw, preview) }
                    } catch (t: Throwable) {
                        Log.e(TAG, "parse grip event failed", t)
                    }
                }
                null
            }
            listener = proxy
            motion = motionClass.getConstructor(Int::class.javaPrimitiveType).newInstance(TYPE_SMART_GRIP)
            val ok = mc.getMethod(
                "registerDeviceListener", lc, dc, Handler::class.java
            ).invoke(manager, proxy, motion, handler) as Boolean
            registered = ok
            error = if (ok) "" else "registerDeviceListener 返回 false"
            Log.i(TAG, "support=$supportState registered=$ok")
        } catch (t: Throwable) {
            var c: Throwable = t
            while (c.cause != null && c.cause !== c) c = c.cause!!
            error = "${c.javaClass.simpleName}: ${c.message}"
            registered = false
            Log.e(TAG, "start failed", t)
        }
    }

    private fun handleEvent(subType: Int, len: Int, raw: Float, preview: String) {
        eventSubType = subType
        eventLength = len
        rawValue = raw
        valuesPreview = preview
        if (subType != TYPE_SMART_GRIP) return
        val code = if (raw.isNaN() || raw < 0f || raw > 5f) -1 else raw.roundToInt()
        gripCode = when (code) {
            1 -> 1
            2 -> 2
            3 -> 3
            else -> 0
        }
        val label = gripLabel(gripCode)
        events.add(0, "sub=$subType len=$len $preview → $label")
        while (events.size > 4) events.removeAt(events.size - 1)
    }

    fun stop() {
        if (registered) {
            try {
                val mc = managerClass ?: Class.forName("com.hihonor.android.hwextdevice.HWExtDeviceManager")
                mc.getMethod(
                    "unregisterDeviceListener",
                    listenerClass ?: Class.forName("com.hihonor.android.hwextdevice.HWExtDeviceEventListener"),
                    deviceClass ?: Class.forName("com.hihonor.android.hwextdevice.devices.IHWExtDevice")
                ).invoke(manager, listener, motion)
            } catch (t: Throwable) {
                Log.w(TAG, "unregister failed", t)
            }
        }
        registered = false
        manager = null
        listener = null
        motion = null
    }

    fun supportLabel(): String = when (supportState) {
        0 -> "0 支持"
        1 -> "1 设备不支持"
        2 -> "2 系统设置关闭"
        3 -> "3 无权限（hihonor:read_sensor_data）"
        4 -> "4 其他失败"
        else -> "$supportState 未检测"
    }

    fun gripLabel(code: Int = gripCode): String = when (code) {
        1 -> "左手握持"
        2 -> "右手握持"
        3 -> "双手握持"
        0 -> "未握持 / 未知"
        else -> "未知"
    }
}
