---
title: Prerequisites
description: Create a least-privilege Cloudflare API token, prepare DNS A/AAAA records, and enable SSH on Synology DSM or SRM.
---

# Prerequisites

Before installing the agent on your Synology NAS or router, complete the three preparation steps below.

## 1. Cloudflare API Token

You do **not** need your Cloudflare Global API Key. Create a scoped API token instead:

1. Sign in to the [Cloudflare Dashboard](https://dash.cloudflare.com/profile/api-tokens) (or [create a Cloudflare account](https://dash.cloudflare.com/sign-up)).
2. Click **Create Token** → **Create Custom Token** (see [Cloudflare API Token documentation](https://developers.cloudflare.com/fundamentals/api/get-started/create-token/)).
3. Grant the following **minimum (least-privilege) permissions**:

| Scope | Resource | Permission |
| --- | --- | --- |
| **Zone** | **Zone** | **Read** |
| **Zone** | **DNS** | **Edit** |

4. Under **Zone Resources**, choose either:
   - **Include → All zones** (to allow updating any domain in your account), or
   - **Include → Specific zone → `<your-domain>`** (to restrict the token to selected zones).
5. Copy the generated API token and store it securely.

![Cloudflare API token permissions configuration](../assets/images/cloudflare-api-token.png)

## 2. Existing DNS Records in Cloudflare

The agent updates **existing** DNS records; it does not create new records automatically.

1. Open your domain in Cloudflare and go to **DNS → Records** (see [Managing DNS records in Cloudflare](https://developers.cloudflare.com/dns/manage-dns-records/how-to/create-dns-records/)).
2. Create an `A` record for each domain/subdomain you want to keep updated (using any placeholder IPv4 address such as `1.2.3.4`).
3. If your network has IPv6 and you want dual-stack updates, also create an `AAAA` record for the same hostnames.

!!! tip "Cloudflare Proxy (Orange Cloud)"
    Turning **Proxied** on is optional. Enabling it hides your home IP address behind Cloudflare for [supported HTTP/HTTPS proxy ports](../guides/troubleshooting.md#default-cloudflare-proxy-ports).

![Cloudflare DNS A records example](../assets/images/cloudflare-dns-records.png)

## 3. SSH Access to Synology DSM or SRM

You need temporary SSH access with `sudo` (root) privileges to run the installer:

- **Synology DSM:** Go to **Control Panel → Terminal & SNMP → Enable SSH service**.
- **Synology SRM:** Go to **Control Panel → Services → System Services → Terminal → Enable SSH service**.

See Synology's guide: [How can I sign in to DSM/SRM with root privilege via SSH?](https://kb.synology.com/en-global/DSM/tutorial/How_to_login_to_DSM_with_root_permission_via_SSH_Telnet)

![Enabling SSH service in Synology Control Panel](../assets/images/synology-ssh-settings.png)

!!! warning "Security reminder"
    Disable SSH again once installation and testing are complete if you do not otherwise need it.
