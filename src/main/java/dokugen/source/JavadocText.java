package dokugen.source;

import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.JavadocComment;

/** Extracts the text body of a Javadoc/comment without comment markers. */
public final class JavadocText{
    private JavadocText(){}

    public static String raw(JavadocComment comment){
        return raw(comment == null ? null : comment.getContent());
    }

    public static String raw(Comment comment){
        return raw(comment == null ? null : comment.getContent());
    }

    public static String raw(String content){
        if(content == null) return "";
        String s = content.replace("\r\n", "\n").replace('\r', '\n').strip();
        if(s.startsWith("/**")) s = s.substring(3);
        if(s.endsWith("*/")) s = s.substring(0, s.length() - 2);

        String[] lines = s.split("\n", -1);
        StringBuilder out = new StringBuilder();
        for(String line : lines){
            String l = line.replaceFirst("^[ \\t]*\\*?", "");
            if(l.startsWith(" ")) l = l.substring(1);
            out.append(l.stripTrailing()).append('\n');
        }

        String[] result = out.toString().split("\n", -1);
        int start = 0;
        int end = result.length;
        while(start < end && result[start].isBlank()) start++;
        while(end > start && result[end - 1].isBlank()) end--;
        StringBuilder trimmed = new StringBuilder();
        for(int i = start; i < end; i++){
            if(i > start) trimmed.append('\n');
            trimmed.append(result[i]);
        }
        return trimmed.toString();
    }
}
