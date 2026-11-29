package net.danlab.senda;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Senda (DanLab): abre el selector de fotos de Android, que enseña juntas las fotos
 * del móvil y las de la nube (Google Fotos), y copia las elegidas para que la app las lea.
 */
@CapacitorPlugin(name = "SendaPicker")
public class SendaPickerPlugin extends Plugin {

    @PluginMethod
    public void pickPhotos(PluginCall call) {
        try {
            int max = 100;
            if (Build.VERSION.SDK_INT >= 33) max = Math.max(2, Math.min(max, MediaStore.getPickImagesMaxLimit()));
            PickVisualMediaRequest req = new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build();
            Intent intent = new ActivityResultContracts.PickMultipleVisualMedia(max).createIntent(getContext(), req);
            startActivityForResult(call, intent, "picked");
        } catch (Exception e) {
            call.reject("No se pudo abrir el selector de fotos", e);
        }
    }

    @ActivityCallback
    private void picked(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
            JSObject r = new JSObject();
            r.put("photos", new JSArray());
            call.resolve(r);
            return;
        }
        Intent data = result.getData();
        final List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri u = clip.getItemAt(i).getUri();
                if (u != null) uris.add(u);
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        // Copiar puede tardar (las fotos de la nube se descargan): se hace fuera de la pantalla
        new Thread(() -> {
            File dir = new File(getContext().getCacheDir(), "senda-picked");
            if (dir.exists()) {
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) f.delete();
            } else {
                dir.mkdirs();
            }
            JSArray out = new JSArray();
            int k = 0;
            for (Uri u : uris) {
                k++;
                String name = "foto" + k + ".jpg";
                long taken = 0;
                try (Cursor c = getContext().getContentResolver().query(u, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (i >= 0 && c.getString(i) != null) name = c.getString(i);
                        int t = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN);
                        if (t >= 0) taken = c.getLong(t);
                    }
                } catch (Exception ignored) { }
                File dest = new File(dir, k + "_" + name.replaceAll("[^A-Za-z0-9._-]", "_"));
                try (InputStream in = getContext().getContentResolver().openInputStream(u);
                     OutputStream os = new FileOutputStream(dest)) {
                    if (in == null) continue;
                    byte[] buf = new byte[65536];
                    int r;
                    while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
                } catch (Exception e) {
                    dest.delete();
                    continue;
                }
                JSObject f = new JSObject();
                f.put("path", dest.getAbsolutePath());
                f.put("name", name);
                f.put("taken", taken);
                out.put(f);
            }
            JSObject r = new JSObject();
            r.put("photos", out);
            call.resolve(r);
        }).start();
    }
}
