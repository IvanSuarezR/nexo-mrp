FROM node:24.21.0-alpine AS build
WORKDIR /workspace
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:stable-alpine
ENV PORT=8080 \
    NGINX_ENVSUBST_FILTER="^(BACKEND_URL|PORT)$"
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /workspace/dist/frontend/browser /usr/share/nginx/html
EXPOSE 8080
