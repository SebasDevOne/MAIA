# Frontend de MAIA: se compila con Node y se sirve con nginx.
# nginx entrega la SPA y reenvía /api y /actuator al backend, así el navegador habla con un solo
# origen (sin CORS) igual que con el proxy de desarrollo.

# ---------- 1. Build ----------
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
# npm ci falla en Linux con un lockfile generado en Windows por un error conocido de npm con las
# dependencias opcionales de Tailwind (@emnapi en oxide-wasm32). npm install respeta las versiones
# fijadas en el lock y completa solo lo que falta para esta plataforma.
RUN npm install --no-audit --no-fund
COPY . .
RUN npm run build

# ---------- 2. Servidor ----------
FROM nginx:1.27-alpine
# URL interna del backend dentro de la red de Docker (se puede cambiar al levantar el contenedor).
ENV MAIA_BACKEND_URL=http://backend:8080
COPY docker/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/maia/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=10s --timeout=3s --retries=5 CMD wget -qO- http://127.0.0.1/healthz || exit 1
