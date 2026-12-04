---
description: Standalone native Cloudflare DDNS agent for Synology DSM and SRM with multi-domain, subdomain, wildcard, and IPv4/IPv6 dual-stack support.
---

# Synology DDNS Cloudflare Native Agent

[![Unit tests](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/test.yml/badge.svg)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/test.yml)
[![Installer tests](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/installer-test.yml/badge.svg)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/actions/workflows/installer-test.yml)
[![Latest Release](https://img.shields.io/github/v/release/mrikirill/KTSynologyDDNSCloudflareMultidomain)](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases)
[![Sponsor](https://img.shields.io/badge/sponsor-GitHub%20Sponsors-brightgreen)](https://github.com/sponsors/mrikirill)

A lightweight, standalone native Dynamic DNS (DDNS) agent written in **Kotlin/Native** for **Synology DSM** (`x86_64`) and **Synology SRM** (`ARM64`). It updates multiple Cloudflare DNS records—root domains, subdomains, regional domains, and wildcards—across both **IPv4 (`A`)** and **IPv6 (`AAAA`)** without needing PHP, Python, or a JVM.

Based on the original [PHP Synology Cloudflare DDNS agent](https://github.com/mrikirill/SynologyDDNSCloudflareMultidomain), rewritten as a compiled native binary with an embedded Mozilla CA root certificate bundle and full unit test coverage.

## Key Features

- **Standalone native binary:** Compiled with [Kotlin/Native](https://kotlinlang.org/docs/native-overview.html) and [Ktor Curl Engine](https://ktor.io/docs/client-engines.html#curl) — no JVM, PHP, or runtime packages required.
- **Embedded Mozilla CA bundle:** Ships with an up-to-date Mozilla root certificate bundle so HTTPS/TLS works reliably even on older Synology DSM/SRM certificate stores.
- **Synology DSM & SRM support:** Prebuilt release binaries for both **Linux x86_64 (DSM)** and **Linux ARM64 (SRM routers)**.
- **Multi-domain, subdomain & wildcard support:** Update any mix of apex domains, subdomains, multi-level regional domains (`dev.my.domain.com.au`), and wildcards (`*.example.com`) separated by `|`.
- **IPv4 & IPv6 dual-stack:** Updates both `A` and `AAAA` records automatically using [Cloudflare API v4](https://developers.cloudflare.com/api/) and [ipify.org](https://www.ipify.org/).
- **Smart change detection (`nochg`):** Skips unnecessary Cloudflare API writes when DNS records already match your current IP address.
- **Built-in diagnostics:** Append `--debug` for step-by-step stderr output with automatic API token masking.

## Quick Start

1. Create a scoped [Cloudflare API Token](getting-started/prerequisites.md#1-cloudflare-api-token) with **Zone:Read** and **DNS:Edit** permissions.
2. SSH into your Synology device and run the POSIX-compatible installer:

```sh
wget https://raw.githubusercontent.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/main/install.sh -O install.sh && sudo sh install.sh
```

3. Choose your preferred setup method in the [Installation Guide](getting-started/installation.md):
   - **Method 1 (Recommended):** Synology Task Scheduler
   - **Method 2:** Synology Built-in DDNS Provider

## Next Steps

- [Prerequisites](getting-started/prerequisites.md) — Set up your Cloudflare API token, DNS records, and SSH access.
- [Installation](getting-started/installation.md) — Step-by-step DSM and SRM setup for Task Scheduler or built-in DDNS.
- [Configuration & CLI](guides/configuration.md) — Multi-domain syntax, CLI flags (`--debug`, `--version`), and environment variables.
- [Troubleshooting](guides/troubleshooting.md) — Debug mode, Synology status codes, free TLD restrictions, and Cloudflare proxy ports.
- [Building & Contributing](development/building.md) — Local Kotlin/Native builds, Docker cross-compilation, and test suites.

## Support This Project

If this project saves you time, consider supporting its maintenance on [GitHub Sponsors](https://github.com/sponsors/mrikirill).
