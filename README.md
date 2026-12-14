# PDFile

A fast, lightweight Android PDF reader and editor built with Jetpack Compose, Material 3, and PDFBox-Android.

## Features

- **Multi-Instance PDF Viewing**: Open multiple PDFs simultaneously as separate tasks in Android Recents (`documentLaunchMode="intoExisting"`).
- **Light & Smart OLED Dark Themes**: Opens PDFs in their original light theme by default, with a one-tap Light/Dark theme switcher in the reader header.
- **Fast Local PDF Explorer**: Scans device storage for PDFs with swipe-down refresh, light-theme mini previews, and header-toggled search.
- **Reader Tools**:
  - In-document text search
  - Page reordering and cropping
  - Annotations, signatures, and text notes
  - Auto-scroll mode
  - Volume-key page scrolling
  - Save / export edited PDFs

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 (AMOLED dark UI)
- **PDF Engine**: Android `PdfRenderer` + `com.tom-roush:pdfbox-android`

## Building

```bash
# Debug APK
./gradlew assembleDebug

# Release APK
./gradlew assembleRelease
```
