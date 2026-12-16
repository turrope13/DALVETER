"""Generate a tiny untrained Llama GGUF v3 for the DALVETER host JNI test."""
import struct
import sys
from pathlib import Path

ALIGN = 32
WIDTH = 8
OUTPUT_TOKEN = 4


def gguf_string(text):
    data = text.encode("utf-8")
    return struct.pack("<Q", len(data)) + data


def value(kind, datum):
    if kind == 8:
        return gguf_string(datum)
    return struct.pack({4: "<I", 5: "<i", 6: "<f", 7: "<?"}[kind], datum)


def fixture():
    # These are invented tokens/weights, not an extract from a trained model.
    # Keep byte fallback present so the standard SPM tokenizer can look up LF.
    words = ["<unk>", "<s>", "</s>", "▁", "X", "Y"] + [
        f"<0x{i:02X}>" for i in range(256)
    ]
    vocab = len(words)
    scalars = [
        ("general.architecture", 8, "llama"),
        ("general.name", 8, "DALVETER Synthetic JNI Fixture"),
        ("general.alignment", 4, ALIGN),
        ("general.file_type", 4, 0),
        ("llama.context_length", 4, 64),
        ("llama.embedding_length", 4, WIDTH),
        ("llama.feed_forward_length", 4, WIDTH * 2),
        ("llama.block_count", 4, 1),
        ("llama.attention.head_count", 4, 1),
        ("llama.attention.head_count_kv", 4, 1),
        ("llama.attention.layer_norm_rms_epsilon", 6, 1e-5),
        ("llama.rope.dimension_count", 4, WIDTH),
        ("tokenizer.ggml.model", 8, "llama"),
        ("tokenizer.ggml.bos_token_id", 4, 1),
        ("tokenizer.ggml.eos_token_id", 4, 2),
        ("tokenizer.ggml.unknown_token_id", 4, 0),
        ("tokenizer.ggml.add_bos_token", 7, True),
        ("tokenizer.ggml.add_eos_token", 7, False),
    ]
    arrays = [
        ("tokenizer.ggml.tokens", 8, words),
        ("tokenizer.ggml.scores", 6, [0.0] * 6 + [-100.0] * 256),
        ("tokenizer.ggml.token_type", 5, [2, 3, 3, 1, 1, 1] + [6] * 256),
    ]
    W = WIDTH
    F = WIDTH * 2
    tensors = [
        ("token_embd.weight", (W, vocab), [1.0] * (W * vocab)),
        ("output_norm.weight", (W,), [1.0] * W),
        ("output.weight", (W, vocab), [
            float(token == OUTPUT_TOKEN) for token in range(vocab) for _ in range(W)
        ]),
        ("blk.0.attn_norm.weight", (W,), [1.0] * W),
        ("blk.0.attn_q.weight", (W, W), [0.0] * (W * W)),
        ("blk.0.attn_k.weight", (W, W), [0.0] * (W * W)),
        ("blk.0.attn_v.weight", (W, W), [0.0] * (W * W)),
        ("blk.0.attn_output.weight", (W, W), [0.0] * (W * W)),
        ("blk.0.ffn_norm.weight", (W,), [1.0] * W),
        ("blk.0.ffn_gate.weight", (W, F), [0.0] * (W * F)),
        ("blk.0.ffn_down.weight", (F, W), [0.0] * (F * W)),
        ("blk.0.ffn_up.weight", (W, F), [0.0] * (W * F)),
    ]
    head = bytearray(struct.pack("<4sIQQ", b"GGUF", 3, len(tensors), len(scalars) + len(arrays)))
    for name, kind, datum in scalars:
        head += gguf_string(name) + struct.pack("<I", kind) + value(kind, datum)
    for name, kind, data in arrays:
        head += gguf_string(name) + struct.pack("<IIQ", 9, kind, len(data))
        for datum in data:
            head += value(kind, datum)
    data = bytearray()
    for name, shape, weights in tensors:
        head += gguf_string(name) + struct.pack("<I", len(shape))
        head += struct.pack(f"<{len(shape)}QIQ", *shape, 0, len(data))  # GGML F32.
        data += struct.pack(f"<{len(weights)}f", *weights)
        data += bytes(-len(data) % ALIGN)
    head += bytes(-len(head) % ALIGN)
    return head + data


if __name__ == "__main__":
    Path(sys.argv[1]).write_bytes(fixture())
