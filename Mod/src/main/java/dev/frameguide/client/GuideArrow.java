package dev.frameguide.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class GuideArrow {
    // Slim swept wings and a narrow spine. A small ridge down the middle
    // catches the light without widening the arrow when seen from behind.
    private static final float[][] EDGE={
        {0,.67f},{-.288f,.235f},{-.218f,.164f},{-.052f,.391f},
        {-.052f,-.582f},{0,-.625f},{.052f,-.582f},
        {.052f,.391f},{.218f,.164f},{.288f,.235f}
    };
    private static final float[] NECK={0,.46f}, END={0,-.58f};

    static void render(GuiGraphicsExtractor g,DeltaTracker timer){
        var m=Minecraft.getInstance();var route=FrameClient.route;
        if(route==null||m.player==null||m.level!=route.world()||!m.player.isAlive())return;
        var cam=m.gameRenderer.mainCamera();
        if(!cam.isInitialized())return;
        float pt=timer.getGameTimeDeltaPartialTick(false);
        Vec3 player=m.player.getPosition(pt);
        Vec3 delta=route.point().subtract(player);
        double horizontal=delta.horizontalDistance();
        int levels=levels(route.point().y,m.player.getBlockY());
        double bearing=Math.atan2(-delta.x,delta.z)-Math.toRadians(cam.yRot());
        var aim=angles(levels,horizontal,bearing);
        highlight(g,m,route);
        float bob=(float)Math.sin((m.player.tickCount+pt)*.135);
        float w=g.guiWidth(),h=g.guiHeight();
        float cx=w*.5f,cy=h*(.20f-.012f*bob),scale=h*.158f;
        if(!m.options.getCameraType().isFirstPerson()){
            Vec3 anchor=player.add(0,m.player.getBbHeight()+.78+bob*.065,0);
            Vec3 screen=m.gameRenderer.projectPointToScreen(anchor);
            double range=anchor.distanceTo(cam.position());
            if(inFront(m,anchor) && Double.isFinite(screen.x+screen.y)){
                cx=(float)((1+screen.x)*.5*w);
                cy=(float)((1-screen.y)*.5*h);
                double zoom=Math.tan(Math.toRadians(cam.getFov()*.5));
                scale=(float)Math.clamp(.96*h/(2*range*zoom),h*.095,h*.19);
            }
        }
        float padding=.74f*scale;
        cx=Math.clamp(cx,padding,w-padding);
        cy=Math.clamp(cy,padding,h-padding);
        var geometry=new HudMesh(g,80);
        var projection=new Projection(cx,cy,scale,(float)Math.sin(aim.turn),(float)Math.cos(aim.turn),
                (float)Math.sin(aim.depth),(float)Math.cos(aim.depth));
        mesh(projection,geometry);
        geometry.finish(g);
    }

    record Aim(double turn,double depth){}
    static int levels(double frameY,int playerBlockY){
        return (int)Math.floor(frameY)-playerBlockY;
    }
    static Aim angles(int levels,double horizontal,double bearing){
        // The label and arrow use exactly the same signed Y difference.
        // Forward only tips the compass up if both items share a block level.
        double pitch=Math.atan2(levels,horizontal);
        double side=Math.sin(bearing)*Math.cos(pitch);
        double forward=Math.cos(bearing)*Math.cos(pitch);
        double rise=levels==0?forward*Math.sin(Math.toRadians(7)):Math.sin(pitch);
        double depth=Math.atan2(-forward,Math.hypot(side,rise));
        return new Aim(-Math.atan2(side,rise),Math.clamp(depth,-1.02,1.02));
    }

    private static boolean inFront(Minecraft m,Vec3 point){
        var camera=m.gameRenderer.mainCamera();
        return camera.forwardVector().dot(point.subtract(camera.position()).toVector3f())>.1f;
    }
    private static Vec3 previous;
    private static int checkTick;
    private static Direction face;
    private static void highlight(GuiGraphicsExtractor g,Minecraft m,FrameClient.Route route){
        var camera=m.gameRenderer.mainCamera().position();
        if(route.point().distanceToSqr(camera)>1024||!inFront(m,route.point()))return;
        if(previous!=route.point() || m.player.tickCount-checkTick>=6){
            previous=route.point();checkTick=m.player.tickCount;face=null;
            for(var e:m.level.entitiesForRendering()){
                if(e instanceof net.minecraft.world.entity.decoration.ItemFrame f &&
                        f.position().distanceToSqr(route.point())<.005 && !f.getItem().isEmpty() &&
                        f.getItem().is(FrameClient.items.get(route.id()).icon().getItem())){
                    face=f.getDirection();break;
                }
            }
        }
        if(face==null)return;
        var center=route.point().add(face.getStepX()*.047,face.getStepY()*.047,face.getStepZ()*.047);
        // HUD draws after depth testing. Explicitly hide the frame outline
        // through walls, including when the third-person camera moves.
        if(m.level.clip(new ClipContext(camera,center,ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,m.player)).getType()!=HitResult.Type.MISS)return;
        var rotate=new Quaternionf().rotationTo(0,0,1,face.getStepX(),face.getStepY(),face.getStepZ());
        var outline=new HudMesh(g,32);
        for(int i=0;i<4;i++){
            float x=(i%2==0?1:-1),y=(i<2?1:-1);
            if(!line(g,m,outline,center,rotate,x*.416f,y*.416f,x*.228f,y*.39f))return;
            if(!line(g,m,outline,center,rotate,x*.416f,y*.39f,x*.39f,y*.228f))return;
        }
        outline.finish(g);
    }
    private static boolean line(GuiGraphicsExtractor g,Minecraft m,HudMesh mesh,Vec3 center,Quaternionf q,
                                float x,float y,float x2,float y2){
        for(int i=0;i<4;i++){
            Vector3f off=q.transform(new Vector3f((i==1||i==2)?x2:x,i>=2?y2:y,0));
            Vec3 world=center.add(off.x,off.y,off.z);
            if(!inFront(m,world))return false;
            var screen=m.gameRenderer.projectPointToScreen(world);
            mesh.put((float)((1+screen.x)*.5*g.guiWidth()),(float)((1-screen.y)*.5*g.guiHeight()),0xffffdf51);
        }
        return true;
    }
    record Projection(float x,float y,float size,float sin,float cos,float tilt,float flat){}
    private static void mesh(Projection p,HudMesh v){
        for(int i=0;i<EDGE.length;i++){
            int j=(i+1)%EDGE.length;
            int shade=i==0||i==9?0xffffbd38:0xffad580d;
            vertex(p,v,EDGE[i],-.04f,shade);vertex(p,v,EDGE[j],-.04f,shade);
            vertex(p,v,EDGE[j],.024f,shade);vertex(p,v,EDGE[i],.024f,shade);
        }
        for(int side:new int[]{1,-1}){
            int wing=side==1?1:9, inside=side==1?2:8, neck=side==1?3:7, tail=side==1?4:6;
            int gold=side==1?0xffffdf51:0xffffb41e;
            int light=side==1?0xfffff2a2:0xffffd33c;
            vertex(p,v,EDGE[0],.04f,light);vertex(p,v,EDGE[wing],.024f,gold);
            vertex(p,v,EDGE[inside],.024f,gold);vertex(p,v,NECK,.058f,light);
            vertex(p,v,NECK,.058f,light);vertex(p,v,EDGE[inside],.024f,gold);
            vertex(p,v,EDGE[neck],.024f,gold);vertex(p,v,NECK,.058f,light);
            vertex(p,v,NECK,.058f,light);vertex(p,v,EDGE[neck],.024f,gold);
            vertex(p,v,EDGE[tail],.024f,gold);vertex(p,v,END,.058f,light);
            vertex(p,v,END,.058f,light);vertex(p,v,EDGE[tail],.024f,gold);
            vertex(p,v,EDGE[5],.024f,gold);vertex(p,v,END,.058f,light);
        }
    }
    private static void vertex(Projection p,HudMesh v,float[] xy,float z,int c){
        float a=xy[0], b=xy[1]*p.flat-z*p.tilt;
        float s=p.size/(1-(xy[1]*p.tilt+z*p.flat)*.14f);
        v.put(p.x+s*(a*p.cos-b*p.sin),p.y-s*(a*p.sin+b*p.cos),c);
    }
}
