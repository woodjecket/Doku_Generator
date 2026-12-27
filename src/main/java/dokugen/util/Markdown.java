package dokugen.util;

/** Shared Markdown escaping helpers. */
public final class Markdown{
    private Markdown(){}

    /** Wraps arbitrary text in an inline code span, choosing a safe backtick fence. */
    public static String inlineCode(String text){
        if(text == null) return "";
        String value = text.replace("\r\n", "\n").replace('\r', '\n').replace('\n', ' ');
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
        String fence = "`".repeat(maxRun + 1);
        boolean pad = value.startsWith("`") || value.endsWith("`") || value.startsWith(" ") || value.endsWith(" ");
        return pad ? fence + " " + value + " " + fence : fence + value + fence;
    }

    /** Makes text safe for a Markdown table cell. */
    public static String tableCell(String text){
        if(text == null) return "";
        return text.replace("\r\n", "\n").replace('\r', '\n')
            .replace("|", "\\|")
            .replace("\n", "<br>");
    }

    /** GitHub-style-ish anchor, deterministic for ASCII Java type names. */
    public static String anchor(String value){
        String normalized = value == null ? "" : value.toLowerCase(java.util.Locale.ROOT);
        return normalized.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }
}
