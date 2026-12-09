#version 330

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

layout(std140) uniform WaypointFocus {
    mat4 Unproject;
    ivec4 Parameters;
    vec4 Waypoints[32];
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 color = texture(SceneColor, texCoord);
    float depth = texture(SceneDepth, texCoord).r;
    float saturation = 0.0;

    if (Parameters.x > 0 && depth < 1.0) {
        float clipZ = Parameters.y == 1 ? depth : depth * 2.0 - 1.0;
        vec4 point = Unproject * vec4(texCoord * 2.0 - 1.0, clipZ, 1.0);
        vec3 position = point.xyz / point.w;
        float nearest = 256.0;
        for (int i = 0; i < Parameters.x; ++i) {
            vec3 offset = position - Waypoints[i].xyz;
            nearest = min(nearest, dot(offset, offset));
        }
        saturation = 1.0 - smoothstep(196.0, 256.0, nearest);
    }

    float gray = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    fragColor = vec4(mix(vec3(gray), color.rgb, saturation), color.a);
}
