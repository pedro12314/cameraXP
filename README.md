# cameraXP

An Android camera app with professional controls, 360° panoramas, code scanning and automatic updates.

## Features

**Photo**
- PRO mode with manual control of ISO, shutter speed, white balance, focus and exposure
- Night and manufacturer HDR/multi-frame processing, where supported
- 360° Photo Sphere with guided capture and a spherical viewer
- Document scanning with perspective correction

**Video**
- High-bitrate recording, slow motion and timelapse
- OIS or gyroscope stabilization, with a clear indication of what is active
- Smooth zoom between lenses

**Tools**
- 14 composition grids (rule of thirds, golden ratio, spiral, aspect formats, portrait and more)
- Horizon lock
- QR and barcode scanner

**App**
- Update checks through GitHub Releases, with a notification and in-app installation

## Requirements

- Android 8.0 or later (Android 10+ recommended)
- Rear camera and for some features OIS and a gyroscope

## Build

```bash
git clone https://github.com/pedro12314/cameraXP.git
cd cameraXP
cp .env.example .env   # add your Gemini API key to .env
./gradlew assembleDebug
```

A release build requires a signing keystore and the variables `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD`.

## Notes

AI scene analysis uses the Gemini API and requires your own API key.

The app is still under active development, so some features may not work on all devices.

from pedrotech33 and claude + gemini tools
