package dokugen.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OutputPathsTest{
    @TempDir
    Path temp;

    @Test
    void defaultOutputPath(){
        Path expected = Path.of("output", "TypesPublisher.zh_CN.md").toAbsolutePath().normalize();
        assertEquals(expected, OutputPaths.resolve(null, null, null, "zh_CN"));
    }

    @Test
    void outputDirectoryAndFileName(){
        Path directory = temp.resolve("docs");
        Path expected = directory.resolve("TypeReference.md").toAbsolutePath().normalize();
        assertEquals(expected, OutputPaths.resolve(null, directory, "TypeReference.md", "zh_CN"));
    }

    @Test
    void outputDirectoryOnlyUsesTheDefaultName(){
        Path directory = temp.resolve("docs");
        Path expected = directory.resolve("TypesPublisher.zh_CN.md").toAbsolutePath().normalize();
        assertEquals(expected, OutputPaths.resolve(null, directory, null, "zh_CN"));
    }

    @Test
    void outputNameOnlyUsesTheDefaultDirectory(){
        Path expected = Path.of("output", "Custom.md").toAbsolutePath().normalize();
        assertEquals(expected, OutputPaths.resolve(null, null, "Custom.md", "zh_CN"));
    }

    @Test
    void explicitFileIsUsedAsIs(){
        Path file = temp.resolve("nested").resolve("AllTypes.md");
        assertEquals(file.toAbsolutePath().normalize(), OutputPaths.resolve(file, null, null, "en"));
    }

    @Test
    void fullTargetCannotBeMixedWithDirectoryOrName(){
        Path file = temp.resolve("types.md");
        assertThrows(IllegalArgumentException.class,
            () -> OutputPaths.resolve(file, temp.resolve("docs"), null, "en"));
        assertThrows(IllegalArgumentException.class,
            () -> OutputPaths.resolve(file, null, "types.md", "en"));
    }

    @Test
    void rejectsNonPortableFileNames(){
        for(String name : new String[]{
            "", " ", ".", "..", "a/b.md", "a\\b.md", "bad:name.md", "trailing.", "CON.md"
        }){
            assertThrows(IllegalArgumentException.class, () -> OutputPaths.validateFileName(name), name);
        }
    }

    @Test
    void acceptsNormalFileNames(){
        OutputPaths.validateFileName("TypesPublisher.zh_CN.md");
        OutputPaths.validateFileName("Type Reference - zh CN (v2).md");
    }
}
