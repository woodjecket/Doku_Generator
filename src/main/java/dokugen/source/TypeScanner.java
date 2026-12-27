package dokugen.source;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.Expression;
import dokugen.model.FieldDoc;
import dokugen.model.TypeDoc;
import dokugen.util.Hashing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Scans Mindustry Java sources and builds the data model used by the Types page.
 * Only the source tree is read; no compiled class is required for scanning.
 */
public final class TypeScanner{
    private TypeScanner(){}

    public record ScanResult(List<TypeDoc> types, List<String> missingBases){}

    /**
     * Ordered candidates are tried from left to right. The fallback names cover earlier
     * Mindustry package layouts (Effect and Weather moved between versions).
     */
    private static final List<List<String>> BASE_CANDIDATES = List.of(
        List.of("mindustry.ctype.Content"),
        List.of("mindustry.entities.Effect", "mindustry.entities.effect.Effect"),
        List.of("mindustry.entities.abilities.Ability"),
        List.of("mindustry.entities.bullet.BulletType"),
        List.of("mindustry.type.Weapon", "mindustry.type.weapons.Weapon"),
        List.of("mindustry.type.Weather", "mindustry.type.weather.Weather"),
        List.of("mindustry.world.draw.DrawBlock")
    );

    private static final Set<String> JSON_CANNOT_SUPPORT = Set.of(
        "Texture", "UnitEngine", "UnlockableContent", "Mesh", "PlanetGrid", "Consume",
        "FileMapGenerator", "PathCost", "Rect", "Build", "Bolt", "IntIntMap", "Stat",
        "TechNode", "KeyBind", "Bits", "ModContentInfo"
    );
    private static final Set<String> FIELD_JSON_CANNOT_SUPPORT = Set.of("lastConfig", "id");

    public static ScanResult scan(Path sourceRoot) throws IOException{
        List<Path> files;
        try(Stream<Path> stream = Files.walk(sourceRoot)){
            files = stream.filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().endsWith(".java"))
                .sorted()
                .toList();
        }

        ParserConfiguration configuration = new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_17)
            .setTabSize(4);
        JavaParser parser = new JavaParser(configuration);

        List<RawType> rawTypes = new ArrayList<>();
        for(Path file : files){
            String content = Files.readString(file, StandardCharsets.UTF_8);
            ParseResult<CompilationUnit> result = parser.parse(content);
            if(!result.isSuccessful() || result.getResult().isEmpty()){
                String problems = result.getProblems().stream()
                    .map(p -> p.getVerboseMessage())
                    .collect(java.util.stream.Collectors.joining("; "));
                throw new IOException("Failed to parse " + file + ": " + problems);
            }
            CompilationUnit cu = result.getResult().get();
            String packageName = cu.getPackageDeclaration()
                .map(p -> p.getNameAsString())
                .orElse("");
            NameContext context = NameContext.of(cu, packageName);

            for(var declaration : cu.getTypes()){
                if(!declaration.isClassOrInterfaceDeclaration()) continue;
                ClassOrInterfaceDeclaration c = declaration.asClassOrInterfaceDeclaration();
                if(c.isInterface()) continue;
                String simpleName = c.getNameAsString();
                String fqn = packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
                String rawSuper = c.getExtendedTypes().isEmpty()
                    ? null
                    : c.getExtendedTypes().get(0).getNameWithScope();
                rawTypes.add(new RawType(fqn, simpleName, packageName, c, context, rawSuper));
            }
        }

        Map<String, RawType> byFqn = new LinkedHashMap<>();
        Map<String, List<RawType>> bySimple = new HashMap<>();
        for(RawType type : rawTypes){
            byFqn.putIfAbsent(type.fqn, type);
            bySimple.computeIfAbsent(type.simpleName, k -> new ArrayList<>()).add(type);
        }

        List<String> baseFqns = new ArrayList<>();
        List<String> missingBases = new ArrayList<>();
        for(List<String> candidates : BASE_CANDIDATES){
            String found = candidates.stream().filter(byFqn::containsKey).findFirst().orElse(null);
            if(found == null){
                missingBases.add(candidates.get(0));
            }else{
                baseFqns.add(found);
            }
        }

        for(RawType type : rawTypes){
            type.superFqn = type.rawSuper == null
                ? "java.lang.Object"
                : resolveType(type.rawSuper, type.context, byFqn, baseFqns);
        }

        Set<String> baseSet = new HashSet<>(baseFqns);
        List<RawType> selected = new ArrayList<>();
        for(RawType type : rawTypes){
            if(!type.fqn.startsWith("mindustry.")) continue;
            if(extendsBase(type, byFqn, baseSet)) selected.add(type);
        }
        selected.sort(Comparator.comparing((RawType t) -> t.simpleName).thenComparing(t -> t.fqn));

        List<TypeDoc> types = new ArrayList<>();
        for(RawType type : selected){
            String rawClassDoc = type.declaration.getJavadocComment().map(JavadocText::raw).orElse("");
            List<FieldDoc> fields = new ArrayList<>();
            for(FieldDeclaration field : type.declaration.getFields()){
                if(isExcludedField(field)) continue;
                for(VariableDeclarator variable : field.getVariables()){
                    String fieldType = variable.getTypeAsString();
                    if(isExcludedFieldType(fieldType, variable, field)) continue;

                    String rawDoc;
                    if(variable.getComment().isPresent()){
                        rawDoc = JavadocText.raw(variable.getComment().get());
                    }else{
                        rawDoc = field.getJavadocComment().map(JavadocText::raw).orElse("");
                    }
                    String sourceDefault = variable.getInitializer().map(Expression::toString).orElse("");
                    fields.add(new FieldDoc(
                        variable.getNameAsString(),
                        fieldType,
                        JavadocMarkdown.convert(rawDoc),
                        Hashing.hashJavadoc(rawDoc),
                        sourceDefault
                    ));
                }
            }
            types.add(new TypeDoc(
                type.fqn,
                type.simpleName,
                type.packageName,
                type.superFqn,
                JavadocMarkdown.convert(rawClassDoc),
                Hashing.hashJavadoc(rawClassDoc),
                fields
            ));
        }
        return new ScanResult(types, missingBases);
    }

    private static boolean extendsBase(RawType type, Map<String, RawType> byFqn, Set<String> baseSet){
        Set<String> visited = new HashSet<>();
        RawType current = type;
        while(current != null && visited.add(current.fqn)){
            if(baseSet.contains(current.fqn)) return true;
            if(current.superFqn == null) return false;
            current = byFqn.get(current.superFqn);
        }
        return false;
    }

    private static boolean isExcludedField(FieldDeclaration field){
        return field.isPrivate() || field.isStatic() || field.isProtected() || field.isFinal();
    }

    private static boolean isExcludedFieldType(String fieldType, VariableDeclarator variable, FieldDeclaration field){
        boolean typeHasGeneric = fieldType.contains("<")
            && !(fieldType.contains("Seq") || fieldType.contains("Set"));
        boolean initHasLambda = variable.getInitializer().map(i -> i.toString().contains("->")).orElse(false);
        boolean typeUnsupported = JSON_CANNOT_SUPPORT.stream().anyMatch(fieldType::contains);
        boolean fieldUnsupported = FIELD_JSON_CANNOT_SUPPORT.contains(variable.getNameAsString());
        return typeHasGeneric || initHasLambda || typeUnsupported || fieldUnsupported;
    }

    private static String resolveType(String rawName, NameContext context, Map<String, RawType> byFqn, List<String> baseFqns){
        String name = rawName.replaceAll("<.*$", "").strip();
        if(name.isEmpty()) return name;
        if(name.contains(".")){
            if(byFqn.containsKey(name) || baseFqns.contains(name)) return name;
            String first = name.substring(0, name.indexOf('.'));
            String firstResolved = resolveSimple(first, context, byFqn, baseFqns);
            if(firstResolved.contains(".")){
                return firstResolved + name.substring(first.length());
            }
            return name;
        }
        return resolveSimple(name, context, byFqn, baseFqns);
    }

    private static String resolveSimple(String name, NameContext context, Map<String, RawType> byFqn, List<String> baseFqns){
        String explicit = context.explicitImports.get(name);
        if(explicit != null) return explicit;

        if(!context.packageName.isEmpty()){
            String samePackage = context.packageName + "." + name;
            if(byFqn.containsKey(samePackage) || baseFqns.contains(samePackage)) return samePackage;
        }

        for(String prefix : context.wildcardImports){
            String candidate = prefix + "." + name;
            if(byFqn.containsKey(candidate) || baseFqns.contains(candidate)) return candidate;
        }

        if(!context.packageName.isEmpty()){
            String samePackage = context.packageName + "." + name;
            if(byFqn.containsKey(samePackage)) return samePackage;
        }
        return "java.lang." + name;
    }

    private static final class NameContext{
        final String packageName;
        final Map<String, String> explicitImports = new HashMap<>();
        final List<String> wildcardImports = new ArrayList<>();

        private NameContext(String packageName){
            this.packageName = packageName;
        }

        static NameContext of(CompilationUnit cu, String packageName){
            NameContext context = new NameContext(packageName);
            for(ImportDeclaration declaration : cu.getImports()){
                if(declaration.isStatic()) continue;
                String name = declaration.getNameAsString();
                if(declaration.isAsterisk()){
                    context.wildcardImports.add(name);
                }else{
                    int dot = name.lastIndexOf('.');
                    context.explicitImports.put(dot >= 0 ? name.substring(dot + 1) : name, name);
                }
            }
            return context;
        }
    }

    private static final class RawType{
        final String fqn;
        final String simpleName;
        final String packageName;
        final ClassOrInterfaceDeclaration declaration;
        final NameContext context;
        final String rawSuper;
        String superFqn;

        RawType(String fqn, String simpleName, String packageName, ClassOrInterfaceDeclaration declaration,
                NameContext context, String rawSuper){
            this.fqn = fqn;
            this.simpleName = simpleName;
            this.packageName = packageName;
            this.declaration = declaration;
            this.context = context;
            this.rawSuper = rawSuper;
        }
    }
}
