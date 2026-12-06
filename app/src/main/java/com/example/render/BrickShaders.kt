package com.example.render

object BrickShaders {

    const val BRICK_VERTEX_SHADER = """#version 300 es
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        in vec3 aPosition;
        in vec3 aNormal;
        in vec2 aUv;
        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec2 vUv;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
            vUv = aUv;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val BRICK_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        uniform vec3 uCameraPos;
        uniform vec4 uBaseColor;
        uniform vec3 uEmissiveColor;
        uniform float uEmissiveIntensity;
        uniform float uRoughness;
        uniform float uMetalness;
        uniform float uIsShadowDisc;

        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        in vec2 vUv;
        out vec4 fragColor;

        void main() {
            if (uIsShadowDisc > 0.5) {
                float d = length(vUv - vec2(0.5)) * 2.0;
                float alpha = smoothstep(1.0, 0.15, d) * uBaseColor.a;
                fragColor = vec4(0.0, 0.0, 0.0, alpha);
                return;
            }

            vec3 N = normalize(vWorldNormal);
            if (!gl_FrontFacing) N = -N;
            vec3 V = normalize(uCameraPos - vWorldPos);

            // Hemisphere ambient (sky #E0F2FE, ground #334155)
            float hemiFactor = N.y * 0.5 + 0.5;
            vec3 ambient = mix(vec3(0.20, 0.25, 0.33), vec3(0.88, 0.95, 1.0), hemiFactor) * 0.62;

            // Key light (warm sun)
            vec3 keyDir = normalize(vec3(1.2, 2.4, 1.4));
            float keyDiff = max(dot(N, keyDir), 0.0);
            vec3 Hkey = normalize(keyDir + V);
            float shininess = mix(96.0, 14.0, clamp(uRoughness, 0.0, 1.0));
            float keySpec = pow(max(dot(N, Hkey), 0.0), shininess) * mix(0.28, 0.85, uMetalness);
            vec3 keyColor = vec3(1.0, 0.96, 0.90) * (keyDiff * 0.92 + keySpec);

            // Cool cyan rim light
            vec3 rimDir = normalize(vec3(-1.2, 0.8, -1.4));
            float rimDiff = max(dot(N, rimDir), 0.0);
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            vec3 rimColor = vec3(0.22, 0.74, 0.97) * (rimDiff * 0.35 + fresnel * 0.25);

            // Gentle underside fill
            vec3 fillDir = normalize(vec3(0.2, -1.5, 0.5));
            float fillDiff = max(dot(N, fillDir), 0.0);
            vec3 fillColor = vec3(0.65, 0.71, 0.99) * fillDiff * 0.24;

            vec3 lit = uBaseColor.rgb * (ambient + keyColor + rimColor + fillColor);
            lit += uEmissiveColor * uEmissiveIntensity;

            // Subtle ACES-like tone compression
            lit = lit / (lit + vec3(0.85));
            lit = pow(clamp(lit, 0.0, 1.0), vec3(1.0 / 1.08));

            fragColor = vec4(lit, uBaseColor.a);
        }
    """

    const val UNLIT_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        uniform vec4 uColor;
        in vec2 vUv;
        out vec4 fragColor;
        void main() {
            fragColor = uColor;
        }
    """

    const val UNLIT_VERTEX_SHADER = """#version 300 es
        uniform mat4 uMvpMatrix;
        in vec3 aPosition;
        in vec2 aUv;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val THRUSTER_VERTEX_SHADER = """#version 300 es
        uniform mat4 uMvpMatrix;
        uniform float uTime;
        uniform float uFlutter;
        in vec3 aPosition;
        in vec3 aNormal;
        in vec2 aUv;
        out vec2 vUv;
        out vec3 vNormal;

        void main() {
            vUv = aUv;
            vec3 pos = aPosition;
            float tailMask = smoothstep(0.06, 0.96, aUv.y);
            float waveA = sin(aUv.y * 14.0 - uTime * 28.0 + aUv.x * 6.28318);
            float waveB = cos(aUv.y * 23.0 - uTime * 41.0 - aUv.x * 12.56637);
            float radialExpand = 1.0 + tailMask * uFlutter * (0.075 * waveA + 0.045 * waveB);
            pos.xy *= radialExpand;
            pos.z += tailMask * uFlutter * 0.0045 * waveA;
            vNormal = normalize(aNormal);
            gl_Position = uMvpMatrix * vec4(pos, 1.0);
        }
    """

    const val THRUSTER_FRAGMENT_SHADER = """#version 300 es
        precision mediump float;
        uniform float uTime;
        uniform float uPower;
        uniform float uOpacity;
        uniform vec3 uCoreColor;
        uniform vec3 uOuterColor;
        uniform float uFresnelPower;
        in vec2 vUv;
        in vec3 vNormal;
        out vec4 fragColor;

        void main() {
            float fresnel = pow(clamp(abs(vNormal.x) * 0.4 + 0.6, 0.0, 1.0), uFresnelPower);
            float baseRamp = smoothstep(0.0, 0.08, vUv.y);
            float tailFade = 1.0 - smoothstep(0.24, 1.0, vUv.y);

            float streamA = sin(vUv.y * 18.0 - uTime * 34.0) * 0.5 + 0.5;
            float streamB = sin(vUv.y * 31.0 - uTime * 49.0 + vUv.x * 6.28318) * 0.5 + 0.5;
            float machPulse = 0.88 + 0.12 * sin(vUv.y * 22.0 - uTime * 20.0);
            float flicker = 0.87 + 0.13 * (streamA * 0.6 + streamB * 0.4);

            float hotMask = (1.0 - smoothstep(0.0, 0.68, vUv.y));
            vec3 col = mix(uOuterColor, uCoreColor, clamp(hotMask * (0.65 + 0.35 * uPower), 0.0, 1.0));
            col *= machPulse;

            float alpha = uOpacity * fresnel * (0.38 + 0.62 * baseRamp) * tailFade * flicker;
            if (alpha < 0.004) discard;
            fragColor = vec4(col, clamp(alpha, 0.0, 1.0));
        }
    """

    const val AR_BG_VERTEX_SHADER = """#version 300 es
        in vec2 aPosition;
        in vec2 aTexCoord;
        out vec2 vTexCoord;
        void main() {
            vTexCoord = aTexCoord;
            gl_Position = vec4(aPosition, 0.0, 1.0);
        }
    """

    const val AR_BG_FRAGMENT_SHADER = """#version 300 es
        #extension GL_OES_EGL_image_external_essl3 : require
        precision mediump float;
        uniform samplerExternalOES uTexture;
        in vec2 vTexCoord;
        out vec4 fragColor;
        void main() {
            fragColor = texture(uTexture, vTexCoord);
        }
    """
}
