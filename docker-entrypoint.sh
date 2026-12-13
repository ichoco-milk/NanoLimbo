#!/bin/sh
set -eu
umask 077

if [ ! -e /data/settings.ini ]; then
    cp /opt/nanolimbo/settings.ini /data/settings.ini
fi

exec "$@"
