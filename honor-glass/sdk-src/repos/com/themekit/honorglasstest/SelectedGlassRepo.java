package com.themekit.honorglasstest;

import android.graphics.BlendMode;
import com.hihonor.uikit.transparency.data.repo.highgrade.BaseHighGradeMaterialRepo;
import k5.d;

/* JADX INFO: loaded from: /home/user/Doubao/chats/38458622714979074/HonorGlassBarTest/honor-glass/src/main/assets/honor_selected_repo.dex */
public class SelectedGlassRepo extends BaseHighGradeMaterialRepo {
    public SelectedGlassRepo(int i) {
        super(i);
    }

    protected void o(d dVar, d dVar2) {
        super.o(dVar, dVar2);
        BlendMode blendMode = BlendMode.SRC_OVER;
        dVar.q(new int[]{0}, new int[]{15});
        dVar.s(1.0f);
        dVar.r(1.0f);
        dVar.o(new BlendMode[]{blendMode});
        dVar2.q(new int[]{-1}, new int[]{31});
        dVar2.s(1.0f);
        dVar2.r(1.0f);
        dVar2.o(new BlendMode[]{blendMode});
    }
}
