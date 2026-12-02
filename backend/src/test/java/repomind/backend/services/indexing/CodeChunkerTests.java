package repomind.backend.services.indexing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CodeChunkerTests {
    private final CodeChunker chunker = new CodeChunker(8, new CodeFileFilter());

    @Test
    void preservesOriginalLineNumbersWithMixedNewlinesAndRepeatedText() {
        var chunks = chunker.chunkFile("repo", "src/notes.ts", "same\r\n\r\nsame\rnext");
        assertEquals(List.of(1, 3, 4), chunks.stream().map(chunk -> chunk.getMetadata().get("startLine")).toList());
        assertEquals(List.of(2, 3, 4), chunks.stream().map(chunk -> chunk.getMetadata().get("endLine")).toList());
        assertEquals("// File: src/notes.ts\nsame\n", chunks.get(1).getText());
    }

    @Test
    void keepsUnicodeAndLineNumbersWhenSplittingALongLine() {
        var chunks = chunker.chunkFile("repo", "notes.ts", "1234567🚀z\nx");
        assertEquals(List.of(1, 1), chunks.stream().map(chunk -> chunk.getMetadata().get("startLine")).toList());
        assertEquals(List.of(1, 2), chunks.stream().map(chunk -> chunk.getMetadata().get("endLine")).toList());
        assertEquals("// File: notes.ts\n🚀z\nx", chunks.get(1).getText());
    }

    @Test
    void ignoresBlankFiles() {
        assertTrue(chunker.chunkFile("repo", "notes.ts", " \r\n\t").isEmpty());
    }
}
