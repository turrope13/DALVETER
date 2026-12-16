package ru.dikora.app.data.ai;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/** Host-only smoke bound to the production Kotlin class's JNI symbols. */
public final class LlamaCppRuntime {
    private static final int CONTEXT = 256;
    private static final int THREADS = 2;
    private static final int LIMIT = 24;
    private static final int MAX_BYTES = 1_024;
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

    private static void check(boolean condition, String phase) {
        if (!condition) throw new AssertionError("DALVETER_REAL_QWEN " + phase);
    }

    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        new LlamaCppRuntime().verify(args[1]);
    }

    private void verify(String fixture) throws Exception {
        check(nativeInit(""), "initialize production JNI");
        long model = nativeLoadModel(fixture, THREADS, CONTEXT);
        check(model > 0, "load exact real Qwen");
        try {
            int first = generation(model, "Say hello in one short sentence.", false);
            int second = generation(model, "Name one primary color in a short sentence.", false);
            int stoppedAfter = generation(model, "Name a season.", true);
            check(stoppedAfter == 1, "cooperative stop at first completed token");
            System.out.printf("DALVETER_REAL_QWEN bounded tokens: %d, %d; cooperative stop after %d%n",
                first, second, stoppedAfter);
        } finally {
            nativeFreeModel(model);
        }
        check(nativeCreateContext(model, CONTEXT, THREADS) == 0, "released model rejects new context");
        System.out.println("DALVETER_REAL_QWEN release checks PASS");
    }

    private int generation(long model, String neutral, boolean cancelAfterFirst) throws Exception {
        String chat = "<|im_start|>system\nYou are a concise assistant.<|im_end|>\n"
            + "<|im_start|>user\n" + neutral + "<|im_end|>\n<|im_start|>assistant\n";
        long context = nativeCreateContext(model, CONTEXT, THREADS);
        check(context > 0, "create fresh inference context");
        int count = 0;
        int sampled = 0;
        var output = new ByteArrayOutputStream();
        var cancelled = new AtomicBoolean(false);
        try {
            int[] prompt = nativeTokenize(model, chat.getBytes(StandardCharsets.UTF_8));
            check(prompt != null && prompt.length > 0 && prompt.length <= CONTEXT - LIMIT, "valid bounded prompt tokens");
            check(nativeEval(context, prompt, prompt.length), "decode prompt through JNI");
            while (count < LIMIT && !cancelled.get()) {
                sampled++;
                int token = nativeSampleNext(context, model);
                check(token >= 0, "real token sampled");
                if (nativeIsEog(model, token)) break;
                byte[] piece = nativeTokenPiece(model, token);
                check(piece != null && output.size() + piece.length <= MAX_BYTES, "bounded UTF-8 bytes");
                output.writeBytes(piece);
                check(nativeEval(context, new int[] {token}, 1), "decode sampled token through JNI");
                count++;
                if (cancelAfterFirst) cancelled.set(true);
            }
            check(count > 0 && count <= LIMIT, "bounded generated tokens");
            if (cancelAfterFirst) {
                // Boundary stop is a host loop contract; no claim about interrupting a running native decode.
                check(cancelled.get() && sampled == 1, "no second JNI sample after stop");
            } else {
                String result = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(output.toByteArray())).toString().trim();
                check(!result.isBlank() && result.codePoints().anyMatch(Character::isLetter), "nonempty meaningful UTF-8 text");
                check(result.codePoints().noneMatch(c -> Character.isISOControl(c) && !Character.isWhitespace(c)),
                    "no malformed control bytes");
            }
        } finally {
            nativeFreeContext(context);
        }
        check(nativeSampleNext(context, model) == -1, "released context rejects sampling");
        return count;
    }
}
