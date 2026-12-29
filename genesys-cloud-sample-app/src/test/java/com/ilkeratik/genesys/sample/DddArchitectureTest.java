package com.ilkeratik.genesys.sample;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Enforces DDD / Hexagonal dependency boundaries across domain and application packages
 * without requiring an external architecture-testing framework.
 */
class DddArchitectureTest {

    private static final List<String> FORBIDDEN_DOMAIN_IMPORTS = List.of(
            "org.springframework.",
            "com.ilkeratik.genesys.model.",
            "com.ilkeratik.genesys.service.",
            "com.ilkeratik.genesys.sample.infrastructure.",
            "feign.",
            "com.github.benmanes.caffeine.",
            "jakarta.servlet."
    );

    private static final List<String> FORBIDDEN_APPLICATION_IMPORTS = List.of(
            "org.springframework.web.",
            "org.springframework.cache.",
            "com.ilkeratik.genesys.model.",
            "com.ilkeratik.genesys.service.",
            "com.ilkeratik.genesys.sample.infrastructure.",
            "feign.",
            "com.github.benmanes.caffeine.",
            "jakarta.servlet."
    );

    @Test
    void domainLayerRemainsPureJava() throws IOException {
        Path domainRoot = Path.of("src/main/java/com/ilkeratik/genesys/sample/domain");
        List<String> violations = findImportViolations(domainRoot, FORBIDDEN_DOMAIN_IMPORTS);
        assertThat(violations)
                .as("domain/ must stay pure Java with zero framework, starter DTO, or infrastructure imports")
                .isEmpty();
    }

    @Test
    void applicationLayerDependsOnlyOnDomainPorts() throws IOException {
        Path appRoot = Path.of("src/main/java/com/ilkeratik/genesys/sample/application");
        List<String> violations = findImportViolations(appRoot, FORBIDDEN_APPLICATION_IMPORTS);
        assertThat(violations)
                .as("application/ must not depend on web, cache, starter DTO/service, or infrastructure adapters")
                .isEmpty();
    }

    private List<String> findImportViolations(Path root, List<String> forbiddenPrefixes) throws IOException {
        assertThat(root).exists();
        List<String> violations = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(root)) {
            List<Path> javaFiles = paths.filter(p -> p.toString().endsWith(".java")).toList();
            assertThat(javaFiles).isNotEmpty();
            for (Path file : javaFiles) {
                for (String line : Files.readAllLines(file)) {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("import ")) {
                        continue;
                    }
                    String imported = trimmed.substring("import ".length()).replace(";", "").trim();
                    for (String prefix : forbiddenPrefixes) {
                        if (imported.startsWith(prefix)) {
                            violations.add(file + " -> " + imported);
                        }
                    }
                }
            }
        }
        return violations;
    }
}
