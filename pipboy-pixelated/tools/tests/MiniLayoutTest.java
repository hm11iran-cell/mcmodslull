import dev.pipboy.pixelated.mini.MiniLayout;
public class L { static int f=0; static void ck(boolean o,String m){ if(!o){f++;System.out.println("FAIL "+m);} }
 public static void main(String[] a){
  // 1920x1080 at gui scale 3 -> 640x360; inventory 176x166 centred
  int[] p=MiniLayout.place(640,360,232,97,176,166,false,false,false); ck(p!=null&&p[0]==232+176+6,"right default "+(p==null?"null":p[0]));
  p=MiniLayout.place(640,360,232,97,176,166,true,false,false); ck(p!=null&&p[0]==232-6-150,"left preferred");
  p=MiniLayout.place(640,360,232,97,176,166,true,true,false); ck(p!=null&&p[0]==232+176+6,"left busy flips right");
  p=MiniLayout.place(640,360,232,97,176,166,false,false,true); ck(p!=null&&p[0]==232-6-150,"right busy flips left");
  ck(MiniLayout.place(640,360,232,97,176,166,false,true,true)==null,"both busy hides");
  ck(MiniLayout.place(400,300,112,67,176,166,false,false,false)==null,"not enough room hides");
  p=MiniLayout.place(640,300,232,97,176,166,false,false,false); ck(p!=null&&p[1]+170+4<=300,"clamped to screen "+p[1]);
  ck(MiniLayout.place(640,150,232,0,176,166,false,false,false)==null,"too short hides");
  System.out.println(f==0?"ALL PASSED":f+" FAILED"); } }
