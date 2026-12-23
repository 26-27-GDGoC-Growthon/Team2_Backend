package com.growthon.gonggwasa.domain.device.type;

public enum DevicePlatform {
    MACOS, WINDOWS, IOS, ANDROID;

    public boolean isPhone() { return this == IOS || this == ANDROID; }

    public PairingKind kind() { return isPhone() ? PairingKind.PHONE : PairingKind.DESKTOP; }
}
