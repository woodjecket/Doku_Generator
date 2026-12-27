package dokugen.runtime;

import dokugen.source.SourceLayout;
import dokugen.util.GitUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Builds (when needed) the Mindustry desktop fat jar from the supplied source checkout.
 * The generator never edits Mindustry sources. Mindustry's annotation processor does
 * write one tracked generated file while building; any such build side effect is undone
 * after Gradle finishes.
 */
public final class MindustryJar{
    private MindustryJar(){}

    public static Path ensure(SourceLayout layout, Path explicitJar, boolean rebuild) throws IOException{
        if(explicitJar != null){
            Path jar = explicitJar.toAbsolutePath().normalize();
            if(!Files.isRegularFile(jar)){
                throw new IOException("Mindustry jar not found: " + jar);
            }
            return jar;
        }

        Path repo = layout.repoRoot();
        if(repo == null){
            throw new IOException("Could not locate the Mindustry repository root for --src " + layout.sourceRoot()
                + ". Pass --jar <path-to-Mindustry.jar> or point --src at a Mindustry checkout.");
        }
        Path jar = repo.resolve("desktop").resolve("build").resolve("libs").resolve("Mindustry.jar");
        if(!rebuild && Files.isRegularFile(jar) && isUpToDate(repo, jar)){
            return jar;
        }
        build(repo, jar);
        if(!Files.isRegularFile(jar)){
            throw new IOException("Mindustry build finished but " + jar + " was not produced");
        }
        return jar;
    }

    private static boolean isUpToDate(Path repo, Path jar) throws IOException{
        long jarTime = Files.getLastModifiedTime(jar).toMillis();
        long newest = 0L;

        List<Path> directories = List.of(
            repo.resolve("core/src"),
            repo.resolve("desktop/src"),
            repo.resolve("annotations/src/main/java"),
            repo.resolve("core/assets/bundles"),
            repo.resolve("core/assets/locales")
        );
        for(Path directory : directories){
            newest = Math.max(newest, newestMtime(directory));
        }

        List<Path> files = List.of(
            repo.resolve("build.gradle"),
            repo.resolve("settings.gradle"),
            repo.resolve("gradle.properties"),
            repo.resolve("core/build.gradle"),
            repo.resolve("desktop/build.gradle"),
            repo.resolve("annotations/build.gradle"),
            repo.resolve("core/assets/version.properties")
        );
        for(Path file : files){
            if(Files.isRegularFile(file)){
                newest = Math.max(newest, Files.getLastModifiedTime(file).toMillis());
            }
        }
        return jarTime >= newest;
    }

    private static long newestMtime(Path directory) throws IOException{
        if(!Files.isDirectory(directory)) return 0L;
        try(Stream<Path> stream = Files.walk(directory)){
            return stream.filter(Files::isRegularFile)
                .mapToLong(path -> {
                    try{
                        return Files.getLastModifiedTime(path).toMillis();
                    }catch(IOException e){
                        return 0L;
                    }
                })
                .max()
                .orElse(0L);
        }
    }

    private static void build(Path repo, Path jar) throws IOException{
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        Path wrapper = repo.resolve(windows ? "gradlew.bat" : "gradlew");
        if(!Files.isRegularFile(wrapper)){
            throw new IOException("Mindustry Gradle wrapper not found: " + wrapper);
        }

        List<String> command = new ArrayList<>();
        if(windows){
            command.add("cmd.exe");
            command.add("/c");
        }
        command.add(wrapper.toAbsolutePath().toString());
        command.add("desktop:dist");
        command.add("--console=plain");

        BuildGuard guard = BuildGuard.begin(repo);
        System.out.println("Building Mindustry runtime jar: " + jar);
        System.out.println("  " + wrapper.getFileName() + " desktop:dist");

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(repo.toFile());
        pb.inheritIO();
        pb.environment().put("JAVA_HOME", System.getProperty("java.home"));
        try{
            int exit = pb.start().waitFor();
            if(exit != 0){
                throw new IOException("Mindustry Gradle build failed with exit code " + exit);
            }
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();
            throw new IOException("Mindustry Gradle build was interrupted", e);
        }finally{
            guard.restore();
        }
    }

    /**
     * Mindustry's annotation processor updates a tracked resource during normal builds.
     * Snapshot the known generated file bytes and, when this is a git checkout, restore
     * any tracked file that the build made dirty (unless it was already dirty before).
     */
    private static final class BuildGuard{
        private final Path repo;
        private final Path classIds;
        private final byte[] classIdsBefore;
        private final boolean gitRepo;
        private final Set<String> dirtyBefore;

        private BuildGuard(Path repo, Path classIds, byte[] classIdsBefore, boolean gitRepo, Set<String> dirtyBefore){
            this.repo = repo;
            this.classIds = classIds;
            this.classIdsBefore = classIdsBefore;
            this.gitRepo = gitRepo;
            this.dirtyBefore = dirtyBefore;
        }

        static BuildGuard begin(Path repo) throws IOException{
            Path classIds = repo.resolve("annotations/src/main/resources/classids.properties");
            byte[] before = Files.isRegularFile(classIds) ? Files.readAllBytes(classIds) : null;
            boolean gitRepo = GitUtil.isRepository(repo);
            Set<String> dirty = gitRepo ? GitUtil.dirtyTrackedFiles(repo) : Set.of();
            return new BuildGuard(repo, classIds, before, gitRepo, dirty);
        }

        void restore(){
            if(classIdsBefore != null){
                try{
                    byte[] after = Files.isRegularFile(classIds) ? Files.readAllBytes(classIds) : null;
                    if(!Arrays.equals(classIdsBefore, after)){
                        Files.write(classIds, classIdsBefore);
                    }
                }catch(IOException e){
                    System.err.println("Warning: could not restore " + classIds + ": " + e.getMessage());
                }
            }

            if(gitRepo){
                Set<String> dirtyAfter = GitUtil.dirtyTrackedFiles(repo);
                for(String path : dirtyAfter){
                    if(dirtyBefore.contains(path)) continue;
                    try{
                        GitUtil.restoreTrackedFile(repo, path);
                        System.err.println("Restored build-generated change: " + path);
                    }catch(IOException e){
                        System.err.println("Warning: " + e.getMessage());
                    }
                }
            }
        }
    }
}
