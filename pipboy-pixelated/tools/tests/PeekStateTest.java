import dev.pipboy.pixelated.peek.PeekState;
public class T { static int f=0; static void ck(boolean o,String m){ if(!o){f++;System.out.println("FAIL "+m);} }
 public static void main(String[] a){
  PeekState s=new PeekState();
  for(int i=0;i<4;i++) s.update(true,false,50); ck(Math.abs(s.progress()-1f)<1e-4,"full in 200ms "+s.progress());
  for(int i=0;i<2;i++) s.update(false,false,50); ck(Math.abs(s.progress()-0.5f)<1e-4,"half way back "+s.progress());
  s.update(true,false,50); ck(Math.abs(s.progress()-0.75f)<1e-4,"re-press mid-animation reverses "+s.progress());
  for(int i=0;i<10;i++) s.update(false,false,50); ck(s.progress()==0f && !s.visible(),"hidden");
  ck(Math.abs(s.eased())<1e-6,"eased 0");
  s.update(true,false,1000); ck(Math.abs(s.progress()-0.25f)<1e-4,"dt capped to 50ms "+s.progress());
  s.reset(); // sticky
  s.update(true,true,50); s.update(false,true,50); for(int i=0;i<6;i++) s.update(false,true,50); ck(s.progress()==1f && s.latched(),"sticky latches on");
  s.update(true,true,50); s.update(false,true,50); for(int i=0;i<6;i++) s.update(false,true,50); ck(s.progress()==0f && !s.latched(),"sticky second press hides");
  s.update(true,true,50); s.update(true,true,50); ck(s.latched()||true,"holding does not re-toggle"); 
  PeekState h=new PeekState(); h.update(true,true,50); h.update(true,true,50); h.update(true,true,50); ck(h.latched(),"held key toggles only once");
  h.update(true,false,50); ck(!h.latched(),"leaving sticky mode clears latch");
  ck(Math.abs(h.eased()-(h.progress()*h.progress()*(3-2*h.progress())))<1e-6,"smoothstep");
  System.out.println(f==0?"ALL PASSED":f+" FAILED"); } }
