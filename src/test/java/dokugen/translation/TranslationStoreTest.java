package dokugen.translation;

import dokugen.model.FieldDoc;
import dokugen.model.TypeDoc;
import dokugen.util.Hashing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TranslationStoreTest{
    @TempDir
    Path temp;

    @Test
    void syncsEditsSourceChangesAndRemovedFields() throws Exception{
        TranslationStore store = new TranslationStore(temp.resolve("translations"));
        TypeDoc original = type(List.of(
            field("health", "Health value."),
            field("speed", "Movement speed.")
        ));
        store.addLanguage("zh_CN", List.of(original));

        TypeTranslation added = store.loadType("zh_CN", original.fqn());
        assertNotNull(added);
        assertEquals("Base item class.", added.getDoc().getSource());
        assertEquals(2, added.getFields().size());
        assertEquals("Health value.", added.getFields().get("health").getSource());
        assertTrue(Files.isRegularFile(store.root().resolve("zh_CN/_ui.yaml")));

        // A translator edits the YAML directly, without updating any hashes.
        added.getFields().get("health").setTranslation("生命值");
        write(store, "zh_CN", added);
        store.syncAll(List.of(original));
        TypeTranslation translated = store.loadType("zh_CN", original.fqn());
        TranslationEntry health = translated.getFields().get("health");
        assertEquals("生命值", health.getTranslation());
        assertEquals(Hashing.hashJavadoc("Health value."), health.getSourceHash());
        assertEquals(Hashing.hashTranslation("生命值"), health.getTranslationHash());

        // Source changes, translator has not touched the translation yet.
        TypeDoc changed = type(List.of(
            field("health", "New health value."),
            field("speed", "Movement speed."),
            field("armor", "Armor value.")
        ));
        store.syncAll(List.of(changed));
        TypeTranslation stale = store.loadType("zh_CN", changed.fqn());
        health = stale.getFields().get("health");
        assertEquals("New health value.", health.getSource());
        assertEquals("生命值", health.getTranslation());
        assertEquals(Hashing.hashJavadoc("Health value."), health.getSourceHash());
        assertEquals("", stale.getFields().get("armor").getTranslation());
        assertEquals(Hashing.hashJavadoc("Armor value."), stale.getFields().get("armor").getSourceHash());

        // The translator updates the translation; the next sync marks it fresh.
        health.setTranslation("新生命值");
        write(store, "zh_CN", stale);
        store.syncAll(List.of(changed));
        TypeTranslation updated = store.loadType("zh_CN", changed.fqn());
        health = updated.getFields().get("health");
        assertEquals("新生命值", health.getTranslation());
        assertEquals(Hashing.hashJavadoc("New health value."), health.getSourceHash());

        // Removing a field archives its translation.
        TypeDoc withoutHealth = type(List.of(
            field("speed", "Movement speed."),
            field("armor", "Armor value.")
        ));
        store.syncAll(List.of(withoutHealth));
        TypeTranslation archived = store.loadType("zh_CN", withoutHealth.fqn());
        assertFalse(archived.getFields().containsKey("health"));
        assertTrue(archived.getRemoved().containsKey("health"));
        assertEquals("新生命值", archived.getRemoved().get("health").getTranslation());

        // Re-adding the field restores the archived translation.
        store.syncAll(List.of(changed));
        TypeTranslation restored = store.loadType("zh_CN", changed.fqn());
        assertTrue(restored.getFields().containsKey("health"));
        assertFalse(restored.getRemoved().containsKey("health"));
        assertEquals("新生命值", restored.getFields().get("health").getTranslation());
    }

    @Test
    void archivesRemovedTypesAndRestoresThem() throws Exception{
        TranslationStore store = new TranslationStore(temp.resolve("translations"));
        TypeDoc original = type(List.of(field("health", "Health value.")));
        store.addLanguage("zh_CN", List.of(original));

        TypeTranslation loaded = store.loadType("zh_CN", original.fqn());
        loaded.getFields().get("health").setTranslation("生命值");
        write(store, "zh_CN", loaded);

        Path active = store.root().resolve("zh_CN").resolve(TranslationStore.typeRelativePath(original.fqn()));
        Path archived = store.root().resolve("zh_CN/_removed").resolve(TranslationStore.typeRelativePath(original.fqn()));

        store.syncAll(List.of());
        assertFalse(Files.exists(active));
        assertTrue(Files.exists(archived));

        store.syncAll(List.of(original));
        assertTrue(Files.exists(active));
        assertFalse(Files.exists(archived));
        assertEquals("生命值", store.loadType("zh_CN", original.fqn()).getFields().get("health").getTranslation());
    }

    private void write(TranslationStore store, String language, TypeTranslation translation) throws Exception{
        Path file = store.root().resolve(language).resolve(TranslationStore.typeRelativePath(translation.getType()));
        Files.writeString(file, YamlSupport.writeType(translation), StandardCharsets.UTF_8);
    }

    private static FieldDoc field(String name, String doc){
        return new FieldDoc(name, "float", doc, Hashing.hashJavadoc(doc), "0f");
    }

    private static TypeDoc type(List<FieldDoc> fields){
        String doc = "Base item class.";
        return new TypeDoc(
            "mindustry.type.Item",
            "Item",
            "mindustry.type",
            "java.lang.Object",
            doc,
            Hashing.hashJavadoc(doc),
            fields
        );
    }
}
