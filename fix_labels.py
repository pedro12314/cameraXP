import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

# Remove calculateLensData function completely
start_calc = content.find("        fun calculateLensData")
end_calc = content.find("        backCameras.forEach { cameraInfo ->")
content = content[:start_calc] + content[end_calc:]

# We need to replace the logic inside backCameras.forEach and physicalCameraIdsList.forEach
# Let's use a regex or string replacement for the parts that call calculateLensData

replacement1 = """                var focalLength: Float
                if (c2Info != null) {
                    val chars = manager.getCameraCharacteristics(cameraId)
                    val focalLengths = chars.get(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    focalLength = focalLengths?.firstOrNull() ?: 4.3f
                } else {
                    focalLength = 4.3f
                }

                val baseZoom = if (cameraId == "0") 1.0f else {
                    val ratio = focalLength / mainFocalLength
                    when {
                        ratio in 0.01f..0.85f -> if (ratio < 0.75f) 0.5f else 0.6f
                        ratio in 0.85f..1.35f -> 1.0f
                        ratio in 1.35f..4.0f -> 3.0f
                        ratio > 4.0f -> 5.0f
                        else -> 1.0f
                    }
                }
                
                var label = when (baseZoom) {
                    0.5f, 0.6f -> "UW"
                    1.0f -> "W"
                    3.0f -> "T"
                    5.0f -> "T+"
                    else -> "W"
                }

                list.add(LensInfo(id = "logical_$cameraId", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = cameraInfo))"""

# First replacement for logical cameras
pattern1 = r'                var focalLength: Float\n                var label: String\n\n                if \(c2Info != null\) \{\n                    val chars = manager\.getCameraCharacteristics\(cameraId\)\n                    val data = calculateLensData\(chars\)\n                    focalLength = data\.first\n                    label = data\.second\n                \} else \{\n                    focalLength = 4\.3f\n                    label = "W"\n                \}\n\n                val baseZoom = if \(cameraId == "0"\) 1\.0f else \{\n                    val ratio = focalLength / mainFocalLength\n                    when \{\n                        ratio in 0\.01f\.\.0\.85f -> if \(ratio < 0\.6f\) 0\.5f else 0\.6f\n                        ratio in 0\.85f\.\.1\.3f -> 1\.0f\n                        ratio in 1\.3f\.\.4\.0f -> 3\.0f\n                        ratio > 4\.0f -> 5\.0f\n                        else -> 1\.0f\n                    \}\n                \}\n\n                list\.add\(LensInfo\(id = "logical_\$cameraId", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = cameraInfo\)\)'

content = re.sub(pattern1, replacement1, content)


replacement2 = """                            val focalLengths = physChars.get(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                            val focalLength = focalLengths?.firstOrNull() ?: 4.3f

                            val baseZoom = run {
                                val ratio = focalLength / mainFocalLength
                                when {
                                    ratio in 0.01f..0.85f -> if (ratio < 0.75f) 0.5f else 0.6f
                                    ratio in 0.85f..1.35f -> 1.0f
                                    ratio in 1.35f..4.0f -> 3.0f
                                    ratio > 4.0f -> 5.0f
                                    else -> 1.0f
                                }
                            }
                            
                            val label = when (baseZoom) {
                                0.5f, 0.6f -> "UW"
                                1.0f -> "W"
                                3.0f -> "T"
                                5.0f -> "T+"
                                else -> "W"
                            }

                            list.add(LensInfo(id = "physical_$physId", label = label, baseZoom = baseZoom, physicalId = physId, cameraInfo = mainCameraInfo))"""

pattern2 = r'                            val \(focalLength, label\) = calculateLensData\(physChars\)\n\n                            val baseZoom = run \{\n                                val ratio = focalLength / mainFocalLength\n                                when \{\n                                    ratio in 0\.01f\.\.0\.85f -> if \(ratio < 0\.6f\) 0\.5f else 0\.6f\n                                    ratio in 0\.85f\.\.1\.3f -> 1\.0f\n                                    ratio in 1\.3f\.\.4\.0f -> 3\.0f\n                                    ratio > 4\.0f -> 5\.0f\n                                    else -> 1\.0f\n                                \}\n                            \}\n\n                            list\.add\(LensInfo\(id = "physical_\$physId", label = label, baseZoom = baseZoom, physicalId = physId, cameraInfo = mainCameraInfo\)\)'

content = re.sub(pattern2, replacement2, content)

replacement3 = """                var focalLength: Float
                try {
                    val chars = manager.getCameraCharacteristics(pending.cameraId)
                    val focalLengths = chars.get(android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    focalLength = focalLengths?.firstOrNull() ?: mainFocalLength
                } catch (e: Exception) {
                    focalLength = mainFocalLength
                }
                
                val baseZoom = if (pending.cameraId == "0") 1.0f else {
                    val ratio = focalLength / mainFocalLength
                    when {
                        ratio in 0.01f..0.85f -> if (ratio < 0.75f) 0.5f else 0.6f
                        ratio in 0.85f..1.35f -> 1.0f
                        ratio in 1.35f..4.0f -> 3.0f
                        ratio > 4.0f -> 5.0f
                        else -> 1.0f
                    }
                }
                
                val label = when (baseZoom) {
                    0.5f, 0.6f -> "UW"
                    1.0f -> "W"
                    3.0f -> "T"
                    5.0f -> "T+"
                    else -> "W"
                }
                
                list.add(LensInfo(id = "logical_${pending.cameraId}", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = pending.cameraInfo))"""

pattern3 = r'                var focalLength: Float\n                var label: String\n                try \{\n                    val chars = manager\.getCameraCharacteristics\(pending\.cameraId\)\n                    val data = calculateLensData\(chars\)\n                    focalLength = data\.first\n                    label = data\.second\n                \} catch \(e: Exception\) \{\n                    focalLength = mainFocalLength\n                    label = "W"\n                \}\n                val baseZoom = if \(pending\.cameraId == "0"\) 1\.0f else \{\n                    val ratio = focalLength / mainFocalLength\n                    when \{\n                        ratio in 0\.01f\.\.0\.85f -> if \(ratio < 0\.6f\) 0\.5f else 0\.6f\n                        ratio in 0\.85f\.\.1\.3f -> 1\.0f\n                        ratio in 1\.3f\.\.4\.0f -> 3\.0f\n                        ratio > 4\.0f -> 5\.0f\n                        else -> 1\.0f\n                    \}\n                \}\n                list\.add\(LensInfo\(id = "logical_\$\{pending\.cameraId\}", label = label, baseZoom = baseZoom, physicalId = null, cameraInfo = pending\.cameraInfo\)\)'

content = re.sub(pattern3, replacement3, content)

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content)
