FROM postgres:16-alpine

RUN apk add --no-cache tzdata
COPY backup.sh /usr/local/bin/backup.sh
RUN chmod +x /usr/local/bin/backup.sh

ENTRYPOINT ["sh", "-c", "while true; do /usr/local/bin/backup.sh; sleep ${BACKUP_INTERVAL_SECONDS:-86400}; done"]
