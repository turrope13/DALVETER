package ru.dikora.app.data.ai;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Host-only test class. The JNI names are those of the shipping Kotlin class. */
public final class LlamaCppRuntime {
    private native boolean nativeInit(String libraryDirectory);
    private native long nativeLoadModel(String path, int threads, int context);
    private native long nativeCreateContext(long model, int context, int threads);
    private native int[] nativeTokenize(long model, byte[] prompt);
    private native boolean nativeEval(long context, int[] tokens, int count);
    private native int nativeSampleNext(long context, long model);
    private native byte[] nativeTokenPiece(long model, int token);
    private native boolean nativeIsEog(long model, int token);
    private native void nativeFreeContext(long context);
    private native void nativeFreeModel(long model);
    private native String nativeGetModelArch(long model);

    private static void require(boolean condition, String phase) {
        if (!condition) throw new AssertionError("DALVETER host JNI: " + phase);
    }

    public static void main(String[] args) {
        System.load(args[0]);
        verifyInference(args[1]);
    }

    static void verifyInference(String modelPath) {
        new LlamaCppRuntime().runInference(modelPath);
    }

    private void runInference(String modelPath) {
        require(nativeInit(""), "initialize");
        long model = nativeLoadModel(modelPath, 1, 64);
        require(model > 0, "load synthetic model");
        long context = 0;
        try {
            String description = nativeGetModelArch(model);
            require(description != null && description.startsWith("llama "), "model description: " + description);
            context = nativeCreateContext(model, 64, 1);
            require(context > 0, "create context");
            require(nativeSampleNext(context, model) == -1, "sampling requires decoded prompt");
            int[] prompt = nativeTokenize(model, "Y".getBytes(StandardCharsets.UTF_8));
            require(Arrays.equals(prompt, new int[]{1, 3, 5}), "tokenize input");
            require(nativeEval(context, prompt, prompt.length), "decode input");
            for (int step = 0; step < 2; step++) {
                int token = nativeSampleNext(context, model);
                require(token == 4 && !nativeIsEog(model, token), "sample expected output token");
                require(Arrays.equals(nativeTokenPiece(model, token), new byte[]{'X'}), "decode token bytes");
                require(nativeEval(context, new int[]{token}, 1), "incremental decode");
            }
            require(nativeIsEog(model, 2), "recognize EOS");
        } finally {
            if (context > 0) nativeFreeContext(context);
            nativeFreeModel(model);
        }
        require(nativeSampleNext(context, model) == -1, "released context cannot sample");
        System.out.println("DALVETER host JNI generated XX from synthetic GGUF");
    }
}
