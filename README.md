# Bluetooth HID Profile Tester

Android app that turns a phone into a **Bluetooth HID mouse + keyboard** so you can drive a paired computer without extra host software.

Requires **Android 9+** (API 28). The app uses `BluetoothHidDevice`, added in Android P.

## What works

- Register as **InokiHID** (mouse + keyboard combo)
- Connect / disconnect a paired host from the app
- Touchpad: swipe to move, tap to click, two-finger scroll
- Left / right buttons (press and hold to drag)
- Nudge and scroll buttons
- **Air mouse**: `GAME_ROTATION_VECTOR` (gyroscope fallback) aims the cursor
- US-English text sending plus Esc / Tab / Enter / Backspace / arrows

## 使用方法

1. 在系统蓝牙设置里把手机和电脑配对。
2. 打开本应用，允许定位权限（旧版 Android 使用蓝牙需要），并打开蓝牙。
3. 在 Host 列表里选中电脑，点 **Connect**。电脑应把手机识别为名为 `InokiHID` 的鼠标/键盘。
4. 用触控板移动光标，或打开 **Air mouse**，像遥控器一样对准屏幕。
5. 在输入框里输入英文后点 **Send text**，或用下方快捷键。

如果手机点 Connect 后没有连上，在电脑的蓝牙设备列表里再点一次该 HID 设备。更换 HID 描述符后需要重新配对。

## Build

Open the project in Android Studio and run the `app` configuration, or:

```bash
./gradlew assembleDebug
./gradlew test
```

Install the debug APK on a physical phone. Emulators typically have no Bluetooth HID support.

## Layout

- `HidController` — HID profile proxy, register/connect, send reports
- `MouseReport` / `KeyboardReport` — payloads matching `Descriptors`
- `AirMouse` — rotation vector → relative X/Y
- `TouchpadView` — on-screen relative pointer
- `HidKeyMap` — US QWERTY character → HID usage
