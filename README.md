[![Unit tests](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/test.yml/badge.svg)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/test.yml)
[![Installer tests](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/installer-test.yml/badge.svg)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/installer-test.yml)
[![Latest Release](https://img.shields.io/github/v/release/mrikirill/KTSynologyDDNSCloudflareMultidomain)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Platforms](https://img.shields.io/badge/Synology-DSM%20(x64)%20%7C%20SRM%20(ARM64)-orange)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases)
[![Sponsor](https://img.shields.io/badge/sponsor-GitHub%20Sponsors-brightgreen)](https://github.com/sponsors/mrikirill)

# Synology Dynamic DNS Native Agent for Cloudflare (Multi-Domain, Subdomains & Wildcards)

A standalone native Dynamic DNS (DDNS) agent for **Synology DSM** (`x86_64`) and **Synology SRM** (`ARM64`) devices that updates Cloudflare DNS `A` (IPv4) and `AAAA` (IPv6) records across multiple domains, subdomains, regional domains, and wildcards — with no PHP, Python, or JVM runtime required.

- **Full Documentation:** https://mrikirill.github.io/KTSynologyDDNSCloudflareMultidomain/
- **Releases:** https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases
- **Original PHP Version:** https://github.com/mrikirill/SynologyDDNSCloudflareMultidomain

## Why This Project?

Built with [Kotlin/Native](https://kotlinlang.org/docs/native-overview.html) and the [Ktor Curl Engine](https://ktor.io/docs/client-engines.html#curl), this agent compiles down to a single native executable per architecture with an embedded Mozilla CA root certificate bundle and full unit test coverage.

### Highlights

- **Standalone native executable** — no JVM, PHP, or third-party runtime packages needed on your NAS or router.
- **Synology DSM (`linuxX64`) & SRM (`linuxArm64`) support** — prebuilt binaries published on [GitHub Releases](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases) with SHA-256 checksums.
- **Multi-domain, subdomain & wildcard updates** — update any combination (e.g. `domain.com|vpn.domain.com|*.domain.com|app.my.domain.com.au`) in one run.
- **Dual-stack IPv4 + IPv6** — uses [Cloudflare API v4](https://developers.cloudflare.com/api/) and [ipify.org](https://www.ipify.org/) for automatic IPv4 (in Task Scheduler mode) and IPv6 detection.
- **Smart change detection (`nochg`)** — skips Cloudflare `PATCH` requests when records already match your current IP.
- **Embedded Mozilla CA bundle** — reliable TLS verification out of the box, written to a `0600` temp file and cleaned up on exit.
- **Verbose `--debug` mode** — step-by-step diagnostics on `stderr` with automatic API token masking.

## Quick Start

### 1. Prerequisites

1. **Cloudflare API Token:** Create a scoped Custom Token in the [Cloudflare Dashboard](https://dash.cloudflare.com/profile/api-tokens) ([docs](https://developers.cloudflare.com/fundamentals/api/get-started/create-token/)) with least-privilege permissions:
   - **Zone → Zone → Read**
   - **Zone → DNS → Edit**
   - **Zone Resources:** **Include → All zones** (or **Include → Specific zone → `<your-domain>`**)

   ![Cloudflare API token permissions setup](docs/assets/images/cloudflare-api-token.png)

2. **Existing DNS Records:** Ensure an `A` record (and optionally `AAAA` for IPv6) already exists in Cloudflare for each domain/subdomain you want to update ([Cloudflare DNS docs](https://developers.cloudflare.com/dns/manage-dns-records/how-to/create-dns-records/)).

   ![Cloudflare DNS A records example](docs/assets/images/cloudflare-dns-records.png)

3. **SSH Access:** Enable SSH temporarily on your Synology device ([Synology SSH guide](https://kb.synology.com/en-global/DSM/tutorial/How_to_login_to_DSM_with_root_permission_via_SSH_Telnet)):
   - **DSM:** **Control Panel → Terminal & SNMP → Enable SSH service**
   - **SRM:** **Control Panel → Services → System Services → Terminal → Enable SSH service**

   ![Synology SSH service settings](docs/assets/images/synology-ssh-settings.png)

### 2. Install the Binary

SSH into your Synology device and run the POSIX `sh` installer (compatible with both DSM and SRM's `busybox sh`):

```sh
wget https://raw.githubusercontent.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/main/install.sh -O install.sh && sudo sh install.sh
```

This downloads the matching binary (`LinuxX64` or `LinuxArm64`) to `/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe`, verifies its SHA-256 checksum when published, and registers `[Cloudflare]` in `/etc.defaults/ddns_provider.conf`.

> To pin a specific version: `sudo sh install.sh --version v1.5.0`

### 3. Configure DDNS Updates

Choose one of two setup methods:

#### Method 1: Synology Task Scheduler (Recommended)

Survives DSM/SRM updates, has no UI character limit, and supports passing the API token via an environment variable so it does not appear in process listings:

1. Open **Control Panel → Task Scheduler → Create → Scheduled Task → User-defined script**.
2. **General:** Name it (e.g., `Cloudflare DDNS Update`) and select user `root`.
3. **Schedule:** Run daily every 5 or 15 minutes.
4. **Task Settings → User-defined script:**

```sh
CLOUDFLARE_API_TOKEN="YOUR_CLOUDFLARE_API_TOKEN" \
  /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe "domain1.com|sub.domain2.com|*.domain2.com"
```

*(Positional 2-argument form is also supported: `/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe "domain1.com|sub.domain2.com" "YOUR_CLOUDFLARE_API_TOKEN"`.)*

#### Method 2: Synology Built-in DDNS

1. Open DDNS settings:
   - **DSM:** **Control Panel → External Access → DDNS → Add**
   - **SRM:** **Network Center → Internet → QuickConnect & DDNS → DDNS → Add**
2. Configure:
   - **Service provider:** `Cloudflare`
   - **Hostname:** Any placeholder value (e.g. `cloudflare.local`) — unused by the agent.
   - **Username / Email:** Domain(s) separated by `|` (e.g. `mydomain.com|vpn.mydomain.com`). Note: Synology's UI limits this field to ~256 characters.
   - **Password / Key:** Your Cloudflare API Token.

   ![Synology DDNS Cloudflare setup screen](docs/assets/images/synology-ddns-setup.png)

3. Click **Test Connection**, then **OK** to save.
4. Remove `install.sh` and disable SSH if you no longer need it.

## CLI Options & Debugging

```sh
# Show installed version
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe --version

# Show usage help
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe --help

# Run with verbose diagnostic output to stderr (API token is masked)
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe \
  "domain1.com|vpn.domain2.com" "YOUR_CLOUDFLARE_API_TOKEN" "any" "1.2.3.4" --debug
```

See the [Troubleshooting Guide](https://mrikirill.github.io/KTSynologyDDNSCloudflareMultidomain/guides/troubleshooting/) for the full Synology output status code table (`good`, `nochg`, `badauth`, `nohost`, `notfqdn`, `badconn`, `badagent`, `911`), Cloudflare free TLD limits, and supported proxy ports.

## Building Locally

Requires **JDK 21** and `libcurl` headers (or **Docker** for cross-compiling Linux binaries on macOS/Windows):

```sh
# Run unit tests
./gradlew check

# Build for host platform
./gradlew build

# Cross-compile with Docker
docker buildx build --platform linux/amd64 --output type=local,dest=./dist/x64 .
docker buildx build --platform linux/arm64 --output type=local,dest=./dist/arm64 .
```

See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Building Guide](https://mrikirill.github.io/KTSynologyDDNSCloudflareMultidomain/development/building/) for full development and installer test instructions.

## Credits & Support

- Documentation built with [MkDocs](https://www.mkdocs.org/) & [Material for MkDocs](https://squidfunk.github.io/mkdocs-material/).
- If this project is helpful, please consider supporting it via [![Sponsor](https://img.shields.io/badge/sponsor-GitHub%20Sponsors-brightgreen)](https://github.com/sponsors/mrikirill).
