package dokugen.translation;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Deterministic YAML reading/writing for the translation files. The writer is intentionally
 * small and fixed-format: text bodies use literal block scalars when non-empty, and the
 * field/removed maps are sorted by key.
 */
public final class YamlSupport{
    private YamlSupport(){}

    private static final int SCHEMA_VERSION = 1;
    private static final String TRANSLATOR_NOTE =
        "# Only edit translation values. source, sourceHash and translationHash are managed by Doku_Generator.\n";

    // ---------------------------------------------------------------------
    // Reading
    // ---------------------------------------------------------------------

    public static TypeTranslation readType(Path file) throws IOException{
        Map<String, Object> root = readRoot(file);
        Object schema = root.get("schema");
        if(schema != null && !String.valueOf(schema).equals(Integer.toString(SCHEMA_VERSION))){
            throw new IOException("Unsupported translation schema in " + file + ": " + schema);
        }

        TypeTranslation translation = new TypeTranslation();
        translation.setType(str(root.get("type")));
        translation.setDoc(readEntry(root.get("doc")));
        readEntries(root.get("fields"), translation.getFields());
        readEntries(root.get("removed"), translation.getRemoved());
        return translation;
    }

    /** Returns key -> translation text for a _ui.yaml file. */
    public static Map<String, String> readUi(Path file) throws IOException{
        Map<String, Object> root = readRoot(file);
        Map<String, String> result = new LinkedHashMap<>();
        Object strings = root.get("strings");
        if(strings instanceof Map<?, ?> map){
            for(Map.Entry<?, ?> entry : map.entrySet()){
                if(entry.getValue() instanceof Map<?, ?> value){
                    result.put(String.valueOf(entry.getKey()), strip(str(value.get("translation"))));
                }
            }
        }
        return result;
    }

    private static void readEntries(Object value, Map<String, TranslationEntry> target){
        if(!(value instanceof Map<?, ?> map)) return;
        for(Map.Entry<?, ?> entry : map.entrySet()){
            target.put(String.valueOf(entry.getKey()), readEntry(entry.getValue()));
        }
    }

    private static TranslationEntry readEntry(Object value){
        TranslationEntry entry = new TranslationEntry();
        if(!(value instanceof Map<?, ?> map)) return entry;
        entry.setSource(strip(str(map.get("source"))));
        entry.setSourceHash(str(map.get("sourceHash")).trim());
        entry.setTranslation(strip(str(map.get("translation"))));
        entry.setTranslationHash(str(map.get("translationHash")).trim());
        return entry;
    }

    private static Map<String, Object> readRoot(Path file) throws IOException{
        Object root;
        try(Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)){
            root = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
        }catch(RuntimeException e){
            throw new IOException("Invalid YAML in " + file + ": " + e.getMessage(), e);
        }
        if(root == null) return Map.of();
        if(!(root instanceof Map<?, ?> map)){
            throw new IOException("Expected a YAML mapping in " + file);
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>)map;
        return result;
    }

    private static String str(Object value){
        return value == null ? "" : String.valueOf(value);
    }

    private static String strip(String value){
        return value == null ? "" : value.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    // ---------------------------------------------------------------------
    // Writing
    // ---------------------------------------------------------------------

    public static String writeType(TypeTranslation translation){
        StringBuilder out = new StringBuilder(TRANSLATOR_NOTE);
        out.append("schema: ").append(SCHEMA_VERSION).append('\n');
        out.append("type: ").append(scalar(translation.getType())).append('\n');
        appendEntry(out, "doc", translation.getDoc(), 0);
        appendEntryMap(out, "fields", translation.getFields());
        appendEntryMap(out, "removed", translation.getRemoved());
        return out.toString();
    }

    public static String writeUi(Map<String, String> translations){
        StringBuilder out = new StringBuilder(TRANSLATOR_NOTE);
        out.append("schema: ").append(SCHEMA_VERSION).append('\n');
        out.append("strings:\n");
        for(Map.Entry<String, String> label : UiLabels.SOURCES.entrySet()){
            String key = label.getKey();
            String translation = strip(translations.getOrDefault(key, ""));
            out.append("  ").append(key).append(":\n");
            out.append("    source: ").append(textValue(label.getValue(), 4)).append('\n');
            out.append("    translation: ").append(textValue(translation, 4)).append('\n');
        }
        return out.toString();
    }

    private static void appendEntryMap(StringBuilder out, String name, Map<String, TranslationEntry> map){
        if(map.isEmpty()){
            out.append(name).append(": {}\n");
            return;
        }
        out.append(name).append(":\n");
        for(Map.Entry<String, TranslationEntry> entry : map.entrySet()){
            appendEntry(out, entry.getKey(), entry.getValue(), 2);
        }
    }

    private static void appendEntry(StringBuilder out, String key, TranslationEntry entry, int keyIndent){
        out.append(" ".repeat(keyIndent)).append(scalarKey(key)).append(":\n");
        int indent = keyIndent + 2;
        out.append(" ".repeat(indent)).append("source: ").append(textValue(entry.getSource(), indent)).append('\n');
        out.append(" ".repeat(indent)).append("sourceHash: ").append(scalar(entry.getSourceHash())).append('\n');
        out.append(" ".repeat(indent)).append("translation: ").append(textValue(entry.getTranslation(), indent)).append('\n');
        out.append(" ".repeat(indent)).append("translationHash: ").append(scalar(entry.getTranslationHash())).append('\n');
    }

    /** A property value that may be a multiline literal block. */
    private static String textValue(String value, int propertyIndent){
        String text = strip(value);
        if(text.isEmpty()) return "\"\"";
        if(text.indexOf('\n') < 0) return quote(text);

        StringBuilder out = new StringBuilder("|-\n");
        String contentIndent = " ".repeat(propertyIndent + 2);
        String[] lines = text.split("\n", -1);
        for(String line : lines){
            if(line.isEmpty()){
                out.append('\n');
            }else{
                out.append(contentIndent).append(line).append('\n');
            }
        }
        // The entry is appended with another newline by the caller; drop the last one.
        out.setLength(out.length() - 1);
        return out.toString();
    }

    private static String scalar(String value){
        String text = value == null ? "" : value.strip();
        if(text.isEmpty()) return "\"\"";
        return quote(text);
    }

    private static String scalarKey(String key){
        String value = key == null ? "" : key;
        return value.matches("[A-Za-z_][A-Za-z0-9_$-]*") ? value : quote(value);
    }

    private static String quote(String value){
        StringBuilder out = new StringBuilder(value.length() + 2);
        out.append('"');
        for(int i = 0; i < value.length(); i++){
            char c = value.charAt(i);
            switch(c){
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if(c < 0x20){
                        out.append(String.format("\\u%04x", (int)c));
                    }else{
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
        return out.toString();
    }
}
