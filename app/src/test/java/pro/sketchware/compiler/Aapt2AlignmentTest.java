package pro.sketchware.compiler;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.List;

/** Guards the bundled AAPT2 executables against 4 KB-only ELF layouts. */
public class Aapt2AlignmentTest {

    private static final long PAGE_16_KB = 0x4000L;
    private static final int PT_LOAD = 1;

    @Test
    public void sixtyFourBitAapt2LoadSegmentsAre16KbAligned() throws Exception {
        for (String abi : List.of("arm64-v8a", "x86_64")) {
            File binary = new File("src/main/jniLibs/" + abi + "/libaapt2.so");
            assertTrue(abi + " libaapt2.so is missing", binary.isFile());

            ByteBuffer elf = ByteBuffer.wrap(Files.readAllBytes(binary.toPath()))
                    .order(ByteOrder.LITTLE_ENDIAN);
            assertEquals(abi + " is not a 64-bit ELF", 2, elf.get(4));

            long programHeadersOffset = elf.getLong(32);
            int programHeaderSize = elf.getShort(54) & 0xffff;
            int programHeaderCount = elf.getShort(56) & 0xffff;

            boolean sawLoadSegment = false;
            for (int i = 0; i < programHeaderCount; i++) {
                int header = (int) programHeadersOffset + i * programHeaderSize;
                if (elf.getInt(header) != PT_LOAD) {
                    continue;
                }
                sawLoadSegment = true;

                long fileOffset = elf.getLong(header + 8);
                long virtualAddress = elf.getLong(header + 16);
                long alignment = elf.getLong(header + 48);

                assertTrue(abi + " PT_LOAD is aligned to " + alignment + " bytes",
                        alignment >= PAGE_16_KB);
                assertEquals(abi + " PT_LOAD offset and address are not congruent",
                        virtualAddress % alignment, fileOffset % alignment);
            }
            assertTrue(abi + " has no PT_LOAD segment", sawLoadSegment);
        }
    }
}
