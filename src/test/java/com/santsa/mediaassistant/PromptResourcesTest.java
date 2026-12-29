package com.santsa.mediaassistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** A wrong prompt path in a @Value would otherwise only be noticed when the application starts. */
class PromptResourcesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Pattern PROMPT_PATH = Pattern.compile("classpath:(prompts/[^\"]+)");

    @Test
    void promptFilesAndTheirReferencesInCodeMatch() throws IOException {
        Set<String> referenced = new TreeSet<>();
        for (Path source : filesIn(Path.of("src/main/java"), ".java")) {
            Matcher matcher = PROMPT_PATH.matcher(Files.readString(source));
            while (matcher.find()) {
                referenced.add(matcher.group(1));
            }
        }

        Set<String> existing = new TreeSet<>();
        for (Path prompt : filesIn(RESOURCES.resolve("prompts"), "")) {
            existing.add(RESOURCES.relativize(prompt).toString().replace('\\', '/'));
        }

        assertThat(existing).isNotEmpty().isEqualTo(referenced);
    }

    private static Set<Path> filesIn(Path root, String suffix) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return new TreeSet<>(paths.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(suffix)).toList());
        }
    }
}
