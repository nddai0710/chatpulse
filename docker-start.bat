@echo off
echo =============================================================================
echo Starting ChatPulse Services with Docker Compose...
echo =============================================================================

docker-compose up -d --build

echo.
echo =============================================================================
echo ChatPulse Services Started!
echo - Frontend UI   : http://localhost:3000
echo - Backend API   : http://localhost:8080
echo - Swagger Docs  : http://localhost:8080/swagger-ui/index.html
echo - PostgreSQL    : localhost:5432 (db: chat_db, user: postgres)
echo =============================================================================
echo Run 'docker-compose logs -f' to view live container logs.
echo Run 'docker-compose down' to stop all services.
echo =============================================================================
pause

