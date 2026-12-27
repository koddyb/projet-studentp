.PHONY: setup secret up down logs dev-tools clean seed test test-local e2e
setup: ; test -f .env || cp .env.example .env
secret: setup ; bash scripts/gen-jwt-token.sh
up: setup ; docker compose up --build -d --wait
down: ; docker compose down
logs: ; docker compose logs -f
dev-tools: setup ; docker compose --profile dev up -d mongo-express
clean: ; docker compose down -v
seed: setup ; set -a; . ./.env; set +a; docker compose exec -T mongo mongosh --quiet -u "$$MONGO_ROOT_USER" -p "$$MONGO_ROOT_PASSWORD" --authenticationDatabase admin "$$MONGO_DB" --file /dev/stdin < db/seed/seed.js
test: setup ; docker compose run --rm --no-deps backend ./mvnw -B test
test-local: ; cd backend && ./mvnw -B test
e2e: ; cd e2e && npm ci && npx playwright test
