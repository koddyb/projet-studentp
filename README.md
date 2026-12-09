# Plateforme de formation : Projet M1 MongoDB

Spring Boot 4 (Java 21) + MongoDB 7 + Next.js, le tout orchestré par Docker Compose (monorepo).

```
backend/   API Spring Boot (Maven wrapper)
frontend/  Next.js (App Router, TypeScript, Tailwind)
db/        init/ (index, user), seed/, queries/
e2e/       tests Playwright
docs/      cahier des charges, modèle, rapport
```

## Prérequis
Docker (Compose v2) et Git. JDK 21 / Node 24 sont optionnels (tout tourne dans Docker).

## Démarrage
```bash
make setup          # copie .env.example vers .env
# Éditer .env : remplacer chaque CHANGE_ME (jamais commité)
make up             # mode dev (hot reload) : mongo + backend + frontend
```
- Frontend : http://localhost:3000
- API : http://localhost:8080/actuator/health
- Mongo Express (optionnel) : `make dev-tools` puis http://localhost:8081
- Mode production-like : `docker compose -f docker-compose.yml up --build -d --wait`
- Repartir d'une base vide (rejoue `db/init`) : `make clean`

## Tests
`make test` (backend) · `make e2e` (Playwright, stack Docker lancée avec le seed).

## Workflow Git
GitHub Flow : `main` protégée, branches `feat/*` `fix/*` `docs/*`, PR avec 1 review et CI verte, conventional commits (en anglais). Jamais de secret dans le dépôt.
