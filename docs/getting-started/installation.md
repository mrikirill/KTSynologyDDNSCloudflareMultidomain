---
title: Installation
description: Install the Cloudflare DDNS native agent on Synology DSM (x86_64) or Synology SRM (ARM64) using Task Scheduler or Synology DDNS.
---

# Installation

The installer automatically detects your CPU architecture (`x86_64` for Synology DSM or `aarch64` for Synology SRM), downloads the matching native binary from [GitHub Releases](https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/releases), verifies its SHA-256 checksum when published, and installs it to:

```text
/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe
```

!!! info "Synology SRM (ARM64) Compatibility"
    `install.sh` is written in strict POSIX `sh` so it runs cleanly on Synology SRM (`busybox sh`) without requiring `bash`. Always invoke it with `sh install.sh`.

## Step 1: Download & Install the Binary

SSH into your Synology device and run:

```sh
wget https://raw.githubusercontent.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/main/install.sh -O install.sh && sudo sh install.sh
```

To pin a specific release version instead of `latest`:

```sh
sudo sh install.sh --version v1.5.0
```

---

## Step 2: Choose an Integration Method

You can run the agent in two ways:

1. **Method 1 — Synology Task Scheduler (Recommended):** Survives DSM/SRM updates cleanly, has no 256-character UI input limit, and supports environment-variable tokens.
2. **Method 2 — Synology Built-in DDNS:** Integrates directly into DSM/SRM's DDNS settings screen.

=== "Method 1: Task Scheduler (Recommended)"

    This is the most reliable method and works identically on DSM and SRM.

    1. Open **Control Panel → Task Scheduler**.
    2. Click **Create → Scheduled Task → User-defined script**.
    3. On the **General** tab:
       - **Task:** `Cloudflare DDNS Update`
       - **User:** `root`
    4. On the **Schedule** tab:
       - Choose **Run on the following days → Daily**, and set a repeat interval (for example, every **5** or **15 minutes**).
    5. On the **Task Settings** tab, enter the script below in **Run command → User-defined script**:

    ```sh
    CLOUDFLARE_API_TOKEN="YOUR_CLOUDFLARE_API_TOKEN" \
      /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe "domain1.com|sub.domain2.com|*.domain2.com"
    ```

    *(You can also pass the token as the second positional argument if preferred:)*

    ```sh
    /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe "domain1.com|sub.domain2.com" "YOUR_CLOUDFLARE_API_TOKEN"
    ```

    - Separate multiple domains with `|`.
    - In 1-arg / 2-arg mode, the agent automatically detects both your public IPv4 and IPv6 addresses.
    - If your IP has not changed, the agent returns `nochg` without sending unnecessary updates to Cloudflare.

    6. Click **OK** to save. Select the task and click **Run** to test immediately.

=== "Method 2: Synology Built-in DDNS"

    The installer automatically registers `[Cloudflare]` in `/etc.defaults/ddns_provider.conf`.

    1. Open the DDNS settings screen:
       - **DSM:** **Control Panel → External Access → DDNS → Add**
       - **SRM:** **Network Center → Internet → QuickConnect & DDNS → DDNS → Add**
    2. Fill in the fields as follows:
       - **Service provider:** `Cloudflare`
       - **Hostname:** Any placeholder value (e.g., `cloudflare.local`) — Synology requires a value here, but the agent reads your domain list from **Username** to support multiple domains.
       - **Username / Email:** Your Cloudflare domain(s), separated by `|`:
         - Single domain: `mydomain.com`
         - Multiple domains: `mydomain.com|vpn.mydomain.com|*.mydomain.com`
       - **Password / Key:** Your Cloudflare API Token.

    !!! note "Field length limit"
        Synology's DDNS UI enforces a character limit (~256 characters) on the **Username** field. If you manage many domains, use **Method 1 (Task Scheduler)** instead.

    ![Synology DDNS Cloudflare settings screen](../assets/images/synology-ddns-setup.png)

    3. Click **Test Connection** to verify (should show **Normal**), then click **OK** to save.

---

## Step 3: Clean Up

Remove the downloaded installer script and disable SSH if you no longer need it:

```sh
rm -f install.sh
```
