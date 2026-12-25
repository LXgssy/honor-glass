package androidx.core.graphics;

import android.graphics.BlendMode;

/**
 * Runtime compatibility helper required by Honor's extracted transparency SDK dex
 * (decompiled BlendMode accessor). Kept in the parent class loader so the dex payload
 * loaded via DexClassLoader can resolve it on every Honor device.
 */
public final class q {
    public static BlendMode a() {
        return BlendMode.LUMINOSITY;
    }
}
