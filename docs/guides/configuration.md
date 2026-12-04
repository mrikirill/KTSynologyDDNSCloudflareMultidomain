---
title: Configuration & CLI
description: Multi-domain syntax, wildcard records, IPv4/IPv6 dual-stack behavior, environment variables, and CLI flags for the Cloudflare DDNS agent.
---

# Configuration & CLI Reference

## Invocation Modes

The binary supports three calling conventions:

### 1. Synology DDNS Mode (4 Arguments)

Invoked automatically by Synology DSM/SRM using `/etc.defaults/ddns_provider.conf`:

```sh
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe \
  "<hostnames>" "<api_token>" "<unused_hostname>" "<ipv4>"
```

- Uses the IPv4 address passed by Synology (`$4`).
- Automatically checks for a public IPv6 address via `api6.ipify.org` (with a fast 5-second connect timeout so IPv4-only networks aren't delayed).

### 2. Standalone / Task Scheduler Mode (2 Arguments)

```sh
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe \
  "<hostnames>" "<api_token>"
```

- Automatically detects your public IPv4 (`api.ipify.org`) and IPv6 (`api6.ipify.org`).

### 3. Environment Variable Mode (1 Argument — Recommended for Task Scheduler)

Passing the API token via the `CLOUDFLARE_API_TOKEN` environment variable prevents exposing it in process listings (`ps aux`):

```sh
CLOUDFLARE_API_TOKEN="<api_token>" \
  /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe "<hostnames>"
```

## CLI Options

| Flag | Description |
| --- | --- |
| `--debug` | Print verbose step-by-step diagnostics to **stderr** (API token is automatically masked). Standard Synology status code is still written to **stdout**. |
| `-v`, `--version` | Print the agent version and exit. |
| `-h`, `--help` | Print usage instructions and exit. |

## Hostname Syntax & Matching Rules

- Separate multiple hostnames with `|`, for example:
  ```text
  example.com|nas.example.com|*.example.com|home.example.co.uk
  ```
- Hostnames are trimmed, case-insensitive, and deduplicated automatically.
- **Exact & subdomain zone matching:** Each hostname is matched against your active Cloudflare zones on dot boundaries (e.g., `notexample.com` will never match `example.com`). If you have nested zones (such as `sub.example.com` and `example.com`), the most specific zone is selected.
- **Multi-page accounts:** The agent automatically paginates across all active Cloudflare zones (even accounts with >50 zones).
- **Wildcard records:** Leading wildcards (`*.example.com`) are supported and properly URL-encoded when querying Cloudflare.

## Change Detection (`good` vs. `nochg`)

Before sending a `PATCH` request, the agent compares each Cloudflare record's current IP address against your detected IP:

- If **all** matched records already point to the current IP, no `PATCH` request is sent and the agent outputs `nochg`.
- If one or more records have changed and update successfully, the agent outputs `good`.

## TLS / CA Certificates

The agent embeds the official [Mozilla CA root certificate bundle](https://curl.se/docs/caextract.html) directly into the binary. On startup, it writes the bundle to a unique, `0600`-permissioned temporary file (via POSIX `mkstemp`), passes it to `libcurl`, and deletes the temporary file on exit.
