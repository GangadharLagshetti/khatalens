# KhataLens: first slice

Upload a text-based GST invoice PDF, extract fields, check totals, save, list.
Needs Java 21 and Maven 3.9+.

    mvn test
    mvn -pl apps/document-intelligence-service spring-boot:run

Open http://localhost:8083. Data is stored in an H2 file by default.

PostgreSQL: run `docker compose up -d`, then set
DB_URL=jdbc:postgresql://localhost:5432/kl_document_db, DB_USER=kl, DB_PASSWORD=localonly.

## Not built yet
Identity/login, Gmail integration, separate receipt and notification services, gateway,
RabbitMQ, OCR for scans and images, React/Android, AWS and CI.
The "workspace" selector does not isolate users. Do not expose this to a network.
The parser expects one labelled value per line; real invoice layouts will need more rules.
