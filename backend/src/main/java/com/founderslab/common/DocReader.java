package com.founderslab.common;

import com.founderslab.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
public class DocReader {

    private final Path root;

    public DocReader(Path root) {
        this.root = root;
    }

    @Autowired
    public DocReader(@Value("${founderslab.docs.dir:../docs}") String docsDir) {
        this(Path.of(docsDir));
    }

    public String include(String repoRelativePath) {
        String relative = repoRelativePath.startsWith("docs/")
                ? repoRelativePath.substring("docs/".length())
                : repoRelativePath;
        try {
            String text = Files.readString(root.resolve(relative)).strip();
            if (text.isEmpty()) {
                throw unread(repoRelativePath);
            }
            return """
                    Trusted writing rules from %s. This file is not a founder answer.
                    <trusted-rules file="%s">
                    %s
                    </trusted-rules>
                    """.formatted(repoRelativePath, repoRelativePath, text);
        } catch (IOException exception) {
            throw unread(repoRelativePath);
        }
    }

    private static ApiException unread(String repoRelativePath) {
        return ApiException.unprocessable(repoRelativePath + " could not be read.", List.of());
    }
}
