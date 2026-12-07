package com.lepu.lepuble.ble.cmd;

import androidx.annotation.NonNull;

public class RunStatus {
    int status;
//    int preStatus;

    RunStatus(byte b) {
        status = b & 0x0f;
//        preStatus = (b >> 4) & 0x0f;
    }

    static String getStatusMsg(int s) {
        switch (s) {
            case 0x00: return "Standby (lead detached)";
            case 0x01: return "Preparing measurement (discarding initial waveform)";
            case 0x02: return "Recording";
            case 0x03: return "Analyzing and saving";
            case 0x04: return "Saved (remains in this state until standby)";
            case 0x05: return "Recording shorter than 30 seconds";
            case 0x06: return "Entering standby after six retries";
            case 0x07: return "Lead disconnected";
            default: return "undefined";
        }

    }

    @NonNull
    @Override
    public String toString() {
        return "Current Status: " + status + " " + getStatusMsg(status);
//                "Previous Status: " + preStatus + " " + getStatusMsg(preStatus);
    }
}
