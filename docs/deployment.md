# Private beta deployment plan

Use the three selected free tiers for a small personal beta. Expect cold starts, quota limits and occasional interruptions. No hosted deployment or external execution has been verified. Check the provider dashboards and current terms before enabling any services. Avoid metered add-ons and automatic paid upgrades.

| Component | Proposed setup | Limits and implications |
| --- | --- | --- |
| React | Vercel Hobby with root `frontend`, Node 24, `npm ci`, `npm run build`, output `dist` | [Vercel Hobby terms](https://vercel.com/legal/terms) restrict use to personal or noncommercial projects. Keep all secrets out of build variables and client bundles. |
| Spring Boot | One Render Free Docker web service for HTTPS and [WebSockets](https://render.com/docs/websocket) | [Render Free](https://render.com/docs/free) advises against production use. A service sleeps after 15 idle minutes and can take about a minute to wake. The workspace gets 750 free instance hours per month. [512 MB of RAM](https://render.com/pricing) calls for conservative JVM settings. |
| PostgreSQL | Neon Free, Postgres 15, same region as Render whenever possible | [Neon Free](https://neon.com/docs/introduction/plans) lists 100 CU-hours, 1 GB storage and 5 GB public transfer per project, with compute scaling to zero after five idle minutes. Monitor receipt growth and allow time for wake-up. |
| Java execution | A separate owner-controlled, dedicated Linux worker with a hardened sandbox | This remains a launch dependency. The local Docker adapter is a development proof. The three selected plans alone do not establish a verified isolation boundary for arbitrary Java. |

## Connect the services

1. Review credential rotation and repository visibility before publishing. Provision distinct hosted credentials through provider secret settings. Exclude local application properties, build outputs, private fixtures and local configuration from any deployment context. Never send an existing local secret to a provider.
2. Give Flyway a [direct Neon connection](https://neon.com/docs/guides/flyway) with verified TLS. Use the same direct connection with a small Hikari pool for this single API instance. Configure the datasource with Spring environment variables. Start with minimum idle zero and maximum pool size four. Validate V1–V10 and a restore on disposable data before opening the beta.
3. Prepare a multi-stage Java 25 image for the API with a nonroot runtime, explicit Hibernate validation and open-in-view disabled. Bind `SERVER_PORT` to Render's assigned port and use `/api/v1/health` as the startup check. Smoke-test a database-backed route separately. Start with a 224 MiB Java heap cap and measure memory at cold start and under concurrent duels. Keep the local judge off and do not mount a container socket. Forward the original HTTPS scheme through the trusted proxy and verify Secure, HttpOnly and SameSite cookie attributes.
4. Set `VITE_WS_ORIGIN` on Vercel to the public Render WSS origin without a trailing slash. The [build configuration](../frontend/vercel.ts) uses [Vercel programmatic configuration](https://vercel.com/docs/project-configuration/vercel-ts) to send `/api/:path*` to the same Render host over HTTPS. Verify that private paths bypass edge caching and that cookies stay first-party on Vercel. Set `CODEVERSUS_CLIENT_ORIGIN` on Spring to the exact HTTPS frontend origin. The socket takes a 30-second, single-use member ticket in its first message. Do not put tickets or invitations in request logs. A reconnect fetches a fresh snapshot. A single Render instance keeps the in-memory ticket store and refresh notifications consistent.
5. Before any public access, add rate limits for guest creation, ticket issuance and submissions. Check quotas, bounded request sizes, database retention, privacy and the cold-start experience. Keep an independent recoverable backup. Run the two-browser workflow through the actual HTTPS origins, with a third guest excluded, and test reconnect after a service restart.

## Judge decision

For a zero subscription budget, prefer a dedicated spare machine under the owner's control if available. This still consumes electricity and requires maintenance. A production adapter would have the worker claim jobs over an authenticated outbound channel, with no inbound Docker access and no direct database access. Use disposable hardened isolation per compile and per run, deny network and metadata access, cap all resources and test cleanup on failure. The API must validate the worker result against the submission ID and pinned problem version. The existing worker protocol is local only.

If dedicated hardware is unavailable, approve a separate sandbox provider only after confirming Java 25, enforced limits, network denial, data retention, free quotas and cost controls. No external judge has been selected or authorized. Until this is resolved, keep hosted submissions closed. Neither public examples nor repository-visible seed fixtures are confidential. Provision fresh private judging data separately before public competition.

## Release checks

Require a green GitHub `build-and-test` check before merging. Re-run the opt-in container suite on the target architecture, check the production frontend build and confirm all services stay within quota. Record the deployed revision and a tested rollback plan. Roll back application versions only when compatible with the current schema. Preserve migration history and database contents.
