# Security

This project is alpha and should not be used with valuable production data.

Report vulnerabilities privately using GitHub's private vulnerability reporting, if available. Otherwise open an issue only to request a private contact channel; do not disclose duplication steps or private server data in public. Include the release, Paper build, Java version and a sanitized reproduction.

Do not expose an unauthenticated Minecraft test server. The integration harness binds to loopback only. No telemetry or credentials are required by the plugin.

Risk areas: cross-plugin inventory changes, forced crash durability across independent vanilla and plugin files, world protection, machine authorization, migration coverage and custom recipes. Preserve backups and stop updating until a suspected loss or duplication bug is diagnosed.
