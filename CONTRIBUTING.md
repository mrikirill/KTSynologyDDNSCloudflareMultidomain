# Contributing to KTSynologyDDNSCloudflareMultidomain

First off, thanks for taking the time to contribute!

The following is a set of guidelines for contributing to this project. Use your best judgment, and feel free to propose changes to this document in a pull request.

## How Can I Contribute?

### Reporting Bugs

- **Use a clear and descriptive title** identifying the issue.
- **Describe the exact steps to reproduce** in as much detail as possible.
- **Include your Synology model, DSM/SRM version, and agent version** (`--version`).
- **Include sanitized `--debug` output** (the agent masks your API token automatically, but review logs before posting).

### Suggesting Enhancements

- **Use a clear and descriptive title** for the suggestion.
- **Explain the use case** and why the enhancement would be useful to Synology DSM/SRM users.

### Pull Requests

1. Fork the repository and create your branch from `main`.
2. Add or update unit tests (and installer tests when modifying `install.sh`).
3. Ensure `./gradlew check`, `shellcheck --shell=sh install.sh`, and the installer tests pass.
4. Keep code formatting consistent with `.editorconfig` and Kotlin official code style.
5. Open a pull request against `main`.

## Development Setup

### Prerequisites

- **JDK 21** (e.g., Eclipse Temurin or Homebrew `openjdk@21`).
- **`libcurl` headers** (`libcurl4-openssl-dev` on Debian/Ubuntu) for Ktor's Curl engine.
- **Docker** (optional, required to cross-compile Linux x64/ARM64 binaries on macOS or Windows).
- **Python 3** and **`shellcheck`** for installer testing.

### Building & Testing Locally

```sh
# Run Kotlin/Native unit tests
./gradlew check

# Build the native executable for your host machine
./gradlew build
```

### Testing the Installer

Installer tests require Python 3 and the shell under test, with no Synology device, root access, or network connection:

```sh
shellcheck --shell=sh install.sh
INSTALL_TEST_SHELL=sh PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -v
```

CI runs these tests across `dash`, `busybox sh`, and `bash`. The tests redirect installation paths into a temporary directory and stub architecture detection, downloads, checksums, and privilege elevation.

For device QA on Synology DSM/SRM, test your candidate `install.sh`, record the model, OS version, and `uname -m`, verify Cloudflare appears in the DDNS provider list (or runs via Task Scheduler), and test updating a disposable DNS record.

### Building for Linux (Cross-Compilation)

Use Docker Buildx to build Linux release binaries on macOS or Windows:

```sh
# Linux x86_64 (Synology DSM)
docker buildx build --platform linux/amd64 --output type=local,dest=./dist/x64 .

# Linux ARM64 (Synology SRM)
docker buildx build --platform linux/arm64 --output type=local,dest=./dist/arm64 .
```

### Building Documentation Locally

```sh
python3 -m venv .venv && .venv/bin/pip install "mkdocs-material>=9.8,<10"
.venv/bin/mkdocs build --strict
.venv/bin/mkdocs serve
```
