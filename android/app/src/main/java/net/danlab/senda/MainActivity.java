package net.danlab.senda;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SendaPhotosPlugin.class);
        // La versión de Google Play se actualiza desde Play, sin actualizador propio
        if (!"play".equals(BuildConfig.FLAVOR)) registerPlugin(SendaUpdatePlugin.class);
        registerPlugin(SendaHealthPlugin.class);
        registerPlugin(SendaDrivePlugin.class);
        registerPlugin(SendaSharePlugin.class);
        registerPlugin(SendaAppsPlugin.class);
        registerPlugin(SendaPickerPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
