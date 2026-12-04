---
title: Troubleshooting
description: Diagnose Synology Cloudflare DDNS issues using --debug mode, Synology status codes, Cloudflare API limits, and proxy port tables.
---

# Troubleshooting & Known Issues

## Running in Debug Mode

SSH into your Synology device and append `--debug` to see step-by-step diagnostic output on **stderr** while the Synology status code prints to **stdout**:

```sh
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe \
  "domain1.com|vpn.domain2.com" "YOUR_CLOUDFLARE_API_TOKEN" "any" "1.2.3.4" --debug
```

Example output:

```text
[DEBUG] Debug mode enabled (version 1.5.0)
[DEBUG] System: Linux 4.4.302+ (x86_64)
[DEBUG] Hostnames: domain1.com|vpn.domain2.com
[DEBUG] Token source: CLI argument (****)
[DEBUG] Embedded CA bundle written to /tmp/ktor_cacert_a1b2c3 (198432 bytes)
[DEBUG] CA bundle: /tmp/ktor_cacert_a1b2c3
[DEBUG] IPv4: 1.2.3.4
[DEBUG] Fetching IPv6 address from ipify...
[DEBUG] IPv6 not available: ...
[DEBUG] Step 1/4: Verifying Cloudflare API token...
[DEBUG] Step 1/4: Token verified successfully
[DEBUG] Step 2/4: Matching hostnames with Cloudflare zones...
[DEBUG] Matched hostname 'domain1.com' to zone 'domain1.com' (...)
[DEBUG] Step 2/4: Matched 2 DNS record request(s)
[DEBUG] Step 3/4: Fetching existing DNS records...
[DEBUG] Step 3/4: Found 2 DNS record(s) (1 need update)
[DEBUG] Step 4/4: Updating DNS records...
[DEBUG] Updated domain1.com (A) -> 1.2.3.4
[DEBUG] Step 4/4: Finished with status 'good'
good
```

!!! note "Security"
    Your Cloudflare API token is never printed in `--debug` output.

## Synology Output Status Codes

From `/etc.defaults/ddns_provider.conf`:

| Code | Meaning | Common Cause |
| --- | --- | --- |
| `good` | Update succeeded | One or more DNS records were updated in Cloudflare. |
| `nochg` | Up to date (no change) | All matched DNS records already pointed to your current IP. |
| `badauth` | Authentication failed | Invalid, expired, or under-scoped Cloudflare API token (needs `Zone:Read` and `DNS:Edit`). |
| `nohost` | Hostname not found | Empty hostname list or none of the specified domains match active zones in your Cloudflare account. |
| `notfqdn` | Invalid hostname | One of the hostnames is not a valid FQDN (e.g., missing a dot or contains invalid characters). |
| `badparam` | Invalid arguments | Missing required CLI arguments or invalid IPv4 address. |
| `badconn` | Connection / TLS failure | Network timeout, DNS resolution error, firewall block, or TLS certificate issue. |
| `badagent` | Update rejected | Cloudflare rejected the DNS record `PATCH` request (e.g., error `1038` for restricted free TLDs). |
| `911` | Provider / lookup error | Cloudflare 5xx server error, or none of the matched hostnames have an existing `A`/`AAAA` record in Cloudflare. |

## Known Issues

### Cloudflare Free TLD API Limitation

Cloudflare's API does not allow updating DNS records for `.cf`, `.ga`, `.gq`, `.ml`, or `.tk` top-level domains. Cloudflare returns:

```json
{
  "result": null,
  "success": false,
  "errors": [
    {
      "code": 1038,
      "message": "You cannot use this API for domains with a .cf, .ga, .gq, .ml, or .tk TLD (top-level domain). To configure the DNS settings for this domain, use the Cloudflare Dashboard."
    }
  ],
  "messages": []
}
```

See [issue #28](https://github.com/mrikirill/SynologyDDNSCloudflareMultidomain/issues/28) and the [Cloudflare Community thread](https://community.cloudflare.com/t/unable-to-update-ddns-using-api-for-some-tlds/167228/61).

### Connection Test Failed or Error 1020

- Re-check your API token permissions in [Prerequisites](../getting-started/prerequisites.md) (`Zone:Read` and `DNS:Edit`).
- Confirm the `A` (and optionally `AAAA`) record already exists in Cloudflare for every hostname you listed.
- Check [Cloudflare Audit Logs](https://developers.cloudflare.com/fundamentals/account/account-security/review-audit-logs/) — successful API updates appear as DNS record update events.
- Run the command manually with `--debug` over SSH to see the exact HTTP status and Cloudflare error code.

### Cloudflare Disappears from DDNS List After a DSM/SRM Update

Synology OS upgrades can reset `/etc.defaults/ddns_provider.conf`. Either:

- Re-run the installer (`sudo sh install.sh`), or
- Switch to **Method 1 (Task Scheduler)** in the [Installation Guide](../getting-started/installation.md), which is unaffected by `/etc.defaults/ddns_provider.conf` resets.

## Default Cloudflare Proxy Ports

If you enable Cloudflare's orange-cloud proxy on your DNS records, only the ports below are proxied by default (source: [Cloudflare Network Ports](https://developers.cloudflare.com/fundamentals/reference/network-ports/)):

| HTTP Ports | HTTPS Ports |
| --- | --- |
| 80 | 443 |
| 8080 | 2053 |
| 8880 | 2083 |
| 2052 | 2087 |
| 2082 | 2096 |
| 2086 | 8443 |
| 2095 | |
