import re

with open('app/src/main/java/com/example/ui/camera/CameraScreen.kt', 'r') as f:
    content = f.read()

# 1. Imports
content = re.sub(r'import android\.speech\..*\n', '', content)

# 2. State variables
content = re.sub(r'    var isVoiceShutterEnabled by remember \{ mutableStateOf\(CameraPreferences\.isVoiceShutterEnabled\(context\)\) \}\n    var isCheeseHeard by remember \{ mutableStateOf\(false\) \}\n', '', content)

# 3. LaunchedEffect (1547-1676)
pattern = r'    LaunchedEffect\(isVoiceShutterEnabled, isVideoMode, isMacroMode, isNightMode, isTimelapseMode, isSlowMoMode, isLockMode\) \{.*?    \}\n\n    LaunchedEffect\(targetZoomRatio'
content = re.sub(pattern, '    LaunchedEffect(targetZoomRatio', content, flags=re.DOTALL)

# 4. CameraHUD parameters
pattern_hud = r'                            isVoiceShutterEnabled = isVoiceShutterEnabled,\n                            onVoiceShutterEnabledChange = \{ \n                                isVoiceShutterEnabled = it \n                                CameraPreferences\.setVoiceShutterEnabled\(context, it\)\n                            \},\n'
content = re.sub(pattern_hud, '', content)

# 5. UI Overlay
pattern_ui = r'                    // Voice Shutter "Cheese" Heard HUD Overlay.*?                    // Video settings drop-down panel'
content = re.sub(pattern_ui, '                    // Video settings drop-down panel', content, flags=re.DOTALL)

# 6. SettingsMenu parameters
pattern_menu = r'    isVoiceShutterEnabled: Boolean,\n    onVoiceShutterEnabledChange: \(Boolean\) -> Unit,\n'
content = re.sub(pattern_menu, '', content)

# 7. Settings Toggle
pattern_toggle = r'                    Box\(modifier = androidx\.compose\.ui\.Modifier\.fillMaxWidth\(\)\.height\(1\.dp\)\.background\(Color\.White\.copy\(alpha = 0\.08f\)\)\)\n\n                    // Voice Shutter Toggle Row.*?                    \}'
content = re.sub(pattern_toggle, '', content, flags=re.DOTALL)

with open('app/src/main/java/com/example/ui/camera/CameraScreen.kt', 'w') as f:
    f.write(content)
