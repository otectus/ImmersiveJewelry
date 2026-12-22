package com.otectus.immersivejewelry;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Since 1.3.2 the stations are Jewelry's own: no compiled class refers to Diegesis, no source imports it, the build does not ask
 * for it, and no scene sits where only Diegesis would look.
 */
class NoDiegesisTest {

    @Test
    void nothingReachesTheLibrary() throws IOException {
        Path classes = Path.of("build/classes/java/main");
        assertTrue(Files.isDirectory(classes), "the main classes are compiled before the tests");
        try (var files = Files.walk(classes)) {
            for (Path path : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                String bytes = new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1);
                assertFalse(bytes.contains("com/pockyl/diegesis"), path + " refers to Diegesis");
            }
        }
        for (String root : List.of("src/main/java", "src/gameTest/java", "src/smokeTest/java", "src/testShared/java")) {
            Path dir = Path.of(root);
            if (!Files.isDirectory(dir)) continue;
            try (var files = Files.walk(dir)) {
                for (Path path : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    assertFalse(Files.readString(path, StandardCharsets.UTF_8).contains("com.pockyl.diegesis"), path + " imports Diegesis");
                }
            }
        }
        for (String file : List.of("build.gradle", "gradle.properties")) {
            assertFalse(Files.readString(Path.of(file), StandardCharsets.UTF_8).toLowerCase(java.util.Locale.ROOT).contains("diegesis"), file);
        }
        assertFalse(Files.exists(Path.of("src/main/resources/assets/immersive_jewelry/diegesis")), "scenes are under workstations/");
    }
}
