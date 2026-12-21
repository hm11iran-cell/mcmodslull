import dev.pipboy.pixelated.fx.HackDirector;
import dev.pipboy.pixelated.fx.HackDirector.*;
import java.util.*;
public class T { static int f=0; static void ck(boolean o,String m){ if(!o){f++;System.out.println("FAIL "+m);} }
 static HackDirector mk(List<Event> ev,boolean fx,boolean reduced,int overload){ var d=new HackDirector(7,ev::add); d.configure(20,60,overload,fx,reduced); return d; }
 static void run(HackDirector d,long ms){ for(long t=0;t<ms;t+=50) d.tick(50); }
 public static void main(String[] a){
  var ev=new ArrayList<Event>(); var d=mk(ev,true,false,5);
  run(d,19_000); ck(ev.isEmpty(),"no glitch before 20 s");
  run(d,45_000); ck(ev.contains(Event.GLITCH),"idle glitch within 20-60 s");
  long g=ev.stream().filter(e->e==Event.GLITCH).count(); ck(g>=1&&g<=3,"glitch count sane "+g);
  // glitch length 200-500 ms
  var d2=mk(new ArrayList<>(),true,false,0); int on=0,maxRun=0,cur=0; for(int i=0;i<2400;i++){ d2.tick(50); if(d2.glitch()>0){cur++;maxRun=Math.max(maxRun,cur);} else cur=0; }
  ck(maxRun*50<=550&&maxRun>=4,"glitch lasts 200-500 ms: run "+maxRun*50);
  // overload at 5 min
  ev.clear(); d=mk(ev,true,false,5); run(d,5*60_000+500); ck(d.phase()==Phase.DEGRADED,"degraded at 5 min "+d.phase());
  run(d,30_000); ck(d.phase()==Phase.STREAMS&&ev.contains(Event.STREAMS_START),"streams after 30 s");
  ck(d.streams()>0.29,"streams visible");
  run(d,30_500); ck(d.phase()==Phase.COMPROMISED&&ev.contains(Event.COMPROMISED),"compromised after 60 s "+d.phase());
  ck(d.inputLocked()&&d.compromised(),"tabs locked"); ck(d.streams()==1f,"full streams");
  // reboot
  ck(d.pressReboot(),"reboot accepted"); ck(ev.contains(Event.REBOOT_PRESS),"press event"); ck(!d.pressReboot(),"double press ignored");
  run(d,300); ck(d.smackProgress()>0&&d.smackProgress()<1,"fist travelling");
  run(d,400); ck(ev.contains(Event.SMACK),"smack event"); 
  boolean sawFlash=false,sawShake=false; for(int i=0;i<10;i++){ d.tick(50); sawFlash|=d.flash()>0; sawShake|=d.shakePixels()>0; } ck(sawFlash&&sawShake,"flash and shake");
  run(d,2000); ck(d.phase()==Phase.NORMAL&&ev.contains(Event.REBOOT_DONE),"back to normal "+d.phase()); ck(d.openMs()<2000,"timer reset "+d.openMs()); ck(!d.inputLocked(),"unlocked");
  // overload 0 = never
  d=mk(new ArrayList<>(),true,false,0); run(d,20*60_000); ck(d.phase()==Phase.NORMAL,"never degrades when 0");
  // accessible: no glitches, banner at overload, no flash/shake, no smack animation
  ev.clear(); d=mk(ev,false,false,1); run(d,59_000); ck(ev.isEmpty()&&d.glitch()==0,"no glitches when effects off");
  run(d,1_500); ck(d.phase()==Phase.COMPROMISED&&d.plain(),"plain banner "+d.phase()); ck(d.streams()==0f,"no streams");
  d.pressReboot(); boolean fl=false; for(int i=0;i<30;i++){ d.tick(50); fl|=d.flash()>0||d.shakePixels()>0; } ck(!fl,"no flash or shake in accessible mode");
  run(d,1500); ck(d.phase()==Phase.NORMAL,"accessible reboot completes");
  d=mk(new ArrayList<>(),true,true,1); run(d,61_000); ck(d.plain()&&d.phase()==Phase.COMPROMISED,"reduced motion acts accessible");
  // manual reset (UI closed) 
  d=mk(new ArrayList<>(),true,false,5); run(d,5*60_000+1000); d.reset(); ck(d.phase()==Phase.NORMAL&&d.openMs()==0,"close resets");
  System.out.println(f==0?"ALL PASSED":f+" FAILED"); } }
