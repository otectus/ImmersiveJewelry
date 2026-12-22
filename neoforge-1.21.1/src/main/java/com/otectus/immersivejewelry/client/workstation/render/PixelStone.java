package com.otectus.immersivejewelry.client.workstation.render;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A solid height field over the item drawing. Each crown column is cut by the live facet planes.
 * Its exposed ends and risers share the same lattice, including the contact face and dop attachment.
 */
final class PixelStone {
    static final float STEP = 9F / 64F;  // Exact binary corners on every shared edge.
    record Tile(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f normal, int face, int stop) {}
    private record Column(int bottom, int top, int back, int front, int tone) {}
    final List<Tile> tiles;
    final float bond;
    private final Tile[] crown, base;

    PixelStone(Polyhedron shape, GemGeometry.Profile profile, float progress) {
        var faces = shape.faces();
        float[] limits = new float[faces.size()];
        for (int i = 0; i < limits.length; i++) {
            var face = faces.get(i);
            limits[i] = face.normal().dot(face.points().get(0)) + 1E-6F;
        }
        String art = ItemPixels.gem(profile);
        Column[] columns = new Column[256];
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = x + 16*z;
            int dx = x-7, dz = z-7;
            // Leave stock around the drawing until the corresponding part of the cut has been made.
            // The union of the four cuts fits inside the stock. No column ever reappears.
            char target = art.charAt(index);
            char stock = ItemPixels.ROUGH.charAt((7 + Math.round(dx*.81F)) + 16*(7 + Math.round(dz*.79F)));
            boolean blank = profile == GemGeometry.Profile.ROUGH || progress <= 0;
            if (stock == '.' && (ItemPixels.EMERALD.charAt(index) != '.' || ItemPixels.BRILLIANT.charAt(index) != '.'
                    || ItemPixels.ROUND.charAt(index) != '.' || ItemPixels.CABOCHON.charAt(index) != '.')) stock = '0';
            if (stock == '.') continue;
            if (target == '.' && progress >= 1 - .085F * Math.max(0, Math.abs(dx)+Math.abs(dz)-5)) continue;
            // Sample inside the girdle. Perimeter cells straddle the analytical edge.
            float sx = dx * .089F, sz = dz * .089F;
            float low = -Float.MAX_VALUE, high = Float.MAX_VALUE;
            int back = -1, front = -1;
            for (int f = 0; f < faces.size(); f++) {
                Vector3f n = faces.get(f).normal();
                float left = limits[f] - sx*n.x - sz*n.z;
                if (n.y == 0) {
                    if (left < 0) { front = -1; break; }
                } else if (n.y < 0) {
                    float distance = left / n.y;
                    if (distance > low) { low = distance; back = f; }
                } else {
                    float distance = left / n.y;
                    if (distance < high) { high = distance; front = f; }
                }
            }
            if (front < 0 || back < 0 || low > high) continue;
            int first = Math.max(-7, (int)Math.ceil(low/STEP));
            int last = Math.min(7, (int)Math.floor(high/STEP));
            if (first > last) continue;
            char shade = blank || target == '.' || progress < .3F ? stock : target;
            columns[index] = new Column(first,last,back,front,shade == '.' ? 1 : shade-'0');
        }
        List<Tile> out = new ArrayList<>();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            Column c = columns[z*16+x];
            if (c == null) continue;
            float x0 = x-7.5F, z0 = z-7.5F;
            float low = c.bottom-.5F, high = c.top+.5F;
            quad(out,x0,high,z0+1, 1,0,0, 0,0,-1,c.front,c.tone);
            quad(out,x0,low,z0, 1,0,0, 0,0,1,c.back,c.tone);
            for (int side = 0; side < 4; side++) {
                int dx = side==0 ? -1 : side==1 ? 1 : 0;
                int dz = side==2 ? -1 : side==3 ? 1 : 0;
                int nx = x+dx, nz = z+dz;
                Column other = nx<0 || nx>=16 || nz<0 || nz>=16 ? null : columns[nz*16+nx];
                // +X starts at the back edge, -X at the front. The winding determines the lit normal.
                float u = x0 + (dx>0 || dz<0 ? 1 : 0);
                float v = z0 + (dx>0 || dz>0 ? 1 : 0);
                float bottom = other == null ? Math.min(high, low+1) : Math.min(high,other.bottom-.5F);
                float top = other == null ? bottom : Math.max(low,other.top+.5F);
                // Split risers at every cell boundary, avoiding T-junctions on the moving silhouette.
                for (float y=low; y<bottom; y++) quad(out,u,y,v, dz,0,-dx, 0,1,0,c.back,other == null ? 0 : 1);
                for (float y=top; y<high; y++) {
                    int stop = other == null ? (y+1 == high ? 0 : 1) : Math.max(1,c.tone-1);
                    quad(out,u,y,v, dz,0,-dx, 0,1,0,c.front,stop);
                }
            }
        }
        tiles = List.copyOf(out);
        crown = out.stream().filter(t -> t.normal.y > 0).toArray(Tile[]::new);
        base = out.stream().filter(t -> t.normal.y < 0).toArray(Tile[]::new);
        bond = (.5F - columns[7*16+7].bottom) * STEP;
    }

    private static void quad(List<Tile> tiles, float x, float y, float z, float ux, float uy, float uz,
                             float vx, float vy, float vz, int face, int tone) {
        Vector3f a = new Vector3f(x,y,z).mul(STEP);
        Vector3f u = new Vector3f(ux,uy,uz).mul(STEP);
        Vector3f v = new Vector3f(vx,vy,vz).mul(STEP);
        Vector3f b = new Vector3f(a).add(u);
        tiles.add(new Tile(a,b,new Vector3f(b).add(v),new Vector3f(a).add(v),u.cross(v).normalize(),face,tone));
    }

    float support(Vector3f down) {
        float max = -Float.MAX_VALUE;
        // A column reaches its support at one end of each axis. The winding of the base
        // runs opposite to the crown along Z. All riser corners lie between these caps.
        boolean up = down.y >= 0;
        boolean ab = up == (down.z >= 0);
        boolean right = down.x >= 0;
        for (Tile t : up ? crown : base) {
            Vector3f corner = ab ? (right ? t.b : t.a) : (right ? t.c : t.d);
            max = Math.max(max, corner.dot(down));
        }
        return max;
    }
}
