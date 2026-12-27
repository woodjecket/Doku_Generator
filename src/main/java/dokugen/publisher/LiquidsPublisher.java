package dokugen.publisher;

import arc.graphics.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.type.*;

import static dokugen.utils.Utils.*;

public class LiquidsPublisher{

    public void publish(){
        var cet = Vars.content.liquids();

        String text = getText(cet);

        for(var liquid : cet){
            new LiquidPublisher(liquid).publish();
        }

    }

    private String getText(Seq<Liquid> cet){
        return h2("流体") +
        table4(cet, "流体");
    }


    public record LiquidPublisher(Liquid liquid){

        public void publish(){

            String text = getText();

        }

        private String getText(){
            StringBuilder sb = new StringBuilder();
            sb.append(Strings.format("[[File:@.png]]<br>\n<br>\n", getSpriteName(liquid)));
            sb.append(h2("统计信息"));

            sb.append(h3s("StatCat", "用途"));
            if(liquid.description != null) sb.append(liquid.description).append("<br>\n");
            if(liquid.details != null) sb.append("''").append(liquid.details).append("''<br>\n");

            sb.append(h3s("StatCat", "基础"));
            sb.append(Strings.format("""
            {| class="wikitable"
            |-
            |爆炸性||@
            |-
            |燃烧性||@
            |-
            |热容量||@
            |-
            |粘度||@
            |-
            |温度||@
            |}
            """, percent(liquid.explosiveness),
            percent(liquid.flammability),
            percent(liquid.heatCapacity),
            percent(liquid.viscosity),
            percent(liquid.temperature)
            ));

            sb.append(h3s("StatCat", "附加信息"));
            sb.append(Strings.format("""
            {| class="wikitable"
            |-
            |颜色||{{颜色链接|颜色=@}}
            |-
            |内部名称||@
            |-
            |逻辑键值||@
            |-
            |ID||@
            |-
            |状态||@
            |-
            |状态效果||@
            |-
            |沸点||@
            """, liquid.color,
            liquid.name,
            "@" + liquid.name,
            liquid.id,
            liquid.gas ? "气体" : "液体",
            contentLink(liquid.effect,ContentSize.middle),
            liquid.boilPoint
            ));
            if(!liquid.lightColor.equals(Color.clear)){
                sb.append("|-\n");
                sb.append("|发光颜色||{{颜色链接|颜色=").append(liquid.lightColor).append("}}\n");
            }
            if(liquid.barColor != null){
                sb.append("|-\n");
                sb.append("|面板颜色||{{颜色链接|颜色=").append(liquid.barColor).append("}}\n");
            }
            if(!liquid.gasColor.equals(Color.lightGray)){
                sb.append("|-\n");
                sb.append("|气体颜色||{{颜色链接|颜色=").append(liquid.gasColor).append("}}\n");
            }

            sb.append("|}\n");
            return sb.toString();

        }


    }


}
