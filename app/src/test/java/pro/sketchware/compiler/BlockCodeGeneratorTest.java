package pro.sketchware.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.besome.sketch.beans.BlockBean;

import org.junit.Test;

import java.util.ArrayList;

public class BlockCodeGeneratorTest {

    private static BlockCodeGenerator generator(ArrayList<BlockBean> blocks) {
        return new BlockCodeGenerator("MainActivity", null, blocks, false);
    }

    private static BlockBean block(String id, String spec, String code) {
        return new BlockBean(id, spec, " ", "", code);
    }

    @Test
    public void emptyOrNullInputProducesEmptyCode() {
        assertTrue(generator(null).a().isEmpty());
        assertTrue(generator(new ArrayList<>()).a().isEmpty());
    }

    @Test
    public void simpleBlockIsGenerated() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        blocks.add(block("1", "myVar", "getVar"));

        assertEquals("myVar", generator(blocks).a());
    }

    @Test
    public void linkedBlocksAreGeneratedInOrder() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        BlockBean first = block("1", "first", "getVar");
        BlockBean second = block("2", "second", "getVar");
        first.nextBlock = 2;
        blocks.add(first);
        blocks.add(second);

        assertEquals("first\r\nsecond", generator(blocks).a());
    }

    @Test
    public void missingNextBlockDoesNotThrow() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        BlockBean first = block("1", "first", "getVar");
        first.nextBlock = 99;
        blocks.add(first);

        assertEquals("first", generator(blocks).a());
    }

    @Test
    public void cyclesAreBrokenInsteadOfOverflowing() {
        ArrayList<BlockBean> blocks = new ArrayList<>();
        BlockBean first = block("1", "first", "getVar");
        BlockBean second = block("2", "second", "getVar");
        first.nextBlock = 2;
        second.nextBlock = 1;
        blocks.add(first);
        blocks.add(second);

        String code = generator(blocks).a();
        assertTrue(code.contains("first"));
        assertTrue(code.contains("second"));
    }

    @Test
    public void extraParametersDoNotThrow() {
        BlockBean bean = new BlockBean("1", "%s", "s", "", "setVarString");
        bean.parameters.add("name");
        bean.parameters.add("value");

        ArrayList<String> params = generator(null).getBlockParams(bean);
        assertEquals(2, params.size());
    }

    @Test
    public void nullParameterBecomesEmptyStringLiteral() {
        BlockBean bean = new BlockBean("1", "%s", "s", "", "setVarString");
        bean.parameters.add(null);

        ArrayList<String> params = generator(null).getBlockParams(bean);
        assertEquals("\"\"", params.get(0));
    }

    @Test
    public void stringParametersAreEscaped() {
        BlockBean bean = new BlockBean("1", "%s", "s", "", "setVarString");
        bean.parameters.add("quote\" backslash\\ newline\n carriage\r tab\t");

        String value = generator(null).getBlockParams(bean).get(0);
        assertTrue(value.contains("\\\""));
        assertTrue(value.contains("\\\\"));
        assertTrue(value.contains("\\n"));
        assertTrue(value.contains("\\r"));
        assertTrue(value.contains("\\t"));
        assertFalse(value.contains("\n"));
        assertFalse(value.contains("\r"));
    }
}
