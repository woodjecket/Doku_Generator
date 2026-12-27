package dokugen.publisher;

import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.type.*;

public class MapPublisher{
    public void publish(){
        StringBuilder sb = new StringBuilder();
        Planet serpulo = Planets.serpulo;
        var sSectors = Vars.content.sectors().select(s -> s.planet == serpulo);
        for(var sector : sSectors){
            sb.append(Strings.format("=== @ ===", sector.localizedName));

            sb.append("<div class=\"mdtMain\">\n" +
            "<div class=\"mdtHome\">\n" +
            "<div class=\"mdtPanel mdtHomeSection\">\n" +
            "<h2 class=\"mdtFoldHeading\" style=\"margin:0 0 8px 0;\">波次<span class=\"mdtFold\"></span></h2>\n" +
            "{| class=\"mdtSideTable\"");

            var map = sector.generator.map;
            var spawns = map.rules().spawns;
            for(int i = 0; i < sector.captureWave; i++){
                sb.append("|波次" + i + "：");
                int finalI = i;
                var number = spawns.map(s -> s.getSpawned(finalI));
            }
        }
    }
}
