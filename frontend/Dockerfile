# =============================================================================
# Angular + Nginx — Multi-stage Dockerfile
# Stage 1 (builder): Node.js compiles the Angular app to static files
# Stage 2 (runtime): Nginx serves the static files + reverse proxies /api
# =============================================================================

# --- Stage 1: Angular Build ---
FROM node:20-alpine AS builder
WORKDIR /app

ARG API_BASE_URL=/api/v1
ENV API_BASE_URL=${API_BASE_URL}

# Install deps first (cached unless package.json changes)
COPY package*.json ./
RUN --mount=type=cache,target=/root/.npm \
    npm ci --prefer-offline

# Copy source and build for production
COPY . .
RUN npm run build:prod


# --- Stage 2: Nginx Runtime ---
FROM nginx:1.27-alpine AS runtime

# Remove default nginx config
RUN rm /etc/nginx/conf.d/default.conf

# Copy our custom nginx config
COPY nginx/nginx.conf /etc/nginx/conf.d/default.conf

# Copy the built Angular app
COPY --from=builder /app/dist/storymaker-frontend/browser /usr/share/nginx/html

EXPOSE 80

# Nginx runs as root by default for port 80; acceptable in containerized environments
CMD ["nginx", "-g", "daemon off;"]
