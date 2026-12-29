package org.jmonkeyengine.jaimeodyssey.terrain;

import com.jme3.math.FastMath;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.util.BufferUtils;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * A continuous elliptical arch with separate normals at the edges of its four faces.
 */
final class Arch extends Mesh {
    Arch(float radius, float rise, float thickness, float depth, int segments) {
        int count = 8 * (segments + 1);
        FloatBuffer xyz = BufferUtils.createFloatBuffer(count * 3);
        FloatBuffer normals = BufferUtils.createFloatBuffer(count * 3);
        FloatBuffer uv = BufferUtils.createFloatBuffer(count * 2);
        ShortBuffer indices = BufferUtils.createShortBuffer(24 * segments);
        float arc = 0;
        for (int i = 0; i <= segments; i++) {
            float angle = FastMath.PI * i / segments;
            float x = FastMath.cos(angle);
            float y = FastMath.sin(angle);
            float dx = rise * x;
            float dy = radius * y;
            float length = FastMath.sqrt(dx * dx + dy * dy);
            if (i > 0) {
                arc += length * FastMath.PI / segments;
            }
            for (int face = 0; face < 4; face++) {
                int sign = (face & 1) == 0 ? 1 : -1;
                for (int edge = 0; edge < 2; edge++) {
                    int side = sign * (2 * edge - 1);
                    float offset = (face < 2 ? side : sign) * thickness;
                    xyz.put((radius + offset) * x).put((rise + offset) * y)
                            .put((face < 2 ? sign : -side) * depth);
                    if (face < 2) {
                        normals.put(0).put(0).put(sign);
                    } else {
                        normals.put(sign * dx / length).put(sign * dy / length).put(0);
                    }
                    uv.put(arc / 3).put(edge * (face < 2 ? thickness : depth) * 2 / 3);
                }
                if (i > 0) {
                    int a = (i - 1) * 8 + face * 2;
                    indices.put((short) a).put((short) (a + 1)).put((short) (a + 8));
                    indices.put((short) (a + 8)).put((short) (a + 1)).put((short) (a + 9));
                }
            }
        }
        setBuffer(Type.Position, 3, xyz.flip());
        setBuffer(Type.Normal, 3, normals.flip());
        setBuffer(Type.TexCoord, 2, uv.flip());
        setBuffer(Type.Index, 3, indices.flip());
        updateBound();
        MikktspaceTangentGenerator.generate(this);
        setStatic();
    }
}
