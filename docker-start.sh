#!/usr/bin/env bash
# =============================================================================
# Starting ChatPulse Services with Docker Compose
# =============================================================================

set -e

echo "============================================================================="
echo "Starting ChatPulse Services with Docker Compose..."
echo "============================================================================="

docker-compose up -d --build

echo ""
echo "============================================================================="
echo "ChatPulse Services Started Successfully!"
echo " - Frontend UI   : http://localhost:3000"
echo " - Backend API   : http://localhost:8080"
echo " - Swagger Docs  : http://localhost:8080/swagger-ui/index.html"
echo " - PostgreSQL    : localhost:5432 (db: chat_db, user: postgres)"
echo "============================================================================="
echo "Use 'docker-compose logs -f' to follow logs."
echo "Use 'docker-compose down' to stop services."
echo "============================================================================="

