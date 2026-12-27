package dokugen.translation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Structural labels used by the generated Markdown page. */
public final class UiLabels{
    private UiLabels(){}

    public static final Map<String, String> SOURCES;
    static{
        LinkedHashMap<String, String> map = new LinkedHashMap<>();
        map.put("title", "Types");
        map.put("contents", "Contents");
        map.put("inheritsFrom", "Inherits from");
        map.put("fields", "Fields");
        map.put("fieldName", "Name");
        map.put("fieldType", "Type");
        map.put("fieldDefault", "Default");
        map.put("fieldDescription", "Description");
        map.put("untranslated", "Untranslated");
        map.put("outdated", "Needs update");
        SOURCES = Collections.unmodifiableMap(map);
    }
}
