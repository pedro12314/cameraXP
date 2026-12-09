import re

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "r") as f:
    content = f.read()

# I swapped the logic incorrectly previously, mainFocal / focalLength was correct for the logic below it
# Example: main (4.3) / tele (9.0) = 0.47 
# Wait, if main / tele = 0.47 -> that hits `ratio in 0.01f..0.85f -> 0.5f` which means tele is assigned 0.5x zoom. That is wrong.

# Let's fix the logic ranges directly.

# focalLength / mainFocalLength is the correct zoom ratio:
# UW: 2.1 / 4.3 = 0.48x -> UW (0.5x)
# W: 4.3 / 4.3 = 1.0x -> W (1.0x)
# T: 9.0 / 4.3 = 2.09x -> T (3.0x)
# T+: 19.0 / 4.3 = 4.41x -> T+ (5.0x)

content = content.replace("val ratio = mainFocalLength / focalLength", "val ratio = focalLength / mainFocalLength")

with open("app/src/main/java/com/example/ui/camera/CameraScreen.kt", "w") as f:
    f.write(content)
