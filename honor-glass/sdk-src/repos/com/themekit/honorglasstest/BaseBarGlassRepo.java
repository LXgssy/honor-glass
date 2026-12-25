package com.themekit.honorglasstest;

import android.graphics.BlendMode;
import androidx.core.graphics.f0;
import androidx.core.graphics.q;
import androidx.core.graphics.s;
import com.hihonor.uikit.transparency.data.repo.highgrade.BaseHighGradeMaterialRepo;
import k5.d;
import k5.g;
import k5.j;
import k5.k;

public class BaseBarGlassRepo extends BaseHighGradeMaterialRepo {
    public BaseBarGlassRepo(int i) { super(i); }

    protected void o(d dVar, d dVar2) {
        super.o(dVar, dVar2);
        dVar2.r(2.0f); dVar2.s(1.1f); dVar2.t(2.0f); dVar2.p(2);
        dVar2.q(new int[]{0, 5066061}, new int[]{153, 102});
        dVar2.o(new BlendMode[]{s.a(), q.a()});
        dVar.r(2.0f); dVar.s(1.5f); dVar.t(2.0f); dVar.p(2);
        dVar.q(new int[]{16777215, 16579836}, new int[]{153, 102});
        dVar.o(new BlendMode[]{s.a(), f0.a()});
    }

    protected void q(g gVar, g gVar2) {
        super.q(gVar, gVar2);
        gVar2.m(Integer.MIN_VALUE); gVar2.q(false);
        gVar2.o(0.3f); gVar2.p(0.54f); gVar2.k(0.52f); gVar2.l(0.1f);
        gVar.m(1073741824); gVar.q(false);
        gVar.o(0.3f); gVar.p(0.54f); gVar.k(0.52f); gVar.l(0.1f);
    }

    protected void r(j jVar, j jVar2) {
        super.r(jVar, jVar2);
        jVar.j(235); jVar.m(5.0f); jVar.k(16777215, 230);
        jVar2.j(235); jVar2.m(5.0f); jVar2.k(16777215, 102);
    }

    protected void s(k kVar, k kVar2) {
        super.s(kVar, kVar2);
        k[] arr = {kVar, kVar2};
        for (int i = 0; i < 2; i++) {
            k v = arr[i];
            v.i(0.0f); v.j(4.0f); v.k(30.0f); v.h(0, 20); v.l(2);
        }
    }
}
