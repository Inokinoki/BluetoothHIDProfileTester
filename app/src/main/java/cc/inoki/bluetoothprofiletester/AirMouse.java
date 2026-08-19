package cc.inoki.bluetoothprofiletester;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import androidx.annotation.Nullable;

/**
 * Turns {@link Sensor#TYPE_GAME_ROTATION_VECTOR} (with gyroscope fallback) into relative mouse
 * movement. Hold the phone like a remote and aim at the host screen.
 */
public class AirMouse implements SensorEventListener {
    public interface Listener {
        void onMouseMovement(short dx, short dy);
    }

    private final SensorManager sensorManager;
    private final Listener listener;
    @Nullable
    private final Sensor rotationSensor;
    @Nullable
    private final Sensor gyroscopeSensor;

    private boolean enabled;
    private boolean firstSample = true;
    private boolean invertY;
    private float speed = OrientationMath.DEFAULT_SPEED;
    private double lastYaw;
    private double lastPitch;
    private long lastGyroTimestamp;

    private final float[] rotationMatrix = new float[9];
    private final float[] orientation = new float[3];

    public AirMouse(Context context, Listener listener) {
        this.sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        this.listener = listener;
        Sensor game = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        this.rotationSensor = game != null
                ? game
                : sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        this.gyroscopeSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    }

    public boolean hasSensor() {
        return rotationSensor != null || gyroscopeSensor != null;
    }

    public void setSpeed(float speed) {
        this.speed = Math.max(200f, speed);
    }

    public void setInvertY(boolean invertY) {
        this.invertY = invertY;
    }

    public void calibrate() {
        firstSample = true;
        lastGyroTimestamp = 0L;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            if (enabled) {
                calibrate();
            }
            return;
        }
        this.enabled = enabled;
        if (enabled) {
            calibrate();
            Sensor sensor = rotationSensor != null ? rotationSensor : gyroscopeSensor;
            if (sensor != null) {
                sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
            }
        } else {
            sensorManager.unregisterListener(this);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!enabled) {
            return;
        }
        if (event.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            handleGyroscope(event);
            return;
        }
        handleRotationVector(event);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void handleRotationVector(SensorEvent event) {
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        SensorManager.getOrientation(rotationMatrix, orientation);
        double yaw = orientation[0];
        double pitch = orientation[1];
        if (Double.isNaN(yaw) || Double.isNaN(pitch)) {
            return;
        }
        if (firstSample) {
            lastYaw = yaw;
            lastPitch = pitch;
            firstSample = false;
            return;
        }
        short[] delta = OrientationMath.toMouseDelta(lastYaw, lastPitch, yaw, pitch, speed, invertY);
        lastYaw = yaw;
        lastPitch = pitch;
        if (delta[0] != 0 || delta[1] != 0) {
            listener.onMouseMovement(delta[0], delta[1]);
        }
    }

    private void handleGyroscope(SensorEvent event) {
        if (lastGyroTimestamp == 0L) {
            lastGyroTimestamp = event.timestamp;
            return;
        }
        float dt = (event.timestamp - lastGyroTimestamp) * 1e-9f;
        lastGyroTimestamp = event.timestamp;
        if (dt <= 0f || dt > 0.25f) {
            return;
        }
        // values: rad/s around device X (pitch), Y (roll), Z (yaw)
        double dPitch = event.values[0] * dt;
        double dYaw = event.values[2] * dt;
        if (invertY) {
            dPitch = -dPitch;
        }
        short dx = MouseReport.clamp((int) Math.round(-dYaw * speed), MouseReport.AXIS_MAX);
        short dy = MouseReport.clamp((int) Math.round(-dPitch * speed), MouseReport.AXIS_MAX);
        if (dx != 0 || dy != 0) {
            listener.onMouseMovement(dx, dy);
        }
    }
}
