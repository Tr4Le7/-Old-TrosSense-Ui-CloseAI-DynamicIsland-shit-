package com.example.xposedfloatingwindow;

import android.content.Context;
import android.view.ViewGroup;
import android.view.View;

public interface FunctionModule {
    String getFunctionName();
    View createExpandPanel(Context context, ViewGroup parent);
    void onStateChanged(boolean enabled);
}