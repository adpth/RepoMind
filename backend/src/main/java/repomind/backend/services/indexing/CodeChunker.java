package repomind.backend.services.indexing;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import repomind.backend.services.ai.RagSettings;

@Component
public class CodeChunker {
    private final int chunkSize;
    private final CodeFileFilter fileFilter;

    public CodeChunker(
            @Value("${app.indexing.chunk-size:800}") int chunkSize,
            CodeFileFilter fileFilter) {
        this.chunkSize = Math.max(2, chunkSize);
        this.fileFilter = fileFilter;
    }

    public List<Document> chunkFile(String repoId, String filePath, String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }

        String source = content.replace("\r\n", "\n").replace('\r', '\n');
        String language = fileFilter.detectLanguage(filePath);
        List<Document> chunks = new ArrayList<>();
        int line = 1;

        for (int start = 0; start < source.length();) {
            int end = start + Math.min(chunkSize, source.length() - start);
            if (end < source.length()) {
                int newline = end - 1;
                while (newline >= start && source.charAt(newline) != '\n') {
                    newline--;
                }
                if (newline >= start) {
                    end = newline + 1;
                } else if (Character.isHighSurrogate(source.charAt(end - 1))
                        && Character.isLowSurrogate(source.charAt(end))) {
                    end--;
                }
            }

            String text = source.substring(start, end);
            int startLine = line;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '\n') {
                    line++;
                }
            }
            if (!text.isBlank()) {
                int endLine = source.charAt(end - 1) == '\n' ? line - 1 : line;
                chunks.add(new Document("// File: " + filePath + "\n" + text, Map.of(
                        RagSettings.METADATA_REPO_ID, repoId,
                        "filePath", filePath,
                        "language", language,
                        "chunkIndex", chunks.size(),
                        "startLine", startLine,
                        "endLine", endLine)));
            }
            start = end;
        }

        return chunks;
    }
}
