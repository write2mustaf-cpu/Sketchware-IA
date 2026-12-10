package pro.sketchware.activities.game;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GameEnginePanelLayoutTest {

    @Test
    public void visiblePanelStopsAboveBottomBar() {
        assertEquals(-56f, GameEnginePanelLayout.targetTranslationY(true, 56, 170), 0.01f);
    }

    @Test
    public void hiddenPanelMovesFullyBelowViewport() {
        assertEquals(170f, GameEnginePanelLayout.targetTranslationY(false, 56, 170), 0.01f);
    }
}
