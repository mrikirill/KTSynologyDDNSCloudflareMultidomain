#!/bin/sh
set -eu

REPO="mrikirill/KTSynologyDDNSCloudflareMultidomain"
TARGET_FILE="/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe"
CONF_FILE="/etc.defaults/ddns_provider.conf"
VERSION="latest"

usage() {
    printf '%s\n' \
        "Usage: sh install.sh [--version <tag>]" \
        "  --version <tag>   Install a specific release tag (e.g. v1.5.0). Defaults to latest." \
        "  -h, --help        Show this help message."
}

while [ "$#" -gt 0 ]; do
    case "$1" in
        --version)
            if [ "$#" -lt 2 ] || [ -z "$2" ]; then
                printf '%s\n' "Error: --version requires a value." >&2
                exit 1
            fi
            VERSION="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            printf '%s\n' "Unknown option: $1" >&2
            usage >&2
            exit 1
            ;;
    esac
done

# Check if system is LinuxX64 or LinuxArm64
ARCH=$(uname -m)
if [ "$ARCH" = "aarch64" ]; then
    SYSTEM="LinuxArm64"
elif [ "$ARCH" = "x86_64" ]; then
    SYSTEM="LinuxX64"
else
    printf '%s\n' "Unsupported architecture: $ARCH"
    exit 1
fi

run_privileged() {
    if [ "$(id -u)" -eq 0 ]; then
        "$@"
    else
        sudo "$@"
    fi
}

ASSET_NAME="KTSynologyDDNSCloudflareMultidomain${SYSTEM}.kexe"
if [ "$VERSION" = "latest" ]; then
    BASE_URL="https://github.com/$REPO/releases/latest/download"
else
    BASE_URL="https://github.com/$REPO/releases/download/$VERSION"
fi
REPO_URL="$BASE_URL/$ASSET_NAME"
CHECKSUM_URL="$REPO_URL.sha256"

DOWNLOAD_PATH=$(mktemp /tmp/KTSynologyDDNS.XXXXXX)
CHECKSUM_PATH=$(mktemp /tmp/KTSynologyDDNS.sha256.XXXXXX)
CONF_TMP=""
cleanup() {
    rm -f "$DOWNLOAD_PATH" "$CHECKSUM_PATH"
    if [ -n "$CONF_TMP" ]; then
        rm -f "$CONF_TMP"
    fi
}
trap cleanup EXIT INT TERM

# Download the release binary
printf '%s\n' "Downloading $ASSET_NAME from $REPO_URL..."
if ! curl -fsSL -o "$DOWNLOAD_PATH" "$REPO_URL"; then
    printf '%s\n' "Failed to download release for $SYSTEM ($VERSION)."
    exit 1
fi

if [ ! -s "$DOWNLOAD_PATH" ]; then
    printf '%s\n' "Downloaded file is empty; aborting."
    exit 1
fi

# Verify SHA-256 checksum when published alongside the release and sha256sum is available
if command -v sha256sum >/dev/null 2>&1; then
    if curl -fsSL -o "$CHECKSUM_PATH" "$CHECKSUM_URL" 2>/dev/null && [ -s "$CHECKSUM_PATH" ]; then
        EXPECTED_HASH=$(awk '{print $1}' "$CHECKSUM_PATH")
        ACTUAL_HASH=$(sha256sum "$DOWNLOAD_PATH" | awk '{print $1}')
        if [ -n "$EXPECTED_HASH" ] && [ "$EXPECTED_HASH" != "$ACTUAL_HASH" ]; then
            printf '%s\n' "Checksum verification failed for $ASSET_NAME!" >&2
            printf '%s\n' "Expected: $EXPECTED_HASH" >&2
            printf '%s\n' "Actual:   $ACTUAL_HASH" >&2
            exit 1
        fi
        printf '%s\n' "SHA-256 checksum verified."
    fi
fi

# Install binary
run_privileged mv "$DOWNLOAD_PATH" "$TARGET_FILE"
run_privileged chmod 755 "$TARGET_FILE"

# Register provider in Synology ddns_provider.conf if present
if [ -f "$CONF_FILE" ]; then
    if grep -q '^\[Cloudflare\]' "$CONF_FILE"; then
        printf '%s\n' "Removing existing Cloudflare configuration..."
        CONF_TMP=$(mktemp /tmp/KTSynologyDDNS.conf.XXXXXX)
        awk '
            /^\[Cloudflare\]/ { skip = 1; next }
            /^\[/ { skip = 0 }
            !skip { print }
        ' "$CONF_FILE" > "$CONF_TMP"
        run_privileged tee "$CONF_FILE" < "$CONF_TMP" > /dev/null
    fi

    # Ensure trailing newline before appending
    if [ -s "$CONF_FILE" ] && [ "$(tail -c 1 "$CONF_FILE" | wc -l)" -eq 0 ]; then
        printf '\n' | run_privileged tee -a "$CONF_FILE" > /dev/null
    fi

    printf '%s\n' '[Cloudflare]' "  modulepath=$TARGET_FILE" '  queryurl=https://www.cloudflare.com/' | run_privileged tee -a "$CONF_FILE" > /dev/null
else
    printf '%s\n' "Note: $CONF_FILE not found; skipped DDNS provider registration (binary installed to $TARGET_FILE)."
fi

printf '%s\n' "Installation complete for $SYSTEM ($VERSION)."
