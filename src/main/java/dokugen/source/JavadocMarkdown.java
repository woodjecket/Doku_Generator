package dokugen.source;

import dokugen.util.Markdown;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the small Javadoc subset used by Mindustry type/field comments to Markdown.
 * It deliberately does not try to be a complete Javadoc renderer; it handles prose,
 * basic HTML, and the common inline tags.
 */
public final class JavadocMarkdown{
    private JavadocMarkdown(){}

    private static final char INLINE_TOKEN = '\u0001';
    private static final char BLOCK_TOKEN = '\u0003';
    private static final char TOKEN_END = '\u0002';

    private static final Pattern HTML_PRE = Pattern.compile("(?is)<pre\\s*>(.*?)</pre\\s*>");
    private static final Pattern HTML_CODE = Pattern.compile("(?is)<code\\s*>(.*?)</code\\s*>");
    private static final Pattern HTML_LINK = Pattern.compile("(?is)<a\\s+[^>]*?href\\s*=\\s*\"([^\"]*)\"[^>]*>(.*?)</a\\s*>");
    private static final Pattern HTML_COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern HTML_BR = Pattern.compile("(?i)<br\\s*/?>");
    private static final Pattern HTML_TAG = Pattern.compile("(?i)<\\s*/?\\s*[a-zA-Z][a-zA-Z0-9]*(?:\\s+[^<>]*?)?/?>");

    public static String convert(String raw){
        if(raw == null || raw.isBlank()) return "";
        List<String> replacements = new ArrayList<>();
        String text = raw.replace("\r\n", "\n").replace('\r', '\n');

        text = replaceInlineTags(text, replacements);
        text = protectHtmlTag(text, HTML_PRE, replacements, true);
        text = protectHtmlTag(text, HTML_CODE, replacements, false);
        text = protectHtmlBreaks(text, replacements);
        text = replaceHtmlLinks(text);

        text = HTML_COMMENT.matcher(text).replaceAll("");
        text = text.replaceAll("(?i)</?p\\s*>", "\n\n");
        text = text.replaceAll("(?i)</?(?:ul|ol)\\s*>", "\n\n");
        text = text.replaceAll("(?i)<li\\s*>", "\n- ");
        text = text.replaceAll("(?i)</li\\s*>", "\n");
        text = text.replaceAll("(?i)<\\s*(?:b|strong)\\s*>", "**");
        text = text.replaceAll("(?i)<\\s*/\\s*(?:b|strong)\\s*>", "**");
        text = text.replaceAll("(?i)<\\s*(?:i|em)\\s*>", "*");
        text = text.replaceAll("(?i)<\\s*/\\s*(?:i|em)\\s*>", "*");
        text = HTML_TAG.matcher(text).replaceAll("");
        text = text.replace("&nbsp;", " ");

        String joined = joinLines(text);
        return restore(joined, replacements).strip();
    }

    private static String replaceInlineTags(String text, List<String> replacements){
        StringBuilder out = new StringBuilder();
        int index = 0;
        while(index < text.length()){
            int start = text.indexOf("{@", index);
            if(start < 0){
                out.append(text, index, text.length());
                break;
            }
            out.append(text, index, start);
            int close = findClosingBrace(text, start + 2);
            if(close < 0){
                out.append(text, start, text.length());
                break;
            }
            String body = text.substring(start + 2, close);
            int ws = firstWhitespace(body);
            String tag = ws < 0 ? body : body.substring(0, ws);
            String content = ws < 0 ? "" : body.substring(ws + 1).strip();
            switch(tag){
                case "code" -> out.append(token(replacements, Markdown.inlineCode(content.replaceAll("\\s+", " ")), false));
                case "literal" -> out.append(token(replacements, escapeHtml(content), false));
                case "link", "linkplain" -> out.append(token(replacements, linkLabel(content), false));
                case "value" -> out.append(token(replacements, linkLabel(content), false));
                case "inheritDoc" -> {
                    // no useful text to add in a class/field comment
                }
                default -> {
                    if(!content.isEmpty()) out.append(content);
                }
            }
            index = close + 1;
        }
        return out.toString();
    }

    private static String linkLabel(String content){
        String value = content.trim();
        if(value.isEmpty()) return "";
        int ws = firstWhitespace(value);
        String target = ws < 0 ? value : value.substring(0, ws);
        String label = ws < 0 ? "" : value.substring(ws + 1).strip();
        if(!label.isEmpty()) return label;

        int hash = target.indexOf('#');
        if(hash >= 0){
            String member = target.substring(hash + 1);
            if(!member.isEmpty()) return member;
            return target.substring(0, hash);
        }
        int dot = target.lastIndexOf('.');
        return dot >= 0 ? target.substring(dot + 1) : target;
    }

    private static String escapeHtml(String value){
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static int firstWhitespace(String value){
        for(int i = 0; i < value.length(); i++){
            if(Character.isWhitespace(value.charAt(i))) return i;
        }
        return -1;
    }

    private static int findClosingBrace(String text, int start){
        int depth = 1;
        for(int i = start; i < text.length(); i++){
            char c = text.charAt(i);
            if(c == '{') depth++;
            else if(c == '}'){
                depth--;
                if(depth == 0) return i;
            }
        }
        return -1;
    }

    private static String token(List<String> replacements, String value, boolean block){
        int index = replacements.size();
        replacements.add(value);
        return (block ? BLOCK_TOKEN : INLINE_TOKEN) + Integer.toString(index) + TOKEN_END;
    }

    private static String restore(String text, List<String> replacements){
        String result = text;
        for(int i = replacements.size() - 1; i >= 0; i--){
            String value = replacements.get(i);
            result = result.replace(tokenString(i, false), value);
            result = result.replace(tokenString(i, true), value);
        }
        return result;
    }

    private static String tokenString(int index, boolean block){
        return (block ? BLOCK_TOKEN : INLINE_TOKEN) + Integer.toString(index) + TOKEN_END;
    }

    private static String protectHtmlTag(String text, Pattern pattern, List<String> replacements, boolean block){
        Matcher matcher = pattern.matcher(text);
        StringBuilder out = new StringBuilder();
        while(matcher.find()){
            String body = matcher.group(1);
            String value = block
                ? fencedCode(body)
                : Markdown.inlineCode(body.replaceAll("\\s+", " ").trim());
            String placeholder = token(replacements, value, block);
            if(block) placeholder = "\n\n" + placeholder + "\n\n";
            matcher.appendReplacement(out, Matcher.quoteReplacement(placeholder));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String fencedCode(String text){
        String value = text.replace("\r\n", "\n").replace('\r', '\n').strip();
        int maxRun = 0;
        int run = 0;
        for(int i = 0; i < value.length(); i++){
            if(value.charAt(i) == '`'){
                run++;
                maxRun = Math.max(maxRun, run);
            }else{
                run = 0;
            }
        }
        String fence = "`".repeat(Math.max(3, maxRun + 1));
        return fence + "\n" + value + "\n" + fence;
    }

    private static String protectHtmlBreaks(String text, List<String> replacements){
        Matcher matcher = HTML_BR.matcher(text);
        StringBuilder out = new StringBuilder();
        while(matcher.find()){
            matcher.appendReplacement(out, Matcher.quoteReplacement(token(replacements, "<br>", false)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String replaceHtmlLinks(String text){
        Matcher matcher = HTML_LINK.matcher(text);
        StringBuilder out = new StringBuilder();
        while(matcher.find()){
            String href = matcher.group(1);
            String label = matcher.group(2);
            matcher.appendReplacement(out, Matcher.quoteReplacement("[" + label + "](" + href + ")"));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String joinLines(String text){
        List<String> blocks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        for(String rawLine : text.split("\n", -1)){
            String line = rawLine.strip();
            if(line.isEmpty()){
                flushParagraph(blocks, paragraph);
                continue;
            }
            boolean block = line.startsWith("- ") || line.startsWith("@")
                || line.startsWith("```") || line.charAt(0) == BLOCK_TOKEN;
            if(block){
                flushParagraph(blocks, paragraph);
                blocks.add(line);
            }else{
                if(paragraph.length() > 0) paragraph.append(' ');
                paragraph.append(line);
            }
        }
        flushParagraph(blocks, paragraph);

        StringBuilder out = new StringBuilder();
        for(int i = 0; i < blocks.size(); i++){
            if(i > 0){
                String previous = blocks.get(i - 1);
                String current = blocks.get(i);
                boolean bothBlocks = (previous.startsWith("- ") || previous.startsWith("@"))
                    && (current.startsWith("- ") || current.startsWith("@"));
                out.append(bothBlocks ? "\n" : "\n\n");
            }
            out.append(blocks.get(i));
        }
        return out.toString();
    }

    private static void flushParagraph(List<String> blocks, StringBuilder paragraph){
        if(paragraph.length() > 0){
            blocks.add(paragraph.toString());
            paragraph.setLength(0);
        }
    }
}
