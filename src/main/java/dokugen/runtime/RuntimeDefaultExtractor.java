package dokugen.runtime;

import arc.*;
import arc.graphics.*;
import arc.mock.*;
import arc.util.*;
import dokugen.utils.MockScene;
import mindustry.*;
import mindustry.core.*;
import mindustry.graphics.*;
import mindustry.net.*;

import java.io.BufferedWriter;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Child-process entry point for reading initialized field values from a Mindustry jar.
 * It is compiled against the old bundled jar for API compatibility but runs with the
 * freshly built jar on its classpath.
 */
public final class RuntimeDefaultExtractor{
    private RuntimeDefaultExtractor(){}

    public static void main(String[] args) throws Exception{
        if(args.length != 2){
            throw new IllegalArgumentException("usage: RuntimeDefaultExtractor <type-list> <output-tsv>");
        }
        List<String> types = Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8)
            .stream().map(String::strip).filter(s -> !s.isEmpty()).toList();
        Path output = Path.of(args[1]);

        bootHeadlessMindustry();

        try(BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)){
            for(String fqn : types){
                extractType(fqn, writer);
            }
        }
    }

    /** Mirrors the old tool's mock bootstrap; no display or real assets are required. */
    private static void bootHeadlessMindustry(){
        Core.settings = new MockSettings();
        Core.app = new MockApplication();
        Core.files = new MockFiles();
        Core.audio = new MockAudio();
        Core.graphics = new MockGraphics();
        Core.input = new MockInput();
        Core.settings.setAppName("Mindustry");
        if(!Core.files.local("locales").exists()){
            Core.files.local("locales").writeString("zh_CN");
        }

        ArcNativesLoader.load();
        Version.enabled = false;
        Vars.headless = true;
        Vars.loadSettings();
        Vars.init();

        Vars.content.createBaseContent();
        Vars.content.createModContent();
        Vars.world = new World();
        Vars.logic = new Logic();
        Vars.content.init();
        Vars.state = new GameState();
        Vars.net = new Net(null);

        Colors.put("accent", Pal.accent);
        Colors.put("stat", Pal.accent);
        Colors.put("health", Pal.health);

        MockScene.init();
        Vars.content.load();
        Vars.content.loadColors();
        Vars.bases.load();
    }

    private static void extractType(String fqn, BufferedWriter writer) throws Exception{
        Class<?> clazz;
        try{
            clazz = Class.forName(fqn);
        }catch(Throwable ignored){
            return;
        }
        int modifiers = clazz.getModifiers();
        if(clazz.isInterface() || Modifier.isAbstract(modifiers)) return;

        Object instance;
        try{
            instance = instantiate(clazz);
        }catch(Throwable ignored){
            return;
        }
        if(instance == null) return;

        for(Field field : clazz.getDeclaredFields()){
            if(Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
            try{
                field.setAccessible(true);
                Object value = field.get(instance);
                String formatted = format(value);
                if(formatted == null) continue;
                String encoded = Base64.getEncoder().encodeToString(formatted.getBytes(StandardCharsets.UTF_8));
                writer.write(fqn);
                writer.write('\t');
                writer.write(field.getName());
                writer.write('\t');
                writer.write(encoded);
                writer.newLine();
            }catch(Throwable ignored){
            }
        }
    }

    private static Object instantiate(Class<?> clazz) throws Exception{
        try{
            Constructor<?> constructor = clazz.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        }catch(NoSuchMethodException ignored){
        }
        try{
            Constructor<?> constructor = clazz.getDeclaredConstructor(String.class);
            constructor.setAccessible(true);
            return constructor.newInstance(clazz.getSimpleName());
        }catch(NoSuchMethodException ignored){
            return null;
        }
    }

    /** Returns null when the value should fall back to the source initializer. */
    private static String format(Object value){
        if(value == null) return null;
        if(value instanceof CharSequence || value instanceof Number || value instanceof Boolean || value instanceof Character){
            return String.valueOf(value);
        }
        if(value instanceof Enum<?> e) return e.name();
        Class<?> clazz = value.getClass();
        if(clazz.isArray()){
            List<String> elements = new ArrayList<>();
            int length = Array.getLength(value);
            for(int i = 0; i < length; i++){
                elements.add(elementDisplay(Array.get(value, i)));
            }
            return "[" + String.join(", ", elements) + "]";
        }
        if(value instanceof Iterable<?> iterable){
            List<String> elements = new ArrayList<>();
            for(Object element : iterable){
                elements.add(elementDisplay(element));
            }
            return "[" + String.join(", ", elements) + "]";
        }
        String name = clazz.getName();
        if(name.equals("arc.graphics.Color") || name.equals("arc.math.geom.Vec2")){
            return String.valueOf(value);
        }
        return null;
    }

    private static String elementDisplay(Object value){
        if(value == null) return "null";
        if(value instanceof Enum<?> e) return e.name();
        return String.valueOf(value);
    }
}
