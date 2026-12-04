# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Return Synology `nochg` status code and skip Cloudflare `PATCH` writes when all matched DNS records already point to the current IP.
- CLI flags `--version` / `-v` and `--help` / `-h`.
- Optional `CLOUDFLARE_API_TOKEN` environment variable fallback for safer Task Scheduler runs.
- Automatic Cloudflare zone pagination for accounts with more than 50 active zones.
- SHA-256 checksum generation in release workflow and automatic verification + `--version <tag>` pinning in `install.sh`.
- Automated GitHub Pages documentation deployment workflow (`.github/workflows/docs.yml`), multi-page docs structure, `robots.txt`, Open Graph/Twitter meta tags, and JSON-LD structured data.
- Dependabot configuration (`.github/dependabot.yml`), `.dockerignore`, and `.editorconfig`.

### Changed
- Upgraded Gradle wrapper (`8.11.1` → `9.8.1`), Kotlin (`2.2.21` → `2.5.0`), Ktor (`3.3.3` → `3.6.2`), `kotlinx-serialization` (`1.9.0` → `1.13.0`), `kotlinx-coroutines` (`1.10.2` → `1.11.0`), Dockerfile base image (`gradle:9.8.1-jdk21`), and GitHub Actions to latest major versions.
- Refreshed embedded Mozilla CA root certificate bundle (`cacert.pem`) and stripped non-PEM comments during build generation.
- Replaced `popen("uname ...")` subshells with direct POSIX `uname()` syscall.
- Used shorter connect/request timeouts for IPv6 detection (`api6.ipify.org`) so IPv4-only networks complete faster.
- Updated documentation links from legacy `support.cloudflare.com` to `developers.cloudflare.com` and fixed broken `master` branch installer URLs to `main`.

### Fixed
- **Zone matching:** Fixed substring false-positive matching (`hostname.contains(zone.name)`) to require exact or dot-boundary suffix match, selecting the most specific zone.
- **FQDN validation:** Validated hostnames strictly before fetching zones and normalized case, whitespace, and trailing pipes/dots.
- **Security (CA bundle temp file):** Replaced predictable `/tmp/ktor_cacert.pem` with atomic `0600` POSIX `mkstemp` file and guaranteed `unlink` cleanup on exit.
- **Installer hardening:** Added `set -eu`, `curl -fsSL`, safe `mktemp` staging with trap cleanup, root/sudo auto-detection, and portable POSIX `awk` config replacement.
- **Resource & request hygiene:** Removed no-op `headers {}` block and early `exitProcess(0)` calls that skipped `finally` cleanup; properly URL-encoded DNS query parameters (including wildcards); removed redundant `id` from `PATCH` request body.
- **SEO:** Fixed `mkdocs.yml` `site_url` so `<link rel="canonical">` and `sitemap.xml` point to `https://mrikirill.github.io/KTSynologyDDNSCloudflareMultidomain/`.

## [1.4.0] - 2026-02-21

### Added
- Embedded Mozilla CA root certificate bundle for standalone TLS verification.
- System OS/architecture information in `--debug` output.

## [1.3.0] - 2026-02-01

### Added
- Verbose `--debug` mode logging diagnostics to `stderr` with masked API token.
- Enhanced HTTP vs. connection error differentiation (`badauth` vs. `badconn` vs. `911`).

## [1.2.0] - 2025-12-12

### Added
- 2-argument Task Scheduler invocation with automatic IPv4 detection via `ipify.org`.
- Updated README with Task Scheduler installation method.

## [1.1.0] - 2025-12-12

### Added
- GitHub Actions release pipeline for Linux x64 and ARM64 binaries.
