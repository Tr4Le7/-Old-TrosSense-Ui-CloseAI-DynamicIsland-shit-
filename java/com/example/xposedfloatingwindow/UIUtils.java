package com.example.xposedfloatingwindow;

import android.content.Context;
import android.util.DisplayMetrics;

public class UIUtils {
    private static final float UI_SCALE = 0.8f;

    public static int dpToPx(Context context, int dp) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return (int) (dp * metrics.density * UI_SCALE);
    }
}