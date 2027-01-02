package dokugen.translation;

import dokugen.util.Hashing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlSupportTest{
    @TempDir
    Path temp;

    @Test
    void roundTripsMultilineDocumentsAndQuotes() throws Exception{
        String classDoc = "First line with \"quotes\" and : a colon.\n\n- item one\n- item two\n  continuation: `code`";
        String classTranslation = "第一行\n\n- 列表项\n第二段";

        TypeTranslation original = new TypeTranslation();
        original.setType("mindustry.type.Item");
        original.setDoc(new TranslationEntry(
            classDoc,
            Hashing.hashJavadoc(classDoc),
            classTranslation,
            Hashing.hashTranslation(classTranslation)
        ));
        original.getFields().put("health", new TranslationEntry(
            "Health value.",
            Hashing.hashJavadoc("Health value."),
            "生命值",
            Hashing.hashTranslation("生命值")
        ));
        original.getFields().put("empty", new TranslationEntry("", Hashing.hashJavadoc(""), "", ""));

        Path file = temp.resolve("Item.yaml");
        Files.writeString(file, YamlSupport.writeType(original));
        TypeTranslation loaded = YamlSupport.readType(file);

        assertEquals(original.getType(), loaded.getType());
        assertEquals(original.getDoc().getSource(), loaded.getDoc().getSource());
        assertEquals(original.getDoc().getTranslation(), loaded.getDoc().getTranslation());
        assertEquals(original.getDoc().getSourceHash(), loaded.getDoc().getSourceHash());
        assertEquals(original.getDoc().getTranslationHash(), loaded.getDoc().getTranslationHash());
        assertEquals("Health value.", loaded.getFields().get("health").getSource());
        assertEquals("生命值", loaded.getFields().get("health").getTranslation());
        assertEquals("", loaded.getFields().get("empty").getSource());
        assertEquals(java.util.List.of("empty", "health"), new java.util.ArrayList<>(loaded.getFields().keySet()));
    }

    @Test
    void uiFileContainsEveryLabelAndPreservesTranslations() throws Exception{
        String content = YamlSupport.writeUi(Map.of("title", "类型"));
        assertTrue(content.contains("untranslated:"));
        assertTrue(content.contains("contributeTranslations:"));
        assertTrue(content.contains("source: \"Types\""));

        Path file = temp.resolve("_ui.yaml");
        Files.writeString(file, content);
        Map<String, String> loaded = YamlSupport.readUi(file);
        assertEquals("类型", loaded.get("title"));
        assertEquals("", loaded.get("contents"));
    }
}
