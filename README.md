# Application Metrics Monitoring – Java + Prometheus + Grafana

Course-end project for **Monitoring and Logging**.

A Java (Spring Boot) book API publishes **custom metrics** with Micrometer. **Prometheus** scrapes them, and a **Grafana** dashboard shows API requests, response times and stock levels in real time. Everything runs with Docker Compose on a Hetzner Cloud VPS.

> 🔒 **Security note:** the server's IP address, host and firewall names and the Grafana admin password are not included in this repository, the documents or the screenshots. Placeholders such as `<SERVER-IP>` and `vps-node` are used instead. The real password lives only in a `.env` file on the server, which is excluded by `.gitignore`.

## Architecture

```
traffic (simulated customers) ──► bookstore-app (Java, :8082)
                                     │ /actuator/prometheus
                                     ▼
node-exporter (server metrics) ──► Prometheus (:9090)
                                     │
                                     ▼
                                  Grafana (:3000) ── "Bookstore API Metrics" dashboard
```

| Container | Image | Role | Port |
|-----------|-------|------|------|
| bookstore-app | built from `app/Dockerfile` | Java book API with custom metrics | 8082 → 8080 |
| prometheus | `prom/prometheus` | Metric server | 9090 |
| node-exporter | `prom/node-exporter` | Server metrics | internal only |
| grafana | `grafana/grafana` | Dashboards | 3000 |
| traffic | `curlimages/curl` | Calls the API every 2 s for live data | – |

## Custom metrics

| Metric | Type | Meaning |
|--------|------|---------|
| `api_book_requests_total{title, action}` | Counter | API requests per book (list / view / order) |
| `api_book_response_seconds_*{title}` | Timer | API response time per book |
| `books_in_stock{title}` | Gauge | Current stock per book |
| `api_book_out_of_stock_total{title}` | Counter | Orders that found the stock empty |

## Repository structure

```
app/                         Spring Boot app (pom.xml, Dockerfile, source code)
prometheus/prometheus.yml    Scrape jobs: prometheus, bookstore-app, node-exporter
grafana/bookstore-dashboard.json   Dashboard as code (import into Grafana)
docker-compose.yml           The five containers, network and volumes
.env.example                 Template for the Grafana admin password
docs/                        Project writeup and screenshots (PDF)
screenshots/                 Screenshots of each step
```

## Run it

```bash
git clone https://github.com/ckaltenbach904/monitoring-prometheus-grafana-java.git
cd monitoring-prometheus-grafana-java
echo "GRAFANA_ADMIN_PASSWORD=$(openssl rand -hex 12)" > .env && chmod 600 .env
docker compose up -d --build
docker compose ps
```

- Java API: `http://<SERVER-IP>:8082/api/books`
- Prometheus: `http://<SERVER-IP>:9090` → Status → Target health (all UP)
- Grafana: `http://<SERVER-IP>:3000` (user `admin`, password from `.env`)
  1. Connections → Data sources → Prometheus, URL `http://prometheus:9090` → **Save & test**
  2. Dashboards → New → Import → paste `grafana/bookstore-dashboard.json` → select the Prometheus data source

Allow ports 3000, 9090 and 8082 in the cloud firewall **only for your own IP**, because Prometheus and the API have no login. Stop everything with `docker compose down`.

## Dashboard panels

| Panel | Type | PromQL |
|-------|------|--------|
| API requests per second by book | Time series | `sum by (title) (rate(api_book_requests_total[1m]))` |
| Average API response time (ms) | Time series | `sum by (title) (rate(api_book_response_seconds_sum[1m])) / sum by (title) (rate(api_book_response_seconds_count[1m])) * 1000` |
| Books in stock | Gauge | `books_in_stock` |
| Total API requests | Stat | `sum(api_book_requests_total)` |

## Screenshots

**01 – GitHub repository with the project files**
![](screenshots/01_github_repository.png)

**02 – Pre-check: free ports, memory and disk**
![](screenshots/02_precheck_ports_memory.png)

**03 – Hetzner firewall rules**
![](screenshots/03_hetzner_firewall_rules.png)

**04 – All containers running (Task 1)**
![](screenshots/04_containers_running.png)

**05 – API responses (Task 2)**
![](screenshots/05_api_responses.png)

**06 – Custom metrics at /actuator/prometheus (Task 2)**
![](screenshots/06_custom_metrics_endpoint.png)

**07 – Prometheus targets all UP (Tasks 1 and 2)**
![](screenshots/07_prometheus_targets_up.png)

**08 – PromQL query `books_in_stock` (Task 2)**
![](screenshots/08_promql_books_in_stock.png)

**09 – Grafana data source connected (Task 3)**
![](screenshots/09_grafana_datasource_ok.png)

**10 – Grafana dashboard: time series, gauge and stat (Task 4)**
![](screenshots/10_grafana_dashboard.png)

**11 – Panel editor with the PromQL query (Task 4)**
![](screenshots/11_panel_editor_promql.png)

## Documents

- [Project writeup (PDF)](docs/Project%20Writeup%20-%20Monitoring%20Prometheus%20Grafana.pdf)
- [All screenshots (PDF)](docs/Screenshots%20-%20Monitoring%20Prometheus%20Grafana.pdf)

## Tools

Java 21 · Spring Boot 3.5 · Micrometer · Prometheus · Grafana · Node Exporter · Docker Compose · Hetzner Cloud
