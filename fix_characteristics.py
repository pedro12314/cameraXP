import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

content = content.replace("val data = calculateLensData(c2Info.cameraCharacteristics as android.hardware.camera2.CameraCharacteristics)", 
                          "val chars = manager.getCameraCharacteristics(cameraId)\n                    val data = calculateLensData(chars)")

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content)
