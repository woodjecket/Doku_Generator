package dokugen.publisher;

import arc.*;
import arc.files.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import dokugen.utils.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.ctype.*;
import mindustry.entities.abilities.*;
import mindustry.gen.*;
import mindustry.type.*;
import mindustry.type.unit.*;
import mindustry.world.blocks.environment.*;
import mindustry.world.meta.*;

import static dokugen.utils.Utils.*;
import static mindustry.Vars.tilesize;

public class UnitsPublisher{
    public static final Seq<String> genNames = new Seq<>();
    private static final Fi gen = Config.srcDirectory.parent().child("assets-raw").child("sprites_out").child("generated");

    static{
        for(Fi fi : gen.list(".png")){
            genNames.add(fi.nameWithoutExtension());
        }
    }

    private int counter;
    //I love latum
    private Seq<UnitType> cet = Vars.content.units().select(u -> !u.hidden || u instanceof NeoplasmUnitType);
    private int[] swidths = {5,//GA
    5,//GS
    5,//CR
    5,//AA
    5,//AS
    5,//WA
    5,//WS
    3//SC
    };
    private int[] ewidths = {5,//TK
    5,//MC
    5,//SP
    2,//NP
    3,//EC
    };

    public void publish(){
        String text = getText(swidths, ewidths);

        for(var e : cet){
            new UnitPublisher(e).publish();
        }

    }

    private String genCette(){
        Seq<UnitType> cette = Vars.content.units().select(u -> u.hidden && !(u instanceof NeoplasmUnitType));
        StringBuilder sb = new StringBuilder();
        sb.append(Strings.format("""
        {| class="wikitable"
        |+ @
        """, "单位（内部）"));
        for(int i = 0; i < cette.size; i++){
            var unit = cette.get(i);
            var link = contentLink(unit, ContentSize.large);
            sb.append("| ").append(link).append("\n");
        }
        sb.append("|}\n");
        return sb.toString();
    }

    private String genTable(int[] widths, String title){
        StringBuilder sb = new StringBuilder();
        sb.append(Strings.format("""
        {| class="wikitable"
        |+ @
        """, title));
        for(int width : widths){
            for(int i = 0; i < width; i++){
                var unit = cet.get(counter);
                counter += 1;
                var link = contentLink(unit, ContentSize.large);
                sb.append("| ").append(link).append("\n");
            }
            for(int i = 0; i < 5 - width; i++){
                sb.append("| ").append("\n");
            }
            sb.append("|-\n");
        }
        sb.append("|}\n");

        return sb.toString();
    }

    private String getText(int[] swidths, int[] ewidths){
        StringBuilder sb = new StringBuilder();
        sb.append(h2("赛普罗"));
        sb.append(genTable(swidths, "单位（赛普罗）"));
        sb.append(h2("埃里克尔"));
        sb.append(genTable(ewidths, "单位（埃里克尔）"));
        //sb.append(genCette());
        return sb.toString();
    }

    private record UnitPublisher(UnitType unit){

        public void publish(){

            String text = getText();

        }

        private String getText(){
            StringBuilder sb = new StringBuilder();
            //It will be a battle here
            sb.append(Strings.format("[[File:@.png]]<br>\n<br>\n", getSpriteName(unit)));
            sb.append(h2("统计信息"));

            sb.append(h3s("StatCat", "用途"));
            if(unit.description != null) sb.append(unit.description).append("<br>\n");
            if(unit.details != null) sb.append("''").append(unit.details).append("''<br>\n");

            sb.append(h3s("StatCat", "基础"));
            sb.append("{| class=\"wikitable\"\n");
            sb.append(tl(Stat.health, unit.health));
            sb.append(tl(Stat.armor, unit.armor));
            sb.append(tl(Stat.speed, unit.speed * 60f / tilesize, StatUnit.tilesSecond));
            sb.append(tl(Stat.size, unit.hitSize / tilesize + " x " + unit.hitSize / tilesize, StatUnit.blocks));
            sb.append(tl(Stat.itemCapacity, unit.itemCapacity));
            sb.append(tl(Stat.range, (int)(unit.maxRange / tilesize), StatUnit.blocks));

            if(unit.abilities.any()){
                var unique = new ObjectSet<String>();

                for(Ability a : unit.abilities){
                    if(a.display && unique.add(a.localized())){
                        sb.append(tl(Stat.abilities, a.localized()));
                    }
                }
            }

            sb.append(tl(Stat.flying, unit.flying));

            if(!unit.flying){
                sb.append(tl(Stat.canBoost, unit.canBoost));
            }

            if(unit.mineTier >= 1){
                sb.append(tl(Stat.mineSpeed, unit.mineSpeed));
                sb.append(tl(Stat.mineTier, drillables(unit.mineSpeed, 1f, 1, null, b -> b.itemDrop != null && (b instanceof Floor f && (((f.wallOre && unit.mineWalls) || (!f.wallOre && unit.mineFloor))) || (!(b instanceof Floor) && unit.mineWalls)) && b.itemDrop.hardness <= unit.mineTier && (!b.playerUnmineable || Core.settings.getBool("doubletapmine")))));
            }

            if(unit.buildSpeed > 0){
                sb.append(tl(Stat.buildSpeed, unit.buildSpeed));
            }

            if(unit.sample instanceof Payloadc){
                String fixed = fixValue(Mathf.sqrt(unit.payloadCapacity / (tilesize * tilesize)));
                sb.append(tl(Stat.payloadCapacity, fixed + "x" + fixed, StatUnit.blocks));
            }

            var reqs = unit.getFirstRequirements();

            if(reqs != null){
                sb.append(tl(Stat.buildCost, itemStacks(true, reqs)));
            }

            if(unit.weapons.any()){
                sb.append(tl(Stat.weapons, weapons(unit, unit.weapons)));
            }

            if(unit.immunities.size > 0){
                var imm = unit.immunities.toSeq().sort();
                //it's redundant to list wet for naval units
                if(unit.naval){
                    imm.remove(StatusEffects.wet);
                }
                StringBuilder v = new StringBuilder();
                for(StatusEffect statusEffect : imm){
                    v.append(contentLink(statusEffect, ContentSize.middle)).append(" ");
                }
                sb.append(tl(Stat.immunities, v));
            }

            sb.append("|}\n");
            return Strings.stripColors(sb.toString());
        }

        ;
    }


}

