package com.otectus.immersivejewelry.client.presentation.worn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivejewelry.client.workstation.render.GemGeometry.Profile;
import com.otectus.immersivejewelry.client.workstation.render.ItemPixels;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.otectus.immersivejewelry.client.presentation.worn.WornJewelryRenderer.Place;

/** Skin-space cuboids baked once for each arm type and skin layer. Colors are resolved at draw time. */
final class WornJewelryMesh {
    private static final float EPS = 1F / 64;
    private record Point(float x, float y, float z) {}
    private record Face(Point[] corners, int nx, int ny, int nz, int row, int tint, float width, float height) {}
    private static final java.util.Map<Profile, List<List<Face>>> MESHES = new java.util.EnumMap<>(Profile.class);
    static {
        for (Profile cut : Profile.values()) MESHES.put(cut, build(ItemPixels.mounted(cut)));
    }

    // Left arm runs from -1 to +3 (+2 slim). The right arm runs from -3 (-2 slim) to +1.
    // All widths include only the skin layer that is actually being drawn.
    private static List<List<Face>> build(String gem) {
        List<List<Face>> meshes = new ArrayList<>();
        for (Place place : Place.values()) {
            for (boolean slim : new boolean[]{false,true}) {
                for (boolean outer : new boolean[]{false,true}) {
                    List<Face> faces = new ArrayList<>();
                    float shell = EPS + (outer ? (place == Place.HEAD ? .5F : .25F) : 0F);
                    float edge = (slim ? 2 : 3) + shell;
                    float front = -2 - shell;
                    switch (place) {
                        case RING_LEFT, RING_RIGHT -> ring(faces,gem,place == Place.RING_LEFT,edge,front);
                        case BRACELET -> bracelet(faces,gem,-1-shell,edge,front);
                        case NECKLACE -> necklace(faces,gem,front);
                        case HEAD -> circlet(faces,gem,4+shell);
                    }
                    meshes.add(List.copyOf(faces));
                }
            }
        }
        return List.copyOf(meshes);
    }

    private static void ring(List<Face> faces, String gem, boolean left, float edge, float front) {
        // The band turns around the outside of the hand, clear of the held-item pivot.
        float outer = left ? edge : -edge;
        float x = left ? edge - 1.875F : -edge - .15625F;
        float center = outer + (left ? -.75F : .75F);
        float z = front - .15625F;
        box(faces,x,9.125F,z,2.03125F,.4375F,.15625F,0,2);
        box(faces,left ? edge : -edge-.15625F,9.125F,front,.15625F,.4375F,1.375F,0,3);
        setting(faces,gem,center,9.34375F,z,.875F,.125F);
        accents(faces,center,9.34375F,z,.66F,.24F);
    }

    private static void bracelet(List<Face> faces, String gem, float inner, float edge, float front) {
        float middle = (inner+edge)*.5F;
        float z = front - .1875F;
        band(faces,inner,edge,front,6.625F,.875F,.1875F);
        // A recessed fastener on the outside, with the stone facing the back of the hand.
        box(faces,edge+.1875F,6.625F,-.4375F,.09375F,.875F,.875F,8,1);
        box(faces,edge+.28125F,6.875F,-.25F,.0625F,.375F,.5F,8,3);
        for (int side : new int[]{-1,1}) {
            float x = middle + side*1.25F;
            box(faces,x-.09375F,6.625F,z-.03125F,.1875F,.875F,.03125F,8,3);
        }
        setting(faces,gem,middle,7.0625F,z,1.25F,.15625F);
        accents(faces,middle,7.0625F,z,1.015625F,.40625F);
    }

    private static void necklace(List<Face> faces, String gem, float front) {
        float z = front - .125F;
        // Short overlapping steps make a continuous V, with the bail resting on the last pair of links.
        for (int i = 0; i < 6; i++) {
            float offset = (5-i)*.4375F;
            for (int side : new int[]{-1,1}) {
                float x = side < 0 ? -offset-.75F : offset;
                box(faces,x,.0625F+i*.4375F,z,.75F,.4375F,.125F,16,i % 3 == 0 ? 3 : 2);
            }
        }
        box(faces,-.25F,2.6875F,z-.0625F,.5F,.5F,.1875F,16,3);
        // A stepped pendant, only a fraction of a skin pixel proud of the shirt.
        box(faces,-.5625F,3.1875F,z,1.125F,.3125F,.125F,16,2);
        box(faces,-1.125F,3.5F,z,2.25F,1.375F,.125F,16,2);
        box(faces,-.8125F,4.875F,z,1.625F,.375F,.125F,16,3);
        box(faces,-.375F,5.25F,z,.75F,.3125F,.125F,16,2);
        setting(faces,gem,0,4.21875F,z,1.6875F,.1875F);
        accents(faces,0,4.21875F,z,1.1875F,.5F);
    }

    private static void circlet(List<Face> faces, String gem, float r) {
        // Follow the hairline above the eye row, including the half-pixel hat shell when visible.
        float z = -r-.15625F;
        band(faces,-r,r,-r,-6.5F,.5625F,.15625F);
        for (int side : new int[]{-1,1}) {
            float x = side * 1.25F;
            box(faces,x-.4375F,-6.625F,z-.0625F,.875F,.8125F,.0625F,8,2);
            box(faces,side*2.125F-.125F,-6.5F,z-.0625F,.25F,.5625F,.0625F,8,3);
        }
        setting(faces,gem,0,-6.1875F,z,1.5F,.15625F);
        accents(faces,0,-6.1875F,z-.0625F,1.359375F,.5F);
    }

    /** A chamfered seat and a shallow crown cut from the same pixels as the item. */
    private static void setting(List<Face> faces, String gem, float x, float y, float z, float size, float depth) {
        float r = size * .5F;
        float lip = size * .125F;
        float plane = z-.09375F;
        box(faces,x-r-lip,y-r+lip,plane,size+2*lip,size-2*lip,.09375F,8,3);
        box(faces,x-r+lip,y-r-lip,plane,size-2*lip,2*lip,.09375F,8,4);
        box(faces,x-r+lip,y+r-lip,plane,size-2*lip,2*lip,.09375F,8,2);
        stone(faces,gem,x-r,y-r,plane-depth,size,depth);
    }

    private static void accents(List<Face> faces, float x, float y, float z, float gap, float width) {
        // Tint indices 10 and 11 are present only when the actual piece carries those stones.
        box(faces,x-gap-width/2,y-width/2,z-.15625F,width,width,.15625F,24,10);
        box(faces,x+gap-width/2,y-width/2,z-.15625F,width,width,.15625F,24,11);
    }

    private static void stone(List<Face> faces, String gem, float x, float y, float z, float size, float depth) {
        float pitch = size/5;
        for (int i = 0; i < gem.length(); i++) {
            if (gem.charAt(i) == '.') continue;
            int col = i%5, row = i/5;
            int start = faces.size();
            int tint = 5 + gem.charAt(i)-'0';
            box(faces,x+col*pitch,y+row*pitch,z,pitch,pitch,depth,24,tint);
            int cell = i;
            faces.subList(start,faces.size()).removeIf(face -> {
                if (face.nz > 0) return true;
                int dc = face.nx, dr = face.ny;
                return (dc != 0 || dr != 0) && col+dc>=0 && col+dc<5 && row+dr>=0 && row+dr<5
                        && gem.charAt(cell+dc+5*dr) != '.';
            });
        }
    }

    private static void band(List<Face> faces, float a, float b, float z, float y, float h, float width) {
        box(faces,a-width,y,z-width,b-a+2*width,h,width,0,2);
        box(faces,a-width,y,-z,b-a+2*width,h,width,0,2);
        int start = faces.size();
        box(faces,a-width,y,z,width,h,-2*z,0,2);
        box(faces,b,y,z,width,h,-2*z,0,2);
        faces.subList(start, faces.size()).removeIf(face -> face.nz != 0);
    }

    private static void box(List<Face> faces, float x, float y, float z, float w, float h, float d, int row, int tint) {
        Point a = new Point(x,y,z), b = new Point(x+w,y,z), c = new Point(x+w,y+h,z), e = new Point(x,y+h,z);
        Point f = new Point(x,y,z+d), g = new Point(x+w,y,z+d), i = new Point(x+w,y+h,z+d), j = new Point(x,y+h,z+d);
        faces.add(new Face(new Point[]{b,a,e,c},0,0,-1,row,tint,w,h));
        faces.add(new Face(new Point[]{f,g,i,j},0,0,1,row,tint,w,h));
        faces.add(new Face(new Point[]{a,f,j,e},-1,0,0,row,tint,d,h));
        faces.add(new Face(new Point[]{g,b,c,i},1,0,0,row,tint,d,h));
        faces.add(new Face(new Point[]{a,b,g,f},0,-1,0,row,tint,w,d));
        faces.add(new Face(new Point[]{j,i,c,e},0,1,0,row,tint,w,d));
    }

    static void render(Place place, boolean slim, boolean outer, VertexConsumer out, PoseStack.Pose pose, int light, int[] colors, Profile cut) {
        Vector3f normal = new Vector3f();
        for (Face face : MESHES.get(cut).get(place.ordinal()*4 + (slim ? 2 : 0) + (outer ? 1 : 0))) {
            boolean shade = face.ny > 0 || face.nx < 0 || face.nz > 0;
            int index = switch (face.tint) {
                case 2 -> shade ? 1 : face.ny < 0 ? 4 : 2;
                case 7 -> shade ? 6 : face.ny < 0 ? 8 : 7;
                default -> face.tint;
            };
            if (index >= colors.length) continue;
            int color = colors[index];
            pose.normal().transform(normal.set(face.nx,face.ny,face.nz)).normalize();
            for (int i = 0; i < 4; ++i) {
                Point p = face.corners[i];
                float u = ((shade ? 16 : 0) + (i == 1 || i == 2 ? face.width : 0)) / 32F;
                float v = (face.row + (i >= 2 ? face.height : 0)) / 32F;
                out.addVertex(pose.pose(),p.x,p.y,p.z).setColor(color >> 16 & 255,color >> 8 & 255,color & 255,255)
                        .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(normal.x,normal.y,normal.z);
            }
        }
    }

    private WornJewelryMesh() {}
}
