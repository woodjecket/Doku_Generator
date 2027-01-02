package dokugen;

import dokugen.model.TypeDoc;
import dokugen.render.TypesMarkdownRenderer;
import dokugen.runtime.MindustryJar;
import dokugen.runtime.RuntimeDefaults;
import dokugen.source.SourceLayout;
import dokugen.source.TypeScanner;
import dokugen.translation.TranslationStore;
import dokugen.translation.TypeTranslation;
import dokugen.util.FileUtil;
import dokugen.util.GitUtil;
import dokugen.util.OutputPaths;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Main{
    private static final String DEFAULT_SOURCE = "../Mindustry";
    private static final String DEFAULT_LANGUAGE = "en";
    private static final Path TRANSLATIONS = Path.of("translations");
    private static final Path CACHE = Path.of("build", "cache");

    public static void main(String[] args){
        int code = new Main().run(args);
        if(code != 0) System.exit(code);
    }

    private int run(String[] args){
        try{
            if(args.length == 0 || isHelp(args[0])){
                printUsage();
                return 0;
            }
            return switch(args[0]){
                case "generate" -> generate(args);
                case "lang" -> lang(args);
                case "help" -> {
                    printUsage();
                    yield 0;
                }
                default -> throw new UsageException("Unknown command: " + args[0]);
            };
        }catch(UsageException e){
            System.err.println("error: " + e.getMessage());
            System.err.println("Run with --help for usage.");
            return 2;
        }catch(Exception e){
            System.err.println("error: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
            if(System.getenv("DOKU_DEBUG") != null){
                e.printStackTrace(System.err);
            }
            return 1;
        }
    }

    private int generate(String[] args) throws Exception{
        Options options = Options.parse(args, 1);
        if(options.flag("help")){
            printGenerateUsage();
            return 0;
        }

        String language = options.value("lang", DEFAULT_LANGUAGE);
        if(!TranslationStore.isValidLanguage(language)){
            throw new UsageException("Invalid language code: " + language);
        }

        if(options.has("out-dir") && options.value("out-dir").isBlank()){
            throw new UsageException("--out-dir must not be empty");
        }
        Path explicitOut = options.has("out") ? resolve(options.value("out")) : null;
        Path outDir = options.has("out-dir") ? resolve(options.value("out-dir")) : null;
        String outName = options.value("out-name");
        Path output;
        try{
            output = OutputPaths.resolve(explicitOut, outDir, outName, language);
        }catch(IllegalArgumentException e){
            throw new UsageException(e.getMessage());
        }

        Path source = resolve(options.value("src", DEFAULT_SOURCE));
        SourceLayout layout = SourceLayout.locate(source);
        Path explicitJar = options.has("jar") ? resolve(options.value("jar")) : null;
        boolean rebuild = options.flag("rebuild");

        TypeScanner.ScanResult scan = TypeScanner.scan(layout.sourceRoot());
        for(String missing : scan.missingBases()){
            System.err.println("warning: base class not found in source: " + missing);
        }
        List<TypeDoc> types = scan.types();
        if(types.isEmpty()){
            throw new IOException("No Mindustry types were found under " + layout.sourceRoot());
        }
        System.out.println("Scanned " + types.size() + " types, "
            + types.stream().mapToInt(t -> t.fields().size()).sum() + " fields.");

        Path jar = MindustryJar.ensure(layout, explicitJar, rebuild);
        RuntimeDefaults defaults = RuntimeDefaults.extract(jar, layout.assetsDir(), types, CACHE);

        TranslationStore store = new TranslationStore(TRANSLATIONS);
        store.syncAll(types);
        if(!language.equalsIgnoreCase("en") && !store.hasLanguage(language)){
            System.out.println("No " + TRANSLATIONS.resolve(language)
                + " directory yet; showing English Javadoc with markers. Run: lang add " + language);
        }

        Map<String, String> ui = Map.of();
        if(!language.equalsIgnoreCase("en") && store.hasLanguage(language)){
            ui = store.loadUi(language);
        }

        Map<String, TypeTranslation> translations = new LinkedHashMap<>();
        if(!language.equalsIgnoreCase("en") && store.hasLanguage(language)){
            for(TypeDoc type : types){
                TypeTranslation translation = store.loadType(language, type.fqn());
                if(translation != null) translations.put(type.fqn(), translation);
            }
        }

        GitUtil.Info git = GitUtil.info(layout.repoRoot());
        String markdown = TypesMarkdownRenderer.render(types, language, git, ui, translations, defaults);

        boolean changed = FileUtil.writeIfChanged(output, markdown);

        int totalFields = types.stream().mapToInt(t -> t.fields().size()).sum();
        int fallbackFields = 0;
        for(TypeDoc type : types){
            for(var field : type.fields()){
                if(defaults.get(type.fqn(), field.name()) == null) fallbackFields++;
            }
        }
        System.out.println("Runtime defaults: " + (totalFields - fallbackFields) + "/" + totalFields
            + " fields resolved from the jar"
            + (fallbackFields == 0 ? "." : "; " + fallbackFields + " fell back to source initializers."));
        System.out.println((changed ? "Wrote " : "Unchanged ") + output);
        return 0;
    }

    private int lang(String[] args) throws Exception{
        if(args.length < 2 || isHelp(args[1])){
            printLangUsage();
            return 0;
        }
        return switch(args[1]){
            case "add" -> {
                if(args.length < 3 || args[2].startsWith("--")){
                    throw new UsageException("Missing language code for 'lang add'");
                }
                String language = args[2];
                if(!TranslationStore.isValidLanguage(language)){
                    throw new UsageException("Invalid language code: " + language);
                }
                Options options = Options.parse(args, 3);
                if(options.flag("help")){
                    printLangUsage();
                    yield 0;
                }
                Path source = resolve(options.value("src", DEFAULT_SOURCE));
                SourceLayout layout = SourceLayout.locate(source);
                TypeScanner.ScanResult scan = TypeScanner.scan(layout.sourceRoot());
                for(String missing : scan.missingBases()){
                    System.err.println("warning: base class not found in source: " + missing);
                }
                TranslationStore store = new TranslationStore(TRANSLATIONS);
                store.addLanguage(language, scan.types());
                System.out.println("Created " + TRANSLATIONS.resolve(language)
                    + " with one YAML file per type (" + scan.types().size() + ").");
                System.out.println("Edit the translation fields, then run: generate --lang " + language);
                yield 0;
            }
            case "list" -> {
                TranslationStore store = new TranslationStore(TRANSLATIONS);
                List<String> languages = store.languages();
                if(languages.isEmpty()){
                    System.out.println("No languages added yet.");
                }else{
                    languages.forEach(System.out::println);
                }
                yield 0;
            }
            default -> throw new UsageException("Unknown lang subcommand: " + args[1]);
        };
    }

    private static Path resolve(String path){
        return Path.of(path).toAbsolutePath().normalize();
    }

    private static boolean isHelp(String arg){
        return arg.equals("--help") || arg.equals("-h") || arg.equals("help");
    }

    private static void printGenerateUsage(){
        System.out.println("""
            Usage: generate [options]

              --lang <code>      output language (default: en; en uses the source Javadoc)
              --src <dir>        Mindustry checkout or core/src directory (default: ../Mindustry)
              --out <file>       full output path (default: output/TypesPublisher.<lang>.md)
              --out-dir <dir>    output directory (default: output)
              --out-name <name>  output file name, including extension (default: TypesPublisher.<lang>.md)
              --jar <file>       use this Mindustry jar and skip the automatic build
              --rebuild          force the automatic Mindustry jar build
              --help             show this help

            Use either --out or --out-dir/--out-name, not both.
            The command synchronizes all existing translations first, then renders one
            Markdown file for the requested language.

            Example:
              generate --lang zh_CN --out-dir ../docs/types --out-name TypesPublisher.zh_CN.md
            """);
    }

    private static void printLangUsage(){
        System.out.println("""
            Usage:
              lang add <code> [--src <dir>]
                  Create translations/<code>/_ui.yaml and one YAML file per current type.
              lang list
                  List language directories under translations/.
            """);
    }

    private static void printUsage(){
        System.out.println("""
            Doku_Generator - Mindustry Types Javadoc generator

            Usage:
              generate [options]       Synchronize translations and write one Markdown page
              lang add <code>          Add a language with a full set of YAML skeletons
              lang list                List available languages
              help                     Show this help

            Run 'generate --help' or 'lang --help' for command options.
            """);
    }

    /** Tiny --name value / --flag parser. Supports --name=value too. */
    private static final class Options{
        private final Map<String, String> values;
        private final Set<String> flags;

        private Options(Map<String, String> values, Set<String> flags){
            this.values = values;
            this.flags = flags;
        }

        static Options parse(String[] args, int start) throws UsageException{
            Map<String, String> values = new LinkedHashMap<>();
            Set<String> flags = new java.util.LinkedHashSet<>();
            for(int i = start; i < args.length; i++){
                String arg = args[i];
                if(arg.equals("-h") || arg.equals("--help")){
                    flags.add("help");
                    continue;
                }
                if(!arg.startsWith("--")){
                    throw new UsageException("Unexpected argument: " + arg);
                }
                String body = arg.substring(2);
                String name;
                String value = null;
                int equals = body.indexOf('=');
                if(equals >= 0){
                    name = body.substring(0, equals);
                    value = body.substring(equals + 1);
                }else{
                    name = body;
                }

                switch(name){
                    case "lang", "src", "out", "out-dir", "out-name", "jar" -> {
                        if(value == null){
                            if(i + 1 >= args.length) throw new UsageException("Missing value for --" + name);
                            value = args[++i];
                        }
                        values.put(name, value);
                    }
                    case "rebuild" -> {
                        if(value != null) throw new UsageException("--rebuild does not take a value");
                        flags.add(name);
                    }
                    default -> throw new UsageException("Unknown option: --" + name);
                }
            }
            return new Options(values, flags);
        }

        boolean has(String name){
            return values.containsKey(name);
        }

        String value(String name, String fallback){
            return values.getOrDefault(name, fallback);
        }

        String value(String name){
            return values.get(name);
        }

        boolean flag(String name){
            return flags.contains(name);
        }
    }

    private static final class UsageException extends Exception{
        UsageException(String message){
            super(message);
        }
    }
}
