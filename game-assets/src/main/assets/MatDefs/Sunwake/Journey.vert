#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform mat4 g_ViewMatrix;
uniform mat4 g_ProjectionMatrix;
uniform mat4 g_WorldMatrixInverse;
uniform vec3 m_NormalScale;
attribute vec3 inPosition;
attribute vec3 inNormal;
varying vec3 direction;
varying vec3 ray;

void main() {
    vec4 pos = g_ViewMatrix * vec4(inPosition, 0.0);
    gl_Position = g_ProjectionMatrix * vec4(pos.xyz, 1.0);
    direction = (g_WorldMatrixInverse * vec4(inNormal * m_NormalScale, 0.0)).xyz;
    ray = inPosition;
}
