package dokugen.util;

import java.nio.file.Path;

/** Resolves the output target for generated language pages. */
public final class OutputPaths{
    private OutputPaths(){}

    /**
     * Either {@code explicitFile} is used (full path), or {@code outputDirectory} and
     * {@code fileName} describe the target. The two forms cannot be mixed.
     */
    public static Path resolve(Path explicitFile, Path outputDirectory, String fileName, String language){
        if(explicitFile != null && (outputDirectory != null || fileName != null)){
            throw new IllegalArgumentException("Use --out <file> or --out-dir/--out-name, not both");
        }
        if(explicitFile != null){
            return explicitFile.toAbsolutePath().normalize();
        }
        if(outputDirectory != null && outputDirectory.toString().isBlank()){
            throw new IllegalArgumentException("--out-dir must not be empty");
        }
        String name = fileName == null ? defaultFileName(language) : fileName;
        validateFileName(name);

        Path directory = outputDirectory == null ? Path.of("output") : outputDirectory;
        return directory.resolve(name).toAbsolutePath().normalize();
    }

    public static String defaultFileName(String language){
        return "TypesPublisher." + language + ".md";
    }

    public static void validateFileName(String name){
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("--out-name must not be empty");
        }
        if(name.equals(".") || name.equals("..")){
            throw new IllegalArgumentException("--out-name must be a file name, not " + name);
        }
        if(name.indexOf('/') >= 0 || name.indexOf('\\') >= 0){
            throw new IllegalArgumentException("--out-name must not contain directory separators: " + name);
        }
        if(name.endsWith(".") || name.endsWith(" ")){
            throw new IllegalArgumentException("--out-name must not end with a dot or space: " + name);
        }
        if(name.matches("(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?$")){
            throw new IllegalArgumentException("--out-name uses a reserved file name: " + name);
        }
        for(int i = 0; i < name.length(); i++){
            char c = name.charAt(i);
            if(c < 0x20 || "<>:\"|?*".indexOf(c) >= 0){
                throw new IllegalArgumentException("--out-name contains a character that is not portable: " + name);
            }
        }
    }
}
