FROM node:24.23.0-trixie-slim@sha256:83079001d4ca6bf276035aa1c7b819b9542fc87a858a4fdc52ccc014bbf92143 AS build
WORKDIR /build

COPY .node-version package.json pnpm-lock.yaml ./
RUN test "$(node --version)" = "v$(tr -d '\r\n' < .node-version)" \
    && npm install --global "$(node -p 'require("./package.json").packageManager')" \
    && pnpm install --frozen-lockfile

COPY . .
RUN pnpm run typecheck \
    && pnpm run lint \
    && pnpm run format:check \
    && pnpm run test \
    && pnpm run build

FROM nginx/nginx-unprivileged:1.30.6@sha256:bf862988aa6e67f92cf0ddeeeb53c1e23023bc71132e444e7f6f7605f68dd8a5 AS runtime
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/ /opt/quizforge/

USER 101
EXPOSE 8080
