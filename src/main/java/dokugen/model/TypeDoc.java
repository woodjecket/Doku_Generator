package dokugen.model;

import java.util.List;

/** One documented Mindustry type. Documents are already in Markdown form. */
public record TypeDoc(
    String fqn,
    String simpleName,
    String packageName,
    String superFqn,
    String sourceDoc,
    String sourceHash,
    List<FieldDoc> fields
){
    public TypeDoc{
        fields = List.copyOf(fields);
    }
}
