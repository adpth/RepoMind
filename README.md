# RepoMind

RepoMind helps you get oriented in a GitHub repository. Sign in, pick a repository, and ask how a feature works. RepoMind streams an answer and links to the source lines it used.

The homepage includes a fictional notes app you can try without signing in. Open the code excerpt to see why archived notes can't be edited.

![RepoMind homepage showing the archived-note example and its source excerpt](docs/repomind-home.png)

## How it works

The Spring Boot backend fetches files from GitHub and indexes them in the background. It stores OpenAI embeddings, file paths, and line ranges in PostgreSQL with pgvector. When you ask a question, it searches the selected repository's index and streams the answer to the Next.js frontend using Server-Sent Events. Re-index after changing the repository if you want answers based on the latest code.

## Run locally

You'll need Java 21 or newer, Node.js 20.9 or newer, Docker with Compose, a GitHub OAuth app, and an OpenAI API key.

1. Start the database from the repository root.

   ```sh
   docker compose up -d --wait postgres
   ```

   PostgreSQL listens on port 5433 by default. If you set `REPOMIND_DB_PORT`, use the same port in the JDBC URL.

2. Register a [GitHub OAuth app](https://github.com/settings/applications/new). Use `http://localhost:3000` as the homepage and `http://localhost:8080/login/oauth2/code/github` as the authorization callback. Generate a client secret, then put these settings in a local `backend/.env.local` file. Replace the credential values before starting the backend. Use a persistent encryption password and a random hex salt (generate one with `openssl rand -hex 16`).

   ```sh
   SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/repomind
   SPRING_DATASOURCE_USERNAME=postgres
   SPRING_DATASOURCE_PASSWORD=postgres
   SPRING_JPA_HIBERNATE_DDL_AUTO=update
   SPRING_AI_VECTORSTORE_PGVECTOR_INITIALIZESCHEMA=true
   SPRING_AI_VECTORSTORE_PGVECTOR_DIMENSIONS=1536
   SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENTID='your-client-id'
   SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENTSECRET='your-client-secret'
   SPRING_AI_OPENAI_API_KEY='your-openai-api-key'
   APP_TOKEN_ENCRYPTOR_PASSWORD='your-encryption-password'
   APP_TOKEN_ENCRYPTOR_SALT='your-hex-salt'
   APP_FRONTEND_URL=http://localhost:3000
   APP_CORS_ALLOWED_ORIGINS=http://localhost:3000
   ```

3. Start Spring Boot from the repository root.

   ```sh
   cd backend
   set -a
   . ./.env.local
   set +a
   ./mvnw spring-boot:run
   ```

4. In a second terminal, start the frontend from the repository root.

   ```sh
   cd client
   npm ci
   npm run dev
   ```

Open [RepoMind on localhost](http://localhost:3000). If you change the frontend or backend URL, update the OAuth callback, CORS origin, and `NEXT_PUBLIC_API_BASE_URL` to match. Use the same hostname for both servers so the browser can share the session cookie across ports.
