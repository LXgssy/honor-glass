package com.themekit.honorglasstest;

import android.graphics.BlendMode;
import androidx.core.graphics.s;
import com.hihonor.uikit.transparency.data.repo.highgrade.BaseHighGradeMaterialRepo;
import k5.d;
import k5.g;
import k5.j;
import k5.k;

public class FollowGlassRepo extends BaseHighGradeMaterialRepo {
    public FollowGlassRepo(int i) { super(i); }

    protected void o(d dVar, d dVar2) {
        super.o(dVar, dVar2);
        d[] arr = {dVar, dVar2};
        for (int i = 0; i < 2; i++) {
            d v = arr[i];
            v.r(0.0f); v.s(1.2f); v.t(2.0f); v.p(2);
            v.q(new int[]{16250871, 16777215}, new int[]{26, 0});
            v.o(new BlendMode[]{s.a(), s.a()});
        }
    }

    protected void q(g gVar, g gVar2) {
        super.q(gVar, gVar2);
        g[] arr = {gVar, gVar2};
        for (int i = 0; i < 2; i++) {
            g v = arr[i];
            v.m(0); v.n(0.3f); v.q(false);
            v.o(0.13f); v.p(0.6f); v.k(0.52f); v.l(0.2f);
        }
    }

    protected void r(j jVar, j jVar2) {
        super.r(jVar, jVar2);
        jVar.j(248); jVar.m(6.0f); jVar.k(16777215, 230);
        jVar2.j(248); jVar2.m(6.0f); jVar2.k(16777215, 128);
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
