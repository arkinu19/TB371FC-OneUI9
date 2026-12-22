# Discord bug report bot

The project-maintained Python bot, report-record and diagnostic-request helpers, report relay and Discord adapter. The ordinary inbox, ticket status, local reply cache, optional GitHub and FCM integrations, and optional report intake remain separate. This is source, not a running-server export.

1. Install the dependencies from requirements.txt in a virtual environment.
2. Copy config.example.json to config.json and configure your own Discord bot. Grant only the channel permissions it needs. Put credentials outside the repository. Keep options you do not use blank.
3. Run python bot.py. To inspect the options without opening a Discord session, run python bot.py --help.

The Codex reply path requires an explicitly configured guild; existing approval and routing checks remain. GitHub requires an explicit destination, and Firebase topic sends require explicit topics. Without an explicit API listener setting the HTTP service is loopback-only with an OS-assigned port. Set api_bind_host and api_port (or SERVER_PORT) locally if needed. Only expose application routes behind an appropriately controlled proxy. Leave report_relay_enabled off unless you have configured protected intake. Supply its distinct edge credential separately as TB371FC_REPORT_EDGE_SECRET; an unconfigured edge does not accept intake. Keep runtime state, tickets, attachments and any reply cache private. Never enable a public GitHub reply cache for private report data.

The entrypoint and two helper modules are from the maintained project source tree. The two relay modules are from the preserved 071 candidate whose deployment was recorded locally; no live server was queried. This package excludes actual server configuration, logs, ticket records, credentials, telemetry deployment, and end-user data. Standard provider API names remain in source; they do not select any project account. This README assigns no additional source license.
