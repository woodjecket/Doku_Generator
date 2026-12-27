package dokugen.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Resolved paths for a Mindustry checkout or a standalone source directory. */
public record SourceLayout(Path repoRoot, Path sourceRoot, Path assetsDir){
    /**
     * Accepts either a Mindustry repository root (containing {@code core/src}) or the
     * {@code core/src} directory itself.
     */
    public static SourceLayout locate(Path input) throws IOException{
        Path resolved = input.toAbsolutePath().normalize();
        if(Files.isDirectory(resolved.resolve("core/src/mindustry"))){
            return new SourceLayout(resolved, resolved.resolve("core/src"), resolved.resolve("core/assets"));
        }
        if(Files.isDirectory(resolved.resolve("mindustry"))){
            Path repo = findRepoRoot(resolved);
            Path assets = repo == null ? null : repo.resolve("core/assets");
            return new SourceLayout(repo, resolved, assets);
        }
        throw new IOException("Not a Mindustry source directory: " + resolved
            + " (expected " + resolved.resolve("core/src/mindustry") + " or " + resolved.resolve("mindustry") + ")");
    }

    private static Path findRepoRoot(Path sourceRoot){
        // The usual layout is <repo>/core/src. Walk up a few levels and look for the
        // Gradle wrapper alongside core/assets so no assumption about depth is baked in.
        Path current = sourceRoot;
        for(int i = 0; i < 6 && current != null; i++){
            if(Files.isRegularFile(current.resolve("gradlew")) || Files.isRegularFile(current.resolve("gradlew.bat"))){
                if(Files.isDirectory(current.resolve("core/assets"))) return current;
            }
            current = current.getParent();
        }
        return null;
    }
}
