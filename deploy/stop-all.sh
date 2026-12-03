#!/usr/bin/env bash

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RUN_DIR="$ROOT_DIR/run"

stop_by_pidfile() {
    local name="$1"
    local pidfile="$2"
    if [ -f "$pidfile" ]; then
        local pid
        pid="$(cat "$pidfile")"
        if kill -0 "$pid" 2>/dev/null; then
            echo "--> Stopping $name (PID $pid)..."
            kill "$pid" 2>/dev/null || true
            for _ in $(seq 1 10); do
                if ! kill -0 "$pid" 2>/dev/null; then
                    break
                fi
                sleep 1
            done
            if kill -0 "$pid" 2>/dev/null; then
                echo "    Force killing $name (PID $pid)..."
                kill -9 "$pid" 2>/dev/null || true
            fi
        fi
        rm -f "$pidfile"
    fi
}

stop_by_pidfile "HAProxy" "$RUN_DIR/haproxy.pid"
stop_by_pidfile "starship-service #1" "$RUN_DIR/starship-21139.pid"
stop_by_pidfile "starship-service #2" "$RUN_DIR/starship-21140.pid"
stop_by_pidfile "WildFly 1" "$RUN_DIR/wildfly1.pid"
stop_by_pidfile "Consul" "$RUN_DIR/consul.pid"

pkill -f "$RUN_DIR/haproxy.cfg" 2>/dev/null || true
pkill -f "starship-service.jar" 2>/dev/null || true
pkill -f "jboss-modules.jar" 2>/dev/null || true
pkill -f "consul-config.json" 2>/dev/null || true

sleep 2
echo "All SOA Lab 3 processes stopped."

