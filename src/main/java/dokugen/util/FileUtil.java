package dokugen.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** UTF-8, LF, write-if-changed helpers. */
public final class FileUtil{
    private FileUtil(){}

    public static String readString(Path path) throws IOException{
        return Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n").replace('\r', '\n');
    }

    /** Writes UTF-8 with LF line endings, only if the bytes actually changed. */
    public static boolean writeIfChanged(Path path, String content) throws IOException{
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if(Files.isRegularFile(path)){
            byte[] old = Files.readAllBytes(path);
            if(Arrays.equals(old, bytes)) return false;
        }
        Path parent = path.toAbsolutePath().getParent();
        if(parent != null) Files.createDirectories(parent);
        Files.write(path, bytes);
        return true;
    }

    public static void write(Path path, String content) throws IOException{
        Path parent = path.toAbsolutePath().getParent();
        if(parent != null) Files.createDirectories(parent);
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    /** Removes empty directories between start (inclusive) and the filesystem root. */
    public static void deleteEmptyDirectories(Path start) throws IOException{
        if(start == null || !Files.isDirectory(start)) return;
        List<Path> paths;
        try(Stream<Path> walk = Files.walk(start)){
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for(Path path : paths){
            if(!Files.isDirectory(path)) continue;
            try(Stream<Path> children = Files.list(path)){
                if(children.findAny().isEmpty()){
                    Files.deleteIfExists(path);
                }
            }
        }
    }
}
