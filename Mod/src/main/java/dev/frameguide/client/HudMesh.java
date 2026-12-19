package dev.frameguide.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.frameguide.client.mixin.GuiLayerAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

// Geometry is projected during extraction. The drawing thread receives only
// screen-space vertices, rendered by the same pipeline as vanilla GUI fills.
final class HudMesh implements GuiElementRenderState {
    private final float[] xy;
    private final int[] color;
    private int size;
    private final Matrix3x2f transform;
    private ScreenRectangle bounds;
    private float minX=Float.POSITIVE_INFINITY,minY=Float.POSITIVE_INFINITY;
    private float maxX=Float.NEGATIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;

    HudMesh(GuiGraphicsExtractor g,int capacity){
        transform=new Matrix3x2f(g.pose());
        xy=new float[capacity*2];color=new int[capacity];
    }
    void put(float x,float y,int argb){
        float u=transform.m00()*x+transform.m10()*y+transform.m20();
        float v=transform.m01()*x+transform.m11()*y+transform.m21();
        minX=Math.min(minX,u);maxX=Math.max(maxX,u);
        minY=Math.min(minY,v);maxY=Math.max(maxY,v);
        xy[size*2]=u;xy[size*2+1]=v;color[size++]=argb;
    }
    void finish(GuiGraphicsExtractor g){
        if(size==0 || !Float.isFinite(minX+minY+maxX+maxY))return;
        int x=(int)Math.floor(minX)-1,y=(int)Math.floor(minY)-1;
        bounds=new ScreenRectangle(x,y,(int)Math.ceil(maxX)-x+1,(int)Math.ceil(maxY)-y+1);
        ((GuiLayerAccess)(Object)g).frameguide$state().addGuiElement(this);
    }
    private void emit(VertexConsumer v,int i){
        v.addVertex(xy[i*2],xy[i*2+1],0).setColor(color[i]);
    }
    @Override public void buildVertices(VertexConsumer v){
        for(int i=0;i<size;i+=4){
            int k=i*2;
            float area=(xy[k+2]-xy[k])*(xy[k+5]-xy[k+1])-(xy[k+3]-xy[k+1])*(xy[k+4]-xy[k]);
            // Clockwise in screen coordinates, including mirrored wing faces.
            emit(v,i);emit(v,area>0?i+3:i+1);emit(v,i+2);emit(v,area>0?i+1:i+3);
        }
    }
    @Override public ScreenRectangle bounds(){return bounds;}
    @Override public ScreenRectangle scissorArea(){return null;}
    @Override public RenderPipeline pipeline(){return RenderPipelines.GUI;}
    @Override public TextureSetup textureSetup(){return TextureSetup.noTexture();}
}
