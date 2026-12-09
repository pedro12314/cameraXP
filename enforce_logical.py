import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

# Make the ranges wider to catch edge cases
replacement = """                    when {
                        ratio < 0.85f -> if (ratio < 0.75f) 0.5f else 0.6f
                        ratio >= 0.85f && ratio < 1.35f -> 1.0f
                        ratio >= 1.35f && ratio < 4.0f -> 3.0f
                        ratio >= 4.0f -> 5.0f
                        else -> 1.0f
                    }"""

pattern = r'                    when \{\n                        ratio in 0\.01f\.\.0\.85f -> if \(ratio < 0\.75f\) 0\.5f else 0\.6f\n                        ratio in 0\.85f\.\.1\.35f -> 1\.0f\n                        ratio in 1\.35f\.\.4\.0f -> 3\.0f\n                        ratio > 4\.0f -> 5\.0f\n                        else -> 1\.0f\n                    \}'

content = re.sub(pattern, replacement, content)

# Check and update the empty logical bug
empty_logical = """        if (list.isEmpty()) {
            list.add(LensInfo(id = "logical_0", label = "W", baseZoom = 1.0f, physicalId = null, cameraInfo = mainCameraInfo))
        }"""

new_empty_logical = """        if (list.isEmpty()) {
            list.add(LensInfo(id = "logical_0", label = "W", baseZoom = 1.0f, physicalId = null, cameraInfo = mainCameraInfo))
        } else {
            // Guarantee at least one W camera exists for fallback
            if (list.none { it.baseZoom == 1.0f }) {
                list.add(LensInfo(id = "logical_0", label = "W", baseZoom = 1.0f, physicalId = null, cameraInfo = mainCameraInfo))
            }
        }"""

content = content.replace(empty_logical, new_empty_logical)

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content)
