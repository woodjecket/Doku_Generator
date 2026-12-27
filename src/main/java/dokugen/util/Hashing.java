package dokugen.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Small deterministic hashing helpers used by translation files and the runtime cache. */
public final class Hashing{
    private Hashing(){}

    /**
     * Hash of a Javadoc source text. Whitespace (including Javadoc reflowing) is ignored
     * so that formatting-only commits do not mark every translation as outdated.
     */
    public static String hashJavadoc(String raw){
        String normalized = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        return "sha256:" + sha256Hex(normalized);
    }

    /** Hash of exactly the stored translation text, with normalized line endings. */
    public static String hashTranslation(String text){
        if(text == null || text.isEmpty()) return "";
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        return "sha256:" + sha256Hex(normalized);
    }

    public static String hashFile(Path path) throws IOException{
        MessageDigest digest = newSha256();
        try(InputStream in = Files.newInputStream(path)){
            byte[] buffer = new byte[8192];
            int read;
            while((read = in.read(buffer)) != -1){
                digest.update(buffer, 0, read);
            }
        }
        return "sha256:" + hex(digest.digest());
    }

    private static String sha256Hex(String text){
        return hex(newSha256().digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static MessageDigest newSha256(){
        try{
            return MessageDigest.getInstance("SHA-256");
        }catch(NoSuchAlgorithmException e){
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String hex(byte[] bytes){
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for(byte b : bytes){
            out.append(Character.forDigit((b >>> 4) & 0xF, 16));
            out.append(Character.forDigit(b & 0xF, 16));
        }
        return out.toString();
    }
}
