#!/usr/bin/env bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RUN_DIR="$ROOT_DIR/run"
LOG_DIR="$ROOT_DIR/logs"
WF1="${WILDFLY1_HOME:-$HOME/wildfly1}"

CONSUL_PORT="${CONSUL_PORT:-21500}"
CONSUL_DNS_PORT="${CONSUL_DNS_PORT:-21501}"
WF1_PORT="${WF1_PORT:-21038}"
SS1_PORT="${SS1_PORT:-21139}"
SS2_PORT="${SS2_PORT:-21140}"
HAPROXY_PORT="${HAPROXY_PORT:-21138}"
HAPROXY_STATS_PORT="${HAPROXY_STATS_PORT:-21184}"
EJB_POOL_MAX_SIZE="${EJB_POOL_MAX_SIZE:-20}"

mkdir -p "$RUN_DIR" "$LOG_DIR" "$RUN_DIR/consul-data"

export PATH="$HOME/bin:$HOME/.local/bin:/usr/local/bin:/usr/local/sbin:$PATH"
if [ -d "/usr/local/openjdk11" ]; then
    export JAVA_HOME="/usr/local/openjdk11"
    export PATH="$JAVA_HOME/bin:$PATH"
fi
unset _JAVA_OPTIONS JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS

CONSUL_BIN="$(command -v consul || true)"
HAPROXY_BIN="$(command -v haproxy || true)"

if [ -z "$CONSUL_BIN" ]; then
    echo "ERROR: 'consul' binary not found in PATH (checked \$HOME/bin too)."
    echo "Run: bash $SCRIPT_DIR/install-consul-helios.sh"
    exit 1
fi
if [ -z "$HAPROXY_BIN" ]; then
    echo "ERROR: 'haproxy' binary not found in PATH."
    echo "Ensure haproxy is installed or placed in \$HOME/bin/haproxy."
    exit 1
fi

STARSHIP_JAR="$ROOT_DIR/starship-service/target/starship-service.jar"
if [ ! -f "$STARSHIP_JAR" ]; then
    echo "ERROR: $STARSHIP_JAR not found. Run $SCRIPT_DIR/build-and-deploy.sh first."
    exit 1
fi

# 1. Consul
echo "--> [1/5] Starting Consul (HTTP :$CONSUL_PORT, DNS :$CONSUL_DNS_PORT)..."
GOMAXPROCS=2 nohup "$CONSUL_BIN" agent \
    -config-file="$SCRIPT_DIR/consul/consul-config.json" \
    -data-dir="$RUN_DIR/consul-data" \
    > "$LOG_DIR/consul.log" 2>&1 &
echo $! > "$RUN_DIR/consul.pid"

consul_ok=""
for i in $(seq 1 20); do
    sleep 1
    leader="$(curl -s "http://127.0.0.1:${CONSUL_PORT}/v1/status/leader" || true)"
    if [ -n "$leader" ] && [ "$leader" != "\"\"" ]; then
        consul_ok="yes"
        echo "    Consul is UP (leader=$leader, after ${i}s)"
        break
    fi
done
if [ "$consul_ok" != "yes" ]; then
    echo "ERROR: Consul did not elect a leader. Check $LOG_DIR/consul.log"
    exit 1
fi

# 2. WildFly 1 (spacemarine-ejb.jar + spacemarine-web.war)
echo "--> [2/5] Starting WildFly 1 (HTTPS :$WF1_PORT, EJB pool max-size=$EJB_POOL_MAX_SIZE)..."
rm -f "$WF1/standalone/deployments/"*.failed 2>/dev/null || true

export JAVA_OPTS="-Xms128m -Xmx512m -XX:MaxMetaspaceSize=256m -XX:MaxDirectMemorySize=64m -Xss192k -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:CICompilerCount=2 -Dorg.jboss.weld.bootstrap.concurrentDeployment=false -Dorg.jboss.as.server.boot.threads=4 -Djboss.msc.max.container.threads=4 -Dspacemarine.ejb.pool.max-size=${EJB_POOL_MAX_SIZE} -Dconsul.port=${CONSUL_PORT}"
nohup "$WF1/bin/standalone.sh" -b 0.0.0.0 -bmanagement 0.0.0.0 \
    > "$LOG_DIR/wildfly1.log" 2>&1 &
echo $! > "$RUN_DIR/wildfly1.pid"

wf_code=""
for i in $(seq 1 24); do
    sleep 5
    wf_code="$(curl -k -s -o /dev/null -w "%{http_code}" "https://127.0.0.1:${WF1_PORT}/api/v1/health" || true)"
    if [ "$wf_code" = "200" ]; then
        echo "    WildFly 1 is UP (/api/v1/health -> 200 after $((i*5))s)"
        break
    fi
done
if [ "$wf_code" != "200" ]; then
    echo "ERROR: WildFly 1 did not respond 200 on /api/v1/health (got: $wf_code). Check $LOG_DIR/wildfly1.log"
    exit 1
fi

echo "    Waiting for 'spacemarine-service' registration in Consul..."
for i in $(seq 1 15); do
    reg="$(curl -s "http://127.0.0.1:${CONSUL_PORT}/v1/health/service/spacemarine-service?passing=true" || true)"
    if echo "$reg" | grep -q "spacemarine-service"; then
        echo "    Consul reports 'spacemarine-service' as PASSING!"
        break
    fi
    sleep 2
done

# 3 & 4. Two Spring Boot instances of starship-service
BOOT_JVM_OPTS="-Xms64m -Xmx256m -XX:MaxMetaspaceSize=128m -Xss192k -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:CICompilerCount=2"

start_starship() {
    local idx="$1"
    local port="$2"
    echo "--> [$((idx+2))/5] Starting starship-service #$idx (Spring Boot HTTPS :$port)..."
    nohup java $BOOT_JVM_OPTS -jar "$STARSHIP_JAR" \
        --server.port="$port" \
        --server.tomcat.threads.max=10 \
        --server.tomcat.threads.min-spare=2 \
        --spring.cloud.consul.host=127.0.0.1 \
        --spring.cloud.consul.port="$CONSUL_PORT" \
        > "$LOG_DIR/starship-${port}.log" 2>&1 &
    echo $! > "$RUN_DIR/starship-${port}.pid"

    local scode=""
    for i in $(seq 1 20); do
        sleep 2
        scode="$(curl -k -s -o /dev/null -w "%{http_code}" "https://127.0.0.1:${port}/actuator/health" || true)"
        if [ "$scode" = "200" ]; then
            echo "    starship-service #$idx (:$port) is UP (after $((i*2))s)"
            return 0
        fi
    done
    echo "ERROR: starship-service #$idx (:$port) did not start (code=$scode). Check $LOG_DIR/starship-${port}.log"
    exit 1
}

start_starship 1 "$SS1_PORT"
start_starship 2 "$SS2_PORT"

# 5. HAProxy Load Balancer
echo "--> [5/5] Starting HAProxy (HTTPS :$HAPROXY_PORT; stats :$HAPROXY_STATS_PORT)..."
HAPROXY_CFG="$RUN_DIR/haproxy.cfg"
CERT_PATH="$SCRIPT_DIR/ssl/starship-haproxy.pem"

HAPROXY_MODE="static"
if [ "${HAPROXY_STATIC:-0}" != "1" ] && [ -f "$SCRIPT_DIR/haproxy/haproxy.cfg.consul-dns.template" ]; then
    sed -e "s|__CERT_PATH__|${CERT_PATH}|g" \
        -e "s|__CONSUL_DNS_PORT__|${CONSUL_DNS_PORT}|g" \
        "$SCRIPT_DIR/haproxy/haproxy.cfg.consul-dns.template" > "$HAPROXY_CFG"
    if "$HAPROXY_BIN" -c -f "$HAPROXY_CFG" >/dev/null 2>&1; then
        HAPROXY_MODE="consul-dns (dynamic SRV discovery)"
    else
        echo "    HAProxy does not support server-template/resolvers; falling back to static backend config."
        sed "s|__CERT_PATH__|${CERT_PATH}|g" "$SCRIPT_DIR/haproxy/haproxy.cfg.template" > "$HAPROXY_CFG"
        "$HAPROXY_BIN" -c -f "$HAPROXY_CFG"
    fi
else
    sed "s|__CERT_PATH__|${CERT_PATH}|g" "$SCRIPT_DIR/haproxy/haproxy.cfg.template" > "$HAPROXY_CFG"
    "$HAPROXY_BIN" -c -f "$HAPROXY_CFG"
fi

echo "    HAProxy discovery mode: $HAPROXY_MODE"
nohup "$HAPROXY_BIN" -f "$HAPROXY_CFG" > "$LOG_DIR/haproxy.log" 2>&1 &
echo $! > "$RUN_DIR/haproxy.pid"

lb_code=""
for i in $(seq 1 10); do
    sleep 2
    lb_code="$(curl -k -s -o /dev/null -w "%{http_code}" -X POST "https://127.0.0.1:${HAPROXY_PORT}/api/v1/starship/1/unload-all" || true)"
    if [ "$lb_code" = "200" ]; then
        break
    fi
done

echo ""
echo "================ SOA LAB 3 STATUS ================"
echo "Consul UI/API     : http://helios:${CONSUL_PORT}/ui"
echo "SpaceMarine (WF1) : https://helios:${WF1_PORT}/api/v1/space-marines  (health HTTP $wf_code)"
echo "Starship #1       : https://127.0.0.1:${SS1_PORT}"
echo "Starship #2       : https://127.0.0.1:${SS2_PORT}"
echo "HAProxy (Starship): https://helios:${HAPROXY_PORT}/api/v1/starship   (HTTP $lb_code, mode=$HAPROXY_MODE)"
echo "HAProxy Stats     : http://helios:${HAPROXY_STATS_PORT}/stats"
echo "User threads      : $(ps -H -U "$USER" 2>/dev/null | wc -l || true)"
echo "Logs directory    : $LOG_DIR"
echo "=================================================="
