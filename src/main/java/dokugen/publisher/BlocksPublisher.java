package dokugen.publisher;

import arc.func.*;
import arc.scene.ui.*;
import arc.scene.ui.layout.*;
import arc.struct.*;
import arc.struct.ObjectMap.*;
import arc.util.*;
import com.github.javaparser.*;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import dokugen.utils.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.ctype.*;
import mindustry.type.*;
import mindustry.world.*;
import mindustry.world.blocks.*;
import mindustry.world.blocks.defense.turrets.*;
import mindustry.world.blocks.environment.*;
import mindustry.world.blocks.legacy.*;
import mindustry.world.blocks.production.*;
import mindustry.world.consumers.*;
import mindustry.world.meta.*;

import java.io.*;
import java.util.*;

import static dokugen.utils.Utils.*;
import static mindustry.Vars.*;


public class BlocksPublisher{
    public static JavaParser parser = new JavaParser();
    private static Map<Category, String> categoryTr = ofLinked(
    Category.turret, "炮塔",
    Category.production, "开采",
    Category.distribution, "物流",
    Category.liquid, "流体",
    Category.power, "电力",
    Category.defense, "防御",
    Category.crafting, "制造",
    Category.units, "单位",
    Category.effect, "杂项",
    Category.logic, "逻辑"
    );


    public void publish(){
        for(Category category : categoryTr.keySet()){
            new BlockGroupPublisher(category).publish();
        }
    }

    private String getText(){
        StringBuilder sb = new StringBuilder();
        for(String value : categoryTr.values()){
            sb.append("* [[").append(value).append("类]]\n");
        }
        return sb.toString();
    }

    public record BlockGroupPublisher(Category group){

        public void publish(){
            var cet = Vars.content.blocks().select(b -> b.category == group);

            //Special for `distribution`, it contains all blocks that don't has a category
            if(group == Category.distribution){
                cet.removeAll(b -> b instanceof Floor || b instanceof Prop || b instanceof ConstructBlock || b instanceof LegacyBlock || b instanceof TreeBlock || b instanceof Cliff || b instanceof TallBlock);
            }

            var serpuloCet = cet.select(b -> Arrays.stream(b.requirements).noneMatch(itemStack ->
            false));
            var erekirCet = cet.select(b -> Arrays.stream(b.requirements).noneMatch(itemStack ->
            false));
            var bothCet = serpuloCet.select(erekirCet::contains);
            serpuloCet.removeAll(bothCet);
            erekirCet.removeAll(bothCet);

            for(Block block : cet){
                new BlockPublisher(block).publish();
            }

        }

        public String localizedName(){
            return categoryTr.get(group);
        }


        private String getText(Seq<Block> serpuloCet, Seq<Block> erekirCet, Seq<Block> bothCet){
            StringBuilder sb = new StringBuilder();
            sb.append(h2("赛普罗"));
            sb.append(table4(serpuloCet, localizedName() + "类（赛普罗）"));
            if(!bothCet.isEmpty()){
                sb.append(h2("共有"));
                sb.append(table4(bothCet, localizedName() + "类（共有）"));
            }
            if(!erekirCet.isEmpty()){
                sb.append(h2("埃里克尔"));
                sb.append(table4(erekirCet, localizedName() + "类（埃里克尔）"));
            }
            return sb.toString();
        }

        public record BlockPublisher(Block b){
            public static ObjectMap<Class<? extends Block>, Cons2<WikiBuilder, Block>> blockMap = new ObjectMap<>();
            public static ObjectMap<Class<? extends Consume>, Cons2<WikiBuilder, Consume>> consumeMap = new ObjectMap<>();

            static{
                //region turret
                block(BaseTurret.class, (e, b) -> {
                    e.add(Stat.shootRange, b.range / tilesize, StatUnit.blocks);
                });
                block(ReloadTurret.class, (e, b) -> {
                    if(b.coolant != null){
                        e.remove(Stat.booster);
                        e.add(Stat.booster, Utils.boosters(b.reload, b.coolant.amount, b.coolantMultiplier, true, l -> l.coolant && b.consumesLiquid(l)));
                    }
                });
                block(Turret.class, (e, b) -> {
                    e.add(Stat.inaccuracy, (int)b.inaccuracy, StatUnit.degrees);
                    e.add(Stat.reload, 60f / (b.reload) * b.shoot.shots, StatUnit.perSecond);
                    e.add(Stat.targetsAir, b.targetAir);
                    e.add(Stat.targetsGround, b.targetGround);
                    if(b.ammoPerShot != 1) e.add(Stat.ammoUse, b.ammoPerShot, StatUnit.perShot);
                    if(b.heatRequirement > 0) e.add(Stat.input, b.heatRequirement, StatUnit.heatUnits);
                });
                block(ItemTurret.class, (e, b) -> {
                    e.remove(Stat.itemCapacity);
                    e.add(Stat.ammo, ammo(b.ammoTypes, 0, false));
                });
                block(LiquidTurret.class, (e, b) -> {
                    e.add(Stat.ammo, ammo(b.ammoTypes, 0, false));
                });
                block(LaserTurret.class, (e, b) -> {
                    e.remove(Stat.booster);
                    e.add(Stat.input, Utils.boosters(b.reload, b.coolant.amount, b.coolantMultiplier, false, b::consumesLiquid));
                });
                block(PayloadAmmoTurret.class, (e, b) -> {
                    e.remove(Stat.itemCapacity);
                    e.add(Stat.ammo, ammo(b.ammoTypes, 0, true));
                });
                block(TractorBeamTurret.class, (e, b) -> {
                    e.add(Stat.targetsAir, b.targetAir);
                    e.add(Stat.targetsGround, b.targetGround);
                    if(b.damage > 0.0F){
                        e.add(Stat.damage, b.damage * 60.0F, StatUnit.perSecond);
                    }
                });
                block(PowerTurret.class, (e, b) -> {
                    e.add(Stat.ammo, Utils.ammo(ObjectMap.of(b, b.shootType), 0, false));
                });
                block(PointDefenseTurret.class, (e, b) -> {
                    e.add(Stat.reload, 60.0F / b.reload, StatUnit.perSecond);
                });
                block(ContinuousTurret.class, (e, b) -> {
                    e.add(Stat.ammo, Utils.ammo(ObjectMap.of(b, b.shootType), 0, false));
                    e.remove(Stat.reload);
                    e.remove(Stat.inaccuracy);
                });
                block(ContinuousLiquidTurret.class, (e, b) -> {
                    e.remove(Stat.ammo);
                    e.add(Stat.ammo, Utils.number(b.liquidConsumed * 60.0F, StatUnit.perSecond, true));
                    e.add(Stat.ammo, Utils.ammo(b.ammoTypes, 0, false));
                });
                //endregion
                block(Drill.class, (e, b) -> {
                    e.add(Stat.drillTier, Utils.drillables(b.drillTime, b.hardnessDrillMultiplier, b.size * b.size, b.drillMultipliers, w -> w instanceof Floor f && !f.wallOre && f.itemDrop != null &&
                    f.itemDrop.hardness <= b.tier && f.itemDrop != b.blockedItem && (indexer.isBlockPresent(f) || state.isMenu())));

                    e.add(Stat.drillSpeed, 60f / b.drillTime * b.size * b.size, StatUnit.itemsSecond);

                    if(b.liquidBoostIntensity != 1 && b.findConsumer(f -> f instanceof ConsumeLiquidBase) instanceof ConsumeLiquidBase consBase){
                        e.remove(Stat.booster);
                        e.add(Stat.booster,
                        Utils.speedBoosters("{0}" + StatUnit.timesSpeed.localized(),
                        consBase.amount,
                        b.liquidBoostIntensity * b.liquidBoostIntensity, false, b::consumesLiquid)
                        );
                    }
                });
                block(GenericCrafter.class, (e, b) -> {
                    e.timePeriod = b.craftTime;
                    if(b.hasItems && b.itemCapacity > 0 || b.outputItems != null){
                        e.add(Stat.productionTime, b.craftTime / 60.0F, StatUnit.seconds);
                    }

                    if(b.outputItems != null){
                        e.add(Stat.output, Utils.itemStacks(b.craftTime, b.outputItems));
                    }

                    if(b.outputLiquids != null){
                        e.add(Stat.output, Utils.liquids(1.0F, b.outputLiquids));
                    }
                });
                block(AttributeCrafter.class, (e, b) -> {
                    e.append("谁来救救我");
                });
                block(HeatCrafter.class, (e, b) -> {
                    e.add(Stat.input, b.heatRequirement, StatUnit.heatUnits);
                    e.add(Stat.maxEfficiency, (int)(b.maxEfficiency * 100f), StatUnit.percent);
                });
                block(Pump.class, (e, b) -> {
                    e.add(Stat.output, 60f * b.pumpAmount * b.size * b.size, StatUnit.liquidSecond);
                });
                block(Separator.class, (e, b) -> {
                    e.timePeriod = b.craftTime;
                    e.add(Stat.output, Utils.items(item -> Structs.contains(b.results, i -> i.item == item)));
                    e.add(Stat.productionTime, b.craftTime / 60f, StatUnit.seconds);
                });
                block(BeamDrill.class, (e, b) -> {
                    e.add(Stat.drillTier, Utils.drillables(b.drillTime, 0f, b.size, b.drillMultipliers, w -> (w instanceof Floor f && f.wallOre && f.itemDrop != null && f.itemDrop.hardness <= b.tier) || (w instanceof StaticWall wall && w.itemDrop != null && wall.itemDrop.hardness <= b.tier)));

                    e.add(Stat.drillSpeed, 60f / b.drillTime * b.size, StatUnit.itemsSecond);

                    if(b.optionalBoostIntensity != 1 && b.findConsumer(f -> f instanceof ConsumeLiquidBase && f.booster) instanceof ConsumeLiquidBase consBase){
                        e.remove(Stat.booster);
                        e.add(Stat.booster,
                        Utils.speedBoosters("{0}" + StatUnit.timesSpeed.localized(),
                        consBase.amount, b.optionalBoostIntensity, false,
                        l -> (b.consumesLiquid(l) && (b.findConsumer(f -> f instanceof ConsumeLiquid).booster || ((ConsumeLiquid)b.findConsumer(f -> f instanceof ConsumeLiquid)).liquid != l)))
                        );
                    }
                });
                block(SolidPump.class, (e, b) -> {
                    e.append("已阅，这个写完我大概要过劳死了");
                });
                block(Fracker.class, (e, b) -> {
                    e.timePeriod = b.itemUseTime;
                    e.add(Stat.productionTime, b.itemUseTime / 60.0F, StatUnit.seconds);
                });
            }

            private static <E extends Block> void block(Class<E> clazz, Cons2<WikiBuilder, E> cons2){
                blockMap.put(clazz, (Cons2<WikiBuilder, Block>)cons2);
            }

            private static <E extends Consume> void consume(Class<E> clazz, Cons2<WikiBuilder, E> cons2){
                consumeMap.put(clazz, (Cons2<WikiBuilder, Consume>)cons2);
            }

            public void publish(){
                String text = Strings.stripColors(getText().replace("[negstat]", ""));
            }

            private String getText(){
                //region Basic stat
                WikiBuilder sb = new WikiBuilder();
                sb.append(Strings.format("[[File:@.png]]<br>\n<br>\n", getSpriteName(b)));
                sb.append(h2("统计信息"));

                sb.append(h3s("StatCat", "用途"));
                if(b.description != null) sb.append(b.description).append("<br>\n");
                if(b.details != null) sb.append("''").append(b.details).append("''<br>\n");


                sb.add(Stat.size, Strings.format("@x@", b.size, b.size));

                if(b.synthetic()){
                    //stats.add(Stat.health, health, StatUnit.none);
                    sb.add(Stat.health, b.health);
                    if(b.armor > 0){
                        //stats.add(Stat.armor, armor, StatUnit.none);
                        sb.add(Stat.armor, b.armor);
                    }
                }

                if(b.canBeBuilt() && b.requirements.length > 0){
                    //stats.add(Stat.buildTime, buildCost / 60, StatUnit.seconds);
                    //sb.add(Stat.buildTime, b.buildCost / 60, StatUnit.seconds);
                    //stats.add(Stat.buildCost, StatValues.items(false, requirements));
                    sb.add(Stat.buildCost, itemStacks(false, b.requirements));
                }

                if(b.instantTransfer){
                    sb.add(Stat.maxConsecutive, 2, StatUnit.none);
                }

                //Note: Power stats are added by the consumers.
                if(b.hasLiquids) sb.add(Stat.liquidCapacity, b.liquidCapacity, StatUnit.liquidUnits);
                if(b.hasItems && b.itemCapacity > 0) sb.add(Stat.itemCapacity, b.itemCapacity, StatUnit.items);

                //endregion
                for(var c : b.consumers){
                    var clazz = c.getClass();
                    consumeMap.get(clazz, (ign, ignore) -> {
                    }).get(sb, c);
                    while((clazz = (Class<? extends Consume>)clazz.getSuperclass()) != Consume.class){
                        consumeMap.get(clazz, (ign, ignore) -> {
                        }).get(sb, c);
                    }
                }

                var clazz = b.getClass();
                var classes = new Seq<Class<?>>();
                classes.add(clazz);
                while((clazz = (Class<? extends Block>)clazz.getSuperclass()) != Block.class){
                    classes.add(clazz);
                }
                classes.reverse().forEach(c -> blockMap.get((Class<? extends Block>)c, (ign, ignore) -> {
                }).get(sb, b));

                {
                    //Fucking auto stat
                    //Blessing upon me
                    for(Entry<StatCat, OrderedMap<Stat, Seq<StatValue>>> e : b.stats.toMap()){
                        for(Entry<Stat, Seq<StatValue>> e2 : e.value){
                            if(e2.value.size == 1){
                                var table = new Table();
                                e2.value.get(0).display(table);
                                if(table.getCells().get(0).get() instanceof Label l){
                                    var str = l.getText().toString();
                                    sb.add(e2.key, str);
                                }
                            }
                        }
                    }
                }

                return sb.toString();
            }
        }
    }
}