package com.otectus.immersivejewelry.client.workstation.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameDrawingTest {
    @Test
    void everyDesignUsesAnIntactItemMask() {
        for (var body : DesignLayout.Body.values()) {
            var draw = FrameRenderer.drawing(body);
            int count = 0;
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int shade = draw.shade(x,y);
                if (shade >= 0) {
                    assertTrue(shade <= 4);
                    count++;
                }
            }
            int expected = switch (body) {
                case RING -> 131;
                case CUFF, LINKS -> 135;
                case PENDANT, LOCKET, HALO -> 125;
                case CIRCLET, DIADEM -> 92;
            };
            org.junit.jupiter.api.Assertions.assertEquals(expected, count);
        }
    }

    @Test
    void braceletRemainsConnectedAcrossBothShoulders() {
        var drawing = FrameRenderer.drawing(DesignLayout.Body.CUFF);
        var seen = new java.util.HashSet<Integer>();
        var queue = new java.util.ArrayDeque<Integer>();
        queue.add(2*16+7);
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
            if (!seen.add(index)) continue;
            for (int i : new int[]{-16,-1,1,16}) {
                int neighbor = index+i;
                if (drawing.shade(neighbor%16,neighbor/16) >= 0) queue.add(neighbor);
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals(135,seen.size());
    }
}
