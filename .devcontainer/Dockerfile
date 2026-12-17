# Source-only sandbox. No Gradle tasks, SDK licenses or model calls.
FROM mcr.microsoft.com/devcontainers/java:3.0.0-17-bookworm@sha256:905a8d1f105d3d5bdaf22ac0136d849eddc0e78813134e8090d3daacc9410f4b
USER root
# Yarn is unused; remove its inherited repository (signature verification stays enabled).
RUN rm -f /etc/apt/sources.list.d/yarn.list /etc/apt/sources.list.d/yarn.sources && apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    xfce4 xfce4-terminal dbus-x11 xauth tigervnc-standalone-server tigervnc-tools \
    novnc websockify curl ca-certificates python3 python3-venv sqlite3 \
    cmake clang shellcheck git unzip libxrender1 libxtst6 libxi6 libgtk-3-0 libnss3 libasound2 \
    && rm -rf /var/lib/apt/lists/*
# Reuse already reviewed pin from dalveter-agent-smoke.yml.
RUN set -eux; test "$(uname -m)" = x86_64; tmp="$(mktemp -d)"; \
    curl --fail --silent --show-error --location --proto '=https' --proto-redir '=https' --max-time 120 \
      -o "$tmp/opencode.tar.gz" https://github.com/anomalyco/opencode/releases/download/v2.5.1/opencode-linux-x64-baseline.tar.gz; \
    printf '%s  %s\n' 44fb9fb3de611c98ea42a1f5b5fc016952044f69afafd392b86f867b64291def "$tmp/opencode.tar.gz" | sha256sum -c -; \
    tar -xzf "$tmp/opencode.tar.gz" -C "$tmp"; \
    exe="$(find "$tmp" -type f -name opencode -print -quit)"; test -n "$exe"; \
    install -m 0755 "$exe" /usr/local/bin/opencode; rm -rf "$tmp"
USER vscode
