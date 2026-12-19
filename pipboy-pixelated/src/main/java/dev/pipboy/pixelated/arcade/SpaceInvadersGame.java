package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** STAR DEFENDER: original formation shooter with bounded projectiles and deterministic wave pacing. */
public final class SpaceInvadersGame extends ArcadeGame {
    private static final int COLS=8, ROWS=4, ALIENS=COLS*ROWS, SHOTS=8, ENEMY_SHOTS=6;
    private final int[] ax=new int[ALIENS], ay=new int[ALIENS];
    private final boolean[] alive=new boolean[ALIENS];
    private final int[] sx=new int[SHOTS], sy=new int[SHOTS];
    private final boolean[] shot=new boolean[SHOTS];
    private final int[] ex=new int[ENEMY_SHOTS], ey=new int[ENEMY_SHOTS];
    private final boolean[] enemyShot=new boolean[ENEMY_SHOTS];
    private int playerX, direction, ticks, wave, fireCooldown, enemyFire;
    private boolean barrier=true;

    public SpaceInvadersGame() {
        super("space_invaders", "STAR DEFENDER", "Defend the relay from incoming formations. Clear each wave and protect your ship.", 2, Icon.WARNING,
                "LEFT/RIGHT or A/D moves your ship.", "SPACE fires a bounded pulse projectile.", "Break every formation before an enemy reaches your line.", "Defensive barrier absorbs one enemy hit per wave.");
        reset();
    }

    @Override public void reset() {
        playerX=W/2-8; direction=1; ticks=0; wave=1; score=0; lives=3; over=false; barrier=true;
        java.util.Arrays.fill(shot,false); java.util.Arrays.fill(enemyShot,false); spawnWave();
    }

    private void spawnWave() {
        java.util.Arrays.fill(alive,true);
        for(int r=0;r<ROWS;r++) for(int col=0;col<COLS;col++){int i=r*COLS+col;ax[i]=30+col*28;ay[i]=24+r*20;}
        direction=1; enemyFire=0; barrier=true;
    }

    @Override public int stepMs(){return 40;}
    @Override public void onKey(int key) {
        if(key==InputConstants.KEY_SPACE && fireCooldown==0 && !over) {
            for(int i=0;i<SHOTS;i++) if(!shot[i]){shot[i]=true;sx[i]=playerX+7;sy[i]=H-24;fireCooldown=5;sfxBlip=true;break;}
        }
    }

    @Override public void step() {
        if(over)return;
        ticks++; if(fireCooldown>0)fireCooldown--;
        if(left)playerX=Math.max(4,playerX-4); if(right)playerX=Math.min(W-20,playerX+4);
        for(int i=0;i<SHOTS;i++) if(shot[i]) {
            sy[i]-=7; if(sy[i]<4){shot[i]=false;continue;}
            for(int a=0;a<ALIENS;a++) if(alive[a] && sx[i]>=ax[a] && sx[i]<=ax[a]+13 && sy[i]>=ay[a] && sy[i]<=ay[a]+9) {
                alive[a]=false;shot[i]=false;score+=10+(ROWS-(a/COLS))*2;sfxBlip2=true;break;
            }
        }
        int min=999,max=-999;
        for(int i=0;i<ALIENS;i++)if(alive[i]){min=Math.min(min,ax[i]);max=Math.max(max,ax[i]+13);}
        if(max>=W-8 || min<=8){direction=-direction;for(int i=0;i<ALIENS;i++)if(alive[i])ay[i]+=7;}
        int move=Math.min(4,1+wave/3);
        for(int i=0;i<ALIENS;i++)if(alive[i]){ax[i]+=direction*move;if(ay[i]>=H-48){over=true;sfxOver=true;return;}}
        if(++enemyFire>=Math.max(8,24-wave*2)){
            enemyFire=0;int pick=(ticks/7)%ALIENS;
            for(int n=0;n<ALIENS;n++){int i=(pick+n)%ALIENS;if(alive[i]){for(int j=0;j<ENEMY_SHOTS;j++)if(!enemyShot[j]){enemyShot[j]=true;ex[j]=ax[i]+6;ey[j]=ay[i]+10;break;}break;}}
        }
        for(int i=0;i<ENEMY_SHOTS;i++)if(enemyShot[i]){
            ey[i]+=4+Math.min(3,wave/2);
            if(ey[i]>=H-22 && ex[i]>=playerX && ex[i]<=playerX+16){
                enemyShot[i]=false;
                if(barrier){barrier=false;sfxBlip=true;}else{lives--;sfxOver=lives<=0;if(lives<=0){over=true;return;}playerX=W/2-8;}
            }
            if(ey[i]>H)enemyShot[i]=false;
        }
        boolean any=false;for(boolean a:alive)any|=a;
        if(!any){wave++;score+=100*wave;spawnWave();sfxBlip2=true;}
    }

    @Override public void render(Canvas c,int x,int y,long ms) {
        c.fill(x,y,W,H,Theme.BG);
        for(int i=0;i<34;i++){int sx=x+(i*47+11)%W,sy=y+(i*29+ticks/3)%H;c.px(sx,sy,Theme.C0);}
        for(int i=0;i<ALIENS;i++)if(alive[i]){
            int color=(i/COLS)==0?Theme.WARN:(i/COLS)==1?Theme.AMBER_CAUTION:Theme.C3;
            c.fill(x+ax[i]+3,y+ay[i],7,3,color);c.fill(x+ax[i],y+ay[i]+3,13,5,color);
            c.fill(x+ax[i]+2,y+ay[i]+8,3,2,color);c.fill(x+ax[i]+8,y+ay[i]+8,3,2,color);
        }
        for(int i=0;i<SHOTS;i++)if(shot[i])c.fill(x+sx[i],y+sy[i],2,7,Theme.HI);
        for(int i=0;i<ENEMY_SHOTS;i++)if(enemyShot[i])c.fill(x+ex[i],y+ey[i],3,6,Theme.WARN);
        int py=H-20;
        if(barrier){c.fill(x+playerX-3,y+py+12,22,2,Theme.C2);}
        c.fill(x+playerX+6,y+py,5,4,Theme.HI);c.fill(x+playerX+2,y+py+4,13,7,Theme.HI);
        c.fill(x+playerX,y+py+10,17,3,Theme.C3);
        c.text("WAVE "+wave+"  SCORE "+score+"  SHIPS "+lives,x+8,y+8,Theme.C3);
        c.outline(x,y,W,H,Theme.C1);
    }

    @Override public void preview(Canvas c,int x,int y,int w,int h,long ms){
        c.fill(x,y,w,h,Theme.BG);
        for(int r=0;r<3;r++)for(int col=0;col<6;col++){
            int xx=x+8+col*10+(int)(Math.sin(ms/260.0)*3),yy=y+5+r*9;
            c.fill(xx,yy,6,5,(r==0?Theme.WARN:r==1?Theme.AMBER_CAUTION:Theme.C3));
        }
        c.fill(x+w/2-4,y+h-10,8,6,Theme.HI);
        c.fill(x+w/2-1,y+h-14,2,4,Theme.C3);
    }
}