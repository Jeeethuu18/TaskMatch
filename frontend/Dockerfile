# Stage 1: Build the React frontend with Node.js 22 Alpine
FROM node:22-alpine AS builder

WORKDIR /app

# Copy package manifests for deterministic dependency installation
COPY package.json package-lock.json ./

# Install dependencies using clean install
RUN npm ci

# Copy the remaining frontend source files
COPY . .

# Configure VITE_API_BASE_URL as a relative /api path for the production build
# This ensures all browser API requests target the same host and are handled via Nginx reverse proxy
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

# Build the production bundle into /app/dist
RUN npm run build

# Stage 2: Serve static production assets with Nginx Alpine
FROM nginx:alpine

# Copy custom Nginx configuration to replace default site configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy production build artifacts from the builder stage
COPY --from=builder /app/dist /usr/share/nginx/html

# Expose standard HTTP port
EXPOSE 80

# Start Nginx in the foreground
CMD ["nginx", "-g", "daemon off;"]
