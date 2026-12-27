package dokugen.translation;

/**
 * One translatable Javadoc snippet. {@code sourceHash} is the hash of the source that
 * the translation currently corresponds to; it is deliberately not bumped when the
 * source changes, so a translation can be reported as outdated.
 *
 * <p>{@code translationHash} is the hash of the translation text at the last sync and
 * is used to detect manual edits made by a translator.</p>
 */
public final class TranslationEntry{
    private String source = "";
    private String sourceHash = "";
    private String translation = "";
    private String translationHash = "";

    public TranslationEntry(){}

    public TranslationEntry(String source, String sourceHash, String translation, String translationHash){
        this.source = source == null ? "" : source;
        this.sourceHash = sourceHash == null ? "" : sourceHash;
        this.translation = translation == null ? "" : translation;
        this.translationHash = translationHash == null ? "" : translationHash;
    }

    public TranslationEntry copy(){
        return new TranslationEntry(source, sourceHash, translation, translationHash);
    }

    public String getSource(){
        return source;
    }

    public void setSource(String source){
        this.source = source == null ? "" : source;
    }

    public String getSourceHash(){
        return sourceHash;
    }

    public void setSourceHash(String sourceHash){
        this.sourceHash = sourceHash == null ? "" : sourceHash;
    }

    public String getTranslation(){
        return translation;
    }

    public void setTranslation(String translation){
        this.translation = translation == null ? "" : translation;
    }

    public String getTranslationHash(){
        return translationHash;
    }

    public void setTranslationHash(String translationHash){
        this.translationHash = translationHash == null ? "" : translationHash;
    }
}
