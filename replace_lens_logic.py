import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

start_str = "    val lensList = remember(physicalCameraIdsList, backCameras) {"
end_str = "        uniqueLenses\n    }"

start_idx = content.find(start_str)
end_idx = content.find(end_str, start_idx) + len(end_str)

new_block = """    val lensList = remember(physicalCameraIdsList, backCameras) {
        val list = mutableListOf<LensInfo>()
        val manager = context.getSystemService(android.content.Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager

        var mainFocalLength = 4.3f
        val mainCameraInfo = backCameras.firstOrNull { info ->
            try {
                androidx.camera.camera2.interop.Camera2CameraInfo.from(info).cameraId == "0"
            } catch (e: Exception) {
                false
            }
        } ?: backCameras.firstOrNull()

        if (mainCameraInfo != null) {
            try {
                val c2Info = androidx.camera.camera2.interop.Camera2CameraInfo.from(mainCameraInfo)
                val focalLengths = c2Info.getCameraCharacteristic(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                mainFocalLength = focalLengths?.firstOrNull() ?: 4.3f
            } catch (e: Exception) {
                mainFocalLength = 4.3f
            }
        }

        val addedSensorIds = mutableSetOf<String>()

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
                addedSensorIds.add(cameraId)

                val ownPhysicalSubIds: Set<String> = try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                        manager.getCameraCharacteristics(cameraId).physicalCameraIds
                    } else emptySet()
                } catch (e: Exception) { emptySet() }
                
                if (ownPhysicalSubIds.size > 1 && physicalCameraIdsList.size > 1) {
                    return@forEach
                }

                val focalLength: Float
                val label: String
                
                if (c2Info != null) {
                    val data = calculateLensData(c2Info.cameraCharacteristics as android.hardware.camera2.CameraCharacteristics)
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
                        val capabilities = physChars.get(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                        val isRgbCamera = capabilities?.contains(android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE) == true
                        
                        if (isRgbCamera) {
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

        if (list.isEmpty()) {
            list.add(LensInfo(id = "logical_0", label = "W", baseZoom = 1.0f, physicalId = null, cameraInfo = mainCameraInfo))
        }

        list.sortBy { it.baseZoom }

        val uniqueLenses = mutableListOf<LensInfo>()
        list.forEach { lens ->
            var label = lens.label
            var suffix = 1
            while (uniqueLenses.any { it.label == label }) {
                suffix++
                label = "${lens.label}$suffix"
            }
            uniqueLenses.add(lens.copy(label = label))
        }
        uniqueLenses
    }"""

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content[:start_idx] + new_block + content[end_idx:])
