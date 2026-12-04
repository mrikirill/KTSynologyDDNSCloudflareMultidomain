---
name: Bug report
about: Create a report to help us improve
title: ''
labels: bug
assignees: ''

---

**Describe the bug**
A clear and concise description of what the bug is.

**To Reproduce**
Steps to reproduce the behavior:
1. Run command or configure Synology DDNS '...'
2. See error / status code '...'

**Expected behavior**
A clear and concise description of what you expected to happen.

**Debug output (sanitized)**
Please run the agent with `--debug` over SSH and paste the output below (verify no secrets remain):
```text
# Paste output of:
# /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe --version
# /usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe ... --debug
```

**Environment (please complete the following information):**
 - Device: [e.g. Synology DS918+, RT2600ac, RT6600ax]
 - OS: [e.g. DSM 7.2, SRM 1.3]
 - Architecture (`uname -m`): [e.g. x86_64, aarch64]
 - Agent Version (`--version`): [e.g. 1.5.0]
 - Integration Method: [Task Scheduler / Built-in DDNS]

**Additional context**
Add any other context or screenshots about the problem here.
