package dokugen.model;

/** One documented field of a Mindustry type. Documents are already in Markdown form. */
public record FieldDoc(
    String name,
    String type,
    String sourceDoc,
    String sourceHash,
    String sourceDefault
){
}
