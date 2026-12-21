import dev.pipboy.pixelated.enchant.AnvilPlanner;
import java.util.*;
public class T {
  static int f=0; static void ck(boolean ok,String m){ if(!ok){f++;System.out.println("FAIL "+m);} }
  public static void main(String[] a){
    ck(AnvilPlanner.xpForLevel(5)==55,"xp5"); ck(AnvilPlanner.xpForLevel(16)==352,"xp16");
    ck(AnvilPlanner.xpForLevel(30)==1395,"xp30");
    var one=AnvilPlanner.plan("Pickaxe",0,List.of(new AnvilPlanner.Want("Efficiency",5,1)));
    ck(one.steps().size()==1 && one.maxStep()==5,"single "+one);
    // four books on a fresh item, anvil cost 2 each (mult 1)
    var w=new ArrayList<AnvilPlanner.Want>();
    for(String n:new String[]{"Mending","Unbreaking","Efficiency","Fortune"}) w.add(new AnvilPlanner.Want(n,3,2));
    var p=AnvilPlanner.plan("Pickaxe",0,w);
    ck(p.steps().size()==4,"4 steps "+p.steps().size());
    // naive sequential order costs more at the end than the planner's maximum
    int naive=0,pen=0,max=0; for(int i=0;i<4;i++){int c=pen+3; max=Math.max(max,c); naive+=c; pen=pen*2+1;}
    ck(p.maxStep()<=max && p.totalLevels()<=naive,"beats naive "+p.maxStep()+" "+p.totalLevels()+" vs "+max+" "+naive);
    // too expensive: heavy penalty item
    var bad=AnvilPlanner.plan("Sword",35,List.of(new AnvilPlanner.Want("Sharpness",5,1)));
    ck(bad.tooExpensive(),"too expensive");
    var none=AnvilPlanner.plan("X",0,List.of()); ck(none.steps().isEmpty(),"empty");
    long t=System.nanoTime(); var big=new ArrayList<AnvilPlanner.Want>(); for(int i=0;i<8;i++) big.add(new AnvilPlanner.Want("E"+i,2+i%3,1+i%4));
    var pb=AnvilPlanner.plan("Chestplate",0,big); double ms=(System.nanoTime()-t)/1e6;
    ck(pb.steps().size()==8,"8 steps"); ck(ms<2000,"fast "+ms);
    System.out.println(f==0?"ALL PASSED ("+ms+" ms for 8)":f+" FAILED"); p.steps().forEach(System.out::println);
  }
}
