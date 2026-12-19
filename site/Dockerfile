# The landing page, built and served by nginx. The context is the root of the repository, because
# the page is built from the app's own art:
#   docker build -f site/Dockerfile -t heroweight-site .
FROM node:22-alpine AS build
WORKDIR /repo
COPY mobile/src/ui/art mobile/src/ui/art
COPY mobile/assets/images mobile/assets/images
COPY backend/src/test/resources/progression/rules.json backend/src/test/resources/progression/rules.json
COPY site site
RUN node site/build.mjs

FROM nginxinc/nginx-unprivileged:1.29-alpine
COPY site/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /repo/site/dist /usr/share/nginx/html
EXPOSE 8080
