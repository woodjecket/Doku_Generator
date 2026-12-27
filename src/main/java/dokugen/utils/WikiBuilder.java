package dokugen.utils;

import arc.struct.ObjectMap.*;
import arc.struct.*;
import mindustry.world.meta.*;

import java.util.*;

import static dokugen.utils.Utils.*;

public class WikiBuilder{
    private LinkedHashMap<Stat, String> map = new LinkedHashMap<>();
    private StringBuilder stringBuilder = new StringBuilder();
    /** Production time period in ticks. Used for crafters. **/
    public float timePeriod = -1;

    public WikiBuilder add(Stat stat, String value, StatUnit unit){
        map.put(stat, value + unit.localized());
        return this;
    }

    public WikiBuilder add(Stat stat, Number value, StatUnit unit){
        map.put(stat, value + unit.localized());
        return this;
    }

    public WikiBuilder add(Stat stat, String value){
        map.put(stat, value);
        return this;
    }

    public WikiBuilder add(Stat stat, Number value){
        map.put(stat, value.toString());
        return this;
    }

    public WikiBuilder add(Stat stat, boolean bool){
        map.put(stat, bool ? "是" : "否");
        return this;
    }

    public WikiBuilder remove(Stat stat){
        map.remove(stat);
        return this;
    }

    public WikiBuilder append(String str){
        stringBuilder.append(str);
        return this;
    }

    public String toString(){
        StringBuilder sb = new StringBuilder(stringBuilder);
        OrderedMap<StatCat, OrderedMap<Stat, String>> resultMap = new OrderedMap<>();
        map.forEach((k, v) -> {
            if(resultMap.get(k.category) == null) resultMap.put(k.category, new OrderedMap<>());
            resultMap.get(k.category).put(k, v);
        });
        resultMap.orderedKeys().sort();
        resultMap.values().forEach(m -> m.orderedKeys().sort());
        for(Entry<StatCat, OrderedMap<Stat, String>> entry : resultMap){
            sb.append(h3s("StatCat", entry.key.localized()));
            if(!entry.value.isEmpty()){
                sb.append("{| class=\"wikitable\"\n");
                for(Entry<Stat, String> stringEntry : entry.value){
                    sb.append(tl(stringEntry.key, stringEntry.value));
                }
                sb.append("|}\n");
            }
        }
        return sb.toString();
    }


}
