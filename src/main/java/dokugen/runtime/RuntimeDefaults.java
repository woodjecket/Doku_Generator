package dokugen.runtime;

import dokugen.model.TypeDoc;
import dokugen.util.Hashing;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Reads field default values from the auto-built Mindustry jar in an isolated child JVM. */
public final class RuntimeDefaults{
    private static final int CACHE_VERSION = 1;

    private final Map<String, String> values;

    public RuntimeDefaults(Map<String, String> values){
        this.values = values;
    }

    public String get(String fqn, String field){
        return values.get(key(fqn, field));
    }

    public int size(){
        return values.size();
    }

    private static String key(String fqn, String field){
        return fqn + "#" + field;
    }

    public static RuntimeDefaults extract(Path jar, Path assetsDir, List<TypeDoc> types, Path cacheRoot) throws IOException{
        if(assetsDir == null || !Files.isDirectory(assetsDir)){
            throw new IOException("Mindustry assets directory not found: " + assetsDir
                + ". Runtime default extraction needs the checkout's core/assets directory; pass a full Mindustry checkout as --src or use --jar with a full checkout.");
        }

        List<String> typeNames = new ArrayList<>();
        for(TypeDoc type : types) typeNames.add(type.fqn());
        typeNames.sort(String::compareTo);

        String jarHash = Hashing.hashFile(jar);
        String typesHash = Hashing.hashTranslation(String.join("\n", typeNames));
        String cacheName = "runtime-defaults-v" + CACHE_VERSION + "-"
            + shortHash(jarHash) + "-" + shortHash(typesHash) + ".tsv";
        Path cache = cacheRoot.resolve(cacheName);
        if(Files.isRegularFile(cache)){
            System.out.println("Runtime defaults: using cache " + cache);
            return new RuntimeDefaults(readTsv(cache));
        }

        Path input = Files.createTempFile("doku-types-", ".txt");
        Path output = Files.createTempFile("doku-defaults-", ".tsv");
        Path log = Files.createTempFile("doku-runtime-", ".log");
        try{
            Files.write(input, typeNames, StandardCharsets.UTF_8);

            String javaHome = System.getProperty("java.home");
            String javaExe = Path.of(javaHome, "bin", File.separator.equals("/") ? "java" : "java.exe").toString();
            String childClasspath = jar.toAbsolutePath() + File.pathSeparator + System.getProperty("java.class.path");

            List<String> command = List.of(
                javaExe,
                "-cp", childClasspath,
                RuntimeDefaultExtractor.class.getName(),
                input.toAbsolutePath().toString(),
                output.toAbsolutePath().toString()
            );
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.directory(assetsDir.toFile());
            pb.redirectErrorStream(true);
            pb.redirectOutput(log.toFile());

            System.out.println("Runtime defaults: booting Mindustry default-value extractor...");
            Process process = pb.start();
            int exit;
            try{
                exit = process.waitFor();
            }catch(InterruptedException e){
                Thread.currentThread().interrupt();
                throw new IOException("Runtime default extraction was interrupted", e);
            }
            if(exit != 0){
                throw new IOException("Runtime default extractor failed with exit code " + exit + tail(log, 8000));
            }
            if(!Files.isRegularFile(output)){
                throw new IOException("Runtime default extractor did not produce its output file" + tail(log, 8000));
            }

            // Persist the raw extractor output so later runs on the same jar/types are instant.
            Files.createDirectories(cacheRoot);
            Files.copy(output, cache, StandardCopyOption.REPLACE_EXISTING);
            return new RuntimeDefaults(readTsv(output));
        }finally{
            try{
                Files.deleteIfExists(input);
                Files.deleteIfExists(output);
                Files.deleteIfExists(log);
            }catch(IOException ignored){
            }
        }
    }

    private static String shortHash(String hash){
        String value = hash.startsWith("sha256:") ? hash.substring("sha256:".length()) : hash;
        return value.length() > 16 ? value.substring(0, 16) : value;
    }

    private static Map<String, String> readTsv(Path file) throws IOException{
        Map<String, String> result = new LinkedHashMap<>();
        try(Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)){
            lines.forEach(line -> {
                if(line.isBlank()) return;
                String[] parts = line.split("\t", -1);
                if(parts.length < 3) return;
                String value = parts[2].isEmpty()
                    ? ""
                    : new String(Base64.getDecoder().decode(parts[2]), StandardCharsets.UTF_8);
                result.put(key(parts[0], parts[1]), value);
            });
        }
        return result;
    }

    private static String tail(Path file, int limit){
        if(!Files.isRegularFile(file)) return "";
        try{
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if(text.length() <= limit) return "\n--- extractor output ---\n" + text;
            return "\n--- extractor output (tail) ---\n" + text.substring(text.length() - limit);
        }catch(IOException e){
            return "";
        }
    }
}
