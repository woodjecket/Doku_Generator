package dokugen.source;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavadocMarkdownTest{
    @Test
    void convertsInlineTagsAndBasicHtml(){
        String raw = """
            Hides this label. If you used {@link #show(Player)} previously, call {@link #hide()}! <b>bold</b> and <code>code</code> and {@code foo} plus {@literal <x>}.
            second line.
            """;
        String expected = "Hides this label. If you used show(Player) previously, call hide()! **bold** and `code` and `foo` plus &lt;x&gt;. second line.";
        assertEquals(expected, JavadocMarkdown.convert(raw));
    }

    @Test
    void protectsInlineCodeFromHtmlConversion(){
        assertEquals("`<b>not bold</b>`", JavadocMarkdown.convert("{@code <b>not bold</b>}"));
        assertEquals("`a*b*`", JavadocMarkdown.convert("<code>a*b*</code>"));
    }

    @Test
    void convertsListsAndParagraphs(){
        assertEquals("Intro\n\n- One\n- Two\n\nOutro",
            JavadocMarkdown.convert("Intro<ul><li>One</li><li>Two</li></ul>Outro"));
        assertEquals("a\n\nb", JavadocMarkdown.convert("a<p>b</p>"));
    }

    @Test
    void keepsHtmlLineBreaks(){
        assertEquals("a<br>b", JavadocMarkdown.convert("a<br/>b"));
        assertEquals("a<br>b", JavadocMarkdown.convert("a<BR>b"));
    }

    @Test
    void convertsHtmlLinks(){
        assertEquals("See [example](https://example.com).",
            JavadocMarkdown.convert("See <a href=\"https://example.com\">example</a>."));
    }

    @Test
    void doesNotLeaveInternalPlaceholders(){
        String converted = JavadocMarkdown.convert("Use {@code foo} and {@link Bar#baz}.");
        assertFalse(converted.contains("\u0001"));
        assertFalse(converted.contains("\u0002"));
        assertFalse(converted.contains("\u0003"));
        assertTrue(converted.contains("`foo`"));
        assertTrue(converted.contains("baz"));
    }

    @Test
    void cleansCommentMarkers(){
        String raw = """
            /**
             * First line.
             *
             * Second line.
             */
            """;
        assertEquals("First line.\n\nSecond line.", JavadocText.raw(raw));
    }
}
