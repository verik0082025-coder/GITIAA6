package io.verzu.reality

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.Surface
import android.view.SurfaceView
import com.google.android.filament.Box
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndexBuffer
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.MathUtils
import com.google.android.filament.RenderableManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.VertexBuffer
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.ChoreographerHelper
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.FilamentHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.filamat.MaterialBuilder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity() {

    companion object {
        init {
            Filament.init()
        }
    }

    private lateinit var surfaceView: SurfaceView
    private lateinit var uiHelper: UiHelper
    private lateinit var displayHelper: DisplayHelper

    private lateinit var engine: Engine
    private lateinit var renderer: Renderer
    private lateinit var scene: Scene
    private lateinit var view: View
    private lateinit var camera: Camera
    private lateinit var skybox: Skybox

    private lateinit var waterMaterial: Material
    private lateinit var environmentMaterial: Material
    private lateinit var waterInstance: MaterialInstance

    private var swapChain: SwapChain? = null
    private var sunLight = 0

    private val frameScheduler = FrameCallback()
    private val entities = mutableListOf<Int>()
    private val vertexBuffers = mutableListOf<VertexBuffer>()
    private val indexBuffers = mutableListOf<IndexBuffer>()
    private val materialInstances = mutableListOf<MaterialInstance>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE

        surfaceView = SurfaceView(this)
        setContentView(surfaceView)

        displayHelper = DisplayHelper(this)
        setupSurfaceView()
        setupFilament()
        setupView()
        setupMaterials()
        setupScene()
    }

    private fun setupSurfaceView() {
        uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        uiHelper.renderCallback = SurfaceCallback()
        uiHelper.attachTo(surfaceView)
    }

    private fun setupFilament() {
        engine = Engine.Builder()
            .featureLevel(Engine.FeatureLevel.FEATURE_LEVEL_1)
            .build()

        renderer = engine.createRenderer()
        frameScheduler.setRenderer(renderer)

        scene = engine.createScene()
        view = engine.createView()
        camera = engine.createCamera(engine.entityManager.create())
    }

    private fun setupView() {
        skybox = Skybox.Builder()
            .color(0.035f, 0.105f, 0.16f, 1.0f)
            .build(engine)

        scene.skybox = skybox
        view.camera = camera
        view.scene = scene
        view.isPostProcessingEnabled = true

        // Screen-space reflections are disabled by default in Filament.
        view.setScreenSpaceReflectionsOptions(
            View.ScreenSpaceReflectionsOptions().apply {
                enabled = true
                thickness = 0.22f
                bias = 0.025f
                maxDistance = 60.0f
                stride = 2.0f
            }
        )

        // Keep the first mobile preset conservative while enabling contact depth.
        view.setAmbientOcclusionOptions(
            View.AmbientOcclusionOptions().apply {
                enabled = true
                radius = 0.45f
                intensity = 0.8f
                resolution = 0.5f
                quality = View.QualityLevel.LOW
            }
        )

        view.setBloomOptions(
            View.BloomOptions().apply {
                enabled = true
                strength = 0.08f
                resolution = 256
                levels = 5
                quality = View.QualityLevel.LOW
            }
        )
        view.setAntiAliasing(View.AntiAliasing.FXAA)

        camera.setExposure(16.0f, 1.0f / 125.0f, 100.0f)
        camera.lookAt(
            0.0, 7.0, 18.0,
            0.0, 2.0, -18.0,
            0.0, 1.0, 0.0
        )
    }

    private fun setupMaterials() {
        MaterialBuilder.init()
        try {
            val waterVertex = """
                void materialVertex(inout MaterialVertexInputs material) {
                    vec3 p = material.worldPosition.xyz;
                    float t = materialParams.time;

                    float phaseA = p.x * 0.42 + t * 1.15;
                    float phaseB = p.z * 0.31 - t * 0.88;
                    float phaseC = (p.x + p.z) * 0.20 + t * 0.53;

                    float height =
                        sin(phaseA) * 0.105 +
                        cos(phaseB) * 0.075 +
                        sin(phaseC) * 0.035;

                    float slopeX =
                        cos(phaseA) * 0.0441 +
                        cos(phaseC) * 0.007;

                    float slopeZ =
                        -sin(phaseB) * 0.02325 +
                        cos(phaseC) * 0.007;

                    material.worldPosition.y += height;
                    material.worldNormal = normalize(vec3(-slopeX, 1.0, -slopeZ));
                }
            """.trimIndent()

            val waterFragment = """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);

                    vec3 n = normalize(getWorldNormalVector());
                    vec3 v = normalize(getWorldViewVector());
                    float fresnel = pow(1.0 - clamp(dot(n, v), 0.0, 1.0), 5.0);

                    vec3 deepWater = vec3(0.004, 0.045, 0.075);
                    vec3 reflectedTint = vec3(0.025, 0.19, 0.23);

                    material.baseColor = vec4(
                        mix(deepWater, reflectedTint, 0.12 + fresnel * 0.62),
                        1.0
                    );
                    material.metallic = 0.12;
                    material.roughness = 0.055;
                    material.reflectance = 0.82;
                    material.clearCoat = 1.0;
                    material.clearCoatRoughness = 0.035;
                }
            """.trimIndent()

            val waterPackage = MaterialBuilder()
                .name("VERZU_WATER")
                .platform(MaterialBuilder.Platform.MOBILE)
                .targetApi(MaterialBuilder.TargetApi.ALL)
                .shading(MaterialBuilder.Shading.LIT)
                .reflectionMode(MaterialBuilder.ReflectionMode.SCREEN_SPACE)
                .specularAntiAliasing(true)
                .uniformParameter(MaterialBuilder.UniformType.FLOAT, "time")
                .materialVertex(waterVertex)
                .material(waterFragment)
                .optimization(MaterialBuilder.Optimization.NONE)
                .build(engine)

            check(waterPackage.isValid) { "Water material compilation failed" }
            val waterBuffer = waterPackage.buffer
            waterMaterial = Material.Builder()
                .payload(waterBuffer, waterBuffer.remaining())
                .build(engine)

            val environmentFragment = """
                void material(inout MaterialInputs material) {
                    prepareMaterial(material);
                    material.baseColor = vec4(materialParams.tint, 1.0);
                }
            """.trimIndent()

            val environmentPackage = MaterialBuilder()
                .name("VERZU_ENVIRONMENT")
                .platform(MaterialBuilder.Platform.MOBILE)
                .targetApi(MaterialBuilder.TargetApi.ALL)
                .shading(MaterialBuilder.Shading.UNLIT)
                .uniformParameter(MaterialBuilder.UniformType.FLOAT3, "tint")
                .material(environmentFragment)
                .optimization(MaterialBuilder.Optimization.NONE)
                .build(engine)

            check(environmentPackage.isValid) { "Environment material compilation failed" }
            val environmentBuffer = environmentPackage.buffer
            environmentMaterial = Material.Builder()
                .payload(environmentBuffer, environmentBuffer.remaining())
                .build(engine)
        } finally {
            MaterialBuilder.shutdown()
        }

        waterInstance = waterMaterial.createInstance()
        waterInstance.setParameter("time", 0.0f)
        materialInstances.add(waterInstance)
    }

    private fun setupScene() {
        createWaterGrid()

        // A warm sun and angular shoreline give the reflection pass real scene content.
        addSphere(
            centerX = 0.0f,
            centerY = 10.5f,
            centerZ = -37.0f,
            radius = 1.8f,
            color = floatArrayOf(1.0f, 0.53f, 0.22f),
            latitudeSegments = 18,
            longitudeSegments = 28
        )

        addPyramid(-21.0f, -0.25f, -32.0f, 12.0f, 5.5f, 9.0f, floatArrayOf(0.035f, 0.105f, 0.12f))
        addPyramid(-8.0f, -0.25f, -29.0f, 11.0f, 7.2f, 10.0f, floatArrayOf(0.045f, 0.14f, 0.15f))
        addPyramid(6.5f, -0.25f, -31.0f, 14.0f, 6.0f, 11.0f, floatArrayOf(0.025f, 0.09f, 0.115f))
        addPyramid(21.0f, -0.25f, -34.0f, 10.0f, 4.5f, 8.0f, floatArrayOf(0.04f, 0.12f, 0.14f))

        sunLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.83f, 0.66f)
            .intensity(85_000.0f)
            .direction(0.18f, -0.62f, -1.0f)
            .castShadows(true)
            .build(engine, sunLight)

        scene.addEntity(sunLight)
    }

    private fun createWaterGrid() {
        val segments = 80
        val rowSize = segments + 1
        val vertexCount = rowSize * rowSize
        val floatSize = 4
        val stride = 9 * floatSize

        val tangentFrame = FloatArray(4)
        MathUtils.packTangentFrame(
            0.0f, 1.0f, 0.0f,
            1.0f, 0.0f, 0.0f,
            0.0f, 0.0f, -1.0f,
            tangentFrame
        )

        val vertexData = ByteBuffer.allocate(vertexCount * stride)
            .order(ByteOrder.nativeOrder())

        for (row in 0..segments) {
            val v = row.toFloat() / segments.toFloat()
            val z = 17.0f - v * 60.0f

            for (column in 0..segments) {
                val u = column.toFloat() / segments.toFloat()
                val x = (u - 0.5f) * 70.0f

                vertexData.putFloat(x)
                vertexData.putFloat(0.0f)
                vertexData.putFloat(z)

                tangentFrame.forEach { vertexData.putFloat(it) }

                vertexData.putFloat(u * 8.0f)
                vertexData.putFloat(v * 8.0f)
            }
        }
        vertexData.flip()

        val indexCount = segments * segments * 6
        val indexData = ByteBuffer.allocate(indexCount * 2)
            .order(ByteOrder.nativeOrder())

        for (row in 0 until segments) {
            for (column in 0 until segments) {
                val a = row * rowSize + column
                val b = a + 1
                val c = a + rowSize
                val d = c + 1

                // Winding is kept consistent; culling is disabled for this water surface.
                indexData.putShort(a.toShort())
                indexData.putShort(c.toShort())
                indexData.putShort(b.toShort())
                indexData.putShort(b.toShort())
                indexData.putShort(c.toShort())
                indexData.putShort(d.toShort())
            }
        }
        indexData.flip()

        val vertexBuffer = VertexBuffer.Builder()
            .bufferCount(1)
            .vertexCount(vertexCount)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, stride)
            .attribute(VertexBuffer.VertexAttribute.TANGENTS, 0, VertexBuffer.AttributeType.FLOAT4, 3 * floatSize, stride)
            .attribute(VertexBuffer.VertexAttribute.UV0, 0, VertexBuffer.AttributeType.FLOAT2, 7 * floatSize, stride)
            .build(engine)
        vertexBuffer.setBufferAt(engine, 0, vertexData)

        val indexBuffer = IndexBuffer.Builder()
            .indexCount(indexCount)
            .bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
        indexBuffer.setBuffer(engine, indexData)

        vertexBuffers.add(vertexBuffer)
        indexBuffers.add(indexBuffer)

        val entity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(Box(0.0f, 0.0f, -13.0f, 35.0f, 0.5f, 30.0f))
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vertexBuffer, indexBuffer, 0, indexCount)
            .material(0, waterInstance)
            .culling(false)
            .receiveShadows(false)
            .castShadows(false)
            .build(engine, entity)

        entities.add(entity)
        scene.addEntity(entity)
    }

    private fun addPyramid(
        centerX: Float,
        baseY: Float,
        centerZ: Float,
        width: Float,
        height: Float,
        depth: Float,
        color: FloatArray
    ) {
        val halfW = width * 0.5f
        val halfD = depth * 0.5f
        val positions = floatArrayOf(
            centerX, baseY + height, centerZ,
            centerX - halfW, baseY, centerZ - halfD,
            centerX + halfW, baseY, centerZ - halfD,
            centerX + halfW, baseY, centerZ + halfD,
            centerX - halfW, baseY, centerZ + halfD
        )
        val indices = shortArrayOf(
            0, 1, 2, 0, 2, 3, 0, 3, 4, 0, 4, 1,
            1, 4, 3, 1, 3, 2
        )

        val materialInstance = createEnvironmentInstance(color)
        val bounds = Box(centerX, baseY + height * 0.5f, centerZ, halfW, height * 0.5f, halfD)
        createPositionRenderable(positions, indices, materialInstance, bounds)
    }

    private fun addSphere(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        radius: Float,
        color: FloatArray,
        latitudeSegments: Int,
        longitudeSegments: Int
    ) {
        val rowSize = longitudeSegments + 1
        val vertexCount = (latitudeSegments + 1) * rowSize
        val positions = FloatArray(vertexCount * 3)
        var cursor = 0

        for (latitude in 0..latitudeSegments) {
            val theta = PI * latitude.toDouble() / latitudeSegments.toDouble()
            val ring = sin(theta).toFloat()
            val y = cos(theta).toFloat()

            for (longitude in 0..longitudeSegments) {
                val phi = 2.0 * PI * longitude.toDouble() / longitudeSegments.toDouble()
                positions[cursor++] = centerX + radius * ring * cos(phi).toFloat()
                positions[cursor++] = centerY + radius * y
                positions[cursor++] = centerZ + radius * ring * sin(phi).toFloat()
            }
        }

        val indexCount = latitudeSegments * longitudeSegments * 6
        val indices = ShortArray(indexCount)
        cursor = 0

        for (latitude in 0 until latitudeSegments) {
            for (longitude in 0 until longitudeSegments) {
                val a = latitude * rowSize + longitude
                val b = a + rowSize
                val c = a + 1
                val d = b + 1

                indices[cursor++] = a.toShort()
                indices[cursor++] = b.toShort()
                indices[cursor++] = c.toShort()
                indices[cursor++] = c.toShort()
                indices[cursor++] = b.toShort()
                indices[cursor++] = d.toShort()
            }
        }

        val materialInstance = createEnvironmentInstance(color)
        val bounds = Box(centerX, centerY, centerZ, radius, radius, radius)
        createPositionRenderable(positions, indices, materialInstance, bounds)
    }

    private fun createEnvironmentInstance(color: FloatArray): MaterialInstance {
        val instance = environmentMaterial.createInstance()
        instance.setParameter("tint", color[0], color[1], color[2])
        materialInstances.add(instance)
        return instance
    }

    private fun createPositionRenderable(
        positions: FloatArray,
        indices: ShortArray,
        materialInstance: MaterialInstance,
        bounds: Box
    ) {
        val vertexCount = positions.size / 3
        val vertexData = ByteBuffer.allocate(positions.size * 4)
            .order(ByteOrder.nativeOrder())
        positions.forEach { vertexData.putFloat(it) }
        vertexData.flip()

        val vertexBuffer = VertexBuffer.Builder()
            .bufferCount(1)
            .vertexCount(vertexCount)
            .attribute(
                VertexBuffer.VertexAttribute.POSITION,
                0,
                VertexBuffer.AttributeType.FLOAT3,
                0,
                3 * 4
            )
            .build(engine)
        vertexBuffer.setBufferAt(engine, 0, vertexData)

        val indexData = ByteBuffer.allocate(indices.size * 2)
            .order(ByteOrder.nativeOrder())
        indices.forEach { indexData.putShort(it) }
        indexData.flip()

        val indexBuffer = IndexBuffer.Builder()
            .indexCount(indices.size)
            .bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
        indexBuffer.setBuffer(engine, indexData)

        vertexBuffers.add(vertexBuffer)
        indexBuffers.add(indexBuffer)

        val entity = EntityManager.get().create()
        RenderableManager.Builder(1)
            .boundingBox(bounds)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vertexBuffer, indexBuffer, 0, indices.size)
            .material(0, materialInstance)
            .culling(false)
            .receiveShadows(false)
            .castShadows(false)
            .build(engine, entity)

        entities.add(entity)
        scene.addEntity(entity)
    }

    override fun onResume() {
        super.onResume()
        frameScheduler.post()
    }

    override fun onPause() {
        frameScheduler.remove()
        super.onPause()
    }

    override fun onDestroy() {
        frameScheduler.remove()
        if (::uiHelper.isInitialized) {
            uiHelper.detach()
        }

        if (::engine.isInitialized) {
            entities.forEach { entity ->
                engine.destroyEntity(entity)
                EntityManager.get().destroy(entity)
            }

            if (sunLight != 0) {
                engine.destroyEntity(sunLight)
                EntityManager.get().destroy(sunLight)
            }

            vertexBuffers.forEach { engine.destroyVertexBuffer(it) }
            indexBuffers.forEach { engine.destroyIndexBuffer(it) }
            materialInstances.forEach { engine.destroyMaterialInstance(it) }

            if (::waterMaterial.isInitialized) engine.destroyMaterial(waterMaterial)
            if (::environmentMaterial.isInitialized) engine.destroyMaterial(environmentMaterial)
            if (::renderer.isInitialized) engine.destroyRenderer(renderer)
            if (::view.isInitialized) engine.destroyView(view)
            if (::scene.isInitialized) engine.destroyScene(scene)
            if (::camera.isInitialized) {
                engine.destroyCameraComponent(camera.entity)
                EntityManager.get().destroy(camera.entity)
            }
            if (::skybox.isInitialized) engine.destroySkybox(skybox)

            engine.destroy()
        }

        super.onDestroy()
    }

    private inner class FrameCallback : ChoreographerHelper() {
        private var startTimeNanos = 0L

        override fun onFrame(frameTimeNanos: Long) {
            if (startTimeNanos == 0L) startTimeNanos = frameTimeNanos

            if (uiHelper.isReadyToRender && swapChain != null) {
                val elapsed = (frameTimeNanos - startTimeNanos) / 1_000_000_000.0f
                waterInstance.setParameter("time", elapsed)

                if (renderer.beginFrame(swapChain!!, frameTimeNanos)) {
                    renderer.render(view)
                    renderer.endFrame()
                }
            }
        }
    }

    private inner class SurfaceCallback : UiHelper.RendererCallback {
        override fun onNativeWindowChanged(surface: Surface) {
            swapChain?.let { engine.destroySwapChain(it) }
            swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
            displayHelper.attach(renderer, surfaceView.display)
        }

        override fun onDetachedFromSurface() {
            displayHelper.detach()
            swapChain?.let {
                engine.destroySwapChain(it)
                engine.flushAndWait()
                swapChain = null
            }
        }

        override fun onResized(width: Int, height: Int) {
            val aspect = width.toDouble() / height.toDouble()
            camera.setProjection(48.0, aspect, 0.1, 180.0, Camera.Fov.VERTICAL)
            view.viewport = Viewport(0, 0, width, height)
            FilamentHelper.synchronizePendingFrames(engine)
        }
    }
}
