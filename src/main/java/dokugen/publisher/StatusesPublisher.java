package dokugen.publisher;

import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.type.*;
import mindustry.world.meta.*;

import static dokugen.utils.Utils.*;

public class StatusesPublisher{

    public void publish(){
        var cet = Vars.content.statusEffects().select(s->!s.isHidden());

        String text = getText(cet);

        for(var e : cet){
            new StatusPublisher(e).publish();
        }

    }

    private String getText(Seq<StatusEffect> cet){
        return h2("状态效果") +
        table4(cet, "状态效果");
    }


    public record StatusPublisher(StatusEffect statusEffect){

        public void publish(){

            String text = getText();

        }

        private String getText(){
            StringBuilder sb = new StringBuilder();
            sb.append(Strings.format("[[File:@.png]]<br>\n<br>\n", getSpriteName(statusEffect)));
            sb.append(h2("统计信息"));

            sb.append(h3s("StatCat", "基础"));
            sb.append(Strings.format("""
            {| class="wikitable"
            |-
            |@||@
            |-
            |@||@
            |-
            |@||@
            |-
            |@||@
            |-
            |@||@
            """,
            Stat.damageMultiplier.localized(), percent(statusEffect.damageMultiplier),
            Stat.healthMultiplier.localized(), percent(statusEffect.healthMultiplier),
            Stat.speedMultiplier.localized(), percent(statusEffect.speedMultiplier),
            Stat.reloadMultiplier.localized(), percent(statusEffect.reloadMultiplier),
            Stat.buildSpeedMultiplier.localized(), percent(statusEffect.buildSpeedMultiplier)));

            if(statusEffect.damage != 0) sb.append("|-\n");
            if(statusEffect.damage > 0) sb.append(Strings.format("|@||@/s", Stat.damage.localized(), statusEffect.damage * 60));
            if(statusEffect.damage < 0) sb.append(Strings.format("|@||@/s", Stat.healing.localized(), -statusEffect.damage * 60));
            if(statusEffect.damage != 0) sb.append("\n");

            boolean noReacts = true;

            if(!statusEffect.opposites.isEmpty()){
                sb.append("|-\n");
                sb.append("|").append(Stat.opposites.localized());
                sb.append("\n|");
                for(var e : statusEffect.opposites.toSeq().sort()){
                    sb.append(contentLink(e, ContentSize.middle)).append("<br>");
                    //stats.add(Stat.opposites, e.emoji() + "" + e);
                }
                sb.append("\n");
            }

            if(statusEffect.reactive){
                var other = Vars.content.statusEffects().find(f -> f.affinities.contains(statusEffect));
                if(other != null && other.transitionDamage > 0){
                    //stats.add(Stat.reactive, other.emoji() + other + " / [accent]" + (int)other.transitionDamage + "[lightgray] " + Stat.damage.localized());
                    sb.append("|-\n");
                    sb.append("|").append(Stat.reactive.localized());
                    sb.append("\n|");
                    sb.append(contentLink(other, ContentSize.middle)).append(" / ").append((int)other.transitionDamage).append(Stat.damage.localized());
                    sb.append("\n");
                    noReacts = false;
                }
            }

            //don't list affinities *and* reactions, as that would be redundant
            if(noReacts){
                if(!statusEffect.affinities.isEmpty()){
                    sb.append("|-\n");
                    sb.append("|").append(Stat.affinities.localized());
                    sb.append("\n|");
                    for(var e : statusEffect.affinities.toSeq().sort()){
                        sb.append(contentLink(e, ContentSize.middle));
                        //stats.add(Stat.affinities, e.emoji() + "" + e);
                    }
                    if(statusEffect.transitionDamage != 0){
                        sb.append("/").append((int)statusEffect.transitionDamage).append(Stat.damage.localized());
                        //stats.add(Stat.affinities, "/ [accent]" + (int)transitionDamage + " " + Stat.damage.localized());
                    }
                    sb.append("\n");
                }
            }

            sb.append("|}\n");
            return sb.toString();

        }


    }


}
