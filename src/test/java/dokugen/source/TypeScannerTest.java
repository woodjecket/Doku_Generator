package dokugen.source;

import dokugen.model.FieldDoc;
import dokugen.model.TypeDoc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TypeScannerTest{
    @TempDir
    Path temp;

    @Test
    void scansSubclassesAndAppliesTheLegacyFieldRules() throws Exception{
        write("mindustry/ctype/Content.java", """
            package mindustry.ctype;
            public abstract class Content {}
            """);
        write("mindustry/foo/Thing.java", """
            package mindustry.foo;
            import mindustry.ctype.*;
            import arc.graphics.Texture;
            import java.util.Map;

            /** A thing with <b>bold</b> text. */
            public class Thing extends Content{
                /** Health value. */
                public int health = 10;
                private int secret;
                public static int shared;
                public final int fixed = 1;
                public Map<String, Integer> map;
                public int id;
                public Texture texture;
                public Runnable lambda = () -> {};
                public float speed = 1.5f;
                public Seq<String> names;
            }
            """);
        write("mindustry/foo/Derived.java", """
            package mindustry.foo;
            /** Derived. */
            public class Derived extends Thing {}
            """);
        write("mindustry/bar/OtherBase.java", """
            package mindustry.bar;
            import mindustry.ctype.Content;
            public class OtherBase extends Content {}
            """);
        write("mindustry/foo/Imported.java", """
            package mindustry.foo;
            import mindustry.bar.OtherBase;
            /** Imported. */
            public class Imported extends OtherBase {}
            """);
        write("mindustry/foo/Other.java", """
            package mindustry.foo;
            public class Other {}
            """);

        TypeScanner.ScanResult result = TypeScanner.scan(temp);
        List<String> fqns = result.types().stream().map(TypeDoc::fqn).toList();
        assertEquals(List.of(
            "mindustry.ctype.Content",
            "mindustry.foo.Derived",
            "mindustry.foo.Imported",
            "mindustry.bar.OtherBase",
            "mindustry.foo.Thing"
        ), fqns);

        TypeDoc thing = result.types().stream()
            .filter(t -> t.fqn().equals("mindustry.foo.Thing"))
            .findFirst().orElseThrow();
        assertEquals("mindustry.ctype.Content", thing.superFqn());
        assertEquals("A thing with **bold** text.", thing.sourceDoc());
        assertTrue(thing.sourceHash().startsWith("sha256:"));

        assertEquals(List.of("health", "speed", "names"),
            thing.fields().stream().map(FieldDoc::name).toList());
        FieldDoc health = thing.fields().get(0);
        assertEquals("Health value.", health.sourceDoc());
        assertEquals("10", health.sourceDefault());
        assertEquals("1.5f", thing.fields().get(1).sourceDefault());

        TypeDoc imported = result.types().stream()
            .filter(t -> t.fqn().equals("mindustry.foo.Imported"))
            .findFirst().orElseThrow();
        assertEquals("mindustry.bar.OtherBase", imported.superFqn());

        assertFalse(fqns.contains("mindustry.foo.Other"));
    }

    private void write(String relative, String content) throws Exception{
        Path file = temp.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}
