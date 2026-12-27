package dokugen.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Read-only git metadata and restoration of files created/changed by the Mindustry build. */
public final class GitUtil{
    private GitUtil(){}

    public record Info(String commit, boolean dirty){}

    public record Result(int exitCode, String output){}

    public static Info info(Path repoRoot){
        if(repoRoot == null) return new Info("unknown", false);
        Result head = run(repoRoot, "rev-parse", "--short", "HEAD");
        String commit = head.exitCode() == 0 ? head.output().trim() : "unknown";
        if(commit.isEmpty()) commit = "unknown";
        return new Info(commit, !dirtyTrackedFiles(repoRoot).isEmpty());
    }

    /**
     * Returns tracked files that are modified, deleted, added to the index, etc.
     * Untracked files are not included.
     */
    public static Set<String> dirtyTrackedFiles(Path repoRoot){
        Set<String> result = new LinkedHashSet<>();
        if(repoRoot == null) return result;
        Result status = run(repoRoot, "status", "--porcelain=v1", "-z", "--untracked-files=no");
        if(status.exitCode() != 0) return result;

        String[] tokens = status.output().split("\0", -1);
        for(int i = 0; i < tokens.length; i++){
            String token = tokens[i];
            if(token.length() < 4) continue;
            char x = token.charAt(0);
            char y = token.charAt(1);
            String path = token.substring(3);
            // Renames/copies contain the original path in a second NUL-terminated token.
            if(x == 'R' || x == 'C' || y == 'R' || y == 'C'){
                i++;
            }
            if(x == '?' || x == '!') continue;
            result.add(path);
        }
        return result;
    }

    /** Restores a tracked file to HEAD. Only use for files that were clean before an external build. */
    public static void restoreTrackedFile(Path repoRoot, String path) throws IOException{
        Result result = run(repoRoot, "restore", "--source=HEAD", "--", path);
        if(result.exitCode() != 0){
            throw new IOException("git restore failed for " + path + ": " + result.output().trim());
        }
    }

    public static boolean isRepository(Path path){
        if(path == null) return false;
        Path current = path.toAbsolutePath();
        while(current != null){
            if(Files.exists(current.resolve(".git"))) return true;
            current = current.getParent();
        }
        return false;
    }

    public static Result run(Path directory, String... args) {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(directory.toAbsolutePath().toString());
        command.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        try{
            Process process = pb.start();
            byte[] output = process.getInputStream().readAllBytes();
            int code = process.waitFor();
            return new Result(code, new String(output, StandardCharsets.UTF_8));
        }catch(IOException | InterruptedException e){
            if(e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Result(-1, e.toString());
        }
    }
}
