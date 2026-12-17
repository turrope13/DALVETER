package ru.dikora.app.data.ai;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;

/** Isolated runner-only Android ART/JNI process, not a DALVETER app build. */
public final class AndroidJniSmoke extends Instrumentation {
    private static final String SHA =
            "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db";
    private static final long SIZE = 491400032L;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Context context = getTargetContext();
        File fixture = new File(context.getFilesDir(), "verified.gguf");
        Bundle result = new Bundle();
        int exit = Activity.RESULT_CANCELED;
        String stage = "sdk_abi";
        try {
            if (Build.VERSION.SDK_INT != 35 || !"x86_64".equals(Build.SUPPORTED_ABIS[0])) {
                throw new AssertionError();
            }
            stage = "offline_gate";
            if (context.checkSelfPermission(Manifest.permission.INTERNET) != PackageManager.PERMISSION_DENIED
                    || Settings.Global.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 1) {
                throw new AssertionError();
            }
            stage = "private_fixture_digest";
            if (fixture.length() != SIZE) throw new AssertionError();
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            byte[] bytes = new byte[1024 * 1024];
            try (InputStream in = new FileInputStream(fixture)) {
                for (int n; (n = in.read(bytes)) != -1;) hash.update(bytes, 0, n);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : hash.digest()) hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            if (!SHA.contentEquals(hex)) throw new AssertionError();
            stage = "load_production_jni";
            System.loadLibrary("dikora_llama_jni");
            stage = "generate_and_release";
            int[] counts = LlamaCppRuntime.verifyInference(fixture.getAbsolutePath());
            result.putString("generated_counts", String.format(Locale.ROOT, "%d,%d", counts[0], counts[1]));
            result.putInt("cancel_after", counts[2]);
            result.putString("fixture_sha256", hex.toString());
            result.putString("dalveter_real_qwen", "ANDROID_35_X86_64_ART_JNI_PASS");
            exit = Activity.RESULT_OK;
        } catch (Exception | LinkageError | AssertionError error) {
            result.putString("failure_phase", stage);
            String message = error.getMessage();
            if (error instanceof AssertionError && message != null && message.startsWith("DALVETER_REAL_QWEN ")) {
                result.putString("failure_check", message);
            }
        } finally {
            if (!fixture.delete()) {
                result.putString("failure_phase", "private_fixture_cleanup");
                exit = Activity.RESULT_CANCELED;
            }
        }
        finish(exit, result);
    }
}
