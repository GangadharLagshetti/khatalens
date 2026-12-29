# KhataLens: first slice

Upload a text-based GST invoice PDF, extract fields, check totals, save, list.
Needs Java 21 and Maven 3.9+.

    mvn test
    mvn -pl apps/document-intelligence-service spring-boot:run

Open http://localhost:8083. Data is stored in an H2 file by default.

PostgreSQL: run `docker compose up -d`, then set
DB_URL=jdbc:postgresql://localhost:5432/kl_document_db, DB_USER=kl, DB_PASSWORD=localonly.

## Login and OCR
Create an account at http://localhost:8083/register, then log in.
For scans and images, install Tesseract and add it to PATH, or set TESSERACT_CMD to the program's full path.

## Gmail
In Google Cloud, enable the Gmail API, create a Web application OAuth client with redirect URI
http://localhost:8083/api/v1/oauth/google/callback, and add yourself as a test user.
Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET in the environment before starting the app.
A scan checks up to 25 matching emails from the last 30 days.

## Not built yet
Separate services and gateway, RabbitMQ, React, Android, AWS deployment.
No email verification or login rate limit. Keep this on your machine.
