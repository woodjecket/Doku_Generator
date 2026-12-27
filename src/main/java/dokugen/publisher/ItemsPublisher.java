package dokugen.publisher;

import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.type.*;

import java.util.*;

import static dokugen.utils.Utils.*;

public class ItemsPublisher{

    public void publish(){
        var s = Items.serpuloItems.sort(Comparator.comparingInt(b -> Vars.content.items().indexOf(b)));
        var e = Items.erekirOnlyItems.sort(Comparator.comparingInt(b -> Vars.content.items().indexOf(b)));

        String text = getText(s, e);

        for(Item item : Vars.content.items()){
            new ItemPublisher(item).publish();
        }

    }

    private String getText(Seq<Item> s, Seq<Item> e){
        return h2("赛普罗") +
        table4(s, "赛普罗") +
        h2("埃里克尔") +
        table4(e, "埃里克尔");
    }

    public record ItemPublisher(Item item){

        public void publish(){

            String text = getText();

        }

        private String getText(){
            StringBuilder sb = new StringBuilder();
            sb.append(Strings.format("[[File:@.png]]<br>\n<br>\n",getSpriteName(item)));
            sb.append(h2("统计信息"));
            sb.append(h3s("StatCat","用途"));
            if(item.description!=null)sb.append(item.description).append("<br>\n");
            if(item.details!=null)sb.append("''").append(item.details).append("''<br>\n");
            sb.append(h3s("StatCat","基础"));
            sb.append(Strings.format("""
            {| class="wikitable"
            |-
            |爆炸性||@
            |-
            |燃烧性||@
            |-
            |放射性||@
            |-
            |放电性||@
            |}
            """, percent(item.explosiveness),
            percent(item.flammability),
            percent(item.radioactivity),
            percent(item.charge)
            ));
            return sb.toString();

        }
    }


}
