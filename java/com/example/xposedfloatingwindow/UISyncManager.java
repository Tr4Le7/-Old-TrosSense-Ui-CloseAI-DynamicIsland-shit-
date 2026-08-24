package com.example.xposedfloatingwindow;

import java.util.HashSet;
import java.util.Set;

public class UISyncManager {
    private static UISyncManager instance;
    private Set<UIInterface> uiSet = new HashSet<>();
    private boolean isShowingAll = false;
    
    // 注意：这里接口名称要一致
    public interface UIInterface {
        void show();
        void hide();
        boolean isShowing();
    }
    
    private UISyncManager() {}
    
    public static synchronized UISyncManager getInstance() {
        if (instance == null) {
            instance = new UISyncManager();
        }
        return instance;
    }
    
    public void registerUI(UIInterface ui) {
        if (ui != null) {
            uiSet.add(ui);
            // 同步新UI到当前状态
            if (isShowingAll && !ui.isShowing()) {
                ui.show();
            } else if (!isShowingAll && ui.isShowing()) {
                ui.hide();
            }
        }
    }
    
    public void unregisterUI(UIInterface ui) {
        uiSet.remove(ui);
    }
    
    public void toggleAll() {
        if (isShowingAll) {
            hideAll();
        } else {
            showAll();
        }
    }
    
    public void showAll() {
        for (UIInterface ui : uiSet) {
            if (!ui.isShowing()) {
                ui.show();
            }
        }
        isShowingAll = true;
    }
    
    public void hideAll() {
        for (UIInterface ui : uiSet) {
            if (ui.isShowing()) {
                ui.hide();
            }
        }
        isShowingAll = false;
    }
    
    public boolean isShowingAll() {
        return isShowingAll;
    }
    
    public int getUICount() {
        return uiSet.size();
    }
    
    public void clearAll() {
        hideAll();
        uiSet.clear();
    }
}