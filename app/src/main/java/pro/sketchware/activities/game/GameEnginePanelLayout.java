package pro.sketchware.activities.game;

/** Geometry for the floating game inspector panel. */
public final class GameEnginePanelLayout {
    private GameEnginePanelLayout() {
    }

    public static float targetTranslationY(boolean visible, int bottomBarHeight, int panelHeight) {
        return visible ? -bottomBarHeight : panelHeight;
    }
}
