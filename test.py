import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

# Try swapping ratio back to main/focal just to see if it was inverted correctly
content = content.replace("val ratio = focalLength / mainFocalLength", "val ratio = mainFocalLength / focalLength")

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content)
