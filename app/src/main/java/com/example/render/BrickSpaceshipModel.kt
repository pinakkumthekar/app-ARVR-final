package com.example.render

import android.opengl.GLES30
import android.opengl.Matrix
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

class BrickSpaceshipModel {

    companion object {
        private const val P = 0.016f
        private const val H = 0.0064f
        private const val SEAM = 0.00035f
        private const val STUD_R = 0.0049f
        private const val STUD_H = 0.0033f
        private const val TARGET_WINGSPAN_METERS = 0.30f
    }

    val root = MeshNode("SpaceshipRoot")
    private val modelGroup = MeshNode("SpaceshipModel")
    private val allMeshes = mutableListOf<GlMesh>()
    private val opaqueNodes = mutableListOf<MeshNode>()
    private val transparentNodes = mutableListOf<MeshNode>()

    val groundRestOffsetY: Float
    var cannonBarrelGroup: MeshNode? = null
        private set
    var cannonMuzzleAnchor: MeshNode? = null
        private set
    private var cannonEmitterMat: BrickMaterial? = null
    private var frontLegPivot: MeshNode? = null
    private var leftRearLegPivot: MeshNode? = null
    private var rightRearLegPivot: MeshNode? = null

    private val engineCoreMats = mutableListOf<BrickMaterial>()
    private val exhaustAnchors = mutableListOf<MeshNode>()
    private val plumeCoreMesh: GlMesh
    private val plumeMidMesh: GlMesh
    private val plumeOuterMesh: GlMesh
    private val shockRingMesh: GlMesh
    val contactShadowMesh: GlMesh

    private var cannonBarrelBaseZ = 0f

    // Runtime thruster visual state
    private var currentActive = false
    private var currentPower = 0f
    private var currentThrust = 0f
    private var currentElapsed = 0f
    private var currentFlameVis = 0f
    private var currentColorMix = 0f

    init {
        val whiteAbs = BrickMaterial(0.957f, 0.965f, 0.980f, roughness = 0.28f, metalness = 0.04f)
        val lavenderAbs = BrickMaterial(0.788f, 0.722f, 0.961f, roughness = 0.30f, metalness = 0.04f)
        val purpleAbs = BrickMaterial(0.298f, 0.114f, 0.584f, roughness = 0.36f, metalness = 0.06f)
        val navyAbs = BrickMaterial(0.086f, 0.133f, 0.290f, roughness = 0.42f, metalness = 0.08f)
        val orangeAbs = BrickMaterial(1.000f, 0.384f, 0.102f, roughness = 0.26f, metalness = 0.05f)
        val technicDark = BrickMaterial(0.165f, 0.200f, 0.275f, roughness = 0.32f, metalness = 0.65f)
        val canopyGlass = BrickMaterial(
            0.220f, 0.741f, 0.973f,
            alpha = 0.56f, roughness = 0.08f, metalness = 0.04f, isDoubleSided = true
        )
        val cyanLightMat = BrickMaterial(
            0.404f, 0.910f, 0.976f,
            roughness = 0.15f, metalness = 0.05f,
            emissiveR = 0.024f, emissiveG = 0.714f, emissiveB = 0.831f, emissiveIntensity = 1.5f
        )
        val redEmitterMat = BrickMaterial(
            1.0f, 0.165f, 0.227f,
            roughness = 0.14f, metalness = 0.1f,
            emissiveR = 1.0f, emissiveG = 0.0f, emissiveB = 0.098f, emissiveIntensity = 1.1f
        )
        cannonEmitterMat = redEmitterMat

        fun trackMesh(m: GlMesh): GlMesh {
            allMeshes.add(m)
            return m
        }

        fun addBox(
            parent: MeshNode,
            w: Float, h: Float, d: Float,
            mat: BrickMaterial, name: String,
            x: Float, y: Float, z: Float,
            withSeam: Boolean = true
        ): MeshNode {
            val inset = if (withSeam) SEAM else 0f
            val mesh = trackMesh(
                MeshBuilder.createBox(
                    max(0.001f, w - inset),
                    max(0.001f, h - inset * 0.5f),
                    max(0.001f, d - inset)
                )
            )
            val node = MeshNode(name, mesh, mat)
            node.setPosition(x, y, z)
            parent.add(node)
            return node
        }

        fun addPlate(
            parent: MeshNode,
            pts: List<Pair<Float, Float>>,
            thickness: Float,
            mat: BrickMaterial,
            name: String,
            yBottom: Float,
            mirrorSide: Int = 1
        ): MeshNode {
            val mesh = trackMesh(MeshBuilder.createFlatExtrudedPlate(pts, thickness, yBottom, mirrorSide))
            val node = MeshNode(name, mesh, mat)
            parent.add(node)
            return node
        }

        fun addStuds(
            parent: MeshNode,
            positions: List<Triple<Float, Float, Float>>,
            mat: BrickMaterial,
            name: String
        ) {
            val mesh = MeshBuilder.createMergedStuds(positions, STUD_R, STUD_H) ?: return
            trackMesh(mesh)
            parent.add(MeshNode(name, mesh, mat))
        }

        fun addSymStudPair(list: MutableList<Triple<Float, Float, Float>>, absX: Float, y: Float, z: Float) {
            if (kotlin.math.abs(absX) < 1e-5f) {
                list.add(Triple(0f, y, z))
            } else {
                list.add(Triple(-absX, y, z))
                list.add(Triple(absX, y, z))
            }
        }

        // 1. CENTRAL BODY
        val centralBody = MeshNode("CentralBody").also { modelGroup.add(it) }
        addBox(centralBody, 4 * P, 1 * H, 8 * P, navyAbs, "BellyKeelPlate", 0f, -2.5f * H, 1.0f * P)
        addBox(centralBody, 4 * P, 2 * H, 2.5f * P, purpleAbs, "BellyRearBlock", 0f, -2 * H, 4.5f * P)
        addBox(centralBody, 6 * P, 2 * H, 7.5f * P, purpleAbs, "BellyHullCore", 0f, -1 * H, 0.8f * P)
        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            addBox(centralBody, 1 * P, 1 * H, 6 * P, navyAbs, "BellyChine$s", side * 3.5f * P, -1.5f * H, 1.2f * P)
        }
        addBox(centralBody, 6 * P, 2 * H, 8.5f * P, whiteAbs, "MainHullDeck", 0f, 1 * H, 1.2f * P)
        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            addBox(centralBody, 1 * P, 2 * H, 6.5f * P, whiteAbs, "HullShoulder$s", side * 3.5f * P, 1 * H, 1.5f * P)
            addBox(centralBody, 1.4f * P, 1.5f * H, 6.2f * P, lavenderAbs, "IntakeCowling$s", side * 2.2f * P, 2.75f * H, 1.6f * P)
            addBox(centralBody, 0.9f * P, 0.8f * H, 1.6f * P, orangeAbs, "IntakeOrangeAccent$s", side * 2.2f * P, 3.9f * H, -0.4f * P)
            addBox(centralBody, 1.2f * P, 1.4f * H, 2.2f * P, purpleAbs, "RearShoulderTrim$s", side * 3.2f * P, 2.2f * H, 3.6f * P)
        }
        addBox(centralBody, 3 * P, 2 * H, 4.4f * P, whiteAbs, "RearDorsalDeck", 0f, 3 * H, 3.5f * P)
        addBox(centralBody, 2.2f * P, 0.8f * H, 3.8f * P, lavenderAbs, "RearDorsalPlate", 0f, 4.4f * H, 3.5f * P)

        val bodyWhiteStuds = mutableListOf<Triple<Float, Float, Float>>()
        for (z in floatArrayOf(-1.5f * P, -0.5f * P, 0.5f * P, 1.5f * P, 2.5f * P, 3.5f * P, 4.5f * P)) {
            addSymStudPair(bodyWhiteStuds, 3.5f * P, 2 * H, z)
        }
        val bodyLavStuds = mutableListOf<Triple<Float, Float, Float>>()
        for (z in floatArrayOf(0.8f * P, 1.8f * P, 2.8f * P, 3.8f * P)) {
            addSymStudPair(bodyLavStuds, 2.2f * P, 3.5f * H, z)
        }
        addStuds(centralBody, bodyWhiteStuds, whiteAbs, "CentralBodyStudsWhite")
        addStuds(centralBody, bodyLavStuds, lavenderAbs, "CentralBodyStudsLavender")

        // 2. NOSE
        val nose = MeshNode("Nose").also { modelGroup.add(it) }
        val noseChinPts = listOf(
            2.6f * P to 3.0f * P, 1.6f * P to 6.8f * P, 0.7f * P to 9.2f * P,
            -0.7f * P to 9.2f * P, -1.6f * P to 6.8f * P, -2.6f * P to 3.0f * P
        )
        addPlate(nose, noseChinPts, 1.6f * H, purpleAbs, "NoseUndersideWedge", -1.8f * H)

        val noseMainPts = listOf(
            2.8f * P to 2.8f * P, 1.8f * P to 6.8f * P, 0.75f * P to 9.8f * P,
            -0.75f * P to 9.8f * P, -1.8f * P to 6.8f * P, -2.8f * P to 2.8f * P
        )
        addPlate(nose, noseMainPts, 2 * H, whiteAbs, "NoseMainWedge", 0f)

        val noseTopPts = listOf(
            1.4f * P to 3.4f * P, 0.9f * P to 7.0f * P, 0.45f * P to 8.8f * P,
            -0.45f * P to 8.8f * P, -0.9f * P to 7.0f * P, -1.4f * P to 3.4f * P
        )
        addPlate(nose, noseTopPts, 1.1f * H, whiteAbs, "NoseUpperSlope", 2 * H)

        addBox(nose, 1 * P, 0.7f * H, 2.2f * P, lavenderAbs, "NoseCenterLavenderTile", 0f, 3.45f * H, -5.4f * P)
        addBox(nose, 1.1f * P, 1.2f * H, 1.2f * P, whiteAbs, "NosePointedTip", 0f, 1.0f * H, -10.1f * P)
        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            addBox(nose, 0.75f * P, 0.8f * H, 1.5f * P, orangeAbs, "NoseAccent$s", side * 1.45f * P, 2.35f * H, -5.6f * P)
            addBox(nose, 0.75f * P, 0.85f * H, 0.7f * P, navyAbs, "NoseLightHousing$s", side * 1.05f * P, -0.75f * H, -6.9f * P)
            val lensMesh = trackMesh(MeshBuilder.createCylinder(0.0046f, 0.0046f, 0.004f, 14, rotateX90 = true))
            val lens = MeshNode("NoseFrontLight$s", lensMesh, cyanLightMat)
            lens.setPosition(side * 1.05f * P, -0.75f * H, -7.28f * P)
            nose.add(lens)
        }
        val noseStuds = mutableListOf<Triple<Float, Float, Float>>()
        for (z in floatArrayOf(-4.2f * P, -5.2f * P, -6.2f * P, -7.2f * P)) {
            addSymStudPair(noseStuds, 0.5f * P, 3.1f * H, z)
        }
        noseStuds.add(Triple(0f, 3.1f * H, -8.1f * P))
        noseStuds.add(Triple(0f, 1.6f * H, -10.1f * P))
        addStuds(nose, noseStuds, whiteAbs, "NoseStudsWhite")

        // 3. COCKPIT
        val cockpit = MeshNode("Cockpit").also { modelGroup.add(it) }
        addBox(cockpit, 2.7f * P, 0.8f * H, 4.8f * P, navyAbs, "CockpitFloor", 0f, 2.2f * H, -1.1f * P)
        for (side in intArrayOf(-1, 1)) {
            addBox(cockpit, 0.4f * P, 1.1f * H, 4.6f * P, navyAbs, if (side < 0) "CockpitWallL" else "CockpitWallR", side * 1.15f * P, 3.0f * H, -1.1f * P)
        }
        addBox(cockpit, 1.2f * P, 0.9f * H, 1.2f * P, navyAbs, "PilotSeatBase", 0f, 2.9f * H, -0.6f * P)
        addBox(cockpit, 1.1f * P, 2.0f * H, 0.55f * P, purpleAbs, "PilotSeatBack", 0f, 3.8f * H, 0.15f * P)
        addBox(cockpit, 1.2f * P, 1.1f * H, 0.8f * P, navyAbs, "CockpitConsole", 0f, 3.1f * H, -2.4f * P)
        addBox(cockpit, 0.5f * P, 0.4f * H, 0.3f * P, cyanLightMat, "CockpitInstrumentDisplay", 0f, 3.75f * H, -2.3f * P)

        // Curved translucent canopy profile (z, y) in Cockpit space
        val canopyProfile = listOf(
            2.6f * P to 0f,
            -2.4f * P to 0f,
            -2.0f * P to 1.6f * H,
            -1.4f * P to 2.9f * H,
            -0.7f * P to 3.8f * H,
            0.1f * P to 4.0f * H,
            0.8f * P to 3.7f * H,
            1.6f * P to 3.1f * H,
            2.2f * P to 2.7f * H
        )
        val canopyMesh = trackMesh(
            MeshBuilder.createProfileExtrudedX(
                profilePts = canopyProfile,
                widthX = 2.5f * P,
                offsetY = 2.8f * H,
                offsetZ = -1.0f * P
            )
        )
        cockpit.add(MeshNode("CockpitCanopy", canopyMesh, canopyGlass))
        addBox(cockpit, 2.65f * P, 1.0f * H, 0.8f * P, purpleAbs, "CockpitRearFrame", 0f, 3.3f * H, 1.45f * P)

        // 4. LEFT WING & RIGHT WING
        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            val wing = MeshNode(if (side < 0) "LeftWing" else "RightWing").also { modelGroup.add(it) }
            addPlate(
                wing,
                listOf(3.0f * P to 0.6f * P, 7.6f * P to -3.2f * P, 7.6f * P to -4.8f * P, 3.0f * P to -4.5f * P),
                1.0f * H, purpleAbs, "WingUnderSpar$s", -1.0f * H, side
            )
            addPlate(
                wing,
                listOf(3.0f * P to 1.4f * P, 8.6f * P to -2.6f * P, 8.6f * P to -5.4f * P, 3.0f * P to -4.8f * P),
                1.1f * H, whiteAbs, "WingMainPlate$s", 0f, side
            )
            addPlate(
                wing,
                listOf(3.0f * P to 0.6f * P, 6.8f * P to -2.2f * P, 6.8f * P to -4.4f * P, 3.0f * P to -4.2f * P),
                1.0f * H, lavenderAbs, "WingLavenderLayer$s", 1.0f * H, side
            )
            addPlate(
                wing,
                listOf(4.2f * P to 1.0f * P, 8.5f * P to -2.2f * P, 8.5f * P to -3.4f * P, 4.2f * P to -0.2f * P),
                1.05f * H, orangeAbs, "WingLeadingOrange$s", 1.0f * H, side
            )
            addBox(wing, 1.05f * P, 1.3f * H, 3.2f * P, orangeAbs, "WingTipBlock$s", side * 9.05f * P, 0.65f * H, 3.9f * P)
            addBox(wing, 0.65f * P, 1.6f * H, 2.1f * P, orangeAbs, "WingTipFin$s", side * 9.2f * P, 2.1f * H, 4.35f * P)
            addBox(wing, 0.65f * P, 0.7f * H, 1.3f * P, whiteAbs, "WingTipCap$s", side * 9.2f * P, 3.25f * H, 4.65f * P)

            val wWhite = mutableListOf<Triple<Float, Float, Float>>()
            val wLav = mutableListOf<Triple<Float, Float, Float>>()
            val wOrange = mutableListOf<Triple<Float, Float, Float>>()
            for ((ax, az) in listOf(
                4.0f to 1.0f, 4.0f to 2.0f, 4.0f to 3.0f,
                5.0f to 1.5f, 5.0f to 2.5f, 5.0f to 3.5f,
                6.0f to 2.5f, 6.0f to 3.5f
            )) {
                wLav.add(Triple(side * ax * P, 2.0f * H, az * P))
            }
            for ((ax, az) in listOf(7.4f to 3.5f, 7.4f to 4.5f, 8.2f to 3.8f, 8.2f to 4.8f)) {
                wWhite.add(Triple(side * ax * P, 1.1f * H, az * P))
            }
            for ((ax, az) in listOf(5.0f to 0.2f, 6.0f to 0.9f, 7.0f to 1.7f, 8.0f to 2.4f)) {
                wOrange.add(Triple(side * ax * P, 2.05f * H, az * P))
            }
            wOrange.add(Triple(side * 9.05f * P, 1.3f * H, 2.9f * P))
            wWhite.add(Triple(side * 9.2f * P, 3.6f * H, 4.65f * P))
            addStuds(wing, wWhite, whiteAbs, "WingStudsWhite$s")
            addStuds(wing, wLav, lavenderAbs, "WingStudsLav$s")
            addStuds(wing, wOrange, orangeAbs, "WingStudsOrange$s")
        }

        // 5. LEFT ENGINE & RIGHT ENGINE
        val engineX = 2.05f * P
        val engineY = 1.6f * H
        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            val engineGroup = MeshNode(if (side < 0) "LeftEngine" else "RightEngine").also {
                it.setPosition(side * engineX, engineY, 5.2f * P)
                modelGroup.add(it)
            }
            val collar = MeshNode("EngineCollar$s", trackMesh(MeshBuilder.createCylinder(1.12f * P, 1.18f * P, 1.4f * P, 18, rotateX90 = true)), whiteAbs)
            collar.setPosition(0f, 0f, -0.5f * P)
            engineGroup.add(collar)

            val housing = MeshNode("EngineHousing$s", trackMesh(MeshBuilder.createCylinder(1.22f * P, 1.18f * P, 1.6f * P, 18, rotateX90 = true)), purpleAbs)
            housing.setPosition(0f, 0f, 0.75f * P)
            engineGroup.add(housing)

            for (angle in floatArrayOf(0f, (PI / 2).toFloat(), PI.toFloat(), (PI * 1.5).toFloat())) {
                val rib = MeshNode("EngineRib$s", trackMesh(MeshBuilder.createBox(0.28f * P, 0.36f * P, 1.35f * P)), lavenderAbs)
                rib.setPosition(cos(angle) * 1.18f * P, sin(angle) * 1.18f * P, 0.7f * P)
                rib.setRotationDeg(0f, 0f, Math.toDegrees(angle.toDouble()).toFloat())
                engineGroup.add(rib)
            }

            val nozzle = MeshNode("EngineNozzleRing$s", trackMesh(MeshBuilder.createCylinder(1.06f * P, 0.92f * P, 0.95f * P, 18, rotateX90 = true)), navyAbs)
            nozzle.setPosition(0f, 0f, 1.85f * P)
            engineGroup.add(nozzle)

            val throat = MeshNode("EngineThroat$s", trackMesh(MeshBuilder.createCylinder(0.84f * P, 0.78f * P, 0.35f * P, 18, rotateX90 = true)), technicDark)
            throat.setPosition(0f, 0f, 2.22f * P)
            engineGroup.add(throat)

            val coreMat = BrickMaterial(
                0.404f, 0.910f, 0.976f,
                roughness = 0.16f, metalness = 0.1f,
                emissiveR = 0.133f, emissiveG = 0.827f, emissiveB = 0.933f, emissiveIntensity = 0.5f
            )
            engineCoreMats.add(coreMat)
            val core = MeshNode("EngineCore$s", trackMesh(MeshBuilder.createCylinder(0.70f * P, 0.70f * P, 0.18f * P, 18, rotateX90 = true)), coreMat)
            core.setPosition(0f, 0f, 2.34f * P)
            engineGroup.add(core)

            val exhaustAnchor = MeshNode(if (side < 0) "LeftEngineExhaust" else "RightEngineExhaust")
            exhaustAnchor.setPosition(side * engineX, engineY, 7.56f * P)
            modelGroup.add(exhaustAnchor)
            exhaustAnchors.add(exhaustAnchor)
        }

        // 6. TOP-MOUNTED LASER CANNON
        val topCannon = MeshNode("TopLaserCannon").also {
            it.setPosition(0f, 4.8f * H, 2.15f * P)
            modelGroup.add(it)
        }
        val turntable = MeshNode("CannonTurntableBase", trackMesh(MeshBuilder.createCylinder(0.75f * P, 0.85f * P, 0.65f * H, 16)), navyAbs)
        turntable.setPosition(0f, 0.32f * H, 0f)
        topCannon.add(turntable)
        addBox(topCannon, 1.1f * P, 1.25f * H, 1.2f * P, purpleAbs, "CannonMountBracket", 0f, 1.2f * H, 0.05f * P)

        val barrelGroup = MeshNode("CannonBarrelGroup").also {
            cannonBarrelBaseZ = -0.05f * P
            it.setPosition(0f, 2.15f * H, cannonBarrelBaseZ)
            topCannon.add(it)
        }
        cannonBarrelGroup = barrelGroup

        addBox(barrelGroup, 1.25f * P, 1.0f * H, 1.65f * P, navyAbs, "CannonReceiver", 0f, 0f, 0.1f * P)
        addBox(barrelGroup, 0.85f * P, 0.45f * H, 1.2f * P, whiteAbs, "CannonTopCap", 0f, 0.72f * H, 0.15f * P)
        for (side in intArrayOf(-1, 1)) {
            addBox(barrelGroup, 0.28f * P, 0.55f * H, 0.95f * P, purpleAbs, if (side < 0) "CannonPodL" else "CannonPodR", side * 0.72f * P, 0f, 0.1f * P)
        }
        val barrelMain = MeshNode("CannonMainBarrel", trackMesh(MeshBuilder.createCylinder(0.24f * P, 0.30f * P, 2.1f * P, 14, rotateX90 = true)), technicDark)
        barrelMain.setPosition(0f, 0f, -1.65f * P)
        barrelGroup.add(barrelMain)

        val barrelCollar = MeshNode("CannonCollar", trackMesh(MeshBuilder.createCylinder(0.36f * P, 0.36f * P, 0.5f * P, 14, rotateX90 = true)), purpleAbs)
        barrelCollar.setPosition(0f, 0f, -1.05f * P)
        barrelGroup.add(barrelCollar)

        val emitterShroud = MeshNode("CannonMuzzleShroud", trackMesh(MeshBuilder.createCylinder(0.30f * P, 0.26f * P, 0.45f * P, 14, rotateX90 = true)), navyAbs)
        emitterShroud.setPosition(0f, 0f, -2.75f * P)
        barrelGroup.add(emitterShroud)

        val emitterCore = MeshNode("CannonRedEmitterCore", trackMesh(MeshBuilder.createCylinder(0.18f * P, 0.18f * P, 0.28f * P, 14, rotateX90 = true)), redEmitterMat)
        emitterCore.setPosition(0f, 0f, -2.92f * P)
        barrelGroup.add(emitterCore)

        val muzzleAnchor = MeshNode("LaserMuzzleAnchor").also {
            it.setPosition(0f, 0f, -3.15f * P)
            barrelGroup.add(it)
        }
        cannonMuzzleAnchor = muzzleAnchor

        // 7. TAIL STABILISER
        val tailStabiliser = MeshNode("TailStabiliser").also {
            it.setPosition(0f, 4.8f * H, 4.4f * P)
            modelGroup.add(it)
        }
        val finProfile = listOf(
            -1.2f * P to 0f,
            1.7f * P to 0f,
            2.1f * P to 5.2f * H,
            0.8f * P to 5.2f * H
        )
        val finMesh = trackMesh(MeshBuilder.createProfileExtrudedX(finProfile, 0.72f * P))
        tailStabiliser.add(MeshNode("TailFinCore", finMesh, whiteAbs))
        addBox(tailStabiliser, 0.86f * P, 1.2f * H, 1.6f * P, purpleAbs, "TailFinTopCap", 0f, 5.5f * H, 1.45f * P)
        addBox(tailStabiliser, 0.86f * P, 1.3f * H, 0.95f * P, purpleAbs, "TailFinBaseTrim", 0f, 0.65f * H, 1.35f * P)
        addStuds(
            tailStabiliser,
            listOf(Triple(0f, 6.1f * H, 1.05f * P), Triple(0f, 6.1f * H, 1.85f * P)),
            purpleAbs,
            "TailFinStuds"
        )

        // 8. LANDING GEAR
        val landingGear = MeshNode("LandingGear").also { modelGroup.add(it) }
        val jointY = -3.0f * H
        val strutLen = 2.0f * H
        val footH = 0.75f * H

        val fPivot = MeshNode("FrontLandingLegPivot").also {
            it.setPosition(0f, jointY, -4.2f * P)
            landingGear.add(it)
        }
        frontLegPivot = fPivot
        fPivot.add(MeshNode("FrontGearJoint", trackMesh(MeshBuilder.createCylinder(0.42f * P, 0.42f * P, 1.1f * P, 12, rotateZ90 = true)), technicDark))
        addBox(fPivot, 0.85f * P, strutLen, 0.9f * P, purpleAbs, "FrontGearStrut", 0f, -strutLen * 0.5f, 0f, withSeam = false)
        addBox(fPivot, 1.8f * P, footH, 2.1f * P, navyAbs, "FrontGearFootPlate", 0f, -strutLen - footH * 0.5f, -0.25f * P, withSeam = false)

        for (side in intArrayOf(-1, 1)) {
            val s = if (side < 0) "L" else "R"
            val rPivot = MeshNode(if (side < 0) "LeftRearLandingLegPivot" else "RightRearLandingLegPivot").also {
                it.setPosition(side * 2.35f * P, jointY, 2.6f * P)
                landingGear.add(it)
            }
            if (side < 0) leftRearLegPivot = rPivot else rightRearLegPivot = rPivot

            rPivot.add(MeshNode("RearGearJoint$s", trackMesh(MeshBuilder.createCylinder(0.42f * P, 0.42f * P, 1.15f * P, 12, rotateX90 = true)), technicDark))
            addBox(rPivot, 0.85f * P, strutLen, 0.95f * P, purpleAbs, "RearGearStrut$s", 0f, -strutLen * 0.5f, 0f, withSeam = false)
            addBox(rPivot, 1.7f * P, footH, 2.3f * P, navyAbs, "RearGearFootPlate$s", 0f, -strutLen - footH * 0.5f, 0f, withSeam = false)
        }

        // Normalize to 0.30m wingspan and center pivot on CentralBody
        val rawWingspan = 19.05f * P
        val uniformScale = TARGET_WINGSPAN_METERS / rawWingspan
        modelGroup.setScale(uniformScale, uniformScale, uniformScale)
        val centerOffsetY = 0.8f * H * uniformScale
        val centerOffsetZ = 1.5f * P * uniformScale
        modelGroup.setPosition(0f, -centerOffsetY, -centerOffsetZ)
        root.add(modelGroup)

        // Extended landing gear bottom = (-3.0 - 2.0 - 0.75) * H = -5.75 * H
        val minYLocal = (-5.75f * H) * uniformScale - centerOffsetY
        groundRestOffsetY = max(0.01f, -minYLocal)

        // Thruster plume meshes
        fun makePlume(maxR: Float, length: Float): GlMesh {
            val profile = listOf(
                maxR * 0.8f to 0f,
                maxR * 1.0f to length * 0.12f,
                maxR * 0.9f to length * 0.34f,
                maxR * 0.62f to length * 0.62f,
                maxR * 0.28f to length * 0.85f,
                maxR * 0.03f to length * 1.0f
            )
            return trackMesh(MeshBuilder.createPlumeLathe(profile, 20))
        }
        plumeCoreMesh = makePlume(0.0085f, 0.048f)
        plumeMidMesh = makePlume(0.0124f, 0.068f)
        plumeOuterMesh = makePlume(0.0168f, 0.086f)
        shockRingMesh = trackMesh(MeshBuilder.createRingXY(0.0038f, 0.0095f, 18))
        contactShadowMesh = trackMesh(MeshBuilder.createQuadXZ(0.34f, 0.34f))

        // Partition render buckets
        fun collectBuckets(node: MeshNode) {
            if (node.mesh != null && node.material != null) {
                if (node.material.alpha < 0.99f) {
                    transparentNodes.add(node)
                } else {
                    opaqueNodes.add(node)
                }
            }
            for (c in node.children) collectBuckets(c)
        }
        collectBuckets(root)

        setLandingGearDeployment(1f)
    }

    fun setLandingGearDeployment(deploy: Float) {
        val d = deploy.coerceIn(0f, 1f)
        val retract = 1f - d
        frontLegPivot?.rotXDeg = -retract * 86.4f
        leftRearLegPivot?.rotZDeg = retract * 82.8f
        rightRearLegPivot?.rotZDeg = -retract * 82.8f
    }

    fun updateEffects(
        elapsed: Float,
        enginePower: Float,
        laserFlashIntensity: Float,
        engineGlow: Float? = null,
        forwardThrust: Float = 0f
    ) {
        val pwr = enginePower.coerceIn(0f, 1f)
        val thrust = forwardThrust.coerceIn(0f, 1f)
        val tSmooth = ((thrust - 0.04f) / (0.88f - 0.04f)).coerceIn(0f, 1f)
        val colorMix = tSmooth * tSmooth * (3f - 2f * tSmooth)
        val glow = (engineGlow ?: if (pwr > 0.01f) max(0.25f, pwr) else 0f).coerceIn(0f, 1f)
        val active = pwr > 0.03f
        val fSmooth = if (active) ((pwr - 0.03f) / (0.14f - 0.03f)).coerceIn(0f, 1f) else 0f
        val flameVis = fSmooth * fSmooth * (3f - 2f * fSmooth)

        currentActive = active
        currentPower = pwr
        currentThrust = thrust
        currentElapsed = elapsed
        currentFlameVis = flameVis
        currentColorMix = colorMix

        for (cMat in engineCoreMats) {
            val mixAmt = if (active) colorMix else 0f
            cMat.r = lerp(0.404f, 1.0f, mixAmt)
            cMat.g = lerp(0.910f, 0.875f, mixAmt)
            cMat.b = lerp(0.976f, 0.522f, mixAmt)
            cMat.emissiveR = lerp(0.133f, 1.0f, mixAmt)
            cMat.emissiveG = lerp(0.827f, 0.482f, mixAmt)
            cMat.emissiveB = lerp(0.933f, 0.0f, mixAmt)
            cMat.emissiveIntensity = when {
                active -> 0.45f + max(glow, pwr) * 2.4f + colorMix * 1.1f
                glow > 0.02f -> 0.24f
                else -> 0.06f
            }
        }

        val flash = laserFlashIntensity.coerceIn(0f, 1f)
        cannonEmitterMat?.emissiveIntensity = 1.0f + flash * 4.5f
        cannonBarrelGroup?.posZ = cannonBarrelBaseZ + flash * 0.008f
    }

    fun drawWithRootMatrix(
        parentWorldMatrix: FloatArray,
        viewProjMatrix: FloatArray,
        cameraPos: FloatArray,
        brickLocs: BrickShaderLocs,
        thrusterLocs: ThrusterShaderLocs,
        unlitLocs: UnlitShaderLocs
    ) {
        root.updateWorldMatrices(parentWorldMatrix)
        drawInternal(viewProjMatrix, cameraPos, brickLocs, thrusterLocs, unlitLocs)
    }

    fun draw(
        viewProjMatrix: FloatArray,
        cameraPos: FloatArray,
        brickLocs: BrickShaderLocs,
        thrusterLocs: ThrusterShaderLocs,
        unlitLocs: UnlitShaderLocs
    ) {
        root.updateWorldMatrices(null)
        drawInternal(viewProjMatrix, cameraPos, brickLocs, thrusterLocs, unlitLocs)
    }

    private fun drawInternal(
        viewProjMatrix: FloatArray,
        cameraPos: FloatArray,
        brickLocs: BrickShaderLocs,
        thrusterLocs: ThrusterShaderLocs,
        unlitLocs: UnlitShaderLocs
    ) {

        val mvp = FloatArray(16)

        // 1. Opaque LEGO bricks
        GLES30.glUseProgram(brickLocs.program)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glUniform3f(brickLocs.cameraPosLoc, cameraPos[0], cameraPos[1], cameraPos[2])
        GLES30.glUniform1f(brickLocs.isShadowDiscLoc, 0f)

        for (node in opaqueNodes) {
            if (!node.visible) continue
            val mesh = node.mesh ?: continue
            val mat = node.material ?: continue
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, node.worldMatrix, 0)
            GLES30.glUniformMatrix4fv(brickLocs.mvpLoc, 1, false, mvp, 0)
            GLES30.glUniformMatrix4fv(brickLocs.modelLoc, 1, false, node.worldMatrix, 0)
            GLES30.glUniform4f(brickLocs.baseColorLoc, mat.r, mat.g, mat.b, mat.alpha)
            GLES30.glUniform3f(brickLocs.emissiveColorLoc, mat.emissiveR, mat.emissiveG, mat.emissiveB)
            GLES30.glUniform1f(brickLocs.emissiveIntensityLoc, mat.emissiveIntensity)
            GLES30.glUniform1f(brickLocs.roughnessLoc, mat.roughness)
            GLES30.glUniform1f(brickLocs.metalnessLoc, mat.metalness)
            mesh.draw(brickLocs.posLoc, brickLocs.normLoc, brickLocs.uvLoc)
        }

        // 2. Translucent cockpit canopy
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        for (node in transparentNodes) {
            if (!node.visible) continue
            val mesh = node.mesh ?: continue
            val mat = node.material ?: continue
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, node.worldMatrix, 0)
            GLES30.glUniformMatrix4fv(brickLocs.mvpLoc, 1, false, mvp, 0)
            GLES30.glUniformMatrix4fv(brickLocs.modelLoc, 1, false, node.worldMatrix, 0)
            GLES30.glUniform4f(brickLocs.baseColorLoc, mat.r, mat.g, mat.b, mat.alpha)
            GLES30.glUniform3f(brickLocs.emissiveColorLoc, mat.emissiveR, mat.emissiveG, mat.emissiveB)
            GLES30.glUniform1f(brickLocs.emissiveIntensityLoc, mat.emissiveIntensity)
            GLES30.glUniform1f(brickLocs.roughnessLoc, mat.roughness)
            GLES30.glUniform1f(brickLocs.metalnessLoc, mat.metalness)
            mesh.draw(brickLocs.posLoc, brickLocs.normLoc, brickLocs.uvLoc)
        }

        // 3. Thruster plasma plumes & Mach shock rings
        if (currentActive) {
            drawThrusterPlumes(viewProjMatrix, thrusterLocs, unlitLocs)
        }

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawThrusterPlumes(
        viewProjMatrix: FloatArray,
        tLocs: ThrusterShaderLocs,
        uLocs: UnlitShaderLocs
    ) {
        val pwr = currentPower
        val thrust = currentThrust
        val elapsed = currentElapsed
        val flameVis = currentFlameVis
        val colorMix = currentColorMix

        val flickerA = 0.92f + sin(elapsed * 34f) * 0.08f
        val flickerB = 0.94f + cos(elapsed * 47f) * 0.06f
        val lenScale = (0.36f + pwr.pow(1.1f) * 0.36f + thrust * 1.14f) * flickerA * (0.35f + 0.65f * flameVis)
        val coreLenScale = lenScale * (1.0f + colorMix * 0.14f)
        val radScale = (0.76f + pwr * 0.24f + thrust * 0.22f) * flickerB * (0.5f + 0.5f * flameVis)

        val plumeModel = FloatArray(16)
        val mvp = FloatArray(16)

        GLES30.glUseProgram(tLocs.program)
        GLES30.glUniform1f(tLocs.timeLoc, elapsed)
        GLES30.glUniform1f(tLocs.powerLoc, pwr)

        for (anchor in exhaustAnchors) {
            // Mid plume
            System.arraycopy(anchor.worldMatrix, 0, plumeModel, 0, 16)
            Matrix.scaleM(plumeModel, 0, radScale, radScale, lenScale)
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, plumeModel, 0)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glUniformMatrix4fv(tLocs.mvpLoc, 1, false, mvp, 0)
            GLES30.glUniform1f(tLocs.flutterLoc, 0.85f)
            GLES30.glUniform1f(tLocs.fresnelLoc, 1.25f)
            GLES30.glUniform1f(tLocs.opacityLoc, flameVis * minOf(0.98f, 0.64f + pwr * 0.16f + colorMix * 0.16f))
            GLES30.glUniform3f(tLocs.coreColorLoc, lerp(0.58f, 1.0f, colorMix), lerp(0.95f, 0.64f, colorMix), lerp(1.0f, 0.12f, colorMix))
            GLES30.glUniform3f(tLocs.outerColorLoc, lerp(0.06f, 0.98f, colorMix), lerp(0.68f, 0.28f, colorMix), lerp(0.98f, 0.02f, colorMix))
            plumeMidMesh.draw(tLocs.posLoc, tLocs.normLoc, tLocs.uvLoc)

            // Core plume
            System.arraycopy(anchor.worldMatrix, 0, plumeModel, 0, 16)
            Matrix.scaleM(plumeModel, 0, radScale, radScale, coreLenScale)
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, plumeModel, 0)
            GLES30.glUniformMatrix4fv(tLocs.mvpLoc, 1, false, mvp, 0)
            GLES30.glUniform1f(tLocs.flutterLoc, 0.55f)
            GLES30.glUniform1f(tLocs.fresnelLoc, 0.75f)
            GLES30.glUniform1f(tLocs.opacityLoc, flameVis * minOf(1f, 0.82f + pwr * 0.12f + colorMix * 0.08f))
            GLES30.glUniform3f(tLocs.coreColorLoc, lerp(0.92f, 1.0f, colorMix), lerp(1.0f, 0.99f, colorMix), lerp(1.0f, 0.88f, colorMix))
            GLES30.glUniform3f(tLocs.outerColorLoc, lerp(0.35f, 1.0f, colorMix), lerp(0.92f, 0.84f, colorMix), lerp(1.0f, 0.25f, colorMix))
            plumeCoreMesh.draw(tLocs.posLoc, tLocs.normLoc, tLocs.uvLoc)

            // Outer additive aura
            System.arraycopy(anchor.worldMatrix, 0, plumeModel, 0, 16)
            Matrix.scaleM(plumeModel, 0, radScale, radScale, lenScale)
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, plumeModel, 0)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glUniformMatrix4fv(tLocs.mvpLoc, 1, false, mvp, 0)
            GLES30.glUniform1f(tLocs.flutterLoc, 1.0f)
            GLES30.glUniform1f(tLocs.fresnelLoc, 1.75f)
            GLES30.glUniform1f(tLocs.opacityLoc, flameVis * minOf(0.78f, 0.28f + pwr * 0.18f + colorMix * 0.28f))
            GLES30.glUniform3f(tLocs.coreColorLoc, lerp(0.18f, 1.0f, colorMix), lerp(0.78f, 0.46f, colorMix), lerp(1.0f, 0.05f, colorMix))
            GLES30.glUniform3f(tLocs.outerColorLoc, lerp(0.02f, 0.92f, colorMix), lerp(0.42f, 0.18f, colorMix), lerp(0.92f, 0.01f, colorMix))
            plumeOuterMesh.draw(tLocs.posLoc, tLocs.normLoc, tLocs.uvLoc)
        }

        // Mach shock rings
        if (pwr > 0.12f) {
            GLES30.glUseProgram(uLocs.program)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            val rColR = lerp(0.729f, 1.0f, colorMix)
            val rColG = lerp(0.953f, 0.902f, colorMix)
            val rColB = lerp(1.0f, 0.600f, colorMix)

            for (anchor in exhaustAnchors) {
                for (idx in 0 until 2) {
                    val travel = ((elapsed * (2.6f + pwr * 1.8f + thrust * 1.4f) + idx * 0.5f) % 1f)
                    val zOff = 0.008f + travel * (0.022f + pwr * 0.032f + thrust * 0.052f)
                    val rScale = (1.0f - travel * 0.52f) * (0.72f + pwr * 0.25f + thrust * 0.28f)
                    val rAlpha = flameVis * (1f - travel) * (0.22f + pwr * 0.28f + colorMix * 0.26f)

                    System.arraycopy(anchor.worldMatrix, 0, plumeModel, 0, 16)
                    Matrix.translateM(plumeModel, 0, 0f, 0f, zOff)
                    Matrix.scaleM(plumeModel, 0, rScale, rScale, 1f)
                    Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, plumeModel, 0)
                    GLES30.glUniformMatrix4fv(uLocs.mvpLoc, 1, false, mvp, 0)
                    GLES30.glUniform4f(uLocs.colorLoc, rColR, rColG, rColB, rAlpha)
                    shockRingMesh.draw(uLocs.posLoc, -1, uLocs.uvLoc)
                }
            }
        }
    }

    fun drawContactShadow(
        viewProjMatrix: FloatArray,
        shadowModelMatrix: FloatArray,
        opacity: Float,
        brickLocs: BrickShaderLocs
    ) {
        val mvp = FloatArray(16)
        Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, shadowModelMatrix, 0)
        GLES30.glUseProgram(brickLocs.program)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glUniformMatrix4fv(brickLocs.mvpLoc, 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(brickLocs.modelLoc, 1, false, shadowModelMatrix, 0)
        GLES30.glUniform4f(brickLocs.baseColorLoc, 0f, 0f, 0f, opacity)
        GLES30.glUniform1f(brickLocs.isShadowDiscLoc, 1f)
        contactShadowMesh.draw(brickLocs.posLoc, brickLocs.normLoc, brickLocs.uvLoc)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    fun release() {
        for (m in allMeshes) m.release()
        allMeshes.clear()
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

class BrickShaderLocs(val program: Int) {
    val mvpLoc = GLES30.glGetUniformLocation(program, "uMvpMatrix")
    val modelLoc = GLES30.glGetUniformLocation(program, "uModelMatrix")
    val cameraPosLoc = GLES30.glGetUniformLocation(program, "uCameraPos")
    val baseColorLoc = GLES30.glGetUniformLocation(program, "uBaseColor")
    val emissiveColorLoc = GLES30.glGetUniformLocation(program, "uEmissiveColor")
    val emissiveIntensityLoc = GLES30.glGetUniformLocation(program, "uEmissiveIntensity")
    val roughnessLoc = GLES30.glGetUniformLocation(program, "uRoughness")
    val metalnessLoc = GLES30.glGetUniformLocation(program, "uMetalness")
    val isShadowDiscLoc = GLES30.glGetUniformLocation(program, "uIsShadowDisc")
    val posLoc = GLES30.glGetAttribLocation(program, "aPosition")
    val normLoc = GLES30.glGetAttribLocation(program, "aNormal")
    val uvLoc = GLES30.glGetAttribLocation(program, "aUv")
}

class ThrusterShaderLocs(val program: Int) {
    val mvpLoc = GLES30.glGetUniformLocation(program, "uMvpMatrix")
    val timeLoc = GLES30.glGetUniformLocation(program, "uTime")
    val powerLoc = GLES30.glGetUniformLocation(program, "uPower")
    val opacityLoc = GLES30.glGetUniformLocation(program, "uOpacity")
    val flutterLoc = GLES30.glGetUniformLocation(program, "uFlutter")
    val coreColorLoc = GLES30.glGetUniformLocation(program, "uCoreColor")
    val outerColorLoc = GLES30.glGetUniformLocation(program, "uOuterColor")
    val fresnelLoc = GLES30.glGetUniformLocation(program, "uFresnelPower")
    val posLoc = GLES30.glGetAttribLocation(program, "aPosition")
    val normLoc = GLES30.glGetAttribLocation(program, "aNormal")
    val uvLoc = GLES30.glGetAttribLocation(program, "aUv")
}

class UnlitShaderLocs(val program: Int) {
    val mvpLoc = GLES30.glGetUniformLocation(program, "uMvpMatrix")
    val colorLoc = GLES30.glGetUniformLocation(program, "uColor")
    val posLoc = GLES30.glGetAttribLocation(program, "aPosition")
    val uvLoc = GLES30.glGetAttribLocation(program, "aUv")
}
