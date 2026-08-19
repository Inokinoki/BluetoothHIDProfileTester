# Bluetooth Profile Tester

Android app that tests Bluetooth profiles a **normal (non-system) app** can actually talk to.

Requires **Android 9+** (API 28).

## What you can test

| Tab | Profile | Role |
| --- | --- | --- |
| **HID** | HID Device | Phone is a mouse + keyboard (`BluetoothHidDevice`) |
| **GATT** | GATT client + server | BLE scan/connect/read/write/notify, or advertise a test service |
| **SPP** | Serial Port Profile | RFCOMM listen/connect and send lines (`0x1101`) |
| **Status** | A2DP, HFP/HSP | Observe connection state; optional HFP voice-recognition |

HID, GATT, and SPP are interactive. A2DP/HFP can be inspected, but connecting a speaker or car kit is done in **system Bluetooth settings** — those `connect()` APIs are not public.

## What a third-party app cannot test

These need privileged / system APIs on stock Android:

- HID **Host** (phone as the computer that owns a mouse)
- PAN, PBAP, MAP, OPP stack control, SAP
- Health Device Profile (removed in API 29)

## 使用方法

1. 允许定位权限并打开蓝牙。
2. **HID**：和电脑配对后 Connect，当空中鼠标/键盘用。
3. **GATT**：Scan 附近 BLE，或 Advertise 让另一台设备连进来。
4. **SPP**：Listen，或对已配对设备 Connect；两台手机可互相对打。
5. **Status**：看每个已配对设备的 A2DP / HFP 状态。

## Tests

```bash
# JVM unit + integration (no phone required)
./gradlew test

# UI smoke on a device or emulator (Bluetooth not required)
./gradlew connectedDebugAndroidTest
```

- **Unit** — report packing, key map, orientation math, profile names
- **Integration** (`ProtocolIntegrationTest`) — HID click/move/scroll session, air-mouse → mouse report, typing `Hi!` as key-down/up frames, descriptor report IDs vs Java report classes, SPP/GATT UUID and payload conventions
- **Smoke** (`AppSmokeTest`) — activity launches, four tabs exist, each tab inflates its primary controls without turning Bluetooth on

There is no on-air Bluetooth integration test here: that needs two physical radios and is not stable in CI.

## Layout

- `HidController` / `AirMouse` / `TouchpadView` — HID mouse + keyboard
- `GattController` — BLE central and peripheral
- `SppController` — RFCOMM serial
- `AudioProfileMonitor` — A2DP / HFP state
- `ProfileNames` — profile id / connection-state labels
