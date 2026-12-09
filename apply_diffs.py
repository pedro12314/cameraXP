import re

# -------------
# DIFF 1 - CameraScreen.kt
# -------------
with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content1 = f.read()

start_str = "        val addedSensorIds = mutableSetOf<String>()"
end_str = "        list.sortBy { it.baseZoom }"

start_idx = content1.find(start_str)
end_idx = content1.find(end_str, start_idx) + len(end_str)

new_block_1 = """        val addedSensorIds = mutableSetOf<String>()
        // Cameras logiche "aggregate" (multi-cam, ownPhysicalSubIds.size > 1) che
        // vengono saltate nel primo giro perché le loro lenti fisiche verranno
        // aggiunte singolarmente nel secondo giro. Se PERÒ nessuna delle loro
        // physicalCameraIds viene poi effettivamente aggiunta (characteristics non
        // leggibili, filtro RGB troppo severo, ecc.) dobbiamo comunque aggiungere la
        // camera logica stessa come fallback, altrimenti quell'obiettivo sparisce del
        // tutto dalla lista.
        data class PendingLogical(val cameraId: String, val cameraInfo: androidx.camera.core.CameraInfo, val ownPhysicalSubIds: Set<String>)
        val pendingLogicals = mutableListOf<PendingLogical>()

        fun isLikelyColorLens(chars: android.hardware.camera2.CameraCharacteristics): Boolean {
            // Molte lenti fisiche "solo streaming" (usate esclusivamente dentro una
            // camera logica multi-cam) NON riportano la capability BACKWARD_COMPATIBLE
            // anche se sono normalissimi sensori RGB: quel controllo era troppo severo
            // e faceva sparire obiettivi validi. Ora includiamo per default ed
            // escludiamo solo se è verificabile che il sensore è mono o depth-only.
            val cfa = try {
                chars.get(android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)
            } catch (e: Exception) { null }
            if (cfa != null && cfa == android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_MONO) {
                return false
            }
            val capabilities = chars.get(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            if (capabilities != null &&
                capabilities.contains(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT) &&
                !capabilities.contains(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE)) {
                return false
            }
            return true
        }

        fun calculateLensData(chars: android.hardware.camera2.CameraCharacteristics, fallbackFocal: Float = 4.3f): Pair<Float, String> {
            val focalLengths = chars.get(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            val focal = focalLengths?.firstOrNull() ?: fallbackFocal

            val sensorSize = chars.get(android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val fov35mmEquiv = if (sensorSize != null && sensorSize.width > 0f && sensorSize.height > 0f) {
                val sensorDiagonal = kotlin.math.sqrt((sensorSize.width * sensorSize.width + sensorSize.height * sensorSize.height).toDouble()).toFloat()
                focal * (43.27f / sensorDiagonal)
            } else {
                focal * 6f
            }

            val minFocusDistance = chars.get(android.hardware.camera2.CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

            val label = when {
                minFocusDistance > 15f -> "M"
                fov35mmEquiv < 20f -> "UW"
                fov35mmEquiv < 36f -> "W"
                fov35mmEquiv < 85f -> "T"
                else -> "T+"
            }
            return focal to label
        }

        backCameras.forEach { cameraInfo ->
            val c2Info = try { androidx.camera.camera2.interop.Camera2CameraInfo.from(cameraInfo) } catch (e: Exception) { null }
            val cameraId = c2Info?.cameraId ?: "0"

            if (!addedSensorIds.contains(cameraId)) {
                val ownPhysicalSubIds: Set<String> = try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        manager.getCameraCharacteristics(cameraId).physicalCameraIds
                    } else emptySet()
                } catch (e: Exception) { emptySet() }

                if (ownPhysicalSubIds.size > 1 && physicalCameraIdsList.size > 1) {
                    pendingLogicals.add(PendingLogical(cameraId, cameraInfo, ownPhysicalSubIds))
                    return@forEach
                }

                addedSensorIds.add(cameraId)

                val focalLength: Float
                val label: String

                if (c2Info != null) {
                    val chars = manager.getCameraCharacteristics(cameraId)
                    val data = calculateLensData(chars)
                    focalLength = data.first
                    label = data.second
                } else {
                    focalLength = 4.3f
                    label = "W"
                }

                val baseZoom = if (cameraId == "0") 1.0f else {
                    val ratio = mainFocalLength / focalLength
                    when {
                        ratio in 0.01f..0.85f -> if (ratio < 0.6f) 0.5f else 0.6f
                        ratio in 0.85f..1.3f -> 1.0f
                        ratio in 1.3f..4.0f -> 3.0f
                        ratio > 4.0f -> 5.0f
                        else -> 1.0f
                    }
                }

                list.add(LensInfo(id = "logical_$cameraId", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = cameraInfo))
            }
        }

        if (physicalCameraIdsList.size > 1 && mainCameraInfo != null) {
            physicalCameraIdsList.forEach { physId ->
                if (!addedSensorIds.contains(physId)) {
                    try {
                        val physChars = manager.getCameraCharacteristics(physId)
                        if (isLikelyColorLens(physChars)) {
                            addedSensorIds.add(physId)

                            val (focalLength, label) = calculateLensData(physChars)

                            val baseZoom = run {
                                val ratio = mainFocalLength / focalLength
                                when {
                                    ratio in 0.01f..0.85f -> if (ratio < 0.6f) 0.5f else 0.6f
                                    ratio in 0.85f..1.3f -> 1.0f
                                    ratio in 1.3f..4.0f -> 3.0f
                                    ratio > 4.0f -> 5.0f
                                    else -> 1.0f
                                }
                            }

                            list.add(LensInfo(id = "physical_$physId", label = label, baseZoom = baseZoom, physicalId = physId, cameraInfo = mainCameraInfo))
                        }
                    } catch (e: Exception) {
                        Log.e("LensDebug", "Failed to interrogate physical camera $physId", e)
                    }
                }
            }
        }

        // Fallback: se una camera logica multi-cam era stata accantonata ma nessuna
        // delle sue lenti fisiche è finita in lista, la aggiungiamo comunque.
        pendingLogicals.forEach { pending ->
            val anyChildAdded = pending.ownPhysicalSubIds.any { addedSensorIds.contains(it) }
            if (!anyChildAdded && !addedSensorIds.contains(pending.cameraId)) {
                addedSensorIds.add(pending.cameraId)
                val focalLength: Float
                val label: String
                try {
                    val chars = manager.getCameraCharacteristics(pending.cameraId)
                    val data = calculateLensData(chars)
                    focalLength = data.first
                    label = data.second
                } catch (e: Exception) {
                    focalLength = mainFocalLength
                    label = "W"
                }
                val baseZoom = if (pending.cameraId == "0") 1.0f else {
                    val ratio = mainFocalLength / focalLength
                    when {
                        ratio in 0.01f..0.85f -> if (ratio < 0.6f) 0.5f else 0.6f
                        ratio in 0.85f..1.3f -> 1.0f
                        ratio in 1.3f..4.0f -> 3.0f
                        ratio > 4.0f -> 5.0f
                        else -> 1.0f
                    }
                }
                list.add(LensInfo(id = "logical_${pending.cameraId}", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = pending.cameraInfo))
            }
        }

        if (list.isEmpty()) {
            list.add(LensInfo(id = "logical_0", label = "W", baseZoom = 1.0f, physicalId = null, cameraInfo = mainCameraInfo))
        }

        list.sortBy { it.baseZoom }"""

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content1[:start_idx] + new_block_1 + content1[end_idx:])


# -------------
# DIFF 2 - HorizonLockEffect.kt
# -------------
with open("app/src/main/java/com/example/ui/camera/HorizonLockEffect.kt", "r") as f:
    content2 = f.read()

# Part A: Replace quadVertices to end of drawFrame
start_str2 = "    private val quadVertices = floatArrayOf("
end_str2 = "    }\n}"

start_idx2 = content2.find(start_str2)
end_idx2 = content2.find(end_str2, start_idx2) + len(end_str2)

new_block_2 = """    private val quadVertices = floatArrayOf(
        -1f, -1f, 0f, 1f,
        1f, -1f, 0f, 1f,
        -1f, 1f, 0f, 1f,
        1f, 1f, 0f, 1f
    )
    private val quadTexCoords = floatArrayOf(
        0f, 0f, 0f, 1f,
        1f, 0f, 0f, 1f,
        0f, 1f, 0f, 1f,
        1f, 1f, 0f, 1f
    )

    private val vertexBuffer: FloatBuffer = toBuffer(quadVertices)
    private val texCoordBuffer: FloatBuffer = toBuffer(quadTexCoords)

    private fun toBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }

    private fun drawFrame() {
        val st = surfaceTexture ?: return
        if (!initialized || outputs.isEmpty()) return
        try {
            st.updateTexImage()
        } catch (e: Exception) {
            return
        }

        val stMatrix = FloatArray(16)
        st.getTransformMatrix(stMatrix)

        for (target in outputs) {
            val texMatrix = FloatArray(16)
            target.surfaceOutput.updateTransformMatrix(texMatrix, stMatrix)

            val aspect = target.size.width.toFloat() / target.size.height.toFloat()
            val mvpMatrix = FloatArray(16)
            Matrix.setIdentityM(mvpMatrix, 0)
            Matrix.scaleM(mvpMatrix, 0, 1f / angleHolder.extraZoom, 1f / angleHolder.extraZoom, 1f)
            Matrix.scaleM(mvpMatrix, 0, aspect, 1f, 1f)
            Matrix.rotateM(mvpMatrix, 0, -angleHolder.angleDegrees, 0f, 0f, 1f)
            Matrix.scaleM(mvpMatrix, 0, 1f / aspect, 1f, 1f)

            if (target.eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e("HorizonLockEffect", "eglSurface non valida per output ${target.size}, salto il frame")
                continue
            }
            val madeCurrent = EGL14.eglMakeCurrent(eglDisplay, target.eglSurface, target.eglSurface, eglContext)
            if (!madeCurrent) {
                Log.e("HorizonLockEffect", "eglMakeCurrent fallita (err=${EGL14.eglGetError()}), salto il frame")
                continue
            }
            GLES20.glViewport(0, 0, target.size.width, target.size.height)
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(program)

            val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
            val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
            val mvpLoc = GLES20.glGetUniformLocation(program, "uMvpMatrix")
            val texMatrixLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")

            vertexBuffer.position(0)
            texCoordBuffer.position(0)

            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 4, GLES20.GL_FLOAT, false, 0, vertexBuffer)
            GLES20.glEnableVertexAttribArray(texLoc)
            GLES20.glVertexAttribPointer(texLoc, 4, GLES20.GL_FLOAT, false, 0, texCoordBuffer)
            GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(texMatrixLoc, 1, false, texMatrix, 0)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            val swapped = EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)
            if (!swapped) {
                Log.e("HorizonLockEffect", "eglSwapBuffers fallita (err=${EGL14.eglGetError()})")
            }

            GLES20.glDisableVertexAttribArray(posLoc)
            GLES20.glDisableVertexAttribArray(texLoc)
        }
    }
}"""

content2 = content2[:start_idx2] + new_block_2 + content2[end_idx2:]

# Part B: Update onOutputSurface in HorizonLockEffect.kt
target_surface = """            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay, eglConfig, surface, intArrayOf(EGL14.EGL_NONE), 0
            )
            outputs.add(OutputTarget(surfaceOutput, eglSurface, surfaceOutput.size))"""

replacement_surface = """            val eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay, eglConfig, surface, intArrayOf(EGL14.EGL_NONE), 0
            )
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e("HorizonLockEffect", "eglCreateWindowSurface fallita per output ${surfaceOutput.size} (err=${EGL14.eglGetError()})")
            }
            outputs.add(OutputTarget(surfaceOutput, eglSurface, surfaceOutput.size))"""

content2 = content2.replace(target_surface, replacement_surface)

with open("app/src/main/java/com/example/ui/camera/HorizonLockEffect.kt", "w") as f:
    f.write(content2)

