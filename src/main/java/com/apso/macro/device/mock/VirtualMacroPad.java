package com.apso.macro.device.mock;

import com.apso.macro.device.ControlId;
import com.apso.macro.device.DeviceCapabilities;
import com.apso.macro.device.DeviceDescriptor;
import com.apso.macro.device.DeviceProvider;
import com.apso.macro.input.InputEvent;
import com.apso.macro.input.InputEventSource;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * MacroPad virtual com K1–K6, KNOB_CW, KNOB_CCW e KNOB_PRESS. Permite desenvolver e testar
 * sem o hardware. Também simula desconexão e reconexão.
 */
public final class VirtualMacroPad implements DeviceProvider, InputEventSource {

    public static final String DEVICE_ID = "virtual-6k-knob";

    private final DeviceDescriptor descriptor = new DeviceDescriptor(
            DEVICE_ID, "APSO Virtual Pad", DeviceDescriptor.Kind.VIRTUAL, null, null,
            DeviceCapabilities.virtualPad());

    private final List<Consumer<InputEvent>> inputListeners = new CopyOnWriteArrayList<>();
    private final List<DeviceListener> deviceListeners = new CopyOnWriteArrayList<>();
    private volatile boolean started;
    private volatile boolean connected = true;

    public DeviceDescriptor descriptor() {
        return descriptor;
    }

    @Override
    public String providerId() {
        return "virtual";
    }

    @Override
    public List<DeviceDescriptor> devices() {
        return List.of(descriptor);
    }

    @Override
    public boolean isConnected(String deviceId) {
        return connected && DEVICE_ID.equals(deviceId);
    }

    public boolean isConnected() {
        return connected;
    }

    @Override
    public void addDeviceListener(DeviceListener listener) {
        deviceListeners.add(listener);
    }

    @Override
    public void removeDeviceListener(DeviceListener listener) {
        deviceListeners.remove(listener);
    }

    @Override
    public void addInputListener(Consumer<InputEvent> listener) {
        inputListeners.add(listener);
    }

    @Override
    public void removeInputListener(Consumer<InputEvent> listener) {
        inputListeners.remove(listener);
    }

    @Override
    public void start() {
        started = true;
    }

    @Override
    public void close() {
        started = false;
    }

    /** Simula ligar/desligar o cabo. Não gera eventos de tecla. */
    public void setConnected(boolean value) {
        if (connected == value) {
            return;
        }
        connected = value;
        for (DeviceListener l : deviceListeners) {
            if (value) {
                l.connected(descriptor);
            } else {
                l.disconnected(descriptor);
            }
        }
    }

    /** Toque completo: tecla = PRESS + RELEASE; rotação = um passo. */
    public void tap(ControlId control) {
        if (control.kind() == ControlId.Kind.ROTATION) {
            emit(control, InputEvent.Type.ROTATE);
        } else {
            emit(control, InputEvent.Type.PRESS);
            emit(control, InputEvent.Type.RELEASE);
        }
    }

    /** Pressiona sem soltar (para simular tecla segurada / repetição). */
    public void pressDown(ControlId control) {
        emit(control, InputEvent.Type.PRESS);
    }

    public void release(ControlId control) {
        emit(control, InputEvent.Type.RELEASE);
    }

    private void emit(ControlId control, InputEvent.Type type) {
        if (!started || !connected) {
            return;
        }
        InputEvent e = InputEvent.of(DEVICE_ID, control, type);
        for (Consumer<InputEvent> l : inputListeners) {
            l.accept(e);
        }
    }
}
