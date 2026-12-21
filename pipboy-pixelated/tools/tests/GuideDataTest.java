import dev.pipboy.pixelated.guide.GuideData;
import java.util.*;
public class T {
  static int f=0; static void ck(boolean o,String m){ if(!o){f++;System.out.println("FAIL "+m);} }
  public static void main(String[] a){
    GuideData d=GuideData.load("en_us");
    ck(d.chapters.size()==18,"chapters "+d.chapters.size());
    Set<String> ids=new HashSet<>();
    Set<String> tabs=Set.of("items","ench","guide");
    for(var c:d.chapters){
      ck(ids.add(c.id),"dup id "+c.id); ck(!c.pages.isEmpty(),"empty "+c.id);
      for(var p:c.pages){ ck(!p.h.isEmpty(),"no heading "+c.id); ck(!p.p.isEmpty(),"no text "+c.id);
        ck(p.p.size()+p.b.size()<=8,"too long "+c.id);
        for(var l:p.links){ ck(tabs.contains(l.tab),"bad tab "+l.tab); ck(!l.label.isEmpty(),"no label");
          if(l.tab.equals("guide")) ck(d.indexOf(l.id)>=0,"dead guide link "+l.id);
          if(l.tab.equals("items")||l.tab.equals("ench")) ck(l.id.isEmpty()||l.id.startsWith("minecraft:"),"bad id "+l.id);} } }
    ck(d.search("dragon").contains(d.indexOf("dragon")),"search dragon");
    ck(d.search("zzzzqq").isEmpty(),"search none"); ck(d.search("").size()==18,"search all");
    ck(d.search("lapis bookshelves").contains(d.indexOf("enchant_brew")),"multi-word");
    ck(GuideData.load("xx_yy").chapters.size()==18,"fallback lang");
    System.out.println(f==0?"ALL PASSED":f+" FAILED");
  }
}
