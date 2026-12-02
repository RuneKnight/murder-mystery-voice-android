package com.murdermysterymaker.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;
import com.murdermysterymaker.app.tts.OnDeviceTtsPlugin;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(OnDeviceTtsPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
