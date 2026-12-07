# LawConnect Contabo deployment

This runbook deploys the Spring Boot backend and a fresh PostgreSQL database on the Contabo VPS. The Next.js frontend remains on Vercel.

## Production architecture

- Host Nginx owns public ports 80 and 443.
- Nginx proxies `lawconnect-api.levinoyugi.com` to `127.0.0.1:8080`.
- The Spring Boot container publishes port 8080 only on host loopback.
- PostgreSQL has no published host port and is reachable only through the private Compose network.
- The PostgreSQL volume is named `lawconnect_postgres_data`.
- PostgreSQL is capped at 2 GB RAM.
- Spring Boot is capped at 1.5 GB RAM with a 1 GB maximum Java heap.

Do not use `docker compose down -v` in production. The `-v` option deletes the PostgreSQL volume.

## 1. Install the tracked deployment on the VPS

Run as the non-root `levin` user:

```bash
sudo install -d -o levin -g levin -m 0750 /opt/lawconnect
git clone https://github.com/Levin010/LawConnect2.0.git /opt/lawconnect
cd /opt/lawconnect
cp .env.production.example .env.production
chmod 600 .env.production
```

If the repository already exists, use a reviewed `git pull --ff-only` instead of cloning over it.

## 2. Create production secrets

Generate independent values on the VPS:

```bash
openssl rand -base64 48
openssl rand -base64 48
openssl rand -hex 64
openssl rand -hex 32
```

Use them respectively for:

1. `POSTGRES_ADMIN_PASSWORD`
2. `POSTGRES_APP_PASSWORD`
3. `JWT_SIGNING_KEY`
4. `MPESA_CALLBACK_TOKEN`

Edit the private environment file directly on the VPS:

```bash
nano .env.production
```

Replace every required placeholder. Copy the existing Cloudinary and SMTP values directly from the current secret store; never paste them into chat, commit them, or include them in an image. Keep `MPESA_ENABLED=false` for the initial deployment.

## 3. Validate and start Compose

```bash
docker compose --env-file .env.production -f compose.prod.yaml config --quiet
docker compose --env-file .env.production -f compose.prod.yaml up -d --build
docker compose --env-file .env.production -f compose.prod.yaml ps
docker compose --env-file .env.production -f compose.prod.yaml logs --tail=200 server
```

The first server startup should show Flyway applying migrations V1 and V2, followed by successful Hibernate validation and application startup.

Verify both container health and the schema history:

```bash
curl --fail http://127.0.0.1:8080/actuator/health
docker compose --env-file .env.production -f compose.prod.yaml exec postgres sh -c 'psql -U "$POSTGRES_APP_USER" -d "$POSTGRES_DB" -c "select version, description, success from flyway_schema_history order by installed_rank;"'
```

## 4. Install and configure Nginx

```bash
sudo apt update
sudo apt install -y nginx certbot python3-certbot-nginx
sudo install -m 0644 deploy/nginx/lawconnect-api.conf /etc/nginx/sites-available/lawconnect-api
sudo ln -s /etc/nginx/sites-available/lawconnect-api /etc/nginx/sites-enabled/lawconnect-api
sudo nginx -t
sudo systemctl enable --now nginx
sudo systemctl reload nginx
```

If the symbolic link already exists, do not recreate it. Test the HTTP endpoint before requesting a certificate:

```bash
curl --fail http://lawconnect-api.levinoyugi.com/actuator/health
```

## 5. Enable HTTPS

```bash
sudo certbot --nginx -d lawconnect-api.levinoyugi.com --redirect
sudo certbot renew --dry-run
```

Verify:

```bash
curl --fail https://lawconnect-api.levinoyugi.com/actuator/health
sudo ss -lntp
sudo ufw status verbose
```

Expected network state:

- Ports 80 and 443 listen publicly through Nginx.
- Port 8080 listens only on `127.0.0.1`.
- Port 5432 is not published on the host.

## 6. Connect the Vercel frontend

After the backend passes HTTPS, REST, and WebSocket tests, configure the Vercel production environment:

```text
NEXT_PUBLIC_API_URL=https://lawconnect-api.levinoyugi.com
NEXT_PUBLIC_WS_URL=https://lawconnect-api.levinoyugi.com/ws
SERVER_API_URL=https://lawconnect-api.levinoyugi.com
```

Redeploy the frontend because the public variables are embedded during the Next.js build. Keep Render and Aiven available until the Contabo deployment has passed the smoke-test and observation period.

## Routine operations

```bash
cd /opt/lawconnect
docker compose --env-file .env.production -f compose.prod.yaml ps
docker compose --env-file .env.production -f compose.prod.yaml logs --tail=200 server
docker stats --no-stream
free -h
df -h /
```

Safe application update:

```bash
cd /opt/lawconnect
git pull --ff-only
docker compose --env-file .env.production -f compose.prod.yaml up -d --build
docker compose --env-file .env.production -f compose.prod.yaml ps
```

Never run an unreviewed cleanup command against Docker volumes. Contabo Auto Backup is the initial recovery mechanism, and a controlled restore test is required before retiring the old hosting services.
