"""Reproducible transport estimate for synthetic short records. No requests."""
import json
from cryptography.hazmat.primitives.asymmetric import ec
from .demo import DAY, fixture
from .packages import SIGN, build, verify


def estimate():
    key = ec.generate_private_key(ec.SECP256R1())
    results = {}
    for count, version, base in [(1000, 62, 0), (10, 63, 62)]:
        rows = [fixture(f"sample-{n:04}", 1 if not base else 2, f"Пример {n} · {version}")
                for n in range(count)]
        packet = build(rows, version, base, DAY, lambda data: key.sign(data, SIGN))
        manifest, _ = verify(packet, key.public_key(), DAY)
        results[manifest["mode"]] = {part: len(data) for part, data in packet.items()}
    return results


if __name__ == "__main__":
    print(json.dumps(estimate()))
