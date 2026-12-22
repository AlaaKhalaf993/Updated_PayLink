package com.paylink.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Guards the dependency rule in architecture.md section 4: a module may use its
 * own package, the shared package, and the edges recorded in sections 4 and 4.4.
 * Any new cross-module import fails this test.
 */
class ModuleBoundaryTest {

    private static final Path SOURCES = Paths.get("src/main/java/com/paylink");

    private static final Pattern PACKAGE =
            Pattern.compile("^package\\s+com\\.paylink\\.(\\w+)", Pattern.MULTILINE);
    private static final Pattern IMPORT =
            Pattern.compile("^import\\s+com\\.paylink\\.(\\w+)", Pattern.MULTILINE);

    /** The edges architecture.md records today. Add one only with a matching entry in section 4.4. */
    private static final Set<String> ALLOWED = Set.of(
            "payments->accounts",
            "payments->catalog",
            "payments->fees",
            "payments->fraud",
            "payments->billers",
            "payments->reconciliation",
            "accounts->payments",
            "fees->accounts",
            "fees->payments",
            "fraud->payments");

    @Test
    void noModuleImportsAnotherModuleOutsideTheRecordedEdges() throws IOException {
        assertThat(Files.isDirectory(SOURCES))
                .as("source root not found, the test must run from the project root")
                .isTrue();

        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                String from = moduleOf(source, file);
                if (from == null) {
                    continue;
                }
                Matcher imports = IMPORT.matcher(source);
                while (imports.find()) {
                    String to = imports.group(1);
                    if (!to.equals(from) && !to.equals("shared")) {
                        found.add(from + "->" + to);
                    }
                }
            }
        }

        assertThat(found)
                .as("cross-module imports found. If one is intended, record it in architecture.md "
                        + "section 4.4 and add it to ALLOWED in this test.")
                .allMatch(ALLOWED::contains);
    }

    /** The module a file belongs to, or null for the root package, which belongs to no module. */
    private static String moduleOf(String source, Path file) {
        Matcher matcher = PACKAGE.matcher(source);
        if (!matcher.find()) {
            assertThat(source).as("no package com.paylink.* in " + file)
                    .contains("package com.paylink;");
            return null;
        }
        return matcher.group(1);
    }
}
