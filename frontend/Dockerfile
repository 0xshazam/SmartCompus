FROM nginx:1.30.6-alpine
LABEL org.opencontainers.image.source="https://github.com/0xshazam/SmartCompus"
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY dist/ /usr/share/nginx/html/
EXPOSE 80
