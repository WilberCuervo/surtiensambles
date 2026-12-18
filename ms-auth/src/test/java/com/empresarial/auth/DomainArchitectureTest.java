package com.empresarial.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class DomainArchitectureTest {
    private static final List<String> DOMAIN_FORBIDDEN_REFERENCES = List.of(
            "org.springframework.", "org.springframework.security.", "org.springframework.data.",
            "org.springframework.web.", "reactor.core.", "io.jsonwebtoken.",
            "infrastructure.drivenadapters.postgres.entity",
            "infrastructure.entrypoints.reactiveweb.dto");

    @Test
    void domainSourceDoesNotDependOnFrameworkOrInfrastructurePackages() throws IOException {
        assertNoReferences(Path.of("src/main/java/com/empresarial/auth/domain"), DOMAIN_FORBIDDEN_REFERENCES);
    }

    @Test
    void applicationSourceDoesNotDependOnInfrastructureOrSpring() throws IOException {
        assertNoReferences(Path.of("src/main/java/com/empresarial/auth/application"),
                List.of("infrastructure.", "org.springframework.", "io.jsonwebtoken."));
    }

    private void assertNoReferences(Path sourcePath, List<String> forbiddenReferences) throws IOException {
        try (var sourceFiles = Files.walk(sourcePath)) {
            for (Path sourceFile : sourceFiles.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(sourceFile, StandardCharsets.UTF_8);
                for (String forbiddenReference : forbiddenReferences) {
                    assertFalse(source.contains(forbiddenReference),
                            () -> sourceFile + " must not reference " + forbiddenReference);
                }
            }
        }
    }
}
