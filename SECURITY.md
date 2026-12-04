# Security Policy

## Supported Versions

Security updates are provided for the current major release line:

| Version | Supported |
| --- | --- |
| 1.x.x | :white_check_mark: |
| < 1.0 | :x: |

## Security Best Practices for Users

- **Use a scoped Cloudflare API Token** with only `Zone:Read` and `DNS:Edit` permissions rather than your Global API Key.
- **Prefer `CLOUDFLARE_API_TOKEN`** in Task Scheduler scripts instead of passing the token as a CLI argument so it is not exposed in process listings.
- **Disable SSH** on your Synology DSM/SRM device once installation is complete.
- **Verify release checksums:** `install.sh` automatically verifies `.sha256` checksums when published alongside releases.

## Reporting a Vulnerability

We take the security of this project seriously. If you discover a security vulnerability, please report it responsibly.

### How to Report

Please do **not** report security vulnerabilities through public GitHub issues.

Instead, report them by emailing [kirill@osome.dev](mailto:kirill@osome.dev). You should receive a response within 48 hours.

### What to Include

- A description of the vulnerability and its potential impact.
- Steps to reproduce the issue.
- Relevant logs or proof-of-concept details (with credentials removed).

### Disclosure Policy

- We will investigate the report, assess severity, and prepare a fix as quickly as possible.
- Please do not disclose the vulnerability publicly until a fix has been released.
