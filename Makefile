.PHONY: setup secret up down logs dev-tools clean test e2e
setup: ; test -f .env || cp .env.example .env
secret: setup ; bash scripts/gen-jwt-token.sh
up: setup ; docker compose up --build -d --wait
down: ; docker compose down
logs: ; docker compose logs -f
dev-tools: setup ; docker compose --profile dev up -d mongo-express
clean: ; docker compose down -v
test: ; cd backend && ./mvnw -B test
e2e: ; cd e2e && npm ci && npx playwright test
