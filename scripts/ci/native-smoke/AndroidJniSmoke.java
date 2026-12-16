package ru.dikora.app.data.ai;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Locale;

/** An isolated runner-only Android process, not part of the DALVETER application. */
public final class AndroidJniSmoke extends Instrumentation {
    private static final String FIXTURE_SHA256 =
            "bfa3ec1e279469297f4e5a473dd319dd876c1bdd1ba4f42371356692674ba311";

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Context context = getTargetContext();
        File fixture = new File(context.getCacheDir(), "synthetic.gguf");
        Bundle result = new Bundle();
        try {
            if (Build.VERSION.SDK_INT != 35 || !"x86_64".equals(Build.SUPPORTED_ABIS[0])) {
                throw new AssertionError("Unexpected Android SDK/ABI");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream stream = new DigestInputStream(
                    context.getAssets().open("synthetic.gguf"), digest)) {
                Files.copy(stream, fixture.toPath());
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            if (!FIXTURE_SHA256.contentEquals(hex) || fixture.length() != 26816) {
                throw new AssertionError("Unexpected on-device fixture");
            }
            System.loadLibrary("dikora_llama_jni");
            LlamaCppRuntime.verifyInference(fixture.getAbsolutePath());
            result.putString("dalveter_native_smoke", "ANDROID_35_X86_64_GENERATED_XX");
            result.putString("fixture_sha256", hex.toString());
        } catch (Exception | LinkageError | AssertionError error) {
            result.putString("stream", "\n" + android.util.Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED, result);
            return;
        } finally {
            fixture.delete();
        }
        finish(Activity.RESULT_OK, result);
    }
}
