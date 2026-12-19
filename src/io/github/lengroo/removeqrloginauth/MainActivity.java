package io.github.lengroo.removeqrloginauth;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * The module's own UI: a single page with what it does, how to use it,
 * acknowledgments, the full AGPLv3 license text, and the risk warning.
 * No switches here - the hook itself has no settings and is active
 * whenever the module is enabled in LSPosed.
 */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView versionView = findViewById(R.id.version);
        versionView.setText(getString(R.string.version_format, appVersion()));

        TextView licenseView = findViewById(R.id.license_full);
        licenseView.setText(readRawText(R.raw.agpl_3_0));
    }

    private String appVersion() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private String readRawText(int resId) {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = getResources().openRawResource(resId);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException e) {
            return getString(R.string.license_load_failed);
        }
        return sb.toString();
    }
}
