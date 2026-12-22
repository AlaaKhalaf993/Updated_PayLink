# Deployment comparison

PayLink today runs locally with docker compose: the app, PostgreSQL and the
three biller mocks. This page compares it with two cloud options. Costs are
described in relative terms in the table below and in numbers in the AWS estimate
at the end of the page.

| | Local (docker compose) | Cloud VM | Managed container service |
|---|---|---|---|
| What it is | Compose on a team laptop or self-hosted runner | One rented server running the same compose file | The provider runs our Docker image; database is a managed service |
| Cost | No rent, but a machine that must stay on and someone's time | Small fixed monthly cost, paid even when idle | Pay for what runs; usually the highest cost for a small steady load, plus a managed database fee |
| Scaling | None. One machine, one instance of the app | Vertical only (bigger server) or manual copies behind a load balancer | Horizontal and automatic: more instances when load grows |
| Setup effort | Lowest. Already working | Medium. Install Docker, secure the server, manage updates | Medium to high. Registry, networking, secrets, managed database |
| Main risks | Laptop off or lost means PayLink is down; no backups unless we add them; not reachable by real billers | Single point of failure; we patch the OS and secure it ourselves; manual backups | Cost can grow without notice; provider lock-in; more moving parts to configure |
| Rollback | Check out the previous commit (or `git revert`), run `docker compose up -d --build`, then check `/actuator/health` by hand. The pipeline does not keep tagged images, so there is no image to redeploy | Same, by hand over SSH | Built in: route traffic back to the previous revision |
| Fit for PayLink | Course work, demos, development | A small pilot with real billers | Production with real money and growth |
## Points that matter for a payment system

- **Billers need a public address.** The TopUpNet callback (`/callbacks/topupnet`) must be reachable from outside. A laptop is not; both cloud options solve this.
- **Money data needs backups.** Local has none by default. A managed database gives automated backups and point-in-time recovery; on a VM we must set them up.
- **Secrets.** `ELECTROCO_SECRET` and database passwords must come from environment variables or a secret store, never from the repository. The default `dev-secret` is for mocks only.
- **Database migrations.** Flyway runs at startup. With several app instances (managed containers), migrations must run once, not in every instance.
- **Rollback of a migration.** Rolling back the image does not undo a migration. Migrations must stay backward compatible for one version, or we restore from a backup.
- **Biller timeouts.** The 10 second timeout and the UNKNOWN outcome do not change between environments, but network latency to real billers does; test it before going live.

## Recommendation

Keep docker compose for development and for the course deliverable. For a
first real deployment, use a managed container service with a managed
database, because backups, rollback and a public address matter more for a
payment system than saving a small monthly cost. A VM is a reasonable cheaper
step if the team can maintain the server.

## Cost estimate (AWS, us-east-1)

Provider: AWS. This is an illustrative, single-region estimate for **US East (N. Virginia), us-east-1**, Linux, 730 hours/month, on-demand, USD, using 20 GB storage and one small always-on environment. It is not a quote and is not a capacity recommendation. Recalculate the complete design in the [AWS Pricing Calculator](https://calculator.aws/#/estimate) before submission or deployment. Pricing pages are dynamic and the estimate snapshot is dated 2026-12-19.

Sizing assumption: 100,000 payments a month is about 3,300 a day and about 2.3 a minute. This is
a monthly average. NFR-02 (100 payments a second for one minute) is a peak, and this estimate
does not claim that either configuration meets it; that is measured by the load test in
`docs/performance.md`.

| Item | VM (EC2) | Managed containers |
|---|---|---|
| Compute | t3.small, 2 vCPU, 2 GB at $0.0209/h: about $15.26 | Fargate, 2 always-on tasks of 0.5 vCPU and 1 GB: about $36.04 |
| Storage | EBS 20 GB gp3: $1.60 | RDS PostgreSQL db.t4g.micro $11.68 + 20 GB gp3 $2.30 |
| Load balancer | none | ALB $16.43 + about 1 LCU $5.84 |
| Public IPv4 ($0.005/h each) | 1 address: $3.65 | ALB in 2 zones: $7.30; NAT gateway: $3.65 |
| NAT gateway | none | $32.85 + about 10 GB processed $0.45 |
| **Indicative total per month** | **about $20.51** | **about $116.54** |

Rate assumptions and source checks (US East, on-demand): t3.small $0.0209/h; Fargate $0.04048 per vCPU-hour and $0.004445 per GB-hour; ALB $0.0225/h plus $0.008 per LCU-hour; NAT gateway $0.045/h plus $0.045/GB; public IPv4 $0.005/h; EBS gp3 $0.08/GB-month. The RDS db.t4g.micro $0.016/h and RDS gp3 $0.115/GB-month figures remain provisional and must be confirmed in the AWS Pricing Calculator for the selected PostgreSQL version, storage and Single-AZ setting. The table assumes 1 LCU for the ALB, 10 GB/month NAT processing, one NAT gateway, two public IPv4 addresses for the ALB and one for NAT, no Multi-AZ, and no extra backup retention.

What the numbers show:

- The NAT gateway is about a third of the managed cost, and it is billed every hour even with no
  traffic. Putting the tasks in public subnets removes it (about $36.5) but gives each task a
  public address (about $3.65 each) and a weaker network boundary.
- Not included: internet data transfer, CloudWatch Logs, RDS Multi-AZ (roughly doubles the
  database cost), backups beyond the free allowance, and taxes.
- The managed option costs about six times the VM for a small steady load. What that money
  buys is the load balancer, a managed database with backups, and rollback by revision.