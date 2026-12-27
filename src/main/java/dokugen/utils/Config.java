package dokugen.utils;

import arc.Files.FileType;
import arc.files.Fi;

/**
 * Paths used by the legacy MediaWiki publishers and the headless runtime bootstrap.
 * None of these paths are hardcoded to a user home directory; they can be overridden
 * with system properties. The new Types generator has its own CLI paths and does not
 * depend on this class except through MockScene during runtime default extraction.
 */
public class Config{
    public static final Fi outDirectory = path("doku.out", "output");
    public static final Fi srcDirectory = path("doku.src", "../Mindustry/core/src");
    public static final Fi docsDirectory = path("doku.docs", "build/docs");
    public static final Fi uiDirectory = path("doku.ui", "../Mindustry/core/assets-raw/sprites_out/ui");
    public static final Fi imageDirectory = outDirectory.child("images");

    private static Fi path(String property, String fallback){
        return new Fi(System.getProperty(property, fallback), FileType.absolute);
    }
}
