package dokugen.utils;

import arc.*;
import arc.func.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.ctype.*;
import mindustry.entities.bullet.*;
import mindustry.type.*;
import mindustry.type.weapons.*;
import mindustry.ui.*;
import mindustry.world.*;
import mindustry.world.blocks.defense.turrets.*;
import mindustry.world.meta.*;

import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

import static dokugen.publisher.UnitsPublisher.genNames;
import static mindustry.Vars.*;

public class Utils{
    public static void write(File file, String content){
        try{
            BufferedWriter writer = new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8, false));
            writer.write(content);
            writer.close();
        }catch(IOException e){
            throw new RuntimeException(e);
        }
    }

    public static String readString(File file){
        try{
            return readString(new BufferedReader(new FileReader(file)));
        }catch(FileNotFoundException e){
            try{
                file.createNewFile();
                return "";
            }catch(IOException ex){
                throw new RuntimeException(ex);
            }
        }
    }

    public static String readString(BufferedReader reader){
        try{
            String l;
            StringBuilder result = new StringBuilder();
            result.append(reader.readLine());
            while((l = reader.readLine()) != null){
                result.append("\n");
                result.append(l);
            }
            return result.toString();
        }catch(IOException e){
            throw new RuntimeException(e);
        }
    }

    public static String percent(Number num){
        return "<span class=StatCat> " + (int)(num.floatValue() * 100f) + "% </span>";
    }

    public static String h2(String h){
        return "== " + h + " ==\n";
    }

    public static String h2s(String clazz, String h){
        return "<h2 class=" + clazz + ">" + h + "</h2>\n";
    }

    public static String h3s(String clazz, String h){
        return "<h3 class=" + clazz + ">" + h + "</h3>\n";
    }

    public static String capitalize(String string){
        return Pattern.compile("^.").matcher(string).replaceFirst(m -> m.group().toUpperCase());
    }

    public static String contentLink(UnlockableContent content, ContentSize size){
        // No `|` exists
        //Fuck you mediawiki template!!!
        return Strings.format("[[文件:@|@x@像素|link=@]][[@]]", capitalize(getSpriteName(content)) + ".png", size.size, size.size, content.localizedName, content.localizedName);
    }

    public static String getSpriteName(UnlockableContent content){
        if(content instanceof Item || content instanceof Liquid){
            //向前兼容
            return content.getContentType().name() + "-" + content.name;
        }
        return content.getContentType().name() + "-" + content.name + "-ui";

    }

    public static <T extends UnlockableContent> String table4(Iterable<T> contents, String title){
        StringBuilder sb = new StringBuilder();
        sb.append(Strings.format("""
        {| class="wikitable"
        |+ @
        """, title));
        int column = 0;
        for(var content : contents){
            var link = contentLink(content, ContentSize.middle);
            sb.append("| ").append(link).append("\n");
            column += 1;
            if(column == 4){
                column = 0;
                sb.append("|-\n");
            }
        }
        sb.append("|}\n");
        return sb.toString();
    }

    public static <K, V> LinkedHashMap<K, V> ofLinked(Object... objects){
        var linked = new LinkedHashMap<K, V>();
        for(int i = 0; i < objects.length; i += 2){
            linked.put((K)objects[i], (V)objects[i + 1]);
        }
        return linked;
    }

    public static String tl(String s1, String s2){
        return Strings.format("""
        |-
        |@||@
        """, s1, s2);
    }

    public static String tl(Stat s1, Object s2){
        return tl(s1.localized(), s2.toString());
    }

    public static String tl(Stat s1, Object s2, StatUnit s3){
        return tl(s1.localized(), s2.toString() + s3.localized());
    }

    public static String itemStacks(boolean shwoName, ItemStack[] reqs){
        StringBuilder sb = new StringBuilder();
        for(ItemStack stack : reqs){
            sb.append(itemStack(shwoName, stack)).append("<br>");
        }
        return sb.toString();
    }

    public static String itemStack(boolean shwoName, ItemStack stack){
        return "<span class=item-stack style=\"float:none\">" + (shwoName ? contentLink(stack.item, ContentSize.middle) : Strings.format("[[File:@.png]]", getSpriteName(stack.item))) +
        "x" + stack.amount + "</span>";
    }

    public static String itemStack(boolean shwoName, ItemStack stack, float timePeriod){
        return new StringBuilder("<span class=item-stack style=\"float:none\">").append(shwoName ? contentLink(stack.item, ContentSize.middle) : Strings.format("[[File:@.png]]", getSpriteName(stack.item)))
        .append("x").append(stack.amount).append(" " + Strings.autoFixed(stack.amount / (timePeriod / 60f), 2) + StatUnit.perSecond.localized() + " </span>").toString();
    }

    public static String itemStacks(float timePeriod, ItemStack... reqs){
        StringBuilder sb = new StringBuilder();
        for(ItemStack stack : reqs){
            sb.append(itemStack(true, stack, timePeriod));
        }
        return sb.toString();
    }

    public static String liquids(float timePeriod, LiquidStack... stacks){
        return liquids(timePeriod, true, stacks);
    }

    public static String liquids(float timePeriod, boolean perSecond, LiquidStack... stacks){
        StringBuilder sb = new StringBuilder();
        for(LiquidStack stack : stacks){
            sb.append(liquid(timePeriod, true, perSecond, stack));
        }
        return sb.toString();

    }

    public static String liquid(float timePeriod, boolean shwoName, boolean perSecond, LiquidStack stack){
        return "<span class=liquid-stack style=\"float:none\">" + (shwoName ? contentLink(stack.liquid, ContentSize.middle) : Strings.format("[[File:@.png]]", getSpriteName(stack.liquid))) +
        "x" + stack.amount + "</span>";
    }

    public static String items(Boolf<Item> filter){
        return items(-1, filter);
    }

    public static String items(float timePeriod, Boolf<Item> filter){
        StringBuilder sb = new StringBuilder();
        Seq<Item> list = content.items().select(i -> filter.get(i) && i.unlockedNow() && !i.isHidden());

        for(int i = 0; i < list.size; i++){
            Item item = list.get(i);

            sb.append(timePeriod <= 0 ? contentLink(item,ContentSize.middle) :"我还没到这呢");

            if(i != list.size - 1){
                sb.append("/");
            }
        }
        return sb.toString();
    }

    public static String drillables(float drillTime, float drillMultiplier, float size, ObjectFloatMap<Item> multipliers, Boolf<Block> filter){
        StringBuilder sb = new StringBuilder();
        for(Block block : Vars.content.blocks()){
            if(!filter.get(block)) continue;
            sb.append("<div>").append(Strings.format("[[File:@.png]]", getSpriteName(block))).append(contentLink(block.itemDrop, ContentSize.middle)).append("</div><br>");
            if(multipliers != null){
                String s = Strings.autoFixed(60f / (Math.max(drillTime + drillMultiplier * block.itemDrop.hardness, drillTime) / multipliers.get(block.itemDrop, 1f)) * size, 2) + StatUnit.perSecond.localized();
                sb.append(s);
            }
        }

        return sb.toString();
    }

    public static String fixValue(float value){
        return Strings.autoFixed(value, 2);
    }

    private static StringBuilder sep(StringBuilder stringBuilder, String text){
        return stringBuilder.append(text).append("<br>");
    }

    //for AmmoListValue
    private static String ammoStat(float val){
        return (val > 0 ? "[stat]+" : "[negstat]") + Strings.autoFixed(val, 1);
    }

    public static <T extends UnlockableContent> String ammo(ObjectMap<T, BulletType> map, int indent, boolean showUnit){
        StringBuilder sb = new StringBuilder();

        var orderedKeys = map.keys().toSeq();
        orderedKeys.sort();

        for(T t : orderedKeys){
            boolean notCompact = (!(t instanceof UnitType) || showUnit) && indent <= 0;

            BulletType type = map.get(t);

            if(type.spawnUnit != null && type.spawnUnit.weapons.size > 0){
                sb.append(ammo(ObjectMap.of(t, type.spawnUnit.weapons.first().bullet), indent, false));
                continue;
            }
            sb.append("<div class=ammo>");
            {
                //no point in displaying unit icon twice
                if(notCompact && !(t instanceof Turret)){
                    sb.append(contentLink(t, ContentSize.middle));
                    sb.append("<br>");
                }

                if(type.damage > 0 && (type.collides || type.splashDamage <= 0)){
                    if(type.continuousDamage() > 0){
                        sb.append(Core.bundle.format("bullet.damage", type.continuousDamage())).append(" ").append(StatUnit.perSecond.localized());
                    }else{
                        sb.append(Core.bundle.format("bullet.damage", type.damage));
                    }
                }

                if(type.buildingDamageMultiplier != 1){
                    int val = (int)(type.buildingDamageMultiplier * 100 - 100);
                    sep(sb, Core.bundle.format("bullet.buildingdamage", ammoStat(val)));
                }

                if(type.rangeChange != 0 && notCompact){
                    sep(sb, Core.bundle.format("bullet.range", ammoStat(type.rangeChange / tilesize)));
                }

                if(type.splashDamage > 0){
                    sep(sb, Core.bundle.format("bullet.splashdamage", (int)type.splashDamage, Strings.fixed(type.splashDamageRadius / tilesize, 1)));
                }

                if(notCompact && !Mathf.equal(type.ammoMultiplier, 1f) && type.displayAmmoMultiplier && (!(t instanceof Turret turret) || turret.displayAmmoMultiplier)){
                    sep(sb, Core.bundle.format("bullet.multiplier", (int)type.ammoMultiplier));
                }

                if(notCompact && !Mathf.equal(type.reloadMultiplier, 1f)){
                    int val = (int)(type.reloadMultiplier * 100 - 100);
                    sep(sb, Core.bundle.format("bullet.reload", ammoStat(val)));
                }

                if(type.knockback > 0){
                    sep(sb, Core.bundle.format("bullet.knockback", Strings.autoFixed(type.knockback, 2)));
                }

                if(type.healPercent > 0f){
                    sep(sb, Core.bundle.format("bullet.healpercent", Strings.autoFixed(type.healPercent, 2)));
                }

                if(type.healAmount > 0f){
                    sep(sb, Core.bundle.format("bullet.healamount", Strings.autoFixed(type.healAmount, 2)));
                }

                if(type.pierce || type.pierceCap != -1){
                    sep(sb, type.pierceCap == -1 ? Core.bundle.get("bullet.infinitepierce") : Core.bundle.format("bullet.pierce", type.pierceCap));
                }

                if(type.incendAmount > 0){
                    sep(sb, Core.bundle.get("bullet.incendiary"));
                }

                if(type.homingPower > 0.01f){
                    sep(sb, Core.bundle.get("bullet.homing"));
                }

                if(type.lightning > 0){
                    sep(sb, Core.bundle.format("bullet.lightning", type.lightning, type.lightningDamage < 0 ? type.damage : type.lightningDamage));
                }

                if(type.pierceArmor){
                    sep(sb, Core.bundle.get("bullet.armorpierce"));
                }

                if(type.suppressionRange > 0){
                    sep(sb, Core.bundle.format("bullet.suppression", Strings.autoFixed(type.suppressionDuration / 60f, 2), Strings.fixed(type.suppressionRange / tilesize, 1)));
                }

                if(type.status != StatusEffects.none){
                    sep(sb, contentLink(type.status, ContentSize.middle) + (type.status.reactive ? "" : "[lightgray] ~ [stat]" + ((int)(type.statusDuration / 60f)) + "[lightgray] " + Core.bundle.get("unit.seconds")));
                }

                if(type.intervalBullet != null){
                    sb.append(Core.bundle.format("bullet.interval", Strings.autoFixed(type.intervalBullets / type.bulletInterval * 60, 2)));

                    sb.append("<br>");
                    sb.append("<div class=interval>");

                    sb.append(ammo(ObjectMap.of(t, type.intervalBullet), indent + 1, false));

                    sb.append("<br>");
                    sb.append("</div>");
                }

                if(type.fragBullet != null){
                    sb.append(Core.bundle.format("bullet.frags", type.fragBullets));

                    sb.append("<br>");
                    sb.append("<div class=frag>");

                    sb.append(ammo(ObjectMap.of(t, type.fragBullet), indent + 1, false));

                    sb.append("</div>");
                    sb.append("<br>");
                }
            }
            sb.append("<br>");
            sb.append("</div>");

        }
        return sb.toString();
    }

    public static String number(float value, StatUnit unit, boolean merge){

        String l1 = (unit.icon == null ? "" : icon(unit) + " ") + fixValue(value);
        String l2 = (unit.space ? " " : "") + unit.localized();
        if(merge){
            return l1 + l2;
        }else{
            return l1 + "<br>" + l2;
        }

    }

    public static String speedBoosters(String unit, float amount, float speed, boolean strength, Boolf<Liquid> filter){
        StringBuilder sb = new StringBuilder();

        for(Liquid liquid : content.liquids()){
            if(!filter.get(liquid)) continue;
            sb.append("<div class=speed-booster>");

            sb.append(contentLink(liquid, ContentSize.middle)).append("<br>");
            sb.append((Strings.autoFixed(amount * 60f, 2) + StatUnit.perSecond.localized())).append("<br>");


            if(speed != Float.MAX_VALUE)
                sb.append(unit.replace("{0}", "[stat]" + Strings.autoFixed(speed * (strength ? liquid.heatCapacity : 1f) + (strength ? 1f : 0f), 2) + "[lightgray]<br>"));


            sb.append("</div>");
        }

        sb.append("<br>");
        return sb.toString();
    }


    private static String icon(StatUnit unit){

        return "";
    }

    public static String weapons(UnitType unit, Seq<Weapon> weapons){
        StringBuilder sb = new StringBuilder();
        for(int i = 0; i < weapons.size; i++){
            Weapon weapon = weapons.get(i);
            if(weapon.flipSprite || !weapon.hasStats(unit)){
                //flipped weapons are not given stats
                continue;
            }
            String name = null;

            if(unit == UnitTypes.disrupt){
                //Only disrupts' weapon is previewed. Unfortunately, it's in unit/weapon
                name = weapon.name + "-preview";
            }else if(genNames.contains(weapon.name + "-outline")){
                //They are in generated
                name = weapon.name + "-outline";
            }else if(genNames.contains(weapon.name)){
                name = weapon.name;
            }
            if(weapon.showStatSprite){
                sb.append(Strings.format("[[文件:@|48x48像素]]", name + ".png")).append("<br>");
            }
            sb.append(weapon(weapon, unit));

        }
        return sb.toString();
    }

    private static String weapon(Weapon weapon, UnitType u){
        StringBuilder sb = new StringBuilder("<div class=weapon>");
        if(weapon instanceof RepairBeamWeapon){

            sb.append("[lightgray]").append(Stat.repairSpeed.localized()).append(": ").append(weapon.mirror ? "2x " : "").append("[white]").append((int)(((RepairBeamWeapon)weapon).repairSpeed * 60)).append(" ").append(StatUnit.perSecond.localized()).append("<br>");
            ;
        }else{
            if(weapon.inaccuracy > 0){
                sb.append("[lightgray]").append(Stat.inaccuracy.localized()).append(": [white]").append((int)weapon.inaccuracy).append(" ").append(StatUnit.degrees.localized()).append("<br>");
            }
            if(!weapon.alwaysContinuous && weapon.reload > 0){
                sb.append("[lightgray]").append(Stat.reload.localized()).append(": ").append(weapon.mirror ? "2x " : "").append("[white]").append(Strings.autoFixed(60f / weapon.reload * weapon.shoot.shots, 2)).append(" ").append(StatUnit.perSecond.localized()).append("<br>");
            }

            sb.append(ammo(ObjectMap.of(u, weapon.bullet), 0, false));
        }
        sb.append("</div>");
        return sb.toString();
    }

    public static String boosters(float reload, float maxUsed, float multiplier, boolean baseReload, Boolf<Liquid> filter){
        StringBuilder sb = new StringBuilder();
        for(Liquid liquid : content.liquids()){
            if(!filter.get(liquid)) continue;
            sb.append("<div class=booster>");
            sb.append(contentLink(liquid, ContentSize.middle)).append("<br>");
            sb.append((Strings.autoFixed(maxUsed * 60f, 2) + StatUnit.perSecond.localized())).append("<br>");

            float reloadRate = (baseReload ? 1f : 0f) + maxUsed * multiplier * liquid.heatCapacity;
            float standardReload = baseReload ? reload : reload / (maxUsed * multiplier * 0.4f);
            float result = standardReload / (reload / reloadRate);
            sb.append(Core.bundle.format("bullet.reload", Strings.autoFixed(result * 100, 2))).append("<br>");
        }
        return sb.toString();
    }

    public enum ContentSize{
        small(12),
        middle(22),
        large(48);
        public final int size;

        ContentSize(int i){
            size = i;
        }
    }

}
