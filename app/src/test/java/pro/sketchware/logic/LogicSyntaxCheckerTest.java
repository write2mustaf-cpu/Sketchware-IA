package pro.sketchware.logic;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.besome.sketch.beans.BlockBean;

import org.junit.Test;

import java.util.ArrayList;

public class LogicSyntaxCheckerTest {

    @Test
    public void emptyBlocksAreValid() {
        LogicSyntaxChecker.SyntaxResult result =
                LogicSyntaxChecker.check("MainActivity", null, new ArrayList<>(), false);

        assertTrue(result.isValid);
    }

    @Test
    public void validGeneratedCodePassesParsing() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        BlockBean bean = new BlockBean("1", "%d", "d", "", "increaseInt");
        bean.parameters.add("counter");
        blocks.add(bean);

        LogicSyntaxChecker.SyntaxResult result =
                LogicSyntaxChecker.check("MainActivity", null, blocks, false);

        assertTrue(result.isValid);
        assertTrue(result.generatedCode.contains("counter++;"));
    }

    @Test
    public void invalidGeneratedCodeReportsLocation() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        BlockBean bean = new BlockBean("1", "%s", "s", "", "setVarString");
        bean.parameters.add("name");
        bean.parameters.add("value");
        blocks.add(bean);

        LogicSyntaxChecker.SyntaxResult result =
                LogicSyntaxChecker.check("MainActivity", null, blocks, false);

        assertFalse(result.isValid);
        assertTrue(result.errorMessage.contains("line "));
    }
}
