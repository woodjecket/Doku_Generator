package dokugen.translation;

import java.util.TreeMap;

/** Translation data for one type. Maps are sorted so writes are deterministic. */
public final class TypeTranslation{
    private String type = "";
    private TranslationEntry doc = new TranslationEntry();
    private final TreeMap<String, TranslationEntry> fields = new TreeMap<>();
    private final TreeMap<String, TranslationEntry> removed = new TreeMap<>();

    public String getType(){
        return type;
    }

    public void setType(String type){
        this.type = type == null ? "" : type;
    }

    public TranslationEntry getDoc(){
        return doc;
    }

    public void setDoc(TranslationEntry doc){
        this.doc = doc == null ? new TranslationEntry() : doc;
    }

    public TreeMap<String, TranslationEntry> getFields(){
        return fields;
    }

    public TreeMap<String, TranslationEntry> getRemoved(){
        return removed;
    }
}
