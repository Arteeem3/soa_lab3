#!/usr/bin/env bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
WF1="${WILDFLY1_HOME:-$HOME/wildfly1}"

if [ -d "/usr/local/openjdk11" ]; then
    export JAVA_HOME="/usr/local/openjdk11"
elif [ -d "/usr/lib/jvm/java-17-openjdk" ]; then
    export JAVA_HOME="/usr/lib/jvm/java-17-openjdk"
fi
[ -n "$JAVA_HOME" ] && export PATH="$JAVA_HOME/bin:$PATH"

echo "=== SOA Lab 3 Independent Microservice Build & Deploy ==="
echo "ROOT_DIR : $ROOT_DIR"
echo "JAVA_HOME: ${JAVA_HOME:-default}"
echo "WF1      : $WF1"

echo "--> 1. Building Microservice 1: spacemarine-service (Java EE 8: api + ejb + jax-rs web)..."
(cd "$ROOT_DIR/spacemarine-service" && mvn clean package -DskipTests)

echo "--> 2. Building Microservice 2: starship-service (standalone Spring Boot JAR)..."
(cd "$ROOT_DIR/starship-service" && mvn clean package -DskipTests)

echo "--> 3. Checking SSL certificates..."
if [ ! -f "$SCRIPT_DIR/ssl/wildfly1.keystore.jks" ] || [ ! -f "$SCRIPT_DIR/ssl/starship-haproxy.pem" ]; then
    echo "    Missing SSL certificates, generating..."
    bash "$SCRIPT_DIR/ssl/generate-certs.sh"
fi

echo "--> 4. Configuring WildFly 1 ($WF1)..."
if [ -d "$WF1" ]; then
    cp "$SCRIPT_DIR/wildfly1/standalone.xml" "$WF1/standalone/configuration/standalone.xml"
    cp "$SCRIPT_DIR/ssl/wildfly1.keystore.jks" "$WF1/standalone/configuration/application.keystore"

    rm -f "$WF1/standalone/deployments/spacemarine-service.war"* 2>/dev/null || true
    rm -f "$WF1/standalone/deployments/"*.failed 2>/dev/null || true

    cp "$SCRIPT_DIR/postgresql-42.5.0.jar" "$WF1/standalone/deployments/"
    cp "$ROOT_DIR/spacemarine-service/spacemarine-ejb/target/spacemarine-ejb.jar" "$WF1/standalone/deployments/"
    cp "$ROOT_DIR/spacemarine-service/spacemarine-web/target/spacemarine-web.war" "$WF1/standalone/deployments/"
    echo "    Deployed to WildFly 1: postgresql-42.5.0.jar, spacemarine-ejb.jar, spacemarine-web.war"
else
    echo "    WARNING: $WF1 not found. Set WILDFLY1_HOME or create ~/wildfly1."
fi

echo "--> 5. Syncing frontend to ~/public_html/soa-lab3 (if ~/public_html exists)..."
if [ -d "$HOME/public_html" ]; then
    mkdir -p "$HOME/public_html/soa-lab3"
    cp "$ROOT_DIR/frontend/"* "$HOME/public_html/soa-lab3/"
    echo "    Frontend copied to $HOME/public_html/soa-lab3"
fi

echo ""
echo "=== Build & Deploy complete! ==="
echo "Service 1 EJB-JAR : $ROOT_DIR/spacemarine-service/spacemarine-ejb/target/spacemarine-ejb.jar"
echo "Service 1 Web-WAR : $ROOT_DIR/spacemarine-service/spacemarine-web/target/spacemarine-web.war"
echo "Service 2 Boot-JAR: $ROOT_DIR/starship-service/target/starship-service.jar"
echo ""
echo "Next step: $SCRIPT_DIR/stop-all.sh && $SCRIPT_DIR/start-all.sh"
