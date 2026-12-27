package dokugen.translation;

import dokugen.model.FieldDoc;
import dokugen.model.TypeDoc;
import dokugen.util.FileUtil;
import dokugen.util.Hashing;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Per-language translation storage rooted at {@code translations/}. Every type gets one
 * YAML file; every field of that type is an entry. Source changes are applied in place:
 * new entries are added empty, changed source text keeps the old translation (which is
 * then reported as outdated), and removed entries are archived.
 */
public final class TranslationStore{
    private final Path root;

    public TranslationStore(Path root){
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root(){
        return root;
    }

    public static boolean isValidLanguage(String language){
        return language != null && language.matches("[A-Za-z0-9][A-Za-z0-9_-]*");
    }

    public static String typeRelativePath(String fqn){
        return fqn.replace('.', '/') + ".yaml";
    }

    public boolean hasLanguage(String language){
        return Files.isDirectory(root.resolve(language));
    }

    public List<String> languages() throws IOException{
        if(!Files.isDirectory(root)) return List.of();
        List<String> result = new ArrayList<>();
        try(Stream<Path> stream = Files.list(root)){
            stream.filter(Files::isDirectory)
                .map(path -> path.getFileName().toString())
                .filter(name -> !name.startsWith(".") && !name.startsWith("_"))
                .sorted()
                .forEach(result::add);
        }
        return result;
    }

    /** Synchronizes every existing language directory. Nothing is created if none exist. */
    public void syncAll(List<TypeDoc> types) throws IOException{
        if(!Files.isDirectory(root)) return;
        for(String language : languages()){
            syncLanguage(language, types);
        }
    }

    /** One-click language creation: directory, UI labels, and all current type files. */
    public void addLanguage(String language, List<TypeDoc> types) throws IOException{
        if(!isValidLanguage(language)){
            throw new IOException("Invalid language code: " + language);
        }
        Path languageDir = root.resolve(language);
        if(Files.exists(languageDir)){
            throw new IOException("Language already exists: " + languageDir);
        }
        Files.createDirectories(languageDir);
        syncLanguage(language, types);
    }

    public TypeTranslation loadType(String language, String fqn) throws IOException{
        Path file = root.resolve(language).resolve(typeRelativePath(fqn));
        if(!Files.isRegularFile(file)) return null;
        return YamlSupport.readType(file);
    }

    public Map<String, String> loadUi(String language) throws IOException{
        Path file = root.resolve(language).resolve("_ui.yaml");
        if(!Files.isRegularFile(file)) return Map.of();
        return YamlSupport.readUi(file);
    }

    private void syncLanguage(String language, List<TypeDoc> types) throws IOException{
        Path languageDir = root.resolve(language);
        if(!Files.isDirectory(languageDir)) return;
        syncUi(languageDir);

        Set<Path> expected = new HashSet<>();
        for(TypeDoc type : types){
            String relative = typeRelativePath(type.fqn());
            Path active = languageDir.resolve(relative).normalize();
            Path archive = languageDir.resolve("_removed").resolve(relative).normalize();
            expected.add(active);

            TypeTranslation translation;
            boolean fromArchive = false;
            if(Files.isRegularFile(active)){
                translation = YamlSupport.readType(active);
            }else if(Files.isRegularFile(archive)){
                translation = YamlSupport.readType(archive);
                fromArchive = true;
            }else{
                translation = new TypeTranslation();
            }

            syncType(translation, type);
            FileUtil.writeIfChanged(active, YamlSupport.writeType(translation));

            if(fromArchive){
                Files.deleteIfExists(archive);
                FileUtil.deleteEmptyDirectories(languageDir.resolve("_removed"));
            }
        }

        List<Path> yamlFiles;
        try(Stream<Path> stream = Files.walk(languageDir)){
            yamlFiles = stream.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().endsWith(".yaml"))
                .toList();
        }
        for(Path file : yamlFiles){
            Path relative = languageDir.relativize(file);
            if(relative.getNameCount() == 1 && relative.getFileName().toString().equals("_ui.yaml")) continue;
            if(relative.getNameCount() > 0 && relative.getName(0).toString().equals("_removed")) continue;
            if(expected.contains(file.toAbsolutePath().normalize())) continue;
            archiveFile(file, languageDir.resolve("_removed").resolve(relative));
        }
        FileUtil.deleteEmptyDirectories(languageDir);
    }

    private void syncUi(Path languageDir) throws IOException{
        Path ui = languageDir.resolve("_ui.yaml");
        Map<String, String> existing = Files.isRegularFile(ui)
            ? YamlSupport.readUi(ui)
            : new LinkedHashMap<>();
        FileUtil.writeIfChanged(ui, YamlSupport.writeUi(existing));
    }

    private static void syncType(TypeTranslation translation, TypeDoc type){
        translation.setType(type.fqn());
        syncEntry(translation.getDoc(), type.sourceDoc(), type.sourceHash());

        TreeMap<String, TranslationEntry> oldActive = new TreeMap<>(translation.getFields());
        TreeMap<String, TranslationEntry> removed = new TreeMap<>(translation.getRemoved());
        TreeMap<String, TranslationEntry> active = new TreeMap<>();

        for(FieldDoc field : type.fields()){
            TranslationEntry entry = oldActive.remove(field.name());
            TranslationEntry archived = removed.remove(field.name());
            if(entry == null) entry = archived;
            if(entry == null) entry = new TranslationEntry();
            syncEntry(entry, field.sourceDoc(), field.sourceHash());
            active.put(field.name(), entry);
        }

        // Anything that used to be an active field but is no longer in the source is archived.
        removed.putAll(oldActive);

        translation.getFields().clear();
        translation.getFields().putAll(active);
        translation.getRemoved().clear();
        translation.getRemoved().putAll(removed);
    }

    private static void syncEntry(TranslationEntry entry, String currentSource, String currentSourceHash){
        String source = normalize(currentSource);
        String translation = normalize(entry.getTranslation());
        String newTranslationHash = Hashing.hashTranslation(translation);
        String oldTranslationHash = entry.getTranslationHash() == null ? "" : entry.getTranslationHash().strip();
        boolean translationChanged = !newTranslationHash.equals(oldTranslationHash);

        String sourceHash;
        if(translation.isEmpty()){
            sourceHash = currentSourceHash;
        }else if(translationChanged){
            // The translator edited the translation, so it is now considered based on the
            // current source (and the next generation will show it as fresh).
            sourceHash = currentSourceHash;
        }else{
            String stored = entry.getSourceHash() == null ? "" : entry.getSourceHash().strip();
            sourceHash = stored.isEmpty() ? currentSourceHash : stored;
        }

        entry.setSource(source);
        entry.setSourceHash(sourceHash);
        entry.setTranslation(translation);
        entry.setTranslationHash(newTranslationHash);
    }

    private static String normalize(String value){
        if(value == null) return "";
        return value.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    private static void archiveFile(Path active, Path archive) throws IOException{
        Files.createDirectories(archive.getParent());
        if(Files.exists(archive)){
            TypeTranslation newer = YamlSupport.readType(active);
            TypeTranslation older = YamlSupport.readType(archive);
            TypeTranslation merged = mergeArchived(newer, older);
            FileUtil.writeIfChanged(archive, YamlSupport.writeType(merged));
            Files.delete(active);
        }else{
            Files.move(active, archive, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * Combines a newer archived type with an older archive. The newer class doc wins,
     * all field/removed entries are kept as future restore candidates.
     */
    private static TypeTranslation mergeArchived(TypeTranslation newer, TypeTranslation older){
        TypeTranslation merged = new TypeTranslation();
        merged.setType(newer.getType().isEmpty() ? older.getType() : newer.getType());
        merged.setDoc(newer.getDoc());
        merged.getFields().putAll(older.getFields());
        merged.getFields().putAll(newer.getFields());
        merged.getRemoved().putAll(older.getRemoved());
        merged.getRemoved().putAll(newer.getRemoved());
        merged.getRemoved().keySet().removeAll(merged.getFields().keySet());
        return merged;
    }
}
