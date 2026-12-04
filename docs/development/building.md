---
title: Building & Contributing
description: Build KTSynologyDDNSCloudflareMultidomain locally with Kotlin/Native or Docker for Linux x86_64 and ARM64, and run unit and installer tests.
---

# Building & Contributing

## Tech Stack

- **Kotlin/Native** (`2.5.0`) targeting `linuxX64`, `linuxArm64`, and `macosArm64`
- **Gradle** (`9.8.1`) with Kotlin DSL and version catalog (`gradle/libs.versions.toml`)
- **Ktor Client** (`3.6.2`) with the **Curl** native engine
- **kotlinx.serialization** (`1.13.0`) & **kotlinx.coroutines** (`1.11.0`)

## Prerequisites

- **JDK 21** (e.g., Eclipse Temurin or Homebrew `openjdk@21`)
- **`libcurl` development headers** (on Ubuntu/Debian: `sudo apt-get install -y libcurl4-openssl-dev`; see [Ktor Curl Engine docs](https://ktor.io/docs/client-engines.html#curl))
- **Docker** (optional, for cross-compiling Linux x64 / ARM64 binaries on macOS or Windows)
- **Python 3** & **`shellcheck`** (for running POSIX installer tests)

## Build & Test Locally

```sh
# Clone the repository
git clone https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain.git
cd KTSynologyDDNSCloudflareMultidomain

# Run unit tests
./gradlew check

# Build the native executable for your host platform
./gradlew build
```

The release executable is written to:

```text
build/bin/native/releaseExecutable/KTSynologyDDNSCloudflareMultidomain.kexe
```

## Cross-Compile Linux Binaries with Docker

Use Docker Buildx to build Synology DSM (`linux/amd64`) and Synology SRM (`linux/arm64`) binaries on any machine:

```sh
# Linux x86_64 (Synology DSM)
docker buildx build --platform linux/amd64 --output type=local,dest=./dist/x64 .

# Linux ARM64 (Synology SRM)
docker buildx build --platform linux/arm64 --output type=local,dest=./dist/arm64 .
```

## Testing the Installer Script

The installer test suite runs without root privileges, network access, or Synology hardware:

```sh
shellcheck --shell=sh install.sh
INSTALL_TEST_SHELL=sh PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -v
```

CI tests `install.sh` across `dash`, `busybox sh`, and `bash`.

## Updating the Embedded CA Bundle

To refresh `src/nativeMain/resources/cacert.pem` from Mozilla's CA bundle:

```sh
curl -fsSL https://curl.se/ca/cacert.pem -o src/nativeMain/resources/cacert.pem
curl -fsSL https://curl.se/ca/cacert.pem.sha256 | awk '{print $1 "  src/nativeMain/resources/cacert.pem"}' | sha256sum -c -
```

Gradle's `generateSources` task automatically strips comments and embeds the PEM blocks into `config.EMBEDDED_CA_BUNDLE` at compile time.

## Contributing

See [CONTRIBUTING.md](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/blob/main/CONTRIBUTING.md) and [SECURITY.md](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/blob/main/SECURITY.md) for guidelines on pull requests, bug reports, and responsible vulnerability disclosure.
